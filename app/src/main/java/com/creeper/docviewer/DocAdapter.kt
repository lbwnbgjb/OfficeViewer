package com.creeper.docviewer

import android.graphics.Color
import android.os.Build
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.creeper.docviewer.data.DocRecord
import com.qmdeve.liquidglass.widget.LiquidGlassView

class DocAdapter(
    private var docs: List<DocRecord> = emptyList(),
    private val onItemClick: (DocRecord) -> Unit,
    private val onDeleteClick: (DocRecord, Int) -> Unit
) : RecyclerView.Adapter<DocAdapter.DocViewHolder>() {

    private var editMode = false

    fun update(newDocs: List<DocRecord>) {
        Log.d("DocAdapter", "update: from ${docs.size} to ${newDocs.size} docs")
        docs = newDocs
        notifyDataSetChanged()
    }

    fun setEditMode(enabled: Boolean) {
        editMode = enabled
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): DocViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_doc, parent, false)
        return DocViewHolder(view)
    }

    override fun onBindViewHolder(holder: DocViewHolder, position: Int) {
        holder.bind(docs[position], editMode)
    }

    override fun getItemCount() = docs.size

    inner class DocViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val ivIcon: ImageView = itemView.findViewById(R.id.iv_file_icon)
        private val tvName: TextView = itemView.findViewById(R.id.tv_file_name)
        private val tvInfo: TextView = itemView.findViewById(R.id.tv_file_info)
        private val ivDelete: ImageView = itemView.findViewById(R.id.iv_delete)
        private val glassView: LiquidGlassView = itemView.findViewById(R.id.glass_item)
        private val llContent: LinearLayout = itemView.findViewById(R.id.ll_content)

        private val density = itemView.resources.displayMetrics.density

        init {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                glassView.apply {
                    setCornerRadius(20f * density)
                    setBlurRadius(20f)
                    setRefractionHeight(8f * density)
                    setTintAlpha(0.15f)
                    setTintColorRed(1f)
                    setTintColorGreen(1f)
                    setTintColorBlue(1f)
                }
            } else {
                glassView.setBackgroundColor(Color.argb(100, 30, 30, 30))
            }

            llContent.post {
                val w = llContent.width
                val h = llContent.height
                if (w > 0 && h > 0) {
                    val lp = glassView.layoutParams
                    lp.width = w
                    lp.height = h
                    glassView.layoutParams = lp
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val glassSource = itemView.rootView
                        .findViewById<ViewGroup>(R.id.fl_glass_source)
                    glassSource?.let { glassView.bind(it) }
                }
            }
        }

        fun bind(record: DocRecord, editMode: Boolean) {
            tvName.text = record.fileName
            tvInfo.text = "${record.fileType.uppercase()} · ${formatSize(record.fileSize)}"

            ivDelete.visibility = if (editMode) View.VISIBLE else View.GONE

            if (editMode) {
                itemView.setOnClickListener(null)
                ivDelete.setOnClickListener {
                    val pos = bindingAdapterPosition
                    if (pos != RecyclerView.NO_POSITION) {
                        onDeleteClick(record, pos)
                    }
                }
            } else {
                ivDelete.setOnClickListener(null)
                itemView.setOnClickListener { onItemClick(record) }
            }
        }

        private fun formatSize(bytes: Long): String {
            return when {
                bytes < 1024 -> "${bytes}B"
                bytes < 1024 * 1024 -> String.format("%.1fKB", bytes / 1024.0)
                else -> String.format("%.1fMB", bytes / (1024.0 * 1024))
            }
        }
    }
}
