package com.acemusic.studio.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Offline-first SQLite library store (zero KSP/annotation-processor overhead, R8-safe).
 * Keeps track metadata, prompts, and local file links available even when offline
 * or when switching between ZeroGPU, Kaggle, and self-hosted backends.
 */
class LocalLibraryDb(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS songs (
                id          TEXT PRIMARY KEY,
                title       TEXT NOT NULL,
                caption     TEXT NOT NULL,
                status      TEXT NOT NULL,
                seconds     REAL NOT NULL DEFAULT 0,
                seed        INTEGER,
                rating      INTEGER NOT NULL DEFAULT 0,
                workspace   TEXT NOT NULL DEFAULT 'default',
                comment     TEXT NOT NULL DEFAULT '',
                updated     REAL NOT NULL DEFAULT 0,
                cover_path  TEXT,
                local_path  TEXT
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_songs_updated ON songs(updated DESC)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < newVersion) {
            onCreate(db)
        }
    }

    fun upsertSongs(items: List<SongItem>) {
        if (items.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            for (s in items) {
                val cv = ContentValues().apply {
                    put("id", s.id)
                    put("title", s.title)
                    put("caption", s.caption)
                    put("status", s.status)
                    put("seconds", s.seconds)
                    if (s.seed != null) put("seed", s.seed) else putNull("seed")
                    put("rating", s.rating)
                    put("workspace", s.workspace)
                    put("comment", s.comment)
                    put("updated", s.updated)
                    put("cover_path", s.coverPath)
                }
                val updated = db.update("songs", cv, "id = ?", arrayOf(s.id))
                if (updated == 0) {
                    db.insertWithOnConflict("songs", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun getSongs(query: String = "", workspace: String? = null): List<SongItem> {
        val db = readableDatabase
        val args = mutableListOf<String>()
        val clauses = mutableListOf<String>()
        if (!workspace.isNullOrBlank() && workspace != "all") {
            clauses.add("workspace = ?")
            args.add(workspace)
        }
        val q = query.trim()
        if (q.isNotEmpty()) {
            clauses.add("(LOWER(title) LIKE ? OR LOWER(caption) LIKE ?)")
            val like = "%${q.lowercase()}%"
            args.add(like)
            args.add(like)
        }
        val where = if (clauses.isNotEmpty()) "WHERE ${clauses.joinToString(" AND ")}" else ""
        val result = mutableListOf<SongItem>()
        db.rawQuery("SELECT * FROM songs $where ORDER BY updated DESC LIMIT 200", args.toTypedArray()).use { c ->
            while (c.moveToNext()) {
                val seedIdx = c.getColumnIndexOrThrow("seed")
                result.add(
                    SongItem(
                        id = c.getString(c.getColumnIndexOrThrow("id")),
                        title = c.getString(c.getColumnIndexOrThrow("title")),
                        caption = c.getString(c.getColumnIndexOrThrow("caption")),
                        status = c.getString(c.getColumnIndexOrThrow("status")),
                        seconds = c.getDouble(c.getColumnIndexOrThrow("seconds")),
                        seed = if (c.isNull(seedIdx)) null else c.getLong(seedIdx),
                        rating = c.getInt(c.getColumnIndexOrThrow("rating")),
                        workspace = c.getString(c.getColumnIndexOrThrow("workspace")),
                        comment = c.getString(c.getColumnIndexOrThrow("comment")),
                        updated = c.getDouble(c.getColumnIndexOrThrow("updated")),
                        coverPath = c.getString(c.getColumnIndexOrThrow("cover_path"))
                    )
                )
            }
        }
        return result
    }

    fun deleteSong(id: String) {
        writableDatabase.delete("songs", "id = ?", arrayOf(id))
    }

    fun updateTitle(id: String, title: String) {
        val cv = ContentValues().apply { put("title", title) }
        writableDatabase.update("songs", cv, "id = ?", arrayOf(id))
    }

    fun updateRating(id: String, rating: Int) {
        val cv = ContentValues().apply { put("rating", rating) }
        writableDatabase.update("songs", cv, "id = ?", arrayOf(id))
    }

    fun setLocalPath(id: String, path: String?) {
        val cv = ContentValues().apply {
            if (path != null) put("local_path", path) else putNull("local_path")
        }
        writableDatabase.update("songs", cv, "id = ?", arrayOf(id))
    }

    companion object {
        private const val DB_NAME = "ace_local_library.db"
        private const val DB_VERSION = 1
    }
}
