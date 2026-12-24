package com.allinonea2z.launcher

import android.app.Activity
import android.app.role.RoleManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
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
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    lateinit var store: Store
    lateinit var wallpaper: WallpaperView
    lateinit var content: FrameLayout
    lateinit var overlay: FrameLayout
    var apps: List<AppEntry> = emptyList()
    var jiggle: Boolean = false
    var torchOn: Boolean = false
    var islandExpanded: Boolean = false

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
                    apps = loadApps(this@MainActivity)
                    pruneLists()
                    if (overlay.childCount == 0) renderHome()
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        store = Store(this)
        apps = loadApps(this)
        ensureDefaults()
        pruneLists()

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

        renderHome()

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
        try {
            unregisterReceiver(receiver)
        } catch (e: Exception) {
            // already unregistered
        }
        super.onDestroy()
    }

    override fun onResume() {
        super.onResume()
        apps = loadApps(this)
        pruneLists()
        if (overlay.childCount == 0) renderHome() else updateClockViews()
    }

    override fun onNewIntent(intent: Intent?) {
        super.onNewIntent(intent)
        jiggle = false
        islandExpanded = false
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
                "island" -> if (islandExpanded) timeText() + "  •  " + batteryText(this) else ""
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

    private fun ensureDefaults() {
        if (store.defaultsDone) return
        val wanted = listOf(
            "dialer", "contacts", "whatsapp", "youtube", "chrome", "browser",
            "camera", "gallery", "photos", "messaging", "messages", "settings",
            "vending", "bkash", "maps", "clock", "calendar", "documentsui",
            "files", "notes", "telegram", "facebook", "imo"
        )
        val picked = ArrayList<String>()
        for (key in wanted) {
            val match = apps.firstOrNull {
                it.pkg.lowercase().contains(key) && it.id !in picked
            }
            if (match != null) picked.add(match.id)
            if (picked.size >= 16) break
        }
        if (picked.size < 8) {
            for (app in apps) {
                if (app.id !in picked) picked.add(app.id)
                if (picked.size >= 12) break
            }
        }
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

    fun openIntent(intent: Intent, failMsg: String) {
        try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
        } catch (e: Exception) {
            toastBn(failMsg)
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

    fun requestDefaultLauncher() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val rm = getSystemService(RoleManager::class.java)
                if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME) &&
                    !rm.isRoleHeld(RoleManager.ROLE_HOME)
                ) {
                    @Suppress("DEPRECATION")
                    startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_HOME), 42)
                    return
                }
            }
            openIntent(Intent(Settings.ACTION_HOME_SETTINGS), "হোম সেটিংস খোলা গেল না")
        } catch (e: Exception) {
            openIntent(Intent(Settings.ACTION_HOME_SETTINGS), "হোম সেটিংস খোলা গেল না")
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
        overlay.removeAllViews()
        clockViews.removeAll { it.first.parent == null && overlay.childCount > 0 }
        overlay.addView(view, FrameLayout.LayoutParams(MATCH, MATCH))
        view.alpha = 0f
        view.animate().alpha(1f).setDuration(180).start()
    }

    fun closeOverlay() {
        overlay.removeAllViews()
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
