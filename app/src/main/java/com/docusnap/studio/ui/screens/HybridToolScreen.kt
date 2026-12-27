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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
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

private fun buildBridgeJs(isDarkMode: Boolean): String = """
    (function() {
      if (window.__docusnapBridgeReady) return;
      window.__docusnapBridgeReady = true;

      // Restyle bundled tools to match DocuSnap Studio Pearl White & Royal Indigo UI (remove chunky neo-brutalist boxes!)
      var style = document.createElement('style');
      style.innerHTML = [
        'header, nav, aside, footer, [href*="x.com"], [href*="github.com"], [href*="jellykit"] { display: none !important; }',
        'html, body, main, #root, #root > div { background: ${if (isDarkMode) "#0A0F1F" else "#F8FAFC"} !important; background-image: none !important; padding-top: 4px !important; margin-top: 0 !important; max-width: 100% !important; overflow-x: hidden !important; font-family: system-ui, -apple-system, Roboto, sans-serif !important; }',
        '/* Replace thick black borders & hard offset drop shadows with soft modern cards */',
        'main section, main article, main > div > div, [class*="shadow-"], [class*="border-2"], [class*="border-4"] { border-color: ${if (isDarkMode) "#334155" else "#E2E8F0"} !important; border-width: 1px !important; box-shadow: ${if (isDarkMode) "none" else "0 2px 10px rgba(15,23,42,0.06)"} !important; border-radius: 14px !important; }',
        'main button { border-width: 1px !important; border-radius: 12px !important; box-shadow: none !important; font-weight: 600 !important; }',
        'main input, main select, main textarea { border: 1px solid ${if (isDarkMode) "#334155" else "#CBD5E1"} !important; border-radius: 10px !important; box-shadow: none !important; }',
        '/* Fix mobile big-number wrapping (e.g. EMI ₹300,000.00) & clipped tables */',
        '[class*="text-2xl"], [class*="text-3xl"], [class*="text-xl"] { font-size: clamp(1rem, 4.4vw, 1.35rem) !important; word-break: keep-all !important; white-space: nowrap !important; font-variant-numeric: tabular-nums !important; }',
        'table { display: block !important; width: 100% !important; overflow-x: auto !important; -webkit-overflow-scrolling: touch !important; }',
        'th, td { white-space: nowrap !important; padding: 8px 10px !important; font-size: 12px !important; }'
      ].join('\n');
      document.head.appendChild(style);

      // Hide clutter sections: "HOW TO USE", "RELATED TOOLS", and library/browser mention lines
      function hideClutter() {
        document.querySelectorAll('h2, h3, p, span').forEach(function(el) {
          var t = (el.textContent || '').trim();
          if (/^HOW TO USE/i.test(t) || /^RELATED TOOLS/i.test(t)) {
            var box = el.closest('section, article, div[class*="rounded"]') || el.parentElement;
            if (box && box !== document.body && box.tagName !== 'MAIN') box.style.display = 'none';
          }
          if (/DOMPurify|in your browser|Runs in this browser/i.test(t)) {
            el.textContent = el.textContent.replace(/with DOMPurify sanitization\.?/gi, '').replace(/in your browser/gi, 'on your phone').replace(/Runs in this browser/gi, 'Offline ready');
          }
        });
      }
      hideClutter();
      setTimeout(hideClutter, 600);
      setTimeout(hideClutter, 1500);

      // Sync theme mode
      try {
        localStorage.setItem('theme', ${if (isDarkMode) "'dark'" else "'light'"});
        if (${if (isDarkMode) "true" else "false"}) {
          document.documentElement.classList.add('dark');
        } else {
          document.documentElement.classList.remove('dark');
        }
      } catch(e) {}

      function sendToNative(fname, href) {
        if (!window.DocuSnapBridge || !href) return false;
        if (href.startsWith('data:')) {
          var mime = href.substring(5, href.indexOf(';')) || 'application/octet-stream';
          window.DocuSnapBridge.saveFile(fname || 'DocuSnap_File', mime, href);
          return true;
        }
        if (href.startsWith('blob:')) {
          fetch(href).then(function(r) { return r.blob(); }).then(function(blob) {
            var reader = new FileReader();
            reader.onloadend = function() {
              window.DocuSnapBridge.saveFile(fname || 'DocuSnap_File', blob.type || 'application/octet-stream', reader.result);
            };
            reader.readAsDataURL(blob);
          }).catch(function(err) {
            window.DocuSnapBridge.showToast('Download error: ' + err);
          });
          return true;
        }
        return false;
      }

      // 1) Intercept programmatic off-DOM downloads: const a = document.createElement('a'); a.download = ...; a.click();
      var origClick = HTMLAnchorElement.prototype.click;
      HTMLAnchorElement.prototype.click = function() {
        var dl = this.getAttribute('download');
        var href = this.getAttribute('href') || this.href || '';
        if (dl !== null && sendToNative(dl, href)) {
          return;
        }
        return origClick.apply(this, arguments);
      };

      // 2) Intercept user taps on DOM <a download="..."> links
      document.addEventListener('click', function(ev) {
        var a = ev.target && ev.target.closest ? ev.target.closest('a[download]') : null;
        if (!a) return;
        var href = a.getAttribute('href') || a.href || '';
        var fname = a.getAttribute('download') || 'DocuSnap_File';
        if (sendToNative(fname, href)) {
          ev.preventDefault();
          ev.stopPropagation();
        }
      }, true);
    })();
""".trimIndent()

/**
 * Full-screen offline WebApp host powered by bundled clean-app assets via WebViewAssetLoader.
 * Zero server uploads, zero external links, native file picker & MediaStore download bridge.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun HybridToolScreen(
    title: String,
    subtitle: String,
    toolSlug: String,
    isDarkMode: Boolean,
    onBack: () -> Unit,
    showNativeHeader: Boolean = true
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
        if (toolSlug.isBlank()) {
            "https://appassets.androidplatform.net/assets/studio/index.html#/"
        } else {
            "https://appassets.androidplatform.net/assets/studio/index.html#/tools/$toolSlug/"
        }
    }

    val bridgeJs = remember(isDarkMode) { buildBridgeJs(isDarkMode) }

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

    val webContent: @Composable () -> Unit = {
        Box(modifier = Modifier.fillMaxSize()) {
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
                            setSupportZoom(true)
                            builtInZoomControls = true
                            displayZoomControls = false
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
                                return host != "appassets.androidplatform.net"
                            }

                            override fun onPageFinished(view: WebView, url: String?) {
                                isLoading = false
                                view.evaluateJavascript(bridgeJs, null)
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
            if (isLoading && !showNativeHeader) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background.copy(alpha = 0.7f)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            }
        }
    }

    if (showNativeHeader) {
        ToolScaffold(
            title = title,
            subtitle = subtitle,
            onBack = safeBack,
            isProcessing = isLoading,
            processingLabel = "Loading offline tool...",
            scrollable = false
        ) {
            webContent()
        }
    } else {
        Surface(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding(),
            color = MaterialTheme.colorScheme.background
        ) {
            webContent()
        }
    }
}
