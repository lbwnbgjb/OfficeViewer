package com.creeper.docviewer.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class DocDatabaseHelper(context: Context) : SQLiteOpenHelper(context, DB_NAME, null, DB_VERSION) {

    companion object {
        private const val DB_NAME = "doc_viewer.db"
        private const val DB_VERSION = 1
        private const val TABLE_NAME = "documents"
        private const val COL_ID = "id"
        private const val COL_FILE_NAME = "file_name"
        private const val COL_FILE_PATH = "file_path"
        private const val COL_FILE_TYPE = "file_type"
        private const val COL_FILE_SIZE = "file_size"
        private const val COL_ADDED_DATE = "added_date"
        private const val COL_ORIGINAL_URI = "original_uri"
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE $TABLE_NAME (
                $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_FILE_NAME TEXT NOT NULL,
                $COL_FILE_PATH TEXT NOT NULL,
                $COL_FILE_TYPE TEXT NOT NULL,
                $COL_FILE_SIZE INTEGER NOT NULL,
                $COL_ADDED_DATE INTEGER NOT NULL,
                $COL_ORIGINAL_URI TEXT
            )
        """.trimIndent())
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_NAME")
        onCreate(db)
    }

    fun insert(record: DocRecord): Long {
        val values = ContentValues().apply {
            put(COL_FILE_NAME, record.fileName)
            put(COL_FILE_PATH, record.filePath)
            put(COL_FILE_TYPE, record.fileType)
            put(COL_FILE_SIZE, record.fileSize)
            put(COL_ADDED_DATE, record.addedDate)
            put(COL_ORIGINAL_URI, record.originalUri)
        }
        return writableDatabase.insert(TABLE_NAME, null, values)
    }

    fun getAll(): List<DocRecord> {
        val list = mutableListOf<DocRecord>()
        val cursor = readableDatabase.query(
            TABLE_NAME, null, null, null, null, null,
            "$COL_ADDED_DATE DESC"
        )
        cursor.use {
            while (it.moveToNext()) {
                list.add(DocRecord(
                    id = it.getLong(it.getColumnIndexOrThrow(COL_ID)),
                    fileName = it.getString(it.getColumnIndexOrThrow(COL_FILE_NAME)),
                    filePath = it.getString(it.getColumnIndexOrThrow(COL_FILE_PATH)),
                    fileType = it.getString(it.getColumnIndexOrThrow(COL_FILE_TYPE)),
                    fileSize = it.getLong(it.getColumnIndexOrThrow(COL_FILE_SIZE)),
                    addedDate = it.getLong(it.getColumnIndexOrThrow(COL_ADDED_DATE)),
                    originalUri = it.getString(it.getColumnIndexOrThrow(COL_ORIGINAL_URI))
                ))
            }
        }
        return list
    }

    fun delete(id: Long): Int {
        return writableDatabase.delete(TABLE_NAME, "$COL_ID = ?", arrayOf(id.toString()))
    }
}
