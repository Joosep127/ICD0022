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
        const val COLUMN_RECORDED_AT = "recorded_at"
        const val COLUMN_TYPE = "type"
        const val COLUMN_ACCURACY = "accuracy"
        const val COLUMN_SESSION_ID = "session_id"
        const val COLUMN_BREAK_BEFORE = "break_before"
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
                ${PointContract.PointEntry.COLUMN_RECORDED_AT} TEXT NOT NULL,
                ${PointContract.PointEntry.COLUMN_TYPE} TEXT NOT NULL,
                ${PointContract.PointEntry.COLUMN_ACCURACY} INTEGER NOT NULL,
                ${PointContract.PointEntry.COLUMN_SESSION_ID} TEXT NOT NULL,
                ${PointContract.PointEntry.COLUMN_BREAK_BEFORE} INTEGER NOT NULL DEFAULT 0
            )
        """.trimIndent())

        createIndexes(db)
    }

    private fun createIndexes(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE INDEX IF NOT EXISTS idx_points_session_id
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
        if (oldVersion < 2) {
            db.execSQL("""
                ALTER TABLE points
                ADD COLUMN recorded_at TEXT NOT NULL DEFAULT ''
            """.trimIndent())

            db.execSQL("""
                ALTER TABLE points
                ADD COLUMN accuracy INTEGER NOT NULL DEFAULT 0
            """.trimIndent())

            db.execSQL("""
                ALTER TABLE points
                ADD COLUMN break_before INTEGER NOT NULL DEFAULT 0
            """.trimIndent())
        }
    }

    fun insertPoint(point: Point): Long {
        val values = ContentValues().apply {
            put(
                PointContract.PointEntry.COLUMN_LATITUDE,
                point.latitude
            )

            put(
                PointContract.PointEntry.COLUMN_LONGITUDE,
                point.longitude
            )

            put(
                PointContract.PointEntry.COLUMN_RECORDED_AT,
                point.recordedAt
            )

            put(
                PointContract.PointEntry.COLUMN_TYPE,
                point.type
            )

            put(
                PointContract.PointEntry.COLUMN_ACCURACY,
                point.accuracy
            )

            put(
                PointContract.PointEntry.COLUMN_SESSION_ID,
                point.sessionId
            )

            put(
                PointContract.PointEntry.COLUMN_BREAK_BEFORE,
                if (point.breakBefore) 1 else 0
            )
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

                        recordedAt = it.getString(
                            it.getColumnIndexOrThrow(
                                PointContract.PointEntry.COLUMN_RECORDED_AT
                            )
                        ),

                        type = it.getString(
                            it.getColumnIndexOrThrow(
                                PointContract.PointEntry.COLUMN_TYPE
                            )
                        ),

                        accuracy = it.getInt(
                            it.getColumnIndexOrThrow(
                                PointContract.PointEntry.COLUMN_ACCURACY
                            )
                        ),

                        sessionId = it.getString(
                            it.getColumnIndexOrThrow(
                                PointContract.PointEntry.COLUMN_SESSION_ID
                            )
                        ),

                        breakBefore = it.getInt(
                            it.getColumnIndexOrThrow(
                                PointContract.PointEntry.COLUMN_BREAK_BEFORE
                            )
                        ) != 0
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
        return getAllPoints(sessionId)
            .filter { it.type == "CP" }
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
        const val DATABASE_VERSION = 2
        const val DATABASE_NAME = "GPSPoints.db"
    }
}
