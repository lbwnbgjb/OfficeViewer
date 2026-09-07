package com.creeper.docviewer

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.creeper.docviewer.view.OfficeViewer
import java.io.File
import java.io.FileOutputStream

/**
 * 用于展示 [OfficeViewer] 的预览页。接收通过 Intent 传递过来的文件 Uri，
 * 将其拷贝到缓存目录后交给 [OfficeViewer.openFile] 解析渲染。
 */
class OfficeViewerActivity : AppCompatActivity() {

    private lateinit var officeViewer: OfficeViewer

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        officeViewer = OfficeViewer(this)
        setContentView(officeViewer)
        ViewCompat.setOnApplyWindowInsetsListener(officeViewer) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        val filePath = intent.getStringExtra(EXTRA_FILE_PATH)
        if (!filePath.isNullOrEmpty()) {
            officeViewer.openFile(filePath)
            return
        }
        val uriString = intent.getStringExtra(EXTRA_URI)
        if (uriString.isNullOrEmpty()) {
            finish()
            return
        }
        openFromUri(Uri.parse(uriString))
    }

    private fun openFromUri(uri: Uri) {
        Thread {
            try {
                val ext = queryExtension(uri)
                val cacheFile = File(cacheDir, if (ext.isNotEmpty()) "preview.$ext" else "preview")
                contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(cacheFile).use { output -> input.copyTo(output) }
                } ?: throw IllegalStateException("无法打开文件流")
                runOnUiThread { officeViewer.openFile(cacheFile.absolutePath) }
            } catch (e: Exception) {
                runOnUiThread {
                    Toast.makeText(this, "读取文件失败：${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }.start()
    }

    private fun queryExtension(uri: Uri): String {
        var name: String? = null
        contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) {
                name = cursor.getString(idx)
            }
        }
        return name?.substringAfterLast('.', "")?.lowercase() ?: ""
    }

    override fun onResume() {
        super.onResume()
        if (::officeViewer.isInitialized) officeViewer.onResume()
    }

    override fun onPause() {
        super.onPause()
        if (::officeViewer.isInitialized) officeViewer.onPause()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::officeViewer.isInitialized) officeViewer.onDestroy()
    }

    companion object {
        private const val EXTRA_URI = "extra_uri"
        private const val EXTRA_FILE_PATH = "extra_file_path"

        fun launch(context: Context, uri: Uri) {
            context.startActivity(
                Intent(context, OfficeViewerActivity::class.java)
                    .putExtra(EXTRA_URI, uri.toString())
            )
        }

        fun launch(context: Context, filePath: String) {
            context.startActivity(
                Intent(context, OfficeViewerActivity::class.java)
                    .putExtra(EXTRA_FILE_PATH, filePath)
            )
        }
    }
}
