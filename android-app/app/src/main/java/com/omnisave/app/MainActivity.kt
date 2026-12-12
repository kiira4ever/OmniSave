package com.omnisave.app

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.text.InputType
import android.webkit.JavascriptInterface
import android.webkit.URLUtil
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.EditText
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI
import java.net.URLEncoder
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private lateinit var webView: WebView
    private val executor: ExecutorService = Executors.newSingleThreadExecutor()
    private var pendingShareText: String? = null
    @Volatile
    private var activeAttemptId: Int = 0

    companion object {
        private const val PREFS_NAME = "omnisave_prefs"
        private const val KEY_SERVER_URL = "server_url"
        private const val DEFAULT_SERVER_URL = "http://127.0.0.1:8765"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        webView = WebView(this)
        setContentView(webView)
        setupWebView()
        setupBackNavigation()

        pendingShareText = extractShareText(intent)
        connectAndLoad(pendingShareText)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val incoming = extractShareText(intent)
        if (!incoming.isNullOrBlank()) {
            pendingShareText = incoming
            connectAndLoad(incoming)
        }
    }

    override fun onDestroy() {
        executor.shutdownNow()
        webView.destroy()
        super.onDestroy()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun setupWebView() {
        val settings = webView.settings
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        settings.mediaPlaybackRequiresUserGesture = false
        settings.allowFileAccess = false
        settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE

        webView.addJavascriptInterface(AndroidBridge(), "AndroidBridge")
        webView.setBackgroundColor(0xFF0B1020.toInt())

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val targetUri = request?.url ?: return false
                val targetHost = targetUri.host ?: return false
                val serverHost = parseHostPort(getServerUrl()).first
                if (targetHost == serverHost || targetHost == "127.0.0.1" || targetHost == "localhost") {
                    return false
                }
                return try {
                    startActivity(Intent(Intent.ACTION_VIEW, targetUri))
                    true
                } catch (_: Exception) {
                    false
                }
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                if (request?.isForMainFrame == true) {
                    showOfflineScreen()
                }
            }
        }

        webView.setDownloadListener { url, userAgent, contentDisposition, mimetype, _ ->
            try {
                val fileName = URLUtil.guessFileName(url, contentDisposition, mimetype)
                val req = DownloadManager.Request(Uri.parse(url))
                req.setMimeType(mimetype)
                if (!userAgent.isNullOrBlank()) {
                    req.addRequestHeader("User-Agent", userAgent)
                }
                req.setTitle(fileName)
                req.setDescription("Mengunduh melalui OmniSave")
                req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                req.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                val dm = getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                dm.enqueue(req)
                Toast.makeText(this, "Menyimpan $fileName ke Download...", Toast.LENGTH_SHORT).show()
            } catch (_: Exception) {
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                } catch (_: Exception) {
                    Toast.makeText(this, "Gagal memulai unduhan.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun setupBackNavigation() {
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (webView.canGoBack()) {
                    webView.goBack()
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })
    }

    private fun extractShareText(intent: Intent?): String? {
        if (intent == null) return null
        if (intent.action == Intent.ACTION_SEND) {
            val text = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim()
            val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT)?.trim()
            return listOfNotNull(text, subject)
                .filter { it.isNotBlank() }
                .joinToString(" ")
                .ifBlank { null }
        }
        return null
    }

    private fun getServerUrl(): String {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_SERVER_URL, DEFAULT_SERVER_URL)?.trim()
        return if (saved.isNullOrBlank()) DEFAULT_SERVER_URL else saved.trimEnd('/')
    }

    private fun saveServerUrl(rawUrl: String) {
        var clean = rawUrl.trim().trimEnd('/')
        if (!clean.startsWith("http://") && !clean.startsWith("https://")) {
            clean = "http://$clean"
        }
        getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SERVER_URL, clean)
            .apply()
    }

    private fun parseHostPort(baseUrl: String): Pair<String, Int> {
        return try {
            val uri = URI(baseUrl)
            val host = uri.host ?: "127.0.0.1"
            val port = if (uri.port > 0) uri.port else if (uri.scheme == "https") 443 else 80
            host to port
        } catch (_: Exception) {
            "127.0.0.1" to 8765
        }
    }

    private fun isTcpReachable(host: String, port: Int): Boolean {
        return try {
            Socket().use { sock ->
                sock.connect(InetSocketAddress(host, port), 500)
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    private fun tryStartTermuxServer(): Boolean {
        return try {
            val runIntent = Intent()
            runIntent.setClassName("com.termux", "com.termux.app.RunCommandService")
            runIntent.action = "com.termux.RUN_COMMAND"
            runIntent.putExtra(
                "com.termux.RUN_COMMAND_PATH",
                "/data/data/com.termux/files/usr/bin/bash"
            )
            runIntent.putExtra(
                "com.termux.RUN_COMMAND_ARGUMENTS",
                arrayOf("/data/data/com.termux/files/home/omnisave/start-termux.sh")
            )
            runIntent.putExtra("com.termux.RUN_COMMAND_BACKGROUND", true)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                startForegroundService(runIntent)
            } else {
                startService(runIntent)
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun connectAndLoad(shareText: String?) {
        val attemptId = ++activeAttemptId
        val baseUrl = getServerUrl()
        val (host, port) = parseHostPort(baseUrl)

        showLoadingScreen("Menghubungkan ke OmniSave...")

        executor.execute {
            var ready = isTcpReachable(host, port)
            if (!ready && (host == "127.0.0.1" || host == "localhost")) {
                runOnUiThread {
                    if (attemptId == activeAttemptId) {
                        showLoadingScreen("Menyalakan server OmniSave di Termux...")
                    }
                }
                tryStartTermuxServer()
                for (i in 0 until 9) {
                    if (attemptId != activeAttemptId) return@execute
                    Thread.sleep(500)
                    if (isTcpReachable(host, port)) {
                        ready = true
                        break
                    }
                }
            }

            runOnUiThread {
                if (attemptId != activeAttemptId) return@runOnUiThread
                if (ready) {
                    val targetUrl = if (!shareText.isNullOrBlank()) {
                        val encoded = URLEncoder.encode(shareText, "UTF-8")
                        "$baseUrl/share?text=$encoded"
                    } else {
                        "$baseUrl/"
                    }
                    pendingShareText = null
                    webView.loadUrl(targetUrl)
                } else {
                    showOfflineScreen()
                }
            }
        }
    }

    private fun showLoadingScreen(message: String) {
        val safeMsg = escapeHtml(message)
        val html = """
            <!DOCTYPE html>
            <html lang="id">
            <head>
              <meta charset="UTF-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
              <style>
                body { margin:0; min-height:100vh; display:grid; place-items:center; background:#0b1020; color:#f1f5f9; font-family:sans-serif; padding:24px; text-align:center; }
                .box { max-width:340px; }
                .spinner { width:44px; height:44px; margin:0 auto 18px; border:4px solid rgba(99,102,241,.25); border-top-color:#06b6d4; border-radius:50%; animation:spin .85s linear infinite; }
                @keyframes spin { to { transform: rotate(360deg); } }
                h2 { margin:0 0 8px; font-size:1.15rem; }
                p { margin:0; color:#94a3b8; font-size:.9rem; }
              </style>
            </head>
            <body>
              <div class="box">
                <div class="spinner"></div>
                <h2>OmniSave</h2>
                <p>$safeMsg</p>
              </div>
            </body>
            </html>
        """.trimIndent()
        webView.loadDataWithBaseURL(null, html, "text/html", "utf-8", null)
    }

    private fun showOfflineScreen() {
        val currentServer = escapeHtml(getServerUrl())
        val hasShare = !pendingShareText.isNullOrBlank()
        val shareNote = if (hasShare) {
            "<p class='note'>Link yang dibagikan sudah siap dan akan langsung terbuka begitu server aktif.</p>"
        } else {
            ""
        }
        val html = """
            <!DOCTYPE html>
            <html lang="id">
            <head>
              <meta charset="UTF-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
              <style>
                * { box-sizing:border-box; }
                body { margin:0; min-height:100vh; display:grid; place-items:center; background:#0b1020; color:#f1f5f9; font-family:sans-serif; padding:20px; }
                .card { width:100%; max-width:400px; background:#111932; border:1px solid rgba(148,163,184,.25); border-radius:18px; padding:22px; display:grid; gap:14px; }
                h2 { margin:0; font-size:1.2rem; }
                p { margin:0; color:#94a3b8; font-size:.9rem; line-height:1.5; }
                code { background:rgba(15,23,42,.9); padding:2px 6px; border-radius:6px; color:#67e8f9; }
                .note { color:#67e8f9; background:rgba(6,182,212,.12); border:1px solid rgba(6,182,212,.3); padding:10px 12px; border-radius:10px; font-size:.84rem; }
                .btn { border:none; border-radius:12px; padding:13px 16px; font-size:.95rem; font-weight:600; cursor:pointer; width:100%; }
                .btn-primary { background:linear-gradient(135deg,#6366f1,#7c3aed); color:#fff; }
                .btn-secondary { background:#1e293b; color:#f1f5f9; border:1px solid rgba(148,163,184,.3); }
                .btn-ghost { background:transparent; color:#94a3b8; border:1px solid rgba(148,163,184,.2); }
              </style>
            </head>
            <body>
              <div class="card">
                <h2>Server OmniSave Belum Aktif</h2>
                <p>OmniSave belum terhubung ke <code>$currentServer</code>.</p>
                $shareNote
                <p>Buka aplikasi <strong>Termux</strong> lalu ketik <code>omnisave</code>, kemudian tekan <strong>Coba Muat Ulang</strong>.</p>
                <button class="btn btn-primary" onclick="AndroidBridge.openTermux()">Buka Termux</button>
                <button class="btn btn-secondary" onclick="AndroidBridge.retryConnect()">Coba Muat Ulang</button>
                <button class="btn btn-ghost" onclick="AndroidBridge.changeServerUrl()">Ubah Alamat Server</button>
              </div>
            </body>
            </html>
        """.trimIndent()
        webView.loadDataWithBaseURL(null, html, "text/html", "utf-8", null)
    }

    private fun escapeHtml(text: String): String {
        return text
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
    }

    inner class AndroidBridge {
        @JavascriptInterface
        fun openTermux() {
            runOnUiThread {
                val launch = packageManager.getLaunchIntentForPackage("com.termux")
                if (launch != null) {
                    startActivity(launch)
                } else {
                    Toast.makeText(this@MainActivity, "Aplikasi Termux tidak ditemukan di HP.", Toast.LENGTH_LONG).show()
                }
            }
        }

        @JavascriptInterface
        fun retryConnect() {
            runOnUiThread {
                connectAndLoad(pendingShareText)
            }
        }

        @JavascriptInterface
        fun changeServerUrl() {
            runOnUiThread {
                val input = EditText(this@MainActivity)
                input.inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
                input.setText(getServerUrl())
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("Alamat Server OmniSave")
                    .setMessage("Default Termux: http://127.0.0.1:8765\nAtau isi IP Wi-Fi PC, misal http://192.168.1.12:8765")
                    .setView(input)
                    .setPositiveButton("Simpan") { _, _ ->
                        val text = input.text?.toString()?.trim().orEmpty()
                        if (text.isNotEmpty()) {
                            saveServerUrl(text)
                            connectAndLoad(pendingShareText)
                        }
                    }
                    .setNegativeButton("Batal", null)
                    .show()
            }
        }
    }
}
