package com.creeper.docviewer

import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.creeper.docviewer.data.DocDatabaseHelper
import com.creeper.docviewer.data.DocRecord
import com.creeper.docviewer.databinding.FragmentHomeBinding
import com.qmdeve.liquidglass.widget.LiquidGlassView
import java.io.File

class HomeFragment : Fragment() {

    companion object {
        private const val TAG = "HomeFragment"
    }

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    private lateinit var dbHelper: DocDatabaseHelper
    private lateinit var adapter: DocAdapter
    private var editMode = false

    private val density by lazy { resources.displayMetrics.density }
    private val mainHandler = Handler(Looper.getMainLooper())

    private val pickFileLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            handlePickedFile(uri)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        dbHelper = DocDatabaseHelper(requireContext())

        setupLiquidGlass()
        setupRecyclerView()
        setupClickListeners()
        loadDocs()
    }

    private fun setupLiquidGlass() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            binding.glassAdd.apply {
                setCornerRadius(20f * density)
                setBlurRadius(20f)
                setRefractionHeight(8f * density)
                setTintAlpha(0.15f)
                setTintColorRed(1f)
                setTintColorGreen(1f)
                setTintColorBlue(1f)
            }
        } else {
            binding.glassAdd.setBackgroundColor(Color.argb(100, 30, 30, 30))
        }

        binding.llAdd.post {
            if (_binding == null) return@post
            val w = binding.llAdd.width
            val h = binding.llAdd.height
            val lp = binding.glassAdd.layoutParams
            lp.width = w
            lp.height = h
            binding.glassAdd.layoutParams = lp

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val glassSource = requireActivity().findViewById<ViewGroup>(R.id.fl_glass_source)
                glassSource?.let { binding.glassAdd.bind(it) }
            }
        }
    }

    private fun setupRecyclerView() {
        adapter = DocAdapter(
            emptyList(),
            onItemClick = { record ->
                OfficeViewerActivity.launch(requireContext(), record.filePath)
            },
            onDeleteClick = { record, position ->
                deleteRecord(record, position)
            }
        )
        binding.rvAdd.layoutManager = LinearLayoutManager(requireContext())
        binding.rvAdd.adapter = adapter
    }

    private fun setupClickListeners() {
        binding.llAdd.setOnClickListener {
            pickFileLauncher.launch(arrayOf("*/*"))
        }

        binding.ivEdit.setOnClickListener {
            editMode = !editMode
            binding.ivEdit.text = if (editMode) "完成" else "编辑"
            adapter.setEditMode(editMode)
        }
    }

    private fun handlePickedFile(uri: Uri) {
        val ctx = context ?: return
        var fileName = "unknown"

        ctx.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (cursor.moveToFirst() && nameIdx >= 0) {
                fileName = cursor.getString(nameIdx)
            }
        }

        Log.d(TAG, "handlePickedFile: uri=$uri, fileName=$fileName")

        Thread {
            try {
                val docsDir = File(ctx.filesDir, "docs")
                docsDir.mkdirs()

                var targetFile = File(docsDir, fileName)
                var counter = 1
                while (targetFile.exists()) {
                    val nameWithoutExt = fileName.substringBeforeLast('.', fileName)
                    val extension = fileName.substringAfterLast('.', "")
                    val newName = if (extension.isNotEmpty())
                        "${nameWithoutExt}($counter).$extension"
                    else
                        "${nameWithoutExt}($counter)"
                    targetFile = File(docsDir, newName)
                    counter++
                }

                ctx.contentResolver.openInputStream(uri)?.use { input ->
                    targetFile.outputStream().use { output -> input.copyTo(output) }
                } ?: throw IllegalStateException("无法打开文件流")

                Log.d(TAG, "File copied to: ${targetFile.absolutePath}, size=${targetFile.length()}")

                val record = DocRecord(
                    fileName = targetFile.name,
                    filePath = targetFile.absolutePath,
                    fileType = targetFile.name.substringAfterLast('.', "").lowercase(),
                    fileSize = targetFile.length(),
                    addedDate = System.currentTimeMillis(),
                    originalUri = uri.toString()
                )

                val rowId = dbHelper.insert(record)
                Log.d(TAG, "Insert result: rowId=$rowId")

                val allDocs = dbHelper.getAll()
                Log.d(TAG, "getAll after insert: ${allDocs.size} docs")

                mainHandler.post {
                    Log.d(TAG, "Posting to main thread: updating adapter with ${allDocs.size} docs")
                    adapter.update(allDocs)
                    Toast.makeText(ctx, "已添加: ${targetFile.name}", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Throwable) {
                Log.e(TAG, "handlePickedFile error", e)
                mainHandler.post {
                    Toast.makeText(ctx, "添加失败: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }.start()
    }

    private fun deleteRecord(record: DocRecord, position: Int) {
        val ctx = context ?: return
        Thread {
            try {
                val file = File(record.filePath)
                if (file.exists()) {
                    file.delete()
                }
                dbHelper.delete(record.id)

                mainHandler.post {
                    loadDocs()
                    Toast.makeText(ctx, "已删除: ${record.fileName}", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                mainHandler.post {
                    Toast.makeText(ctx, "删除失败: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }.start()
    }

    private fun loadDocs() {
        val docs = dbHelper.getAll()
        Log.d(TAG, "loadDocs: ${docs.size} docs")
        adapter.update(docs)
    }

    override fun onResume() {
        super.onResume()
        loadDocs()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
