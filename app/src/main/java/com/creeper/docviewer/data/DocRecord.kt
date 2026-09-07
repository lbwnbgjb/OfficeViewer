package com.creeper.docviewer.data

data class DocRecord(
    val id: Long = 0,
    val fileName: String,
    val filePath: String,
    val fileType: String,
    val fileSize: Long,
    val addedDate: Long,
    val originalUri: String? = null
)
