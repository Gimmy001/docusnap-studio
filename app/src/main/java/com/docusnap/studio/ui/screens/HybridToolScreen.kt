package com.docusnap.studio.ui.screens

import android.annotation.SuppressLint
import android.net.Uri
import android.util.Base64
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebViewAssetLoader
import com.docusnap.studio.data.FileRepository
import com.docusnap.studio.ui.components.ToolScaffold
import com.docusnap.studio.utils.FileUtils
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

private class DocuSnapSaveBridge(
    private val context: android.content.Context
) {
    @JavascriptInterface
    fun saveFile(fileName: String, mimeType: String, base64Data: String) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val cleanName = fileName.ifBlank { "DocuSnap_Export" }
                    .replace(Regex("[^a-zA-Z0-9._-]"), "_")
                val rawBase64 = if (base64Data.contains(",")) {
                    base64Data.substringAfter(",")
                } else {
                    base64Data
                }
                val bytes = Base64.decode(rawBase64, Base64.DEFAULT)
                val draftsDir = FileUtils.getStudioDir(context, "Exports")
                val tempFile = File(draftsDir, cleanName)
                FileOutputStream(tempFile).use { it.write(bytes) }

                val result = FileRepository.saveToGalleryOrDownloads(context, tempFile)
                withContext(Dispatchers.Main) {
                    result
                        .onSuccess { msg ->
                            Toast.makeText(context, "$cleanName • $msg", Toast.LENGTH_LONG).show()
                        }
                        .onFailure { err ->
                            Toast.makeText(context, "Save failed: ${err.message}", Toast.LENGTH_SHORT).show()
                        }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(context, "Could not save file: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    @JavascriptInterface
    fun showToast(msg: String) {
        CoroutineScope(Dispatchers.Main).launch {
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }
}

/**
 * Offline WebView host for bundled Phase 2–4 tools.
 * Runs 100% locally via WebViewAssetLoader with zero server uploads and
 * routes all file downloads directly to Pictures/DocuSnap or Downloads/DocuSnap.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun HybridToolScreen(
    title: String,
    subtitle: String,
    toolSlug: String,
    isDarkMode: Boolean,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var filePathCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }

    val fileChooserLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        filePathCallback?.onReceiveValue(uris.toTypedArray())
        filePathCallback = null
    }

    val assetLoader = remember {
        WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(context))
            .build()
    }

    val targetUrl = remember(toolSlug) {
        "https://appassets.androidplatform.net/assets/studio/index.html#/tools/$toolSlug/"
    }

    // Intercept <a download> blob/data clicks and route straight to native MediaStore save bridge
    val bridgeInjectionJs = remember(isDarkMode) {
        """
        (function() {
          if (window.__docusnapBridgeReady) return;
          window.__docusnapBridgeReady = true;

          // Hide web footer/external promo links so UI feels 100% native DocuSnap Studio
          var style = document.createElement('style');
          style.innerHTML = 'footer, [href*="x.com"], [href*="github.com"], [href*="jellykit"] { display: none !important; }';
          document.head.appendChild(style);

          // Apply theme preference hint
          try {
            if (${if (isDarkMode) "true" else "false"}) {
              document.documentElement.classList.add('dark');
            }
          } catch(e) {}

          // Capture anchor downloads for blob: and data: URLs
          document.addEventListener('click', function(ev) {
            var a = ev.target && ev.target.closest ? ev.target.closest('a[download]') : null;
            if (!a) return;
            var href = a.getAttribute('href') || '';
            var fname = a.getAttribute('download') || 'DocuSnap_File';
            if (href.startsWith('data:') && window.DocuSnapBridge) {
              ev.preventDefault();
              var mime = href.substring(5, href.indexOf(';')) || 'application/octet-stream';
              window.DocuSnapBridge.saveFile(fname, mime, href);
            } else if (href.startsWith('blob:') && window.DocuSnapBridge) {
              ev.preventDefault();
              fetch(href).then(function(r) { return r.blob(); }).then(function(blob) {
                var reader = new FileReader();
                reader.onloadend = function() {
                  window.DocuSnapBridge.saveFile(fname, blob.type || 'application/octet-stream', reader.result);
                };
                reader.readAsDataURL(blob);
              }).catch(function(err) {
                window.DocuSnapBridge.showToast('Download error: ' + err);
              });
            }
          }, true);
        })();
        """.trimIndent()
    }

    val safeBack: () -> Unit = {
        val wv = webViewRef
        if (wv != null && wv.canGoBack()) {
            wv.goBack()
        } else {
            onBack()
        }
    }

    BackHandler(onBack = safeBack)

    DisposableEffect(Unit) {
        onDispose {
            filePathCallback?.onReceiveValue(null)
            filePathCallback = null
            webViewRef?.destroy()
            webViewRef = null
        }
    }

    ToolScaffold(
        title = title,
        subtitle = subtitle,
        onBack = safeBack,
        isProcessing = isLoading,
        processingLabel = "Loading offline tool...",
        scrollable = false
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        allowFileAccess = false
                        allowContentAccess = true
                        databaseEnabled = true
                        mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                        useWideViewPort = true
                        loadWithOverviewMode = true
                    }
                    addJavascriptInterface(DocuSnapSaveBridge(ctx), "DocuSnapBridge")

                    webViewClient = object : WebViewClient() {
                        override fun shouldInterceptRequest(
                            view: WebView,
                            request: WebResourceRequest
                        ): WebResourceResponse? = assetLoader.shouldInterceptRequest(request.url)

                        override fun shouldOverrideUrlLoading(
                            view: WebView,
                            request: WebResourceRequest
                        ): Boolean {
                            val host = request.url.host ?: ""
                            // Strictly keep navigation offline inside local assets
                            return host != "appassets.androidplatform.net"
                        }

                        override fun onPageFinished(view: WebView, url: String?) {
                            isLoading = false
                            view.evaluateJavascript(bridgeInjectionJs, null)
                        }
                    }

                    webChromeClient = object : WebChromeClient() {
                        override fun onShowFileChooser(
                            webView: WebView?,
                            callback: ValueCallback<Array<Uri>>?,
                            fileChooserParams: FileChooserParams?
                        ): Boolean {
                            filePathCallback?.onReceiveValue(null)
                            filePathCallback = callback
                            val types = fileChooserParams?.acceptTypes
                                ?.filter { it.isNotBlank() }
                                ?.toTypedArray()
                                ?.takeIf { it.isNotEmpty() }
                                ?: arrayOf("*/*")
                            runCatching {
                                fileChooserLauncher.launch(types)
                            }.onFailure {
                                filePathCallback?.onReceiveValue(null)
                                filePathCallback = null
                                return false
                            }
                            return true
                        }
                    }

                    webViewRef = this
                    loadUrl(targetUrl)
                }
            }
        )
    }
}
