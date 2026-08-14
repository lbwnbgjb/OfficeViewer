package com.creeper.docviewer.view

import android.content.Context
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.ProgressBar
import android.widget.TextView
import java.io.File
import java.util.Locale
import java.util.concurrent.Executors

/**
 * 基于 WebView + 开源 jit-viewer 的 Office 文件预览控件。
 *
 * jit-viewer 在浏览器端直接解析 Office Open XML（.docx/.xlsx/.pptx），无需后端转换。
 * 所有 WebView 初始化、JS 桥接、生命周期管理均内聚于此控件，调用方只需 [openFile] 即可使用。
 *
 * 使用示例：
 * ```
 * val viewer = OfficeViewer(context)
 * container.addView(viewer)
 * viewer.setOnViewerListener(object : OfficeViewer.OnViewerListener {
 *     override fun onLoaded() {}
 *     override fun onError(message: String) {}
 * })
 * viewer.openFile("/sdcard/Download/demo.docx")
 * ```
 *
 * 注意：
 * 1. jit-viewer 默认通过 CDN 加载，需要联网及 INTERNET 权限；如需离线请参考
 *    assets/office_viewer.html 顶部注释将 SDK 文件改为本地资源。
 * 2. 宿主 Activity/Fragment 的生命周期需转发到 [onResume]/[onPause]/[onDestroy]。
 *
 *
 *
 * @author Creeper
 * @contact wli798197@gmail.com, 3421514864@qq.com
 * @since 2026.8.13
 */
class OfficeViewer @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {

    companion object {
        private const val HOST_PAGE = "file:///android_asset/office_viewer.html"

        /** 文件超过该阈值（10MB）时给出内存提示，仍会继续尝试解析。 */
        private const val LARGE_FILE_HINT_BYTES = 10L * 1024 * 1024
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val ioExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "office-viewer-io").apply { isDaemon = true }
    }

    private lateinit var webView: WebView
    private lateinit var loadingView: View
    private lateinit var tipView: TextView

    /** JS 桥接对象，注意不要混淆/移除。 */
    private val bridge = JsBridge()

    @Volatile private var pageReady = false
    /** 页面未就绪时暂存打开请求，待 onPageReady 后执行。 */
    @Volatile private var pendingOpen: Runnable? = null

    var theme: String = "light" // "light" | "dark"
    var toolbarEnabled: Boolean = true

    private var listener: OnViewerListener? = null

    interface OnViewerListener {
        /** jit-viewer 实例已创建并挂载。 */
        fun onReady() {}
        /** 文件解析并渲染完成。 */
        fun onLoaded() {}
        /** 加载/解析失败。 */
        fun onError(message: String) {}
    }

    fun setOnViewerListener(l: OnViewerListener?) {
        this.listener = l
    }

    /** JS -> Java 桥接。方法名需与 office_viewer.html 中调用保持一致。 */
    private inner class JsBridge {
        @JavascriptInterface
        fun onPageReady() {
            mainHandler.post {
                pageReady = true
                pendingOpen?.let {
                    pendingOpen = null
                    it.run()
                }
            }
        }

        @JavascriptInterface
        fun onReady() {
            mainHandler.post {
                loadingView.visibility = GONE
                listener?.onReady()
            }
        }

        @JavascriptInterface
        fun onLoaded() {
            mainHandler.post {
                loadingView.visibility = GONE
                listener?.onLoaded()
            }
        }

        @JavascriptInterface
        fun onError(message: String) {
            mainHandler.post {
                loadingView.visibility = GONE
                showTip(message)
                listener?.onError(message)
            }
        }
    }

    init {
        initViews()
    }

    private fun initViews() {
        setBackgroundColor(Color.WHITE)

        webView = WebView(context).apply {
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)
        }
        addView(webView)

        loadingView = buildLoadingView().also {
            it.layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER)
            it.visibility = GONE
            addView(it)
        }

        tipView = TextView(context).apply {
            layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER)
            setTextColor(Color.parseColor("#666666"))
            textSize = 14f
            setPadding(24, 24, 24, 24)
            visibility = GONE
        }
        addView(tipView)

        configureWebView()
        webView.addJavascriptInterface(bridge, "AndroidBridge")
        webView.webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView?, url: String?) {
                // 兜底：若 html 的 load 事件因 CDN 阻塞未及时触发，这里也置为就绪
                if (!pageReady) {
                    pageReady = true
                    pendingOpen?.let {
                        pendingOpen = null
                        it.run()
                    }
                }
            }

            override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                // 仅关心主资源失败
                if (request != null && request.isForMainFrame) {
                    bridge.onError("页面加载失败：${error?.description}")
                }
            }
        }
        webView.webChromeClient = object : WebChromeClient() {
            override fun onConsoleMessage(consoleMessage: ConsoleMessage): Boolean {
                return true
            }
        }

        webView.loadUrl(HOST_PAGE)
    }

    private fun configureWebView() {
        val s: WebSettings = webView.settings
        s.javaScriptEnabled = true
        s.domStorageEnabled = true
        s.databaseEnabled = true
        s.useWideViewPort = true
        s.loadWithOverviewMode = true
        s.setSupportZoom(true)
        s.builtInZoomControls = true
        s.displayZoomControls = false
        s.cacheMode = WebSettings.LOAD_DEFAULT
        s.allowFileAccess = true
        s.allowContentAccess = true
        s.mediaPlaybackRequiresUserGesture = false
        // 混合内容（CDN http 资源）允许加载
        s.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
    }

    private fun buildLoadingView(): View {
        return FrameLayout(context).apply {
            val pb = ProgressBar(context).apply {
                layoutParams = LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.CENTER)
            }
            addView(pb)
        }
    }

    private fun showTip(msg: String) {
        tipView.text = msg
        tipView.visibility = VISIBLE
    }

    // ===================== 对外 API =====================

    /**
     * 打开本地 Office 文件。内部读取文件并以 base64 传入 JS，由 jit-viewer 解析。
     * @param filePath 文件绝对路径
     */
    fun openFile(filePath: String) {
        val file = File(filePath)
        if (!file.exists() || !file.isFile) {
            bridge.onError("文件不存在：$filePath")
            return
        }
        if (file.length() > LARGE_FILE_HINT_BYTES) {
            // 仅提示，仍继续
            mainHandler.post { showTip("文件较大，解析中请稍候...") }
        } else {
            mainHandler.post { tipView.visibility = GONE }
        }
        loadingView.visibility = VISIBLE

        val mime = mimeFromName(file.name)
        ioExecutor.execute {
            try {
                val bytes = file.readBytes()
                val b64Data = android.util.Base64.encodeToString(bytes, android.util.Base64.NO_WRAP)
                val b64Name = android.util.Base64.encodeToString(file.name.toByteArray(Charsets.UTF_8), android.util.Base64.NO_WRAP)
                mainHandler.post {
                    runWhenReady {
                        evalOpenFile(b64Data, b64Name, mime)
                    }
                }
            } catch (e: OutOfMemoryError) {
                mainHandler.post { bridge.onError("文件过大，内存不足：${e.message}") }
            } catch (e: Exception) {
                mainHandler.post { bridge.onError("读取文件失败：${e.message}") }
            }
        }
    }

    /**
     * 打开远程 Office 文件（需可公网访问的 URL）。
     * @param url 文件 URL
     * @param filename 文件名（用于类型推断与展示，可为空）
     */
    fun openUrl(url: String, filename: String? = null) {
        if (TextUtils.isEmpty(url)) {
            bridge.onError("URL 为空")
            return
        }
        loadingView.visibility = VISIBLE
        tipView.visibility = GONE

        val b64Name = if (filename.isNullOrEmpty()) ""
        else android.util.Base64.encodeToString(filename.toByteArray(Charsets.UTF_8), android.util.Base64.NO_WRAP)
        val mime = if (filename.isNullOrEmpty()) "" else mimeFromName(filename)

        mainHandler.post {
            runWhenReady {
                val js = String.format(
                    Locale.US,
                    "window.__openOfficeUrl(%s,%s,'%s',%s);",
                    jsString(url), jsString(b64Name), theme, toolbarEnabled
                )
                webView.evaluateJavascript(js, null)
            }
        }
    }

    /** 关闭并清空当前预览。 */
    fun close() {
        webView.evaluateJavascript("if(window.__destroyViewer){window.__destroyViewer();}", null)
        tipView.visibility = GONE
        loadingView.visibility = GONE
    }

    // ===================== 内部工具 =====================

    /** 页面就绪后再执行；若未就绪则暂存，待 onPageReady 触发。 */
    private fun runWhenReady(action: Runnable) {
        if (pageReady) {
            action.run()
        } else {
            pendingOpen = action
        }
    }

    private fun evalOpenFile(b64Data: String, b64Name: String, mime: String) {
        val js = String.format(
            Locale.US,
            "window.__openOfficeFile(%s,%s,%s,'%s',%s);",
            jsString(b64Data), jsString(b64Name), jsString(mime), theme, toolbarEnabled
        )
        webView.evaluateJavascript(js, null)
    }

    /** 将字符串包装为 JS 字符串字面量（含引号），并对特殊字符转义。 */
    private fun jsString(value: String): String {
        val sb = StringBuilder("\"")
        for (c in value) {
            when (c) {
                '\\' -> sb.append("\\\\")
                '"' -> sb.append("\\\"")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> sb.append(c)
            }
        }
        sb.append("\"")
        return sb.toString()
    }

    private fun mimeFromName(name: String): String {
        val ext = name.substringAfterLast('.', "").lowercase(Locale.US)
        return when (ext) {
            "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            "pptx" -> "application/vnd.openxmlformats-officedocument.presentationml.presentation"
            "doc" -> "application/msword"
            "xls" -> "application/vnd.ms-excel"
            "ppt" -> "application/vnd.ms-powerpoint"
            "pdf" -> "application/pdf"
            "csv", "tsv" -> "text/csv"
            "txt" -> "text/plain"
            "md", "markdown" -> "text/markdown"
            "ofd" -> "application/ofd"
            else -> "application/octet-stream"
        }
    }

    // ===================== 生命周期 =====================

    fun onResume() {
        webView.onResume()
    }

    fun onPause() {
        webView.onPause()
    }

    fun onDestroy() {
        webView.removeJavascriptInterface("AndroidBridge")
        webView.loadUrl("about:blank")
        webView.stopLoading()
        (parent as? android.view.ViewGroup)?.removeView(webView)
        webView.destroy()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        onDestroy()
    }
}
