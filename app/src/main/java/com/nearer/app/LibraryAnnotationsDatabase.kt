package com.nearer.app

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.util.UUID

/**
 * Format-neutral private annotations. locationKey is a stable format-specific anchor:
 * EPUB href + progression/CSS selector, PDF page index, or plain-text character offset.
 * Bible verse annotations remain in BibleLocalDatabase and are intentionally not copied here.
 */
internal data class LibraryAnnotation(
    val id: String,
    val documentKey: String,
    val locationKey: String,
    val kind: String,
    val quote: String,
    val body: String,
    val colorArgb: Long,
    val createdAt: Long,
    val updatedAt: Long
)

internal class LibraryAnnotationsDatabase(context: Context) :
    SQLiteOpenHelper(context.applicationContext, "nearer_library_annotations.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE annotations(
            id TEXT PRIMARY KEY NOT NULL,
            document_key TEXT NOT NULL,
            location_key TEXT NOT NULL,
            kind TEXT NOT NULL CHECK(kind IN ('BOOKMARK','HIGHLIGHT','NOTE')),
            quote TEXT NOT NULL DEFAULT '',
            body TEXT NOT NULL DEFAULT '',
            color_argb INTEGER NOT NULL DEFAULT 0,
            created_at INTEGER NOT NULL,
            updated_at INTEGER NOT NULL
        )""")
        db.execSQL("CREATE INDEX annotations_document_idx ON annotations(document_key, updated_at DESC)")
        db.execSQL("CREATE UNIQUE INDEX annotations_bookmark_unique ON annotations(document_key, location_key) WHERE kind='BOOKMARK'")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun save(
        documentKey: String, locationKey: String, kind: String,
        quote: String = "", body: String = "", colorArgb: Long = 0L
    ): LibraryAnnotation {
        require(documentKey.isNotBlank() && locationKey.isNotBlank())
        require(kind in setOf("BOOKMARK", "HIGHLIGHT", "NOTE"))
        require(quote.length <= 16_384 && body.length <= 100_000)
        val now = System.currentTimeMillis()
        val id = if (kind == "BOOKMARK") {
            readableDatabase.rawQuery(
                "SELECT id FROM annotations WHERE document_key=? AND location_key=? AND kind='BOOKMARK'",
                arrayOf(documentKey, locationKey)
            ).use { if (it.moveToFirst()) it.getString(0) else UUID.randomUUID().toString() }
        } else UUID.randomUUID().toString()
        writableDatabase.insertWithOnConflict("annotations", null, ContentValues().apply {
            put("id", id); put("document_key", documentKey); put("location_key", locationKey)
            put("kind", kind); put("quote", quote); put("body", body); put("color_argb", colorArgb)
            put("created_at", now); put("updated_at", now)
        }, SQLiteDatabase.CONFLICT_REPLACE)
        return LibraryAnnotation(id, documentKey, locationKey, kind, quote, body, colorArgb, now, now)
    }

    fun list(documentKey: String? = null, kind: String? = null): List<LibraryAnnotation> {
        val clauses = mutableListOf<String>()
        val args = mutableListOf<String>()
        if (documentKey != null) { clauses += "document_key=?"; args += documentKey }
        if (kind != null) { require(kind in setOf("BOOKMARK", "HIGHLIGHT", "NOTE")); clauses += "kind=?"; args += kind }
        val out = mutableListOf<LibraryAnnotation>()
        readableDatabase.query("annotations", null, clauses.takeIf { it.isNotEmpty() }?.joinToString(" AND "),
            args.takeIf { it.isNotEmpty() }?.toTypedArray(), null, null, "updated_at DESC").use { c ->
            while (c.moveToNext()) out += LibraryAnnotation(
                c.getString(c.getColumnIndexOrThrow("id")),
                c.getString(c.getColumnIndexOrThrow("document_key")),
                c.getString(c.getColumnIndexOrThrow("location_key")),
                c.getString(c.getColumnIndexOrThrow("kind")),
                c.getString(c.getColumnIndexOrThrow("quote")),
                c.getString(c.getColumnIndexOrThrow("body")),
                c.getLong(c.getColumnIndexOrThrow("color_argb")),
                c.getLong(c.getColumnIndexOrThrow("created_at")),
                c.getLong(c.getColumnIndexOrThrow("updated_at"))
            )
        }
        return out
    }

    fun update(
        id: String, quote: String, body: String, colorArgb: Long
    ): Boolean {
        require(quote.length <= 16_384 && body.length <= 100_000)
        val values = ContentValues().apply {
            put("quote", quote)
            put("body", body)
            put("color_argb", colorArgb)
            put("updated_at", System.currentTimeMillis())
        }
        return writableDatabase.update("annotations", values, "id=?", arrayOf(id)) == 1
    }

    fun delete(id: String) { writableDatabase.delete("annotations", "id=?", arrayOf(id)) }
}
