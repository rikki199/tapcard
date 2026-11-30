package app.tapcard

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.nfc.NfcAdapter
import android.nfc.cardemulation.CardEmulation
import android.os.Build
import android.os.Bundle
import android.provider.ContactsContract
import android.provider.ContactsContract.Intents.Insert
import android.provider.Settings
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
import app.tapcard.nfc.Ndef
import org.json.JSONObject

/**
 * Shows the Tap Card screens (bundled from the web/ folder) and connects them to
 * the phone's NFC through the `TapCardNative` JavaScript bridge.
 */
class MainActivity : Activity() {

    private lateinit var web: WebView
    /** Holds the page; padded so the page never sits under the status bar, navigation bar or keyboard. */
    private lateinit var root: FrameLayout
    private val nfc: NfcAdapter? by lazy { NfcAdapter.getDefaultAdapter(this) }
    private var tapMode = false
    private var pageReady = false
    /** "tap" or "qr" when opened from the Quick Settings tile or an app-icon shortcut. */
    private var pendingStart: String? = null

    companion object {
        const val ACTION_TAP = "app.tapcard.TAP"
        const val ACTION_QR = "app.tapcard.QR"
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        web = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            addJavascriptInterface(Bridge(), "TapCardNative")
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView, url: String) { pageReady = true; runPendingStart() }
                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    val url = request.url
                    if (url.scheme == "file") return false // the app's own pages
                    openExternal(url); return true         // websites, tel:, mailto:, maps
                }
            }
        }
        // Android 15 draws apps edge to edge: keep content clear of the status bar, nav bar and keyboard.
        // The page sits inside a frame that leaves room for the system bars and the keyboard.
        // (Padding the WebView itself is not enough: elements pinned to the bottom of the page,
        // like the tab bar, would still be drawn under the navigation buttons.)
        root = FrameLayout(this)
        root.addView(web, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        if (Build.VERSION.SDK_INT >= 30) {
            // Draw behind the bars on every version from Android 11 (Android 15 does this anyway) and pad once, here.
            @Suppress("DEPRECATION") window.setDecorFitsSystemWindows(false)
            root.setOnApplyWindowInsetsListener { v, insets ->
                val i = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout() or WindowInsets.Type.ime())
                v.setPadding(i.left, i.top, i.right, i.bottom)
                WindowInsets.CONSUMED
            }
        }
        setContentView(root)
        rememberStart(intent)
        if (savedInstanceState != null) web.restoreState(savedInstanceState)
        else web.loadUrl("file:///android_asset/index.html")
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        rememberStart(intent); runPendingStart()
    }

    private fun rememberStart(intent: Intent?) {
        pendingStart = when (intent?.action) { ACTION_TAP -> "tap"; ACTION_QR -> "qr"; else -> pendingStart }
    }

    private fun runPendingStart() {
        val what = pendingStart ?: return
        if (!pageReady) return
        pendingStart = null
        web.evaluateJavascript("window.tapcardStart && window.tapcardStart('$what')", null)
    }

    /** Sends an update status to the page (see tapcardOnUpdate in index.html). */
    private fun updateStatus(json: JSONObject) = web.post {
        web.evaluateJavascript("window.tapcardOnUpdate && window.tapcardOnUpdate(${JSONObject.quote(json.toString())})", null)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        web.saveState(outState)
    }

    override fun onResume() {
        super.onResume()
        if (tapMode) startListening()
    }

    override fun onPause() {
        // Android requires releasing the preferred service and reader mode when the screen leaves.
        if (tapMode) stopListening()
        super.onPause()
    }

    @Deprecated("Needed for Android versions before 13")
    override fun onBackPressed() {
        web.evaluateJavascript("window.tapcardBack ? window.tapcardBack() : false") { handled ->
            if (handled != "true") {
                @Suppress("DEPRECATION") super.onBackPressed()
            }
        }
    }

    /**
     * While tap mode is on:
     *  - Android sends taps to Tap Card first, even if another app also answers NFC tag reads;
     *  - this phone stops *reading* NFC (polling) and only *answers* as a tag. Otherwise, with two
     *    Android phones, both try to read each other and this phone may read theirs instead.
     *  - the screen stays on.
     */
    private fun startListening() {
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val adapter = nfc ?: return
        runCatching {
            CardEmulation.getInstance(adapter)
                .setPreferredService(this, ComponentName(this, CardHceService::class.java))
        }
        if (Build.VERSION.SDK_INT >= 35) {
            // Android 15+: the official switch for "don't read tags, keep answering as one".
            runCatching { adapter.setDiscoveryTechnology(this, NfcAdapter.FLAG_READER_DISABLE, NfcAdapter.FLAG_LISTEN_KEEP) }
        } else {
            // Older Android: reader mode with flags set but no technology flags turns off polling
            // while keeping card emulation routed to this app.
            runCatching {
                adapter.enableReaderMode(
                    this, { /* never called: no technologies are polled */ },
                    NfcAdapter.FLAG_READER_SKIP_NDEF_CHECK or NfcAdapter.FLAG_READER_NO_PLATFORM_SOUNDS, null
                )
            }
        }
    }

    private fun stopListening() {
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val adapter = nfc ?: return
        if (Build.VERSION.SDK_INT >= 35) runCatching { adapter.resetDiscoveryTechnology(this) }
        else runCatching { adapter.disableReaderMode(this) }
        runCatching { CardEmulation.getInstance(adapter).unsetPreferredService(this) }
    }

    private fun openExternal(uri: Uri) {
        try { startActivity(Intent(Intent.ACTION_VIEW, uri)) }
        catch (e: ActivityNotFoundException) { toast("No app can open this link") }
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    /** Methods the web page calls as `TapCardNative.xxx()`. They run on a background thread. */
    private inner class Bridge {

        @JavascriptInterface
        fun hceSupported(): Boolean =
            nfc != null && packageManager.hasSystemFeature(PackageManager.FEATURE_NFC_HOST_CARD_EMULATION)

        @JavascriptInterface
        fun nfcEnabled(): Boolean = nfc?.isEnabled == true

        @JavascriptInterface
        fun openNfcSettings() = runOnUiThread {
            try { startActivity(Intent(Settings.ACTION_NFC_SETTINGS)) }
            catch (e: ActivityNotFoundException) { startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS)) }
        }

        /**
         * What a tap sends.
         *  mode "contact": your contact first, so Android phones open Contacts with "save" ready and no
         *                  browser; then the link to your card page, for phones that only follow links.
         *  mode "link":    only the link to your card page (opens in the browser; works on iPhones).
         * Without a web address, only the contact.
         */
        @JavascriptInterface
        fun setCard(url: String, vcard: String, mode: String) {
            val contact = vcard.takeIf { it.isNotBlank() }?.let { Ndef.mimeRecord("text/vcard", it.toByteArray(Charsets.UTF_8)) }
            val link = url.takeIf { it.isNotBlank() }?.let { Ndef.uriRecord(it) }
            val records = when {
                mode == "link" && link != null -> listOf(link)
                else -> listOfNotNull(contact, link)
            }
            CardStore.update(this@MainActivity, if (records.isEmpty()) null else Ndef.message(*records.toTypedArray()))
        }

        /** What a tap sends right now and what happened on the last tap, as JSON for the page. */
        @JavascriptInterface
        fun tapStatus(): String {
            val msg = CardStore.message(this@MainActivity)
            val kind = when {
                msg == null -> "none"
                (msg[0].toInt() and 0x07) == 0x01 -> "link"                 // first record is the link
                (msg[0].toInt() and 0x40) == 0 -> "contact+link"            // contact, then more records
                else -> "contact"
            }
            return JSONObject()
                .put("kind", kind)
                .put("bytes", msg?.size ?: 0)
                .put("stage", TapLog.stage)
                .put("secondsAgo", TapLog.secondsAgo())
                .put("nfcOn", nfc?.isEnabled == true)
                .put("commands", TapLog.commands)
                .put("serviceStarts", TapLog.serviceStarts)
                .put("maker", Build.MANUFACTURER.lowercase())
                .apply {
                    // Self-check: has Android registered Tap Card for tag reads, and does it get them?
                    val adapter = nfc ?: return@apply
                    runCatching {
                        val ce = CardEmulation.getInstance(adapter)
                        val me = ComponentName(this@MainActivity, CardHceService::class.java)
                        val aid = app.tapcard.nfc.Type4Tag.NDEF_AID_HEX
                        put("routed", ce.isDefaultServiceForAid(me, aid))
                    }
                }
                .toString()
        }

        /**
         * Colours the status bar and navigation bar (and the strips behind them) to match the
         * screen, with dark or light icons. The page calls this whenever its background changes.
         */
        @JavascriptInterface
        fun setSystemBars(color: String, dark: Boolean) = runOnUiThread {
            val c = runCatching { Color.parseColor(color) }.getOrNull() ?: return@runOnUiThread
            window.decorView.setBackgroundColor(c)
            root.setBackgroundColor(c) // shows behind the status and navigation bars
            web.setBackgroundColor(c)
            @Suppress("DEPRECATION")
            run { window.statusBarColor = c; window.navigationBarColor = c }
            if (Build.VERSION.SDK_INT >= 29) {
                window.isNavigationBarContrastEnforced = false
                window.isStatusBarContrastEnforced = false
            }
            if (Build.VERSION.SDK_INT >= 30) {
                val light = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
                window.insetsController?.setSystemBarsAppearance(if (dark) 0 else light, light)
            } else {
                @Suppress("DEPRECATION")
                var flags = window.decorView.systemUiVisibility
                @Suppress("DEPRECATION")
                val light = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or (if (Build.VERSION.SDK_INT >= 26) View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR else 0)
                flags = if (dark) flags and light.inv() else flags or light
                @Suppress("DEPRECATION")
                window.decorView.systemUiVisibility = flags
            }
        }

        /** Looks for a newer version on GitHub; answers through tapcardOnUpdate. */
        @JavascriptInterface
        fun checkForUpdate() {
            Thread {
                val latest = Updater.latest()
                val current = Updater.currentCode(this@MainActivity)
                updateStatus(JSONObject().apply {
                    when {
                        latest == null -> put("state", "offline")
                        latest.code > current -> put("state", "available").put("version", latest.name)
                        else -> put("state", "current")
                    }
                })
            }.start()
        }

        /** Downloads and installs the newest version. Progress goes to tapcardOnUpdate. */
        @JavascriptInterface
        fun installUpdate() {
            if (Build.VERSION.SDK_INT >= 26 && !packageManager.canRequestPackageInstalls()) {
                updateStatus(JSONObject().put("state", "needsPermission"))
                runOnUiThread {
                    runCatching { startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName"))) }
                }
                return
            }
            Thread {
                try {
                    val latest = Updater.latest() ?: throw IllegalStateException("offline")
                    if (latest.code <= Updater.currentCode(this@MainActivity)) { updateStatus(JSONObject().put("state", "current")); return@Thread }
                    val file = Updater.download(this@MainActivity, latest.apk) { pct ->
                        updateStatus(JSONObject().put("state", "downloading").put("percent", pct))
                    }
                    updateStatus(JSONObject().put("state", "installing").put("version", latest.name))
                    Updater.install(this@MainActivity, file)
                } catch (e: Exception) {
                    updateStatus(JSONObject().put("state", "error").put("message", e.message ?: e.javaClass.simpleName))
                }
            }.start()
        }

        /**
         * Durable copy of the page's saved data (card details and settings). The WebView's own storage
         * can be lost on some phones; Android's app storage survives updates and is in Android's backup.
         */
        @JavascriptInterface
        fun saveBackup(json: String) {
            getSharedPreferences("tapcard", MODE_PRIVATE).edit().putString("pageBackup", json).apply()
        }

        @JavascriptInterface
        fun loadBackup(): String = getSharedPreferences("tapcard", MODE_PRIVATE).getString("pageBackup", "") ?: ""

        /** Phone maker in lower case ("samsung", "xiaomi"…), used to warn about phones known not to send by tap. */
        @JavascriptInterface
        fun manufacturer(): String = Build.MANUFACTURER.lowercase()

        @JavascriptInterface
        fun appVersion(): String =
            runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull() ?: ""

        /** The Tap Card website for this build, used until the person sets their own. */
        @JavascriptInterface
        fun defaultWebAddress(): String = getString(R.string.default_web_address)

        @JavascriptInterface
        fun enterTapMode() = runOnUiThread { tapMode = true; startListening() }

        @JavascriptInterface
        fun exitTapMode() = runOnUiThread { tapMode = false; stopListening() }

        @JavascriptInterface
        fun share(text: String) = runOnUiThread {
            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
            startActivity(Intent.createChooser(send, null))
        }

        /** Opens the phone's "new contact" screen filled in with the card's details. */
        @JavascriptInterface
        fun saveContact(json: String) = runOnUiThread {
            val p = runCatching { JSONObject(json) }.getOrNull() ?: return@runOnUiThread
            fun s(k: String) = p.optString(k).trim()
            val intent = Intent(Insert.ACTION).apply {
                type = ContactsContract.RawContacts.CONTENT_TYPE
                s("n").takeIf { it.isNotEmpty() }?.let { putExtra(Insert.NAME, it) }
                s("p").takeIf { it.isNotEmpty() }?.let { putExtra(Insert.PHONE, it) }
                s("e").takeIf { it.isNotEmpty() }?.let { putExtra(Insert.EMAIL, it) }
                s("o").takeIf { it.isNotEmpty() }?.let { putExtra(Insert.COMPANY, it) }
                s("t").takeIf { it.isNotEmpty() }?.let { putExtra(Insert.JOB_TITLE, it) }
                s("a").takeIf { it.isNotEmpty() }?.let { putExtra(Insert.POSTAL, it) }
                s("b").takeIf { it.isNotEmpty() }?.let { putExtra(Insert.NOTES, it) }
                val sites = ArrayList<ContentValues>()
                fun site(url: String) = sites.add(ContentValues().apply {
                    put(ContactsContract.Data.MIMETYPE, ContactsContract.CommonDataKinds.Website.CONTENT_ITEM_TYPE)
                    put(ContactsContract.CommonDataKinds.Website.URL, url)
                })
                s("w").takeIf { it.isNotEmpty() }?.let { site(it) }
                s("li").takeIf { it.isNotEmpty() }?.let { site("https://www.linkedin.com/in/" + it.substringAfterLast("/in/").trim('/', '@')) }
                s("ig").takeIf { it.isNotEmpty() }?.let { site("https://instagram.com/" + it.substringAfterLast("/").trim('@')) }
                if (sites.isNotEmpty()) putParcelableArrayListExtra(Insert.DATA, sites)
            }
            try { startActivity(intent) } catch (e: ActivityNotFoundException) { toast("No contacts app found") }
        }
    }
}
