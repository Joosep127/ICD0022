package com.example.androidgpssportsmap.db

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.example.androidgpssportsmap.model.Point

object PointContract {
    object PointEntry {
        const val TABLE_NAME = "points"
        const val COLUMN_ID = "_id"
        const val COLUMN_LATITUDE = "latitude"
        const val COLUMN_LONGITUDE = "longitude"
        const val COLUMN_TYPE = "type"
        const val COLUMN_SESSION_ID = "session_id"
    }
}

class PointDbHelper(context: Context) : SQLiteOpenHelper(
    context,
    DATABASE_NAME,
    null,
    DATABASE_VERSION
) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE ${PointContract.PointEntry.TABLE_NAME} (
                ${PointContract.PointEntry.COLUMN_ID} INTEGER PRIMARY KEY AUTOINCREMENT,
                ${PointContract.PointEntry.COLUMN_LATITUDE} REAL NOT NULL,
                ${PointContract.PointEntry.COLUMN_LONGITUDE} REAL NOT NULL,
                ${PointContract.PointEntry.COLUMN_TYPE} TEXT NOT NULL,
                ${PointContract.PointEntry.COLUMN_SESSION_ID} TEXT NOT NULL
            )
        """.trimIndent())

        db.execSQL("""
            CREATE INDEX idx_points_session_id
            ON ${PointContract.PointEntry.TABLE_NAME} (
                ${PointContract.PointEntry.COLUMN_SESSION_ID},
                ${PointContract.PointEntry.COLUMN_ID}
            )
        """.trimIndent())
    }

    override fun onUpgrade(
        db: SQLiteDatabase,
        oldVersion: Int,
        newVersion: Int
    ) {
        // apparently migrations here
    }

    fun insertPoint(point: Point): Long {
        val values = ContentValues().apply {
            put(PointContract.PointEntry.COLUMN_LATITUDE, point.latitude)
            put(PointContract.PointEntry.COLUMN_LONGITUDE, point.longitude)
            put(PointContract.PointEntry.COLUMN_TYPE, point.type)
            put(PointContract.PointEntry.COLUMN_SESSION_ID, point.sessionId)
        }

        return writableDatabase.insert(
            PointContract.PointEntry.TABLE_NAME,
            null,
            values
        )
    }

    fun getPointsAfter(
        sessionId: String,
        lastDrawnId: Long
    ): List<Point> {

        val points = mutableListOf<Point>()

        val cursor = readableDatabase.query(
            PointContract.PointEntry.TABLE_NAME,
            null,
            "${PointContract.PointEntry.COLUMN_SESSION_ID} = ? AND " +
                    "${PointContract.PointEntry.COLUMN_ID} > ?",
            arrayOf(sessionId, lastDrawnId.toString()),
            null,
            null,
            "${PointContract.PointEntry.COLUMN_ID} ASC"
        )

        cursor.use {
            while (it.moveToNext()) {
                points.add(
                    Point(
                        id = it.getLong(
                            it.getColumnIndexOrThrow(
                                PointContract.PointEntry.COLUMN_ID
                            )
                        ),
                        latitude = it.getDouble(
                            it.getColumnIndexOrThrow(
                                PointContract.PointEntry.COLUMN_LATITUDE
                            )
                        ),
                        longitude = it.getDouble(
                            it.getColumnIndexOrThrow(
                                PointContract.PointEntry.COLUMN_LONGITUDE
                            )
                        ),
                        type = it.getString(
                            it.getColumnIndexOrThrow(
                                PointContract.PointEntry.COLUMN_TYPE
                            )
                        ),
                        sessionId = it.getString(
                            it.getColumnIndexOrThrow(
                                PointContract.PointEntry.COLUMN_SESSION_ID
                            )
                        )
                    )
                )
            }
        }

        return points
    }

    fun getAllPoints(sessionId: String): List<Point> {
        return getPointsAfter(sessionId, 0L)
    }

    fun getCheckpoints(sessionId: String): List<Point> {
        return getAllPoints(sessionId).filter { it.type == "CP" }
    }

    fun getLatestWaypoint(sessionId: String): Point? {
        return getAllPoints(sessionId)
            .lastOrNull { it.type == "WP" }
    }

    fun deleteSessionPoints(sessionId: String): Int {
        return writableDatabase.delete(
            PointContract.PointEntry.TABLE_NAME,
            "${PointContract.PointEntry.COLUMN_SESSION_ID} = ?",
            arrayOf(sessionId)
        )
    }

    companion object {
        const val DATABASE_VERSION = 1
        const val DATABASE_NAME = "GPSPoints.db"
    }
}
