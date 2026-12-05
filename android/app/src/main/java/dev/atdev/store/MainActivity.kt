package dev.atdev.store

import android.app.Activity
import android.app.DownloadManager
import android.app.PendingIntent
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Environment
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import net.openid.appauth.AuthorizationRequest
import net.openid.appauth.AuthorizationResponse
import net.openid.appauth.AuthorizationService
import net.openid.appauth.AuthorizationServiceConfiguration
import net.openid.appauth.ResponseTypeValues
import net.openid.appauth.TokenResponse
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors

class MainActivity : Activity() {
    companion object {
        private const val ACCOUNTS_ISSUER = "https://atdev-accounts.onrender.com"
        private const val OIDC_CLIENT_ID = "atdev-store-android"
        private const val REDIRECT_URI = "dev.atdev.store://oauth/callback"
        private const val CATALOG_URL = "https://raw.githubusercontent.com/Reaccionador2Jeje/AtDev-Store/main/catalog/apps.json"
        private const val USERINFO_URL = "$ACCOUNTS_ISSUER/oauth/userinfo"
        private const val REVOKE_URL = "$ACCOUNTS_ISSUER/oauth/revoke"
    }

    private val io = Executors.newSingleThreadExecutor()
    private var authService: AuthorizationService? = null
    private var accessToken: String? = null
    private var refreshToken: String? = null
    private var accountName: String? = null
    private lateinit var statusText: TextView
    private lateinit var accountText: TextView
    private lateinit var signInButton: Button
    private lateinit var signOutButton: Button
    private lateinit var appsContainer: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        authService = AuthorizationService(this)
        setContentView(buildScreen())
        handleAuthorizationResponse(intent)
        loadCatalog()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleAuthorizationResponse(intent)
    }

    private fun buildScreen(): View {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(11, 18, 32))
        }
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(26), dp(22), dp(28))
        }
        val brand = text("ATDEV  STORE", 13f, Color.rgb(121, 225, 210), true)
        brand.letterSpacing = 0.12f
        content.addView(brand)
        content.addView(text("Tu software.\nEn un solo lugar.", 30f, Color.WHITE, true).apply {
            setPadding(0, dp(14), 0, dp(8))
        })
        content.addView(text("Descubre aplicaciones y herramientas del ecosistema AtDev y de desarrolladores independientes.", 15f, Color.rgb(185, 197, 215), false))
        content.addView(text("CUENTA ATDEV", 12f, Color.rgb(121, 225, 210), true).apply {
            setPadding(0, dp(28), 0, dp(8))
        })
        accountText = text("No has iniciado sesión.", 15f, Color.WHITE, true)
        content.addView(accountText)
        statusText = text("Conecta tu cuenta AtDev para identificarte en la tienda.", 13f, Color.rgb(160, 174, 196), false)
        content.addView(statusText.apply { setPadding(0, dp(5), 0, dp(12)) })
        signInButton = button("Iniciar sesión con AtDev Accounts") { startLogin() }
        content.addView(signInButton)
        signOutButton = button("Cerrar sesión") { signOut() }
        signOutButton.visibility = View.GONE
        content.addView(signOutButton.apply { setPadding(0, dp(8), 0, 0) })
        content.addView(text("EXPLORAR APLICACIONES", 12f, Color.rgb(121, 225, 210), true).apply {
            setPadding(0, dp(30), 0, dp(12))
        })
        appsContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        appsContainer.addView(text("Cargando catálogo…", 14f, Color.LTGRAY, false))
        content.addView(appsContainer)
        content.addView(text("AtDev Accounts administra tu identidad. AtDev Store no guarda tu contraseña. La sesión de esta app se mantiene solo en memoria.", 12f, Color.rgb(130, 145, 166), false).apply {
            setPadding(0, dp(28), 0, 0)
        })
        scroll.addView(content)
        root.addView(scroll)
        return root
    }

    private fun text(value: String, size: Float, color: Int, bold: Boolean): TextView =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
            setPadding(0, dp(3), 0, dp(3))
        }

    private fun button(label: String, action: () -> Unit): Button =
        Button(this).apply {
            text = label
            isAllCaps = false
            setTextColor(Color.rgb(8, 24, 34))
            backgroundTintList = android.content.res.ColorStateList.valueOf(Color.rgb(121, 225, 210))
            setOnClickListener { action() }
        }

    private fun startLogin() {
        signInButton.isEnabled = false
        statusText.text = "Conectando con AtDev Accounts…"
        AuthorizationServiceConfiguration.fetchFromIssuer(Uri.parse(ACCOUNTS_ISSUER)) { serviceConfig, ex ->
            runOnUiThread {
                if (ex != null || serviceConfig == null) {
                    statusText.text = "No se pudo conectar con AtDev Accounts. Inténtalo nuevamente."
                    signInButton.isEnabled = true
                    return@runOnUiThread
                }
                val request = AuthorizationRequest.Builder(
                    serviceConfig,
                    OIDC_CLIENT_ID,
                    ResponseTypeValues.CODE,
                    Uri.parse(REDIRECT_URI)
                ).setScope("openid profile email offline_access").build()

                val callbackIntent = Intent(this, MainActivity::class.java)
                val callback = PendingIntent.getActivity(
                    this, 100, callbackIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                )
                val cancelIntent = Intent(this, MainActivity::class.java).apply {
                    action = "dev.atdev.store.AUTH_CANCELLED"
                }
                val cancel = PendingIntent.getActivity(
                    this, 101, cancelIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                )
                authService?.performAuthorizationRequest(request, callback, cancel)
            }
        }
    }

    private fun handleAuthorizationResponse(intent: Intent?) {
        if (intent == null || intent.action == "dev.atdev.store.AUTH_CANCELLED") {
            if (::signInButton.isInitialized) signInButton.isEnabled = true
            return
        }
        val response = AuthorizationResponse.fromIntent(intent) ?: return
        if (::statusText.isInitialized) statusText.text = "Verificando tu cuenta…"
        authService?.performTokenRequest(response.createTokenExchangeRequest()) { tokenResponse: TokenResponse?, exception ->
            runOnUiThread {
                if (tokenResponse == null || exception != null) {
                    statusText.text = "No se pudo completar el inicio de sesión."
                    signInButton.isEnabled = true
                    return@runOnUiThread
                }
                accessToken = tokenResponse.accessToken
                refreshToken = tokenResponse.refreshToken
                fetchUserInfo(tokenResponse.accessToken ?: "")
            }
        }
    }

    private fun fetchUserInfo(token: String) {
        io.execute {
            try {
                val user = JSONObject(httpGet(USERINFO_URL, token))
                accountName = user.optString("name", user.optString("email", "Cuenta AtDev"))
                runOnUiThread {
                    accountText.text = "Conectado: $accountName"
                    statusText.text = "Tu cuenta AtDev está conectada."
                    signInButton.visibility = View.GONE
                    signOutButton.visibility = View.VISIBLE
                }
            } catch (_: Exception) {
                runOnUiThread {
                    accessToken = null
                    refreshToken = null
                    statusText.text = "El acceso fue autorizado, pero no se pudo consultar tu perfil."
                    signInButton.isEnabled = true
                }
            }
        }
    }

    private fun signOut() {
        val token = refreshToken
        accessToken = null
        refreshToken = null
        accountName = null
        accountText.text = "No has iniciado sesión."
        statusText.text = "Sesión cerrada en este dispositivo."
        signInButton.visibility = View.VISIBLE
        signInButton.isEnabled = true
        signOutButton.visibility = View.GONE
        if (!token.isNullOrBlank()) {
            io.execute {
                try {
                    val body = "token=" + URLEncoder.encode(token, "UTF-8")
                    httpPost(REVOKE_URL, body)
                } catch (_: Exception) {
                    // Local sign-out still completes if the server is temporarily unavailable.
                }
            }
        }
    }

    private fun loadCatalog() {
        io.execute {
            try {
                val root = JSONObject(httpGet(CATALOG_URL))
                val items = root.optJSONArray("apps") ?: JSONArray()
                runOnUiThread { renderApps(items) }
            } catch (_: Exception) {
                runOnUiThread {
                    appsContainer.removeAllViews()
                    appsContainer.addView(text("No se pudo cargar el catálogo. Comprueba tu conexión.", 14f, Color.LTGRAY, false))
                }
            }
        }
    }

    private fun renderApps(items: JSONArray) {
        appsContainer.removeAllViews()
        if (items.length() == 0) {
            appsContainer.addView(text("Todavía no hay aplicaciones publicadas.", 14f, Color.LTGRAY, false))
            return
        }
        for (index in 0 until items.length()) {
            val app = items.optJSONObject(index) ?: continue
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(16), dp(14), dp(16), dp(14))
                background = GradientDrawable().apply {
                    setColor(Color.rgb(24, 35, 55))
                    cornerRadius = dp(16).toFloat()
                    setStroke(dp(1), Color.rgb(42, 59, 83))
                }
            }
            card.addView(text(app.optString("name", "Aplicación"), 18f, Color.WHITE, true))
            card.addView(text(app.optString("description", ""), 13f, Color.rgb(185, 197, 215), false).apply {
                setPadding(0, dp(5), 0, dp(8))
            })
            card.addView(text(app.optJSONArray("platforms").toDisplayString(), 11f, Color.rgb(121, 225, 210), true))
            val repositoryUrl = app.optString("repository", "")
            val actions = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
            }
            if (repositoryUrl.startsWith("https://github.com/")) {
                val slug = repositoryUrl.removePrefix("https://github.com/").trimEnd('/').substringBefore('/')
                    .let { owner -> owner + "/" + repositoryUrl.removePrefix("https://github.com/$owner/").substringBefore('/') }
                val downloadArea = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                lateinit var searchButton: Button
                searchButton = button("Buscar archivos descargables") {
                    searchButton.isEnabled = false
                    searchButton.text = "Buscando archivos…"
                    loadReleaseAssets(slug, downloadArea) {
                        searchButton.isEnabled = true
                        searchButton.text = "Actualizar archivos"
                    }
                }
                actions.addView(searchButton)
                actions.addView(downloadArea)
            }
            if (repositoryUrl.startsWith("https://")) {
                actions.addView(button("Código fuente ↗") {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(repositoryUrl)))
                })
            }
            card.addView(actions)
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
            appsContainer.addView(card, params)
        }
    }

    private fun loadReleaseAssets(repository: String, target: LinearLayout, finished: () -> Unit) {
        target.removeAllViews()
        target.addView(text("Consultando archivos publicados…", 12f, Color.LTGRAY, false))
        io.execute {
            try {
                val releases = JSONArray(httpGet("https://api.github.com/repos/$repository/releases?per_page=10"))
                val assets = mutableListOf<JSONObject>()
                for (i in 0 until releases.length()) {
                    val release = releases.optJSONObject(i) ?: continue
                    val releaseAssets = release.optJSONArray("assets") ?: JSONArray()
                    for (j in 0 until releaseAssets.length()) {
                        val asset = releaseAssets.optJSONObject(j) ?: continue
                        val name = asset.optString("name", "")
                        val downloadUrl = asset.optString("browser_download_url", "")
                        if (name.isNotBlank() && downloadUrl.startsWith("https://")) assets.add(
                            JSONObject().put("name", name)
                                .put("url", downloadUrl)
                                .put("size", asset.optLong("size", 0))
                                .put("release", release.optString("name", release.optString("tag_name", "Release")))
                        )
                    }
                }
                val metadata = JSONObject(httpGet("https://api.github.com/repos/$repository"))
                val branch = metadata.optString("default_branch", "main")
                val encodedBranch = URLEncoder.encode(branch, "UTF-8")
                val tree = JSONObject(httpGet("https://api.github.com/repos/$repository/git/trees/$encodedBranch?recursive=1"))
                    .optJSONArray("tree") ?: JSONArray()
                val binaryFile = Regex("(?i)\\.(apk|aab|iso|img|zip|tar|gz|xz|zst|deb|rpm|exe|msi|npk|qcow2|squashfs|bin|pbp|nes|gba|gbc|nds|sfc|n64|z64)$")
                for (i in 0 until tree.length()) {
                    val node = tree.optJSONObject(i) ?: continue
                    val path = node.optString("path", "")
                    val size = node.optLong("size", 0)
                    if (node.optString("type") != "blob" || !binaryFile.containsMatchIn(path) || size < 256 || size > 100L * 1024L * 1024L) continue
                    val encodedPath = path.split("/").joinToString("/") { Uri.encode(it) }
                    val rawUrl = "https://raw.githubusercontent.com/$repository/$encodedBranch/$encodedPath"
                    assets.add(
                        JSONObject().put("name", path.substringAfterLast('/'))
                            .put("url", rawUrl)
                            .put("size", size)
                            .put("release", "Archivo del repositorio")
                    )
                }
                runOnUiThread {
                    target.removeAllViews()
                    if (assets.isEmpty()) {
                        target.addView(text("Todavía no hay APK, ISO u otros archivos binarios publicados para este proyecto.", 12f, Color.rgb(185, 197, 215), false))
                    } else {
                        assets.forEach { asset ->
                            val name = asset.optString("name")
                            val size = formatDownloadSize(asset.optLong("size"))
                            val releaseName = asset.optString("release")
                            target.addView(text("$name · $size · $releaseName", 12f, Color.WHITE, true))
                            target.addView(button("↓ Descargar archivo") {
                                enqueueDownload(asset.optString("url"), name)
                            })
                        }
                    }
                    finished()
                }
            } catch (_: Exception) {
                runOnUiThread {
                    target.removeAllViews()
                    target.addView(text("No se pudieron consultar los archivos. Comprueba tu conexión e inténtalo de nuevo.", 12f, Color.rgb(255, 180, 150), false))
                    finished()
                }
            }
        }
    }

    private fun enqueueDownload(address: String, fileName: String) {
        try {
            val request = DownloadManager.Request(Uri.parse(address)).apply {
                setTitle(fileName)
                setDescription("Descargando desde AtDev Store")
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setAllowedOverMetered(true)
                setAllowedOverRoaming(false)
                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
            }
            val manager = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
            manager.enqueue(request)
            statusText.text = "Descarga iniciada: $fileName. Puedes seguirla en las notificaciones."
        } catch (_: Exception) {
            statusText.text = "No se pudo iniciar la descarga de $fileName."
        }
    }

    private fun formatDownloadSize(bytes: Long): String {
        if (bytes <= 0) return "tamaño desconocido"
        val units = arrayOf("B", "KB", "MB", "GB")
        var value = bytes.toDouble()
        var unit = 0
        while (value >= 1024 && unit < units.lastIndex) {
            value /= 1024
            unit++
        }
        return String.format(java.util.Locale.ROOT, "%.1f %s", value, units[unit])
    }

    private fun JSONArray?.toDisplayString(): String {
        if (this == null) return "Plataformas no especificadas"
        val values = (0 until length()).mapNotNull { optString(it).takeIf(String::isNotBlank) }
        return values.joinToString(" · ")
    }

    private fun httpGet(address: String, bearer: String? = null): String {
        val connection = (URL(address).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15000
            readTimeout = 15000
            setRequestProperty("Accept", "application/json")
            if (!bearer.isNullOrBlank()) setRequestProperty("Authorization", "Bearer $bearer")
        }
        try {
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream.bufferedReader().use { it.readText() }
            if (code !in 200..299) error("HTTP $code")
            return body
        } finally {
            connection.disconnect()
        }
    }

    private fun httpPost(address: String, body: String): String {
        val connection = (URL(address).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15000
            readTimeout = 15000
            doOutput = true
            setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
        }
        try {
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val response = stream.bufferedReader().use { it.readText() }
            if (code !in 200..299) error("HTTP $code")
            return response
        } finally {
            connection.disconnect()
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    override fun onDestroy() {
        authService?.dispose()
        io.shutdown()
        super.onDestroy()
    }
}
