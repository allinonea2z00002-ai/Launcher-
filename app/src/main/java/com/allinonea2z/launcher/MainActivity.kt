package com.allinonea2z.launcher

import android.app.Activity
import android.app.role.RoleManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.util.concurrent.Executors

class MainActivity : Activity() {

    lateinit var store: Store
    lateinit var wallpaper: WallpaperView
    lateinit var content: FrameLayout
    lateinit var overlay: FrameLayout
    var apps: List<AppEntry> = emptyList()
    var appsLoaded: Boolean = false
    private var loadingApps: Boolean = false
    private val appLoader = Executors.newSingleThreadExecutor()
    var jiggle: Boolean = false
    var torchOn: Boolean = false
    var welcomeDismissed: Boolean = false

    val clockViews = ArrayList<Pair<TextView, String>>()
    val batteryViews = ArrayList<TextView>()
    val handler = Handler(Looper.getMainLooper())

    private val tick = object : Runnable {
        override fun run() {
            updateClockViews()
            handler.postDelayed(this, 15000)
        }
    }

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_BATTERY_CHANGED, Intent.ACTION_TIME_TICK -> updateClockViews()
                Intent.ACTION_PACKAGE_ADDED, Intent.ACTION_PACKAGE_REMOVED,
                Intent.ACTION_PACKAGE_CHANGED -> {
                    clearIconCache()
                    loadAppsAsync(forceRender = overlay.childCount == 0)
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = Store(this)
        // Dark window from the very first frame: never a white flash.
        window.setBackgroundDrawable(ColorDrawable(0xFF0A0A2E.toInt()))
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility =
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION

        val root = FrameLayout(this)
        wallpaper = WallpaperView(this)
        root.addView(wallpaper, FrameLayout.LayoutParams(MATCH, MATCH))
        content = FrameLayout(this)
        root.addView(content, FrameLayout.LayoutParams(MATCH, MATCH))
        overlay = FrameLayout(this)
        root.addView(overlay, FrameLayout.LayoutParams(MATCH, MATCH))
        setContentView(root)

        // Wallpaper + status row + widgets immediately; apps fill in
        // from the background loader a moment later.
        renderHome()
        loadAppsAsync(forceRender = true)
        // Default setup first: welcome screen until this is the
        // phone's home launcher (skip always works, Back too).
        if (!isDefaultLauncher()) showWelcome()

        val filter = IntentFilter()
        filter.addAction(Intent.ACTION_BATTERY_CHANGED)
        filter.addAction(Intent.ACTION_TIME_TICK)
        registerReceiver(receiver, filter)
        val pkgFilter = IntentFilter()
        pkgFilter.addAction(Intent.ACTION_PACKAGE_ADDED)
        pkgFilter.addAction(Intent.ACTION_PACKAGE_REMOVED)
        pkgFilter.addAction(Intent.ACTION_PACKAGE_CHANGED)
        pkgFilter.addDataScheme("package")
        registerReceiver(receiver, pkgFilter)
        handler.post(tick)
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        appLoader.shutdownNow()
        try {
            unregisterReceiver(receiver)
        } catch (e: Exception) {
            // already unregistered
        }
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        applyStatusBar()
        if (appsLoaded) {
            // Keep the current screen; refresh the app list quietly.
            loadAppsAsync(forceRender = false)
            if (overlay.childCount == 0) renderHome() else updateClockViews()
        }
    }

    /** Load installed apps + pre-render squircle icons off the main thread. */
    fun loadAppsAsync(forceRender: Boolean) {
        if (loadingApps) return
        loadingApps = true
        val appCtx = applicationContext
        appLoader.execute {
            val loaded = try {
                loadApps(appCtx)
            } catch (e: Exception) {
                emptyList()
            }
            for (entry in loaded) {
                try {
                    squircleBitmap(entry)
                } catch (e: Exception) {
                    // icon will render lazily on the UI thread instead
                }
            }
            handler.post {
                loadingApps = false
                val firstLoad = !appsLoaded
                val changed = loaded.map { it.id } != apps.map { it.id }
                apps = loaded
                appsLoaded = true
                ensureDefaults()
                migrateBuild2()
                pruneLists()
                if (forceRender || firstLoad || changed) {
                    if (overlay.childCount == 0) renderHome()
                }
            }
        }
    }

    /**
     * System status bar stays visible by default (notification icons
     * matter). Only hidden if the user turns it on in সাজান; swipe-down
     * still reveals it transiently then.
     */
    fun applyStatusBar() {
        val hide = store.hideStatusBar
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val controller = window.insetsController
                if (controller != null) {
                    controller.systemBarsBehavior =
                        WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                    if (hide) {
                        controller.hide(WindowInsets.Type.statusBars())
                    } else {
                        controller.show(WindowInsets.Type.statusBars())
                    }
                }
            }
            @Suppress("DEPRECATION")
            var flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            if (hide && Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
                flags = flags or View.SYSTEM_UI_FLAG_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            }
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = flags
        } catch (e: Exception) {
            // Status bar simply stays as the phone shows it.
        }
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        jiggle = false
        closeOverlay()
        renderHome()
    }

    @Deprecated("Launcher back behaviour")
    override fun onBackPressed() {
        if (overlay.childCount > 0) {
            closeOverlay()
        } else if (jiggle) {
            jiggle = false
            renderHome()
        }
        // On home, Back does nothing — like a real launcher.
    }

    fun updateClockViews() {
        for ((view, kind) in clockViews) {
            view.text = when (kind) {
                "date" -> dateText()
                "datetime" -> dateText() + "  •  " + timeText()
                else -> timeText()
            }
        }
        for (view in batteryViews) view.text = batteryText(this)
    }

    fun visibleApps(): List<AppEntry> {
        val hidden = store.hidden.toSet()
        return apps.filter { it.id !in hidden }
    }

    fun appById(id: String): AppEntry? = apps.firstOrNull { it.id == id }

    fun favouriteEntries(): List<AppEntry> =
        store.favourites.mapNotNull { appById(it) }.filter { it.id !in store.hidden.toSet() }

    fun dockEntries(): List<AppEntry> =
        store.dock.mapNotNull { appById(it) }.filter { it.id !in store.hidden.toSet() }

    private fun pruneLists() {
        val ids = apps.map { it.id }.toSet()
        val fav = store.favourites.filter { it in ids }.toMutableList()
        if (fav.size != store.favourites.size) store.favourites = fav
        val dock = store.dock.filter { it in ids }.toMutableList()
        if (dock.size != store.dock.size) store.dock = dock
        val hidden = store.hidden.filter { it in ids }.toMutableList()
        if (hidden.size != store.hidden.size) store.hidden = hidden
    }

    private val popularKeys = listOf(
        "whatsapp", "youtube", "chrome", "browser", "camera", "gallery",
        "photos", "album", "settings", "vending", "bkash", "maps", "clock",
        "contacts", "messaging", "messages", "dialer", "facebook", "orca",
        "messenger", "telegram", "imo", "github", "documentsui", "files",
        "notes", "calendar", "calculator", "weather", "play", "gmail"
    )

    private fun popularPicks(limit: Int, exclude: Set<String>): ArrayList<String> {
        val picked = ArrayList<String>()
        for (key in popularKeys) {
            val match = apps.firstOrNull {
                it.pkg.lowercase().contains(key) && it.id !in picked && it.id !in exclude
            }
            if (match != null) picked.add(match.id)
            if (picked.size >= limit) break
        }
        if (picked.size < limit) {
            for (app in apps) {
                if (app.id !in picked && app.id !in exclude) picked.add(app.id)
                if (picked.size >= limit) break
            }
        }
        return picked
    }

    private fun ensureDefaults() {
        if (store.defaultsDone || apps.isEmpty()) return
        val picked = popularPicks(24, emptySet())
        store.favourites = picked
        val dockKeys = listOf("dialer", "messaging", "messages", "chrome", "browser", "camera")
        val dock = ArrayList<String>()
        for (key in dockKeys) {
            val match = apps.firstOrNull {
                it.pkg.lowercase().contains(key) && it.id !in dock
            }
            if (match != null) dock.add(match.id)
            if (dock.size >= 4) break
        }
        if (dock.size < 4) {
            for (id in picked) {
                if (id !in dock) dock.add(id)
                if (dock.size >= 4) break
            }
        }
        store.dock = dock
        store.defaultsDone = true
    }

    /**
     * Build 1 home showed only ~12 apps and looked half-empty. On the
     * first build-2 run, expand favourites to ~24 once. The flag means
     * apps the user later removes are never re-added.
     */
    private fun migrateBuild2() {
        if (store.build2Migrated || apps.isEmpty()) return
        if (store.favourites.size <= 12) {
            val hidden = store.hidden.toSet()
            val current = store.favourites.filter { appById(it) != null && it !in hidden }
            val extra = popularPicks(24 - current.size, current.toSet() + hidden)
            store.favourites = (current + extra).toMutableList()
        }
        store.build2Migrated = true
    }

    fun launch(entry: AppEntry) {
        try {
            val intent = Intent(Intent.ACTION_MAIN)
            intent.addCategory(Intent.CATEGORY_LAUNCHER)
            intent.component = ComponentName(entry.pkg, entry.cls)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
            startActivity(intent)
            store.bumpLaunch(entry.id)
            closeOverlay()
        } catch (e: Exception) {
            toastBn("“" + entry.label + "” খোলা গেল না")
        }
    }

    fun openIntent(intent: Intent, failMsg: String): Boolean {
        return try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
            true
        } catch (e: Exception) {
            toastBn(failMsg)
            false
        }
    }

    fun appInfo(entry: AppEntry) {
        openIntent(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + entry.pkg)),
            "অ্যাপের তথ্য খোলা গেল না"
        )
    }

    fun uninstall(entry: AppEntry) {
        openIntent(
            Intent(Intent.ACTION_DELETE, Uri.parse("package:" + entry.pkg)),
            "আনইনস্টল খোলা গেল না"
        )
    }

    fun isDefaultLauncher(): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val rm = getSystemService(RoleManager::class.java)
                if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME)) {
                    return rm.isRoleHeld(RoleManager.ROLE_HOME)
                }
            }
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val resolved = packageManager.resolveActivity(intent, 0)
            resolved?.activityInfo?.packageName == packageName
        } catch (e: Exception) {
            false
        }
    }

    /**
     * Default-launcher flow, front and centre. RoleManager first; if the
     * role is unavailable, declined or fails, fall back to the system
     * home/default-apps settings with a plain instruction.
     */
    fun requestDefaultLauncher() {
        closeOverlay()
        if (isDefaultLauncher()) {
            toastBn("এই অ্যাপটাই এখন ডিফল্ট লঞ্চার ✓")
            renderHome()
            return
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val rm = getSystemService(RoleManager::class.java)
                if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME)) {
                    toastBn("তালিকা থেকে Launcher বেছে নাও")
                    @Suppress("DEPRECATION")
                    startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_HOME), 42)
                    return
                }
            }
        } catch (e: Exception) {
            // fall through to settings below
        }
        openDefaultSettings()
    }

    private fun openDefaultSettings() {
        toastBn("তালিকা থেকে Launcher বেছে নাও")
        val home = Intent(Settings.ACTION_HOME_SETTINGS)
        try {
            startActivity(home)
            return
        } catch (e: Exception) {
            // try the broader default-apps screen next
        }
        try {
            startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
        } catch (e: Exception) {
            toastBn("সেটিংস থেকে ডিফল্ট লঞ্চার বেছে নাও: সেটিংস → অ্যাপ → ডিফল্ট অ্যাপ → হোম")
        }
    }

    @Deprecated("Role request result")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 42) {
            if (isDefaultLauncher()) {
                welcomeDismissed = true
                toastBn("হয়ে গেছে — এখন এটাই ফোনের হোম স্ক্রিন ✓")
            } else {
                // Declined in the system dialog: offer the settings route.
                openDefaultSettings()
            }
            renderHome()
        }
    }

    fun toggleTorch(): Boolean {
        return try {
            val cm = getSystemService(Context.CAMERA_SERVICE) as CameraManager
            var camId: String? = null
            for (id in cm.cameraIdList) {
                val chars = cm.getCameraCharacteristics(id)
                if (chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true) {
                    camId = id
                    break
                }
            }
            if (camId == null) {
                toastBn("এই ফোনে টর্চ পাওয়া গেল না")
                return torchOn
            }
            torchOn = !torchOn
            cm.setTorchMode(camId, torchOn)
            toastBn(if (torchOn) "টর্চ জ্বললো" else "টর্চ নিভলো")
            torchOn
        } catch (e: Exception) {
            torchOn = false
            toastBn("টর্চ চালু করা গেল না")
            false
        }
    }

    fun toastBn(msg: String) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    fun showOverlay(view: View) {
        applyStatusBar()
        overlay.removeAllViews()
        clockViews.removeAll { it.first.parent == null && overlay.childCount > 0 }
        overlay.addView(view, FrameLayout.LayoutParams(MATCH, MATCH))
        view.alpha = 0f
        view.animate().alpha(1f).setDuration(180).start()
    }

    fun closeOverlay() {
        overlay.removeAllViews()
        applyStatusBar()
    }

    fun undoHideBar(entry: AppEntry) {
        val bar = LinearLayout(this)
        bar.orientation = LinearLayout.HORIZONTAL
        bar.gravity = Gravity.CENTER_VERTICAL
        bar.background = rounded(0xEE1B2436.toInt(), 16f, this)
        bar.pad(this, 16, 10, 10, 10)
        val label = tv("“" + entry.label + "” লুকানো হলো", 14f, Color.WHITE)
        bar.addView(label, lpW(0, WRAP, 1f))
        val undo = tv("ফিরিয়ে আনো", 14f, 0xFF7CC4FF.toInt(), bold = true)
        undo.pad(this, 12, 6, 12, 6)
        undo.setOnClickListener {
            val hidden = store.hidden
            hidden.remove(entry.id)
            store.hidden = hidden
            overlay.removeView(bar)
            renderHome()
        }
        bar.addView(undo)
        val params = FrameLayout.LayoutParams(MATCH, WRAP)
        params.gravity = Gravity.BOTTOM
        params.setMargins(dp(16), 0, dp(16), dp(96))
        overlay.addView(bar, params)
        handler.postDelayed({ overlay.removeView(bar) }, 4500)
    }
}
