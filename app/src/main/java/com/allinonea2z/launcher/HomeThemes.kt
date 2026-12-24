package com.allinonea2z.launcher

import android.graphics.Color
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.animation.Animation
import android.view.animation.RotateAnimation
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/*
 * Build 3: ONE premium launcher design. The four build 1/2 themes and the
 * ১–৪ switcher are removed completely; quality over quantity.
 * Default-launcher setup is front and centre: a welcome screen on launch
 * while not default, plus a home banner until it is set.
 */

fun MainActivity.renderHome() {
    clockViews.clear()
    batteryViews.clear()
    wallpaper.variant = store.wallpaper
    wallpaper.invalidate()
    applyStatusBar()
    content.removeAllViews()
    content.addView(buildPremium(), FrameLayout.LayoutParams(MATCH, MATCH))
    updateClockViews()
}

fun MainActivity.clockView(sizeSp: Float, color: Int, kind: String = "time", bold: Boolean = true): TextView {
    val t = tv("", sizeSp, color, bold = bold)
    clockViews.add(Pair(t, kind))
    return t
}

fun MainActivity.batteryView(sizeSp: Float, color: Int): TextView {
    val t = tv("", sizeSp, color)
    batteryViews.add(t)
    return t
}

private fun MainActivity.swipeGestures(view: View, onUp: () -> Unit, onDown: () -> Unit) {
    var startY = 0f
    view.setOnTouchListener { _, event ->
        when (event.action) {
            MotionEvent.ACTION_DOWN -> startY = event.y
            MotionEvent.ACTION_UP -> {
                val dy = event.y - startY
                if (dy < -dp(70)) onUp() else if (dy > dp(70)) onDown()
            }
        }
        false
    }
}

fun MainActivity.appIconView(
    entry: AppEntry,
    labelColor: Int = Color.WHITE,
    sizeDp: Int = store.iconSize,
    showLabel: Boolean = store.showLabels
): View {
    val frame = FrameLayout(this)
    val col = vbox()
    col.gravity = Gravity.CENTER_HORIZONTAL
    col.pad(this, 2, 4, 2, 4)
    val icon = ImageView(this)
    icon.setImageBitmap(squircleBitmap(entry))
    icon.scaleType = ImageView.ScaleType.FIT_CENTER
    col.addView(icon, lp(dp(sizeDp), dp(sizeDp)))
    if (showLabel) {
        val label = tv(entry.label, 11.5f, labelColor, gravity = Gravity.CENTER)
        label.maxLines = 1
        label.ellipsize = android.text.TextUtils.TruncateAt.END
        label.setShadowLayer(3f, 0f, 1f, alphaColor(Color.BLACK, 110))
        val lpLabel = lp(MATCH, WRAP)
        lpLabel.topMargin = dp(3)
        col.addView(label, lpLabel)
    }
    frame.addView(col, FrameLayout.LayoutParams(MATCH, WRAP))

    if (jiggle) {
        val minus = tv("−", 16f, Color.WHITE, bold = true, gravity = Gravity.CENTER)
        minus.background = circle(0xFF8E8E93.toInt())
        val mp = FrameLayout.LayoutParams(dp(22), dp(22))
        mp.gravity = Gravity.TOP or Gravity.START
        mp.setMargins(dp(6), dp(2), 0, 0)
        frame.addView(minus, mp)
        minus.setOnClickListener { hideApp(entry) }
        val anim = RotateAnimation(
            -1.6f, 1.6f, Animation.RELATIVE_TO_SELF, 0.5f,
            Animation.RELATIVE_TO_SELF, 0.5f
        )
        anim.duration = 130
        anim.repeatCount = Animation.INFINITE
        anim.repeatMode = Animation.REVERSE
        frame.startAnimation(anim)
    }

    frame.setOnClickListener {
        if (!jiggle) launch(entry)
    }
    frame.setOnLongClickListener {
        if (!jiggle) showAppMenu(entry)
        true
    }
    return frame
}

fun MainActivity.hideApp(entry: AppEntry) {
    val hidden = store.hidden
    if (entry.id !in hidden) hidden.add(entry.id)
    store.hidden = hidden
    jiggle = false
    renderHome()
    undoHideBar(entry)
}

fun MainActivity.iconGrid(entries: List<AppEntry>, cols: Int): View {
    val box = vbox()
    for (row in entries.chunked(cols)) {
        val rowView = hbox()
        rowView.gravity = Gravity.TOP
        for (entry in row) {
            rowView.addView(appIconView(entry), lpW(0, WRAP, 1f))
        }
        repeat(cols - row.size) {
            rowView.addView(View(this), lpW(0, dp(10), 1f))
        }
        box.addView(rowView, lp(MATCH, WRAP))
    }
    return box
}

fun MainActivity.dockView(): View {
    val dock = hbox()
    dock.background = rounded(
        alphaColor(Color.WHITE, 52), 30f, this,
        strokeColor = alphaColor(Color.WHITE, 70), strokeDp = 1
    )
    dock.pad(this, 8, 8, 8, 8)
    val entries = dockEntries().take(4)
    for (entry in entries) {
        dock.addView(
            appIconView(entry, showLabel = false),
            lpW(0, WRAP, 1f)
        )
    }
    if (entries.isEmpty()) {
        val empty = tv(
            if (appsLoaded) "ডক খালি — অ্যাপে লং-প্রেস করে ডকে রাখো" else " ",
            13f, Color.WHITE, gravity = Gravity.CENTER
        )
        empty.pad(this, 8, 14, 8, 14)
        dock.addView(empty, lpW(0, WRAP, 1f))
    }
    return dock
}

private fun MainActivity.spacer(h: Int): View {
    val v = View(this)
    v.layoutParams = lp(MATCH, dp(h))
    return v
}

private fun MainActivity.flexSpacer(): View {
    val v = View(this)
    v.layoutParams = lpW(MATCH, 0, 1f)
    return v
}

fun MainActivity.glassCard(): LinearLayout {
    val card = vbox()
    card.background = rounded(
        alphaColor(Color.WHITE, 40), 24f, this,
        strokeColor = alphaColor(Color.WHITE, 84), strokeDp = 1
    )
    card.pad(this, 16, 13, 16, 13)
    return card
}

/** Slim banner on home while this is not the phone's default launcher. */
private fun MainActivity.defaultBanner(): View {
    val banner = hbox()
    banner.background = rounded(
        alphaColor(0xFF2E7CF6.toInt(), 205), 20f, this,
        strokeColor = alphaColor(Color.WHITE, 90), strokeDp = 1
    )
    banner.pad(this, 16, 11, 16, 11)
    val text = tv(
        "ফোনের হোমে এখনো বসেনি — চাপ দিয়ে ডিফল্ট করো",
        13.5f, Color.WHITE, bold = true
    )
    banner.addView(text, lpW(0, WRAP, 1f))
    banner.addView(tv("›", 20f, Color.WHITE, bold = true))
    banner.setOnClickListener { requestDefaultLauncher() }
    return banner
}

/**
 * Welcome screen shown on launch while not the default launcher.
 * Never traps the user: "আগে দেখি" skips, Back also goes to home preview.
 */
fun MainActivity.showWelcome() {
    val root = FrameLayout(this)
    root.setBackgroundColor(alphaColor(0xFF05051A.toInt(), 120))

    val card = vbox()
    card.gravity = Gravity.CENTER_HORIZONTAL
    card.background = rounded(
        alphaColor(0xFF141832.toInt(), 238), 30f, this,
        strokeColor = alphaColor(Color.WHITE, 84), strokeDp = 1
    )
    card.pad(this, 26, 30, 26, 26)

    // Small 2x2 squircle logo mark, drawn with views.
    val logo = vbox()
    logo.gravity = Gravity.CENTER_HORIZONTAL
    val logoColors = intArrayOf(
        0xFF2E7CF6.toInt(), 0xFFB45CFF.toInt(),
        0xFFFF5A8A.toInt(), 0xFF3ECF8E.toInt()
    )
    for (r in 0..1) {
        val row = hbox()
        row.gravity = Gravity.CENTER
        for (c in 0..1) {
            val tile = View(this)
            tile.background = rounded(logoColors[r * 2 + c], 9f, this)
            val tileLp = lp(dp(30), dp(30))
            tileLp.setMargins(dp(3), dp(3), dp(3), dp(3))
            row.addView(tile, tileLp)
        }
        logo.addView(row)
    }
    card.addView(logo)
    val title = tv("Launcher", 30f, Color.WHITE, bold = true, gravity = Gravity.CENTER)
    val titleLp = lp(MATCH, WRAP)
    titleLp.topMargin = dp(16)
    card.addView(title, titleLp)
    card.addView(
        tv("প্রিমিয়াম লঞ্চার • বিল্ড ৩", 13f, PREMIUM_SUB, gravity = Gravity.CENTER),
        lp(MATCH, WRAP)
    )
    val line = tv(
        "এই ডিজাইনটা ফোনের হোম স্ক্রিনে লাগাতে\nডিফল্ট লঞ্চার করো",
        16f, Color.WHITE, gravity = Gravity.CENTER
    )
    val lineLp = lp(MATCH, WRAP)
    lineLp.topMargin = dp(18)
    card.addView(line, lineLp)

    val primary = tv("ডিফল্ট লঞ্চার করো", 17f, Color.WHITE, bold = true, gravity = Gravity.CENTER)
    primary.background = rounded(0xFF2E7CF6.toInt(), 20f, this)
    primary.pad(this, 16, 15, 16, 15)
    val primaryLp = lp(MATCH, WRAP)
    primaryLp.topMargin = dp(24)
    primary.setOnClickListener { requestDefaultLauncher() }
    card.addView(primary, primaryLp)

    val secondary = tv("আগে দেখি", 15f, PREMIUM_SUB, bold = true, gravity = Gravity.CENTER)
    secondary.pad(this, 16, 13, 16, 4)
    secondary.setOnClickListener {
        welcomeDismissed = true
        closeOverlay()
        renderHome()
    }
    card.addView(secondary, lp(MATCH, WRAP))

    val cardParams = FrameLayout.LayoutParams(MATCH, WRAP)
    cardParams.gravity = Gravity.CENTER
    cardParams.setMargins(dp(22), dp(22), dp(22), dp(22))
    root.addView(card, cardParams)
    showOverlay(root)
}

/* ---------------- The one premium home ---------------- */

fun MainActivity.buildPremium(): View {
    val root = vbox()
    val topPad = if (store.hideStatusBar) 14 else 46
    root.pad(this, 16, topPad, 16, 12)
    root.setOnLongClickListener {
        if (!jiggle) openCustomise()
        true
    }
    swipeGestures(root, onUp = { openDrawer() }, onDown = { openControlCentre() })

    // Brand row + discoverable সাজান button.
    val brandRow = hbox()
    brandRow.addView(
        tv("প্রিমিয়াম লঞ্চার", 13f, PREMIUM_SUB, bold = true),
        lpW(0, WRAP, 1f)
    )
    val customiseBtn = tv("⚙ সাজান", 13f, Color.WHITE, bold = true)
    customiseBtn.background = rounded(alphaColor(Color.WHITE, 46), 16f, this)
    customiseBtn.pad(this, 13, 7, 13, 7)
    customiseBtn.setOnClickListener { openCustomise() }
    brandRow.addView(customiseBtn)
    root.addView(brandRow, lp(MATCH, WRAP))
    root.addView(spacer(12))

    if (jiggle) {
        val editRow = hbox()
        val done = tv("সম্পন্ন", 15f, Color.WHITE, bold = true)
        done.background = rounded(0xFF2E7CF6.toInt(), 18f, this)
        done.pad(this, 16, 8, 16, 8)
        done.setOnClickListener {
            jiggle = false
            renderHome()
        }
        editRow.addView(done)
        editRow.addView(View(this), lpW(0, dp(1), 1f))
        val hint = tv("− চাপলে অ্যাপ লুকাবে", 12.5f, PREMIUM_SUB)
        editRow.addView(hint)
        root.addView(editRow, lp(MATCH, WRAP))
        root.addView(spacer(10))
    }

    // Premium glass widgets: clock/date + calendar/battery. Real data only.
    val widgetRow = hbox()
    val clockCard = glassCard()
    clockCard.addView(clockView(36f, Color.WHITE))
    clockCard.addView(clockView(13f, PREMIUM_SUB, kind = "date", bold = false))
    widgetRow.addView(clockCard, lpW(0, WRAP, 1f))
    widgetRow.addView(View(this), lp(dp(12), dp(1)))
    val calCard = glassCard()
    calCard.addView(tv(weekdayText(), 12.5f, 0xFFFF8A9A.toInt(), bold = true))
    val dayRow = hbox()
    dayRow.addView(tv(dayNumberText(), 30f, Color.WHITE, bold = true))
    val batt = batteryView(13f, 0xFF7CE8A8.toInt())
    val battLp = lpW(0, WRAP, 1f)
    battLp.leftMargin = dp(10)
    batt.gravity = Gravity.END
    dayRow.addView(batt, battLp)
    calCard.addView(dayRow, lp(MATCH, WRAP))
    val pct = batteryPercent(this)
    val barBg = FrameLayout(this)
    barBg.background = rounded(alphaColor(Color.WHITE, 52), 5f, this)
    val fill = View(this)
    fill.background = rounded(0xFF3ECF8E.toInt(), 5f, this)
    val fillWidth = if (pct >= 0) (pct * 1.1f).toInt().coerceIn(4, 110) else 4
    barBg.addView(fill, FrameLayout.LayoutParams(dp(fillWidth), dp(7)))
    val barLp = lp(MATCH, dp(7))
    barLp.topMargin = dp(7)
    calCard.addView(barBg, barLp)
    widgetRow.addView(calCard, lpW(0, WRAP, 1f))
    root.addView(widgetRow, lp(MATCH, WRAP))
    root.addView(spacer(12))

    // Default banner reserves its own space; grid rows adapt below so
    // nothing clips when the banner is present.
    val showBanner = !jiggle && !isDefaultLauncher()
    if (showBanner) {
        root.addView(defaultBanner(), lp(MATCH, WRAP))
        root.addView(spacer(12))
    }

    // Filled grid: as many rows as the screen honestly fits (4–5).
    val heightDp = resources.displayMetrics.heightPixels / resources.displayMetrics.density
    val reserved = topPad + 30 + 12 + 92 + 12 +
        (if (showBanner) 62 else 0) + (if (jiggle) 48 else 0) +
        38 + 10 + 76 + 12
    val rowHeight = store.iconSize + if (store.showLabels) 24 else 10
    val rows = ((heightDp - reserved) / rowHeight).toInt().coerceIn(4, 5)
    val favs = favouriteEntries().take(store.columns * rows)
    if (favs.isEmpty() && appsLoaded) {
        val empty = tv(
            "হোম খালি — সব অ্যাপ থেকে লং-প্রেস করে হোমে যোগ করো",
            14f, PREMIUM_SUB, gravity = Gravity.CENTER
        )
        empty.pad(this, 10, 26, 10, 26)
        root.addView(empty, lp(MATCH, WRAP))
    } else {
        root.addView(iconGrid(favs, store.columns), lp(MATCH, WRAP))
    }
    root.addView(flexSpacer())

    // Dots (App Library) + খুঁজুন (Spotlight) + সব অ্যাপ (drawer).
    val navRow = hbox()
    navRow.gravity = Gravity.CENTER
    val dots = tv("● ○", 11f, Color.WHITE, gravity = Gravity.CENTER)
    dots.pad(this, 8, 8, 8, 8)
    dots.setOnClickListener { openAppLibrary() }
    navRow.addView(dots)
    val search = tv("⌕ খুঁজুন", 13f, Color.WHITE, bold = true)
    search.background = rounded(alphaColor(Color.WHITE, 52), 16f, this)
    search.pad(this, 14, 7, 14, 7)
    val searchLp = lp(WRAP, WRAP)
    searchLp.leftMargin = dp(10)
    search.setOnClickListener { openSpotlight() }
    navRow.addView(search, searchLp)
    val allApps = tv("︿ সব অ্যাপ", 13f, Color.WHITE, bold = true)
    allApps.background = rounded(alphaColor(Color.WHITE, 52), 16f, this)
    allApps.pad(this, 14, 7, 14, 7)
    val allLp = lp(WRAP, WRAP)
    allLp.leftMargin = dp(10)
    allApps.setOnClickListener { openDrawer() }
    navRow.addView(allApps, allLp)
    root.addView(navRow, lp(MATCH, WRAP))
    root.addView(spacer(10))
    root.addView(dockView(), lp(MATCH, WRAP))
    return root
}
