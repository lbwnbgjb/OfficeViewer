
# Android Office 文档预览示例

基于 WebView 和 JitViewer 的 Android Office 文档预览示例。支持 .docx、.xlsx、.pptx、PDF 等格式。

---

##  项目简介

这是一个 Android 示例项目，演示了如何在应用中直接预览各类 Office 文档（如 `.docx`、`.xlsx`、`.pptx` 和 PDF），音频文件，以及md文件。适合需要为应用集成文档预览功能的开发者参考学习。

项目的核心是一个自定义的 `OfficeViewer` 控件，它基于 Android 的 `WebView`，并利用了强大的 [JitViewer](https://www.npmjs.com/package/jit-viewer) JavaScript SDK 来实现文档渲染。

---

##  主要功能

- **预览常见文档格式**：
    - Word（`.docx`、`.doc`）
    - Excel（`.xlsx`、`.xls`）
    - PowerPoint（`.pptx`、`.ppt`）
    - PDF（`.pdf`）
    - 文本文件（`.txt`、`.csv`、`.md`）
    - 音乐文件
    - CAD图
    - 更多格式...
- 通过系统文件选择器选取文件
- 集成现代 Android `Activity Result API`
- 封装了自包含的 `OfficeViewer` 自定义视图，可方便地放入任何布局中
- 支持本地文件和网络文件预览

---

## ️ 技术实现

### JitViewer SDK

文档渲染功能由开源项目 **JitViewer** SDK 提供支持。它是一个纯前端解决方案，在浏览器中解析和渲染文档，无需后端转换服务。

- **开源协议**：JitViewer 采用 **Apache-2.0 license** 协议发布
- **官方网站**：[https://www.npmjs.com/package/jit-viewer](https://www.npmjs.com/package/jit-viewer)

### 核心逻辑

1. `OfficeViewer` 是一个自定义 `FrameLayout`，内部嵌入了 `WebView`
2. 选择文件后，将其复制到应用的缓存目录
3. `WebView` 加载本地的 HTML 页面（`office_viewer.html`）
4. 文件数据通过 Base64 编码后传递给 HTML 页面
5. 运行在 `WebView` 中的 JitViewer SDK 负责渲染文档

### 项目结构

```
app/src/main/
── java/com/creeper/docviewer/
│   ├── MainActivity.kt            # 主界面
│   ├── OfficeViewerActivity.kt    # 全屏预览 Activity
│   ── view/
│       ── OfficeViewer.kt        # 核心预览控件
── assets/
│   ── office_viewer.html         # JitViewer 页面入口
── res/
    ── layout/
        ── activity_main.xml      # 主界面布局
```

---

##  快速开始

### 环境要求

- Android Studio（推荐最新版本）
- Android SDK API 21 或更高版本
- Gradle 8.0+

### 安装步骤

1. Clone 本仓库：

   ```bash
   git clone https://github.com/yourusername/your-repo-name.git
   ```

2. 用 Android Studio 打开项目
3. 同步 Gradle 并构建项目
4. 在模拟器或真机上运行

---

##  在你的项目中使用

你可以将 `OfficeViewer` 集成到自己的应用中。

### 第一步：复制文件

将以下文件复制到你的项目中：

- `OfficeViewer.kt` → `app/src/main/java/.../view/OfficeViewer.kt`
- `office_viewer.html` → `app/src/main/assets/office_viewer.html`

### 第二步：在布局 XML 中添加

```xml
<com.yourpackage.view.OfficeViewer
    android:id="@+id/officeViewer"
    android:layout_width="match_parent"
    android:layout_height="0dp"
    android:layout_weight="1" />
```

### 第三步：在代码中使用

```kotlin
// 获取 OfficeViewer 实例
val officeViewer = binding.officeViewer

// 设置监听器（可选）
officeViewer.setOnViewerListener(object : OfficeViewer.OnViewerListener {
    override fun onReady() {
        // 预览器已初始化完成
    }
    override fun onLoaded() {
        // 文件加载完成
    }
    override fun onError(message: String) {
        // 加载失败
        Log.e("OfficeViewer", "Error: $message")
    }
})

// 打开本地文件（传入绝对路径）
officeViewer.openFile("/storage/emulated/0/Download/demo.docx")

// 或打开网络文件
officeViewer.openUrl("https://example.com/file.docx", "demo.docx")
```

### 第四步：生命周期管理

```kotlin
override fun onResume() {
    super.onResume()
    officeViewer.onResume()
}

override fun onPause() {
    super.onPause()
    officeViewer.onPause()
}

override fun onDestroy() {
    super.onDestroy()
    officeViewer.onDestroy()
}
```

---

## ️ 重要注意事项

### 权限声明

在 `AndroidManifest.xml` 中添加以下权限：

```xml
<!-- 网络权限：JitViewer 需要从 CDN 加载资源 -->
<uses-permission android:name="android.permission.INTERNET" />

<!-- 文件读取权限：读取设备存储中的文件 -->
<uses-permission android:name="android.permission.READ_EXTERNAL_STORAGE" />
```

### Android 6.0+ 动态权限申请

对于 Android 6.0（API 23）及以上版本，需要动态申请文件读取权限。

### 文件大小限制

- 建议文件大小不超过 **50MB**
- 超大文件可能导致 WebView 内存不足，应用可能会崩溃
- 代码中内置了 **10MB** 的文件大小提示

### Gradle 构建警告

构建时可能会看到一些 Gradle 弃用警告，这是常见情况，不影响功能，可以暂时忽略。

---

##  开源协议

本项目采用 **Apache License 2.0** 协议开源。

```
Copyright 2026 Creeper

Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

    http://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.
```

### 第三方开源协议声明

| 项目 | 协议 | 说明 |
|------|------|------|
| JitViewer | Apache-2.0 | Office 文档渲染引擎 |
| AndroidX | Apache-2.0 | Android 支持库 |

---

##  致谢

本项目离不开 JitViewer 团队的杰出工作。感谢他们创造了这样一个强大且灵活的文档预览工具。

---

##  联系方式

如有任何问题或建议，欢迎提 Issue 或提交 Pull Request。

---

##  相关链接

- [JitViewer 官方文档](https://www.npmjs.com/package/jit-viewer)
- [Android WebView 官方文档](https://developer.android.com/guide/webview)
- [Android Activity Result API](https://developer.android.com/training/basics/intents/result)

---

⭐ 如果这个项目对你有帮助，请给个 Star 支持一下！