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
import android.widget.ScrollView
import android.widget.TextView

fun MainActivity.renderHome() {
    clockViews.clear()
    batteryViews.clear()
    wallpaper.theme = store.theme
    wallpaper.variant = store.wallpaper
    wallpaper.invalidate()
    var flags = android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
        android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
        android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
    if (store.theme == 1) {
        flags = flags or android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or
            android.view.View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
    }
    @Suppress("DEPRECATION")
    window.decorView.systemUiVisibility = flags
    content.removeAllViews()
    val home = when (store.theme) {
        1 -> buildMinimal()
        2 -> buildGlass()
        4 -> buildColourful()
        else -> buildIPhone()
    }
    content.addView(home, FrameLayout.LayoutParams(MATCH, MATCH))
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

fun MainActivity.appIconView(entry: AppEntry, labelColor: Int, sizeDp: Int = store.iconSize, forceMenu: Boolean = false): View {
    val frame = FrameLayout(this)
    val col = vbox()
    col.gravity = Gravity.CENTER_HORIZONTAL
    col.pad(this, 2, 6, 2, 6)
    val icon = ImageView(this)
    icon.setImageDrawable(entry.icon)
    icon.scaleType = ImageView.ScaleType.FIT_CENTER
    col.addView(icon, lp(dp(sizeDp), dp(sizeDp)))
    if (store.showLabels) {
        val label = tv(entry.label, 11.5f, labelColor, gravity = Gravity.CENTER)
        label.maxLines = 1
        label.ellipsize = android.text.TextUtils.TruncateAt.END
        label.setShadowLayer(3f, 0f, 1f, alphaColor(Color.BLACK, 90))
        val lpLabel = lp(MATCH, WRAP)
        lpLabel.topMargin = dp(3)
        col.addView(label, lpLabel)
    }
    frame.addView(col, FrameLayout.LayoutParams(MATCH, WRAP))

    if (jiggle && store.theme == 3) {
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
        if (forceMenu) {
            showAppMenu(entry)
        } else if (store.theme == 3 && !jiggle) {
            jiggle = true
            renderHome()
        } else if (!jiggle) {
            showAppMenu(entry)
        }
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

fun MainActivity.iconGrid(entries: List<AppEntry>, cols: Int, labelColor: Int, forceMenu: Boolean = false): View {
    val box = vbox()
    val rows = entries.chunked(cols)
    for (row in rows) {
        val rowView = hbox()
        rowView.gravity = Gravity.TOP
        for (entry in row) {
            rowView.addView(appIconView(entry, labelColor, forceMenu = forceMenu), lpW(0, WRAP, 1f))
        }
        repeat(cols - row.size) {
            rowView.addView(View(this), lpW(0, dp(10), 1f))
        }
        box.addView(rowView, lp(MATCH, WRAP))
    }
    return box
}

fun MainActivity.dockView(bgColor: Int, labelColor: Int, radius: Float = 26f): View {
    val dock = hbox()
    dock.background = rounded(bgColor, radius, this)
    dock.pad(this, 8, 6, 8, 6)
    val entries = dockEntries().take(4)
    for (entry in entries) {
        dock.addView(appIconView(entry, labelColor, store.iconSize), lpW(0, WRAP, 1f))
    }
    if (entries.isEmpty()) {
        val empty = tv("ডক খালি — অ্যাপে লং-প্রেস করে ডকে রাখো", 13f, labelColor, gravity = Gravity.CENTER)
        empty.pad(this, 8, 14, 8, 14)
        dock.addView(empty, lpW(0, WRAP, 1f))
    }
    return dock
}

fun MainActivity.searchPill(text: String, dark: Boolean, onClick: () -> Unit): View {
    val pill = hbox()
    pill.background = rounded(
        if (dark) alphaColor(Color.WHITE, 42) else alphaColor(Color.WHITE, 190),
        24f, this
    )
    pill.pad(this, 18, 11, 18, 11)
    val label = tv("⌕  $text", 14f, if (dark) Color.WHITE else 0xFF33506E.toInt())
    pill.addView(label, lpW(0, WRAP, 1f))
    pill.setOnClickListener { onClick() }
    return pill
}

fun MainActivity.drawerButton(labelColor: Int): View {
    val btn = tv("︿  সব অ্যাপ", 13f, labelColor, bold = true, gravity = Gravity.CENTER)
    btn.pad(this, 14, 8, 14, 8)
    btn.setOnClickListener { openDrawer() }
    return btn
}

private fun MainActivity.homeShell(): LinearLayout {
    val root = vbox()
    root.pad(this, 18, 44, 18, 14)
    root.setOnLongClickListener {
        if (!jiggle) openCustomise()
        true
    }
    return root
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

/* ---------------- ১ পরিষ্কার মিনিমাল ---------------- */

fun MainActivity.buildMinimal(): View {
    val ink = themeTextColor(1)
    val sub = themeSubColor(1)
    val root = homeShell()
    swipeGestures(root, onUp = { openDrawer() }, onDown = { openControlCentre() })

    root.addView(tv("Launcher • লঞ্চার", 13f, sub, bold = true))
    root.addView(spacer(26))
    root.addView(clockView(76f, ink))
    root.addView(clockView(16f, sub, kind = "date", bold = false))
    root.addView(spacer(6))
    root.addView(batteryView(14f, sub))
    root.addView(spacer(24))
    root.addView(searchPill("অ্যাপ খুঁজুন", dark = false) { openDrawer() }, lp(MATCH, WRAP))
    root.addView(spacer(18))
    val favs = favouriteEntries().take(store.columns * 2)
    root.addView(iconGrid(favs, store.columns, ink), lp(MATCH, WRAP))
    root.addView(flexSpacer())
    val btnRow = hbox()
    btnRow.gravity = Gravity.CENTER
    btnRow.addView(drawerButton(ink))
    root.addView(btnRow, lp(MATCH, WRAP))
    root.addView(spacer(8))
    root.addView(
        dockView(alphaColor(Color.WHITE, 170), ink),
        lp(MATCH, WRAP)
    )
    return root
}

/* ---------------- ২ গ্লাস প্রিমিয়াম ---------------- */

fun MainActivity.glassCard(): LinearLayout {
    val card = vbox()
    card.background = rounded(
        alphaColor(Color.WHITE, 36), 24f, this,
        strokeColor = alphaColor(Color.WHITE, 70), strokeDp = 1
    )
    card.pad(this, 18, 14, 18, 14)
    return card
}

fun MainActivity.buildGlass(): View {
    val root = homeShell()
    swipeGestures(root, onUp = { openDrawer() }, onDown = { openControlCentre() })

    val top = glassCard()
    val topRow = hbox()
    val left = vbox()
    left.addView(clockView(44f, Color.WHITE))
    left.addView(clockView(14f, themeSubColor(2), kind = "date", bold = false))
    topRow.addView(left, lpW(0, WRAP, 1f))
    val right = vbox()
    right.gravity = Gravity.END
    val day = tv(dayNumberText(), 34f, Color.WHITE, bold = true, gravity = Gravity.END)
    right.addView(day)
    right.addView(tv(monthText(), 12f, themeSubColor(2), gravity = Gravity.END))
    topRow.addView(right)
    top.addView(topRow)
    root.addView(top, lp(MATCH, WRAP))
    root.addView(spacer(12))

    val midRow = hbox()
    val battCard = glassCard()
    battCard.addView(tv("ব্যাটারি", 12f, themeSubColor(2)))
    val pct = batteryPercent(this)
    battCard.addView(
        tv(if (pct >= 0) bnDigits(pct.toString()) + "%" else "—", 30f, Color.WHITE, bold = true)
    )
    val barBg = FrameLayout(this)
    barBg.background = rounded(alphaColor(Color.WHITE, 45), 6f, this)
    val fill = View(this)
    fill.background = rounded(0xFF3ECF8E.toInt(), 6f, this)
    val fillWidth = if (pct >= 0) (pct * 1.2f).toInt().coerceIn(4, 120) else 4
    barBg.addView(fill, FrameLayout.LayoutParams(dp(fillWidth), dp(8)))
    val barLp = lp(MATCH, dp(8))
    barLp.topMargin = dp(8)
    battCard.addView(barBg, barLp)
    midRow.addView(battCard, lpW(0, WRAP, 1f))
    midRow.addView(spacer(12).apply { layoutParams = lp(dp(12), dp(1)) })
    val calCard = glassCard()
    calCard.addView(tv(weekdayText(), 13f, 0xFFFF8A9A.toInt(), bold = true))
    calCard.addView(tv(dayNumberText() + " " + monthText(), 19f, Color.WHITE, bold = true))
    calCard.addView(batteryView(12f, themeSubColor(2)))
    midRow.addView(calCard, lpW(0, WRAP, 1f))
    root.addView(midRow, lp(MATCH, WRAP))
    root.addView(spacer(14))
    root.addView(searchPill("অ্যাপ খুঁজুন", dark = true) { openDrawer() }, lp(MATCH, WRAP))
    root.addView(spacer(10))
    val favs = favouriteEntries().take(store.columns * 3)
    root.addView(iconGrid(favs, store.columns, Color.WHITE), lp(MATCH, WRAP))
    root.addView(flexSpacer())
    val btnRow = hbox()
    btnRow.gravity = Gravity.CENTER
    btnRow.addView(drawerButton(Color.WHITE))
    root.addView(btnRow, lp(MATCH, WRAP))
    root.addView(spacer(6))
    root.addView(dockView(alphaColor(Color.WHITE, 42), Color.WHITE), lp(MATCH, WRAP))
    return root
}

/* ---------------- ৩ আইফোন ---------------- */

fun MainActivity.buildIPhone(): View {
    val root = vbox()
    root.pad(this, 16, 40, 16, 8)
    swipeGestures(root, onUp = { openAppLibrary() }, onDown = { openControlCentre() })

    // Dynamic Island
    val islandRow = hbox()
    islandRow.gravity = Gravity.CENTER
    val island = hbox()
    island.gravity = Gravity.CENTER
    island.background = rounded(Color.BLACK, 24f, this)
    island.pad(this, 18, 7, 18, 7)
    val islandText = clockView(12.5f, Color.WHITE, kind = "island")
    island.addView(islandText)
    val dot = View(this)
    dot.background = circle(0xFF2A3A5E.toInt())
    val dotLp = lp(dp(9), dp(9))
    dotLp.leftMargin = dp(8)
    island.addView(dot, dotLp)
    island.setOnClickListener {
        islandExpanded = !islandExpanded
        updateClockViews()
    }
    islandRow.addView(island, lp(if (islandExpanded) MATCH else dp(150), WRAP))
    root.addView(islandRow, lp(MATCH, WRAP))
    root.addView(spacer(12))

    if (jiggle) {
        val editRow = hbox()
        val done = tv("সম্পন্ন", 15f, Color.WHITE, bold = true)
        done.background = rounded(alphaColor(Color.WHITE, 55), 18f, this)
        done.pad(this, 16, 8, 16, 8)
        done.setOnClickListener {
            jiggle = false
            renderHome()
        }
        editRow.addView(done)
        editRow.addView(View(this), lpW(0, dp(1), 1f))
        val customise = tv("সাজান", 15f, Color.WHITE, bold = true)
        customise.background = rounded(alphaColor(Color.WHITE, 55), 18f, this)
        customise.pad(this, 16, 8, 16, 8)
        customise.setOnClickListener {
            jiggle = false
            openCustomise()
        }
        editRow.addView(customise)
        root.addView(editRow, lp(MATCH, WRAP))
        root.addView(spacer(10))
    }

    // iOS widget: clock + calendar + real battery (no fake weather)
    val widget = hbox()
    widget.background = rounded(alphaColor(Color.WHITE, 235), 24f, this)
    widget.pad(this, 18, 14, 18, 14)
    val wLeft = vbox()
    wLeft.addView(tv(weekdayText(), 13f, 0xFFFF3B30.toInt(), bold = true))
    wLeft.addView(tv(dayNumberText(), 40f, 0xFF111111.toInt(), bold = true))
    wLeft.addView(tv(monthText(), 12f, 0xFF666666.toInt()))
    widget.addView(wLeft, lpW(0, WRAP, 1f))
    val wRight = vbox()
    wRight.gravity = Gravity.END
    wRight.addView(clockView(34f, 0xFF111111.toInt()))
    wRight.addView(batteryView(13f, 0xFF2E7D32.toInt()))
    wRight.addView(tv("Launcher", 12f, 0xFF888888.toInt(), gravity = Gravity.END))
    widget.addView(wRight)
    root.addView(widget, lp(MATCH, WRAP))
    root.addView(spacer(14))

    val favs = favouriteEntries().take(store.columns * 3)
    root.addView(iconGrid(favs, store.columns, Color.WHITE), lp(MATCH, WRAP))
    root.addView(flexSpacer())

    // page dots + খুঁজুন pill
    val dotsRow = hbox()
    dotsRow.gravity = Gravity.CENTER
    val dots = tv("● ○", 11f, Color.WHITE, gravity = Gravity.CENTER)
    dots.setOnClickListener { openAppLibrary() }
    dotsRow.addView(dots)
    val search = tv("⌕ খুঁজুন", 12.5f, Color.WHITE, bold = true)
    search.background = rounded(alphaColor(Color.WHITE, 55), 16f, this)
    search.pad(this, 12, 5, 12, 5)
    val searchLp = lp(WRAP, WRAP)
    searchLp.leftMargin = dp(12)
    search.setOnClickListener { openSpotlight() }
    dotsRow.addView(search, searchLp)
    root.addView(dotsRow, lp(MATCH, WRAP))
    root.addView(spacer(10))
    root.addView(dockView(alphaColor(Color.WHITE, 64), Color.WHITE, radius = 30f), lp(MATCH, WRAP))
    root.addView(spacer(10))
    val homeBarRow = hbox()
    homeBarRow.gravity = Gravity.CENTER
    val homeBar = View(this)
    homeBar.background = rounded(Color.WHITE, 3f, this)
    homeBarRow.addView(homeBar, lp(dp(140), dp(5)))
    root.addView(homeBarRow, lp(MATCH, WRAP))
    return root
}

/* ---------------- ৪ রঙিন গ্রিড ---------------- */

fun MainActivity.buildColourful(): View {
    val root = homeShell()
    swipeGestures(root, onUp = { openDrawer() }, onDown = { openControlCentre() })

    root.addView(clockView(40f, Color.WHITE))
    root.addView(clockView(14f, 0xFFFFE9F2.toInt(), kind = "date", bold = false))
    root.addView(spacer(12))
    root.addView(searchPill("অ্যাপ খুঁজুন", dark = true) { openDrawer() }, lp(MATCH, WRAP))
    root.addView(spacer(16))

    val scroll = ScrollView(this)
    val col = vbox()
    val groups = visibleApps().groupBy { categoryName(it.category) }
        .entries.sortedByDescending { it.value.size }
    val folderColors = intArrayOf(
        0xFF3ECF8E.toInt(), 0xFFFF5A76.toInt(), 0xFFFFC24B.toInt(),
        0xFF4B9BFF.toInt(), 0xFFB45CFF.toInt(), 0xFF0EA5C6.toInt()
    )
    val folderEntries = groups.take(6)
    var index = 0
    for (chunk in folderEntries.chunked(2)) {
        val row = hbox()
        for ((name, entries) in chunk) {
            val card = vbox()
            card.background = rounded(alphaColor(folderColors[index % folderColors.size], 225), 24f, this)
            card.pad(this, 14, 12, 14, 12)
            card.addView(tv(name, 16f, Color.WHITE, bold = true))
            card.addView(
                tv(bnDigits(entries.size.toString()) + "টি অ্যাপ", 12f, alphaColor(Color.WHITE, 220))
            )
            val miniRow = hbox()
            val miniLp = lp(MATCH, WRAP)
            miniLp.topMargin = dp(8)
            for (entry in entries.take(4)) {
                val iv = ImageView(this)
                iv.setImageDrawable(entry.icon)
                val ivLp = lp(dp(30), dp(30))
                ivLp.rightMargin = dp(6)
                miniRow.addView(iv, ivLp)
            }
            card.addView(miniRow, miniLp)
            val capturedName = name
            val capturedEntries = entries
            card.setOnClickListener { openCategory(capturedName, capturedEntries) }
            val cardLp = lpW(0, WRAP, 1f)
            cardLp.setMargins(dp(5), dp(5), dp(5), dp(5))
            row.addView(card, cardLp)
            index++
        }
        if (chunk.size == 1) row.addView(View(this), lpW(0, dp(10), 1f))
        col.addView(row, lp(MATCH, WRAP))
    }
    col.addView(spacer(10))
    col.addView(tv("পছন্দের অ্যাপ", 15f, Color.WHITE, bold = true))
    col.addView(spacer(6))
    col.addView(
        iconGrid(favouriteEntries().take(store.columns * 2), store.columns, Color.WHITE),
        lp(MATCH, WRAP)
    )
    scroll.addView(col, FrameLayout.LayoutParams(MATCH, WRAP))
    root.addView(scroll, lpW(MATCH, 0, 1f))
    root.addView(spacer(8))
    val btnRow = hbox()
    btnRow.gravity = Gravity.CENTER
    btnRow.addView(drawerButton(Color.WHITE))
    root.addView(btnRow, lp(MATCH, WRAP))
    root.addView(spacer(6))
    root.addView(dockView(alphaColor(Color.BLACK, 70), Color.WHITE), lp(MATCH, WRAP))
    return root
}
