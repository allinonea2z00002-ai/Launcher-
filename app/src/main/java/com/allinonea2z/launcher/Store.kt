package com.allinonea2z.launcher

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.os.BatteryManager
import java.util.concurrent.ConcurrentHashMap
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

const val BUILD_ID = 3

data class AppEntry(
    val pkg: String,
    val cls: String,
    val label: String,
    val category: Int,
    val icon: Drawable
) {
    val id: String get() = "$pkg/$cls"
}

class Store(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("launcher", Context.MODE_PRIVATE)

    init {
        // Build 3: one premium design. Drop the old theme choice and
        // show the system status bar again unless the user hides it.
        if (!prefs.getBoolean("build3Migrated", false)) {
            prefs.edit()
                .remove("theme")
                .putBoolean("hideStatusBar", false)
                .putBoolean("build3Migrated", true)
                .apply()
        }
    }

    var wallpaper: Int
        get() = prefs.getInt("wallpaper", 0)
        set(v) = prefs.edit().putInt("wallpaper", v).apply()

    var iconSize: Int
        get() = prefs.getInt("iconSize", 58)
        set(v) = prefs.edit().putInt("iconSize", v).apply()

    var columns: Int
        get() = prefs.getInt("columns", 4)
        set(v) = prefs.edit().putInt("columns", v).apply()

    var showLabels: Boolean
        get() = prefs.getBoolean("showLabels", true)
        set(v) = prefs.edit().putBoolean("showLabels", v).apply()

    var defaultsDone: Boolean
        get() = prefs.getBoolean("defaultsDone", false)
        set(v) = prefs.edit().putBoolean("defaultsDone", v).apply()

    var hideStatusBar: Boolean
        get() = prefs.getBoolean("hideStatusBar", false)
        set(v) = prefs.edit().putBoolean("hideStatusBar", v).apply()

    var build2Migrated: Boolean
        get() = prefs.getBoolean("build2Migrated", false)
        set(v) = prefs.edit().putBoolean("build2Migrated", v).apply()

    private fun loadList(key: String): MutableList<String> {
        val raw = prefs.getString(key, "") ?: ""
        if (raw.isEmpty()) return mutableListOf()
        return raw.split("\n").filter { it.isNotEmpty() }.toMutableList()
    }

    private fun saveList(key: String, list: List<String>) {
        prefs.edit().putString(key, list.joinToString("\n")).apply()
    }

    var favourites: MutableList<String>
        get() = loadList("favourites")
        set(v) = saveList("favourites", v)

    var dock: MutableList<String>
        get() = loadList("dock")
        set(v) = saveList("dock", v)

    var hidden: MutableList<String>
        get() = loadList("hidden")
        set(v) = saveList("hidden", v)

    fun launchCount(id: String): Int = prefs.getInt("count_$id", 0)

    fun bumpLaunch(id: String) {
        prefs.edit().putInt("count_$id", launchCount(id) + 1).apply()
    }
}

fun loadApps(ctx: Context): List<AppEntry> {
    val pm = ctx.packageManager
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val resolved = try {
        pm.queryIntentActivities(intent, 0)
    } catch (e: Exception) {
        emptyList()
    }
    val seen = HashSet<String>()
    val out = ArrayList<AppEntry>()
    for (ri in resolved) {
        val ai = ri.activityInfo ?: continue
        if (ai.packageName == ctx.packageName) continue
        val id = ai.packageName + "/" + ai.name
        if (!seen.add(id)) continue
        val label = try {
            ri.loadLabel(pm).toString()
        } catch (e: Exception) {
            ai.packageName
        }
        val icon = try {
            ri.loadIcon(pm)
        } catch (e: Exception) {
            pm.defaultActivityIcon
        }
        val cat = try {
            ai.applicationInfo.category
        } catch (e: Exception) {
            ApplicationInfo.CATEGORY_UNDEFINED
        }
        out.add(AppEntry(ai.packageName, ai.name, label, cat, icon))
    }
    out.sortBy { it.label.lowercase(Locale.ROOT) }
    return out
}

fun categoryName(cat: Int): String = when (cat) {
    ApplicationInfo.CATEGORY_GAME -> "গেম"
    ApplicationInfo.CATEGORY_AUDIO -> "গান ও অডিও"
    ApplicationInfo.CATEGORY_VIDEO -> "ভিডিও"
    ApplicationInfo.CATEGORY_IMAGE -> "ছবি"
    ApplicationInfo.CATEGORY_SOCIAL -> "সামাজিক"
    ApplicationInfo.CATEGORY_NEWS -> "খবর"
    ApplicationInfo.CATEGORY_MAPS -> "মানচিত্র"
    ApplicationInfo.CATEGORY_PRODUCTIVITY -> "কাজের"
    ApplicationInfo.CATEGORY_ACCESSIBILITY -> "সহায়ক"
    else -> "অন্যান্য"
}

fun bnDigits(s: String): String {
    val bn = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')
    val sb = StringBuilder()
    for (c in s) sb.append(if (c in '0'..'9') bn[c - '0'] else c)
    return sb.toString()
}

private fun fmt(pattern: String): String =
    bnDigits(SimpleDateFormat(pattern, Locale("bn", "BD")).format(Date()))

fun timeText(): String = fmt("h:mm")
fun dateText(): String = fmt("EEEE, d MMMM")
fun weekdayText(): String = fmt("EEEE")
fun dayNumberText(): String = fmt("d")
fun monthText(): String = fmt("MMMM yyyy")

fun batteryPercent(ctx: Context): Int {
    return try {
        val bm = ctx.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val v = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        if (v in 0..100) v else -1
    } catch (e: Exception) {
        -1
    }
}

fun batteryText(ctx: Context): String {
    val v = batteryPercent(ctx)
    return if (v >= 0) "ব্যাটারি " + bnDigits(v.toString()) + "%" else "ব্যাটারি —"
}

/* ---- Squircle icon bitmaps, cached so home re-entry is instant ---- */

private val iconCache = ConcurrentHashMap<String, Bitmap>()

fun squircleBitmap(entry: AppEntry): Bitmap {
    iconCache[entry.id]?.let { return it }
    val size = 192
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val radius = size * 0.235f
    val path = Path()
    path.addRoundRect(RectF(0f, 0f, size.toFloat(), size.toFloat()), radius, radius, Path.Direction.CW)
    canvas.clipPath(path)
    val icon = entry.icon
    val oldBounds = icon.bounds
    try {
        icon.setBounds(0, 0, size, size)
        icon.draw(canvas)
    } catch (e: Exception) {
        // leave transparent; label still shows
    } finally {
        icon.bounds = oldBounds
    }
    iconCache[entry.id] = bmp
    return bmp
}

fun clearIconCache() {
    iconCache.clear()
}

