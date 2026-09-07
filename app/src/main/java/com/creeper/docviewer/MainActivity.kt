package com.creeper.docviewer

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.creeper.docviewer.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding

    private val pickFileLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val fileUri: Uri? = result.data?.data
            fileUri?.let {
                OfficeViewerActivity.launch(this@MainActivity, it)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // 设置液态玻璃采样源（壁纸背景层），然后绑定 ViewPager + Tab 联动
        binding.liquidTabLayout.setGlassSource(binding.flGlassSource)
        binding.liquidTabLayout.attachToViewPager(binding.viewPager)

        // 可选：监听 Tab 选中事件
        binding.liquidTabLayout.setOnTabSelectedListener { position ->
            Log.d("LiquidTabLayout", "Tab selected: $position")
        }

        // 可选：动态修改 Tab 标题
        // binding.liquidTabLayout.setTabTitles(arrayOf("文档", "设置"))

        // 可选：手动切换 Tab
        // binding.liquidTabLayout.selectTab(1)
    }

    private fun openFilePicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }
        pickFileLauncher.launch(intent)
    }
}
