package com.example.androidgpssportsmap.utils

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.util.Log
import com.example.androidgpssportsmap.api.Connection
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import java.io.IOException
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import retrofit2.HttpException

private const val MIN_BATCH = 10   // n: send once this many points are waiting
private const val MAX_BATCH = 100  // m: never send more than this in one request
private const val TAG = "QueueManager"

/** Persistent upload queue for route points, grouped by user email and recording. */
object QueueManager {

    private var db: QueueDbHelper? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))
    private val mutex = Mutex()
    private var isOnline = false

    fun init(context: Context) {
        if (db != null) return
        val appContext = context.applicationContext
        db = QueueDbHelper(appContext)
        watchNetwork(appContext)
    }

    /** Saves the point to disk, then uploads if a full group is waiting. */
    @OptIn(ExperimentalUuidApi::class, ExperimentalTime::class)
    fun add(
        sessionId: String,
        type: String,
        latitude: Double,
        longitude: Double,
        accuracy: Float,
        breakBefore: Boolean = false
    ) {
        // Created now, so retries send the same id and the original time
        val point = JsonObject().apply {
            addProperty("clientEventId", Uuid.random().toString())
            addProperty("locationTypeId", locationTypeId(type))
            addProperty("recordedAt", Clock.System.now().toString())
            addProperty("latitude", latitude)
            addProperty("longitude", longitude)
            addProperty("accuracy", accuracy)
            addProperty("breakBefore", breakBefore)
        }

        scope.launch {
            try {
                val email: String? = getUserEmail()
                if (email == null) {
                    Log.e(TAG, "No user email, point not queued")
                    return@launch
                }
                db?.insert(email, sessionId.trim('"'), point.toString())
                flush(MIN_BATCH)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Could not queue point", e)
            }
        }
    }

    /** Sends everything waiting, including groups smaller than n. */
    suspend fun flushAll() = flush(1)

    // TODO: check these against the server's location type ids
    private fun locationTypeId(type: String): Int = when (type) {
        "LOC" -> 1
        "WP" -> 2
        "CP" -> 3
        else -> throw IllegalArgumentException("Unknown point type: $type")
    }

    private suspend fun flush(minSize: Int) = mutex.withLock {
        val queue = db ?: return@withLock

        try {
            val email: String = getUserEmail() ?: return@withLock

            for (sessionId in queue.sessionIds(email)) {
                while (true) {
                    val batch = queue.nextBatch(email, sessionId, MAX_BATCH)
                    if (batch.size < minSize) break

                    try {
                        upload(sessionId, batch.map { it.second })
                        queue.delete(batch.map { it.first })
                    } catch (e: HttpException) {
                        Log.e(TAG, "Upload failed: HTTP ${e.code()}", e)
                        // Temporary problem: stop and retry later
                        if (e.code() in listOf(401, 408, 429) || e.code() >= 500) {
                            return@withLock
                        }
                        // Rejected: keep the points, but don't block other recordings
                        break
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            Log.d(TAG, "No connection, points stay queued: ${e.message}")
        } catch (e: Exception) {
            Log.e(TAG, "Flush failed", e)
        }
    }

    private suspend fun upload(sessionId: String, points: List<String>) {
        val array = JsonArray()
        points.forEach { array.add(JsonParser.parseString(it)) }
        val body = JsonObject().apply { add("points", array) }

        suspend fun send() = Connection.api.uploadLocations(
            authorization = "Bearer ${readToken("access_token")}",
            id = sessionId,
            body = body
        )

        try {
            send()
        } catch (e: HttpException) {
            // The token may have expired while offline: renew and try once more
            if (e.code() != 401 || !renew()) throw e
            send()
        }
    }

    private fun watchNetwork(context: Context) {
        val manager = context.getSystemService(ConnectivityManager::class.java)

        manager.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
            override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                val online = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                // Only act when going from offline to online
                if (online && !isOnline) scope.launch { flushAll() }
                isOnline = online
            }

            override fun onLost(network: Network) {
                isOnline = false
            }
        })
    }
}

private class QueueDbHelper(context: Context) :
    SQLiteOpenHelper(context, "upload_queue.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE queue (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                email TEXT NOT NULL,
                session_id TEXT NOT NULL,
                payload TEXT NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun insert(email: String, sessionId: String, payload: String) {
        val values = ContentValues().apply {
            put("email", email)
            put("session_id", sessionId)
            put("payload", payload)
        }
        writableDatabase.insertOrThrow("queue", null, values)
    }

    fun sessionIds(email: String): List<String> =
        readableDatabase.rawQuery(
            "SELECT session_id FROM queue WHERE email = ? GROUP BY session_id ORDER BY MIN(id)",
            arrayOf(email)
        ).use { cursor ->
            buildList { while (cursor.moveToNext()) add(cursor.getString(0)) }
        }

    /** Oldest points first, as (row id, JSON) pairs. */
    fun nextBatch(email: String, sessionId: String, limit: Int): List<Pair<Long, String>> =
        readableDatabase.rawQuery(
            "SELECT id, payload FROM queue WHERE email = ? AND session_id = ? " +
                    "ORDER BY id LIMIT $limit",
            arrayOf(email, sessionId)
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) add(cursor.getLong(0) to cursor.getString(1))
            }
        }

    fun delete(ids: List<Long>) {
        writableDatabase.delete("queue", "id IN (${ids.joinToString(",")})", null)
    }
}
