package com.nearer.app

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.util.Locale

internal data class DictionaryDefinition(
    val headword: String, val pronunciation: String, val partOfSpeech: String,
    val definition: String, val examples: String, val source: String,
    val license: String, val attribution: String
)

/**
 * On-device dictionary index. Dataset installation is explicit and transactional;
 * each word carries its own source/licence attribution. No network lookup is performed.
 */
internal class LibraryDictionaryDatabase(context: Context) :
    SQLiteOpenHelper(context.applicationContext, "nearer_offline_dictionary.db", null, 1) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE dictionary_entries(
            headword TEXT PRIMARY KEY COLLATE NOCASE NOT NULL,
            normalized TEXT NOT NULL,
            pronunciation TEXT NOT NULL DEFAULT '',
            part_of_speech TEXT NOT NULL DEFAULT '',
            definition TEXT NOT NULL,
            examples TEXT NOT NULL DEFAULT '',
            source TEXT NOT NULL,
            license TEXT NOT NULL,
            attribution TEXT NOT NULL
        )""")
        db.execSQL("CREATE INDEX dictionary_prefix_idx ON dictionary_entries(normalized)")
        db.execSQL("""CREATE TABLE saved_words(
            headword TEXT PRIMARY KEY COLLATE NOCASE NOT NULL,
            saved_at INTEGER NOT NULL,
            note TEXT NOT NULL DEFAULT ''
        )""")
        db.execSQL("""CREATE TABLE lookup_history(
            headword TEXT PRIMARY KEY COLLATE NOCASE NOT NULL,
            looked_up_at INTEGER NOT NULL
        )""")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun install(entries: Sequence<DictionaryDefinition>): Int {
        val db = writableDatabase
        var count = 0
        db.beginTransaction()
        try {
            entries.forEach { entry ->
                require(entry.headword.isNotBlank() && entry.headword.length <= 100)
                require(entry.definition.isNotBlank() && entry.definition.length <= 20_000)
                require(entry.source.isNotBlank() && entry.license.isNotBlank() && entry.attribution.isNotBlank()) {
                    "Dictionary entries require source, licence and attribution."
                }
                db.insertWithOnConflict("dictionary_entries", null, ContentValues().apply {
                    put("headword", entry.headword.trim())
                    put("normalized", normalize(entry.headword))
                    put("pronunciation", entry.pronunciation.take(200))
                    put("part_of_speech", entry.partOfSpeech.take(100))
                    put("definition", entry.definition)
                    put("examples", entry.examples.take(10_000))
                    put("source", entry.source); put("license", entry.license); put("attribution", entry.attribution)
                }, SQLiteDatabase.CONFLICT_REPLACE)
                count++
            }
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
        return count
    }

    fun search(query: String, limit: Int = 40): List<DictionaryDefinition> {
        val q = normalize(query.trim())
        if (q.isBlank()) return emptyList()
        val escapedPrefix = q.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
        fun readMatches(pattern: String): List<DictionaryDefinition> {
            val matches = mutableListOf<DictionaryDefinition>()
            readableDatabase.query("dictionary_entries", null, "normalized LIKE ? ESCAPE '\\'",
                arrayOf(pattern), null, null, "normalized",
                limit.coerceIn(1, 100).toString()).use { c ->
                while (c.moveToNext()) matches += DictionaryDefinition(
                    c.getString(c.getColumnIndexOrThrow("headword")),
                    c.getString(c.getColumnIndexOrThrow("pronunciation")),
                    c.getString(c.getColumnIndexOrThrow("part_of_speech")),
                    c.getString(c.getColumnIndexOrThrow("definition")),
                    c.getString(c.getColumnIndexOrThrow("examples")),
                    c.getString(c.getColumnIndexOrThrow("source")),
                    c.getString(c.getColumnIndexOrThrow("license")),
                    c.getString(c.getColumnIndexOrThrow("attribution"))
                )
            }
            return matches
        }
        // Prefer prefix matches while typing; fall back to a bounded contains-search
        // so learners can find a word even when they remember only its middle.
        val prefixMatches = readMatches("$escapedPrefix%")
        val results = if (prefixMatches.isNotEmpty()) prefixMatches else readMatches("%$escapedPrefix%")
        // Keep the learner's recent-word history in sync with successful searches.
        results.firstOrNull()?.let { recordLookup(it.headword) }
        return results
    }

    fun saveWord(headword: String, note: String = "") {
        require(headword.isNotBlank() && note.length <= 2_000)
        // Saving an already-saved word must never replace its existing private note.
        writableDatabase.insertWithOnConflict("saved_words", null, ContentValues().apply {
            put("headword", headword.trim()); put("saved_at", System.currentTimeMillis()); put("note", note)
        }, SQLiteDatabase.CONFLICT_IGNORE)
    }

    /** Opens the exact saved headword rather than the first result sharing its prefix. */
    fun findExact(headword: String): DictionaryDefinition? {
        val entry = readableDatabase.query(
            "dictionary_entries", null, "headword = ? COLLATE NOCASE",
            arrayOf(headword.trim()), null, null, null, "1"
        ).use { c ->
            if (!c.moveToFirst()) return@use null
            DictionaryDefinition(
                c.getString(c.getColumnIndexOrThrow("headword")),
                c.getString(c.getColumnIndexOrThrow("pronunciation")),
                c.getString(c.getColumnIndexOrThrow("part_of_speech")),
                c.getString(c.getColumnIndexOrThrow("definition")),
                c.getString(c.getColumnIndexOrThrow("examples")),
                c.getString(c.getColumnIndexOrThrow("source")),
                c.getString(c.getColumnIndexOrThrow("license")),
                c.getString(c.getColumnIndexOrThrow("attribution"))
            )
        }
        entry?.let { recordLookup(it.headword) }
        return entry
    }
    fun removeSavedWord(headword: String) {
        writableDatabase.delete("saved_words", "headword=?", arrayOf(headword))
    }

    /** A learner's private reminder stays beside the saved word on this phone. */
    fun savedWordNote(headword: String): String =
        readableDatabase.query("saved_words", arrayOf("note"), "headword=?", arrayOf(headword), null, null, null).use {
            if (it.moveToFirst()) it.getString(0).orEmpty() else ""
        }

    fun updateSavedWordNote(headword: String, note: String) {
        require(note.length <= 2_000) { "Keep your note under 2,000 characters." }
        writableDatabase.update("saved_words", ContentValues().apply { put("note", note) },
            "headword=?", arrayOf(headword))
    }
    fun savedWords(): List<String> {
        val out = mutableListOf<String>()
        readableDatabase.query("saved_words", arrayOf("headword"), null, null, null, null, "headword COLLATE NOCASE").use {
            while (it.moveToNext()) out += it.getString(0)
        }
        return out
    }
    fun history(limit: Int = 30): List<String> {
        val out = mutableListOf<String>()
        readableDatabase.query("lookup_history", arrayOf("headword"), null, null, null, null,
            "looked_up_at DESC", limit.coerceIn(1, 100).toString()).use {
            while (it.moveToNext()) out += it.getString(0)
        }
        return out
    }
    fun recordLookup(word: String) {
        writableDatabase.insertWithOnConflict("lookup_history", null, ContentValues().apply {
            put("headword", word); put("looked_up_at", System.currentTimeMillis())
        }, SQLiteDatabase.CONFLICT_REPLACE)
    }
    fun installPack(manifestSource: String, manifestLicense: String, manifestAttribution: String, records: Sequence<DictionaryDefinition>): Int {
        require(manifestSource.isNotBlank() && manifestLicense.isNotBlank() && manifestAttribution.isNotBlank()) {
            "Dictionary pack manifest must identify source, licence and attribution."
        }
        val db = writableDatabase
        var count = 0
        db.beginTransaction()
        try {
            records.forEach { entry ->
                require(entry.headword.isNotBlank() && entry.headword.length <= 100)
                require(entry.definition.isNotBlank() && entry.definition.length <= 20_000)
                db.insertWithOnConflict("dictionary_entries", null, ContentValues().apply {
                    put("headword", entry.headword.trim())
                    put("normalized", normalize(entry.headword))
                    put("pronunciation", entry.pronunciation.take(200))
                    put("part_of_speech", entry.partOfSpeech.take(100))
                    put("definition", entry.definition)
                    put("examples", entry.examples.take(10_000))
                    put("source", manifestSource); put("license", manifestLicense)
                    put("attribution", manifestAttribution)
                }, SQLiteDatabase.CONFLICT_REPLACE)
                count++
            }
            require(count > 0) { "Dictionary pack contains no entries." }
            db.setTransactionSuccessful()
        } finally { db.endTransaction() }
        return count
    }

    fun entryCount(): Int = readableDatabase.rawQuery("SELECT COUNT(*) FROM dictionary_entries", null).use {
        if (it.moveToFirst()) it.getInt(0) else 0
    }
    companion object {
        fun normalize(value: String): String = java.text.Normalizer.normalize(
            value.lowercase(Locale.ROOT), java.text.Normalizer.Form.NFD
        ).replace(Regex("\\p{Mn}+"), "")
    }
}
