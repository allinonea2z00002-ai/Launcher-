package com.allinonea2z.launcher

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.provider.MediaStore
import android.provider.Settings
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView

private fun MainActivity.panelBg(): Int = when (store.theme) {
    1 -> 0xF7F2F8FF.toInt()
    3 -> 0xF21A1A33.toInt()
    else -> 0xF2101726.toInt()
}

private fun MainActivity.panelInk(): Int = themeTextColor(store.theme)
private fun MainActivity.panelSub(): Int = themeSubColor(store.theme)

private fun MainActivity.panelShell(title: String): LinearLayout {
    val root = vbox()
    root.setBackgroundColor(panelBg())
    root.pad(this, 18, if (store.theme == 3 && store.hideStatusBar) 18 else 44, 18, 16)
    val header = hbox()
    header.addView(tv(title, 22f, panelInk(), bold = true), lpW(0, WRAP, 1f))
    val close = tv("✕", 20f, panelInk(), bold = true, gravity = Gravity.CENTER)
    close.background = circle(alphaColor(panelInk(), 36))
    close.setOnClickListener {
        closeOverlay()
        renderHome()
    }
    header.addView(close, lp(dp(40), dp(40)))
    root.addView(header, lp(MATCH, WRAP))
    val gap = View(this)
    root.addView(gap, lp(MATCH, dp(14)))
    return root
}

private fun MainActivity.searchField(hint: String, onChange: (String) -> Unit): EditText {
    val field = EditText(this)
    field.hint = hint
    field.setTextColor(panelInk())
    field.setHintTextColor(panelSub())
    field.textSize = 16f
    field.background = rounded(alphaColor(panelInk(), 30), 18f, this)
    field.pad(this, 16, 12, 16, 12)
    field.setSingleLine(true)
    field.addTextChangedListener(object : TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {
            onChange(s?.toString()?.trim()?.lowercase() ?: "")
        }
        override fun afterTextChanged(s: Editable?) {}
    })
    return field
}

private fun MainActivity.filtered(query: String): List<AppEntry> {
    val all = visibleApps()
    if (query.isEmpty()) return all
    return all.filter {
        it.label.lowercase().contains(query) || it.pkg.lowercase().contains(query)
    }
}

/* ---------------- App drawer ---------------- */

fun MainActivity.openDrawer() {
    val root = panelShell("সব অ্যাপ")
    val gridBox = vbox()
    val scroll = ScrollView(this)
    scroll.addView(gridBox, FrameLayout.LayoutParams(MATCH, WRAP))

    fun rebuild(query: String) {
        gridBox.removeAllViews()
        if (query.isEmpty()) {
            val recent = visibleApps()
                .filter { store.launchCount(it.id) > 0 }
                .sortedByDescending { store.launchCount(it.id) }
                .take(8)
            if (recent.isNotEmpty()) {
                gridBox.addView(tv("বেশি ব্যবহার করা", 14f, panelSub(), bold = true))
                val hScroll = HorizontalScrollView(this)
                val row = hbox()
                for (entry in recent) {
                    row.addView(appIconView(entry, panelInk()), lp(dp(78), WRAP))
                }
                hScroll.addView(row, FrameLayout.LayoutParams(WRAP, WRAP))
                gridBox.addView(hScroll, lp(MATCH, WRAP))
                val gap = View(this)
                gridBox.addView(gap, lp(MATCH, dp(10)))
            }
        }
        val list = filtered(query)
        if (list.isEmpty()) {
            val empty = tv("কোনো অ্যাপ পাওয়া গেল না", 15f, panelSub(), gravity = Gravity.CENTER)
            empty.pad(this, 0, 30, 0, 30)
            gridBox.addView(empty, lp(MATCH, WRAP))
        } else {
            gridBox.addView(iconGrid(list, store.columns, panelInk(), forceMenu = true), lp(MATCH, WRAP))
        }
    }

    root.addView(searchField("অ্যাপ খুঁজুন (বাংলা / English)") { rebuild(it) }, lp(MATCH, WRAP))
    val customiseBtn = tv("⚙  সাজান (ডিজাইন বদলাও)", 14f, panelInk(), bold = true)
    customiseBtn.pad(this, 4, 12, 4, 2)
    customiseBtn.setOnClickListener { openCustomise() }
    root.addView(customiseBtn, lp(MATCH, WRAP))
    val gap = View(this)
    root.addView(gap, lp(MATCH, dp(12)))
    root.addView(scroll, lpW(MATCH, 0, 1f))
    rebuild("")
    showOverlay(root)
}

/* ---------------- Spotlight (iPhone) ---------------- */

fun MainActivity.openSpotlight() {
    val root = panelShell("খুঁজুন")
    val listBox = vbox()
    val scroll = ScrollView(this)
    scroll.addView(listBox, FrameLayout.LayoutParams(MATCH, WRAP))

    fun rebuild(query: String) {
        listBox.removeAllViews()
        val list = if (query.isEmpty()) {
            val recent = visibleApps()
                .sortedByDescending { store.launchCount(it.id) }
                .take(8)
            if (recent.isEmpty()) favouriteEntries().take(8) else recent
        } else {
            filtered(query).take(20)
        }
        if (query.isEmpty() && list.isNotEmpty()) {
            listBox.addView(tv("সাজেশন", 13f, panelSub(), bold = true))
            val gap = View(this)
            listBox.addView(gap, lp(MATCH, dp(8)))
        }
        if (list.isEmpty()) {
            val empty = tv("কোনো অ্যাপ পাওয়া গেল না", 15f, panelSub(), gravity = Gravity.CENTER)
            empty.pad(this, 0, 30, 0, 30)
            listBox.addView(empty, lp(MATCH, WRAP))
        }
        for (entry in list) {
            val row = hbox()
            row.background = rounded(alphaColor(Color.WHITE, 34), 16f, this)
            row.pad(this, 12, 8, 12, 8)
            val iv = ImageView(this)
            iv.setImageBitmap(squircleBitmap(entry))
            row.addView(iv, lp(dp(38), dp(38)))
            val name = tv(entry.label, 16f, panelInk())
            val nameLp = lpW(0, WRAP, 1f)
            nameLp.leftMargin = dp(12)
            row.addView(name, nameLp)
            row.setOnClickListener { launch(entry) }
            row.setOnLongClickListener {
                showAppMenu(entry)
                true
            }
            val rowLp = lp(MATCH, WRAP)
            rowLp.bottomMargin = dp(8)
            listBox.addView(row, rowLp)
        }
    }

    root.addView(searchField("খুঁজুন") { rebuild(it) }, lp(MATCH, WRAP))
    val gap = View(this)
    root.addView(gap, lp(MATCH, dp(12)))
    root.addView(scroll, lpW(MATCH, 0, 1f))
    rebuild("")
    showOverlay(root)
}

/* ---------------- App Library / category folder ---------------- */

fun MainActivity.openAppLibrary() {
    val root = panelShell("App Library")
    val body = vbox()
    val scroll = ScrollView(this)
    scroll.addView(body, FrameLayout.LayoutParams(MATCH, WRAP))

    fun rebuild(query: String) {
        body.removeAllViews()
        if (query.isNotEmpty()) {
            val list = filtered(query)
            if (list.isEmpty()) {
                val empty = tv("কোনো অ্যাপ পাওয়া গেল না", 15f, panelSub(), gravity = Gravity.CENTER)
                empty.pad(this, 0, 30, 0, 30)
                body.addView(empty, lp(MATCH, WRAP))
            } else {
                body.addView(iconGrid(list, store.columns, panelInk(), forceMenu = true), lp(MATCH, WRAP))
            }
            return
        }
        val groups = visibleApps().groupBy { categoryName(it.category) }
            .entries.sortedByDescending { it.value.size }
        for (chunk in groups.chunked(2)) {
            val row = hbox()
            for ((name, entries) in chunk) {
                val card = vbox()
                card.background = rounded(alphaColor(Color.WHITE, 40), 24f, this)
                card.pad(this, 14, 12, 14, 12)
                card.addView(tv(name, 15f, panelInk(), bold = true))
                card.addView(
                    tv(bnDigits(entries.size.toString()) + "টি অ্যাপ", 12f, panelSub())
                )
                val mini = hbox()
                val miniLp = lp(MATCH, WRAP)
                miniLp.topMargin = dp(8)
                for (entry in entries.take(4)) {
                    val iv = ImageView(this)
                    iv.setImageBitmap(squircleBitmap(entry))
                    val ivLp = lp(dp(32), dp(32))
                    ivLp.rightMargin = dp(6)
                    mini.addView(iv, ivLp)
                }
                card.addView(mini, miniLp)
                val capturedName = name
                val capturedEntries = entries
                card.setOnClickListener { openCategory(capturedName, capturedEntries) }
                val cardLp = lpW(0, WRAP, 1f)
                cardLp.setMargins(dp(5), dp(5), dp(5), dp(5))
                row.addView(card, cardLp)
            }
            if (chunk.size == 1) row.addView(View(this), lpW(0, dp(10), 1f))
            body.addView(row, lp(MATCH, WRAP))
        }
    }

    root.addView(searchField("App Library-তে খুঁজুন") { rebuild(it) }, lp(MATCH, WRAP))
    val gap = View(this)
    root.addView(gap, lp(MATCH, dp(12)))
    root.addView(scroll, lpW(MATCH, 0, 1f))
    rebuild("")
    showOverlay(root)
}

fun MainActivity.openCategory(name: String, entries: List<AppEntry>) {
    val root = panelShell(name)
    val scroll = ScrollView(this)
    val col = vbox()
    val sorted = entries.filter { it.id !in store.hidden.toSet() }
        .sortedBy { it.label.lowercase() }
    col.addView(iconGrid(sorted, store.columns, panelInk(), forceMenu = true), lp(MATCH, WRAP))
    scroll.addView(col, FrameLayout.LayoutParams(MATCH, WRAP))
    root.addView(scroll, lpW(MATCH, 0, 1f))
    showOverlay(root)
}

/* ---------------- Control Centre ---------------- */

private fun MainActivity.controlButton(
    label: String,
    glyph: String,
    active: Boolean,
    onClick: (TextView) -> Unit
): View {
    val col = vbox()
    col.gravity = Gravity.CENTER_HORIZONTAL
    val btn = tv(glyph, 22f, Color.WHITE, bold = true, gravity = Gravity.CENTER)
    btn.background = circle(if (active) 0xFF2E7CF6.toInt() else alphaColor(Color.WHITE, 60))
    btn.setOnClickListener { onClick(btn) }
    col.addView(btn, lp(dp(62), dp(62)))
    val name = tv(label, 11.5f, Color.WHITE, gravity = Gravity.CENTER)
    val nameLp = lp(MATCH, WRAP)
    nameLp.topMargin = dp(5)
    col.addView(name, nameLp)
    return col
}

fun MainActivity.openControlCentre() {
    val root = vbox()
    root.setBackgroundColor(0xE6141830.toInt())
    root.pad(this, 20, if (store.theme == 3 && store.hideStatusBar) 20 else 48, 20, 20)

    val header = hbox()
    header.addView(tv("Control Centre", 20f, Color.WHITE, bold = true), lpW(0, WRAP, 1f))
    val close = tv("✕", 19f, Color.WHITE, bold = true, gravity = Gravity.CENTER)
    close.background = circle(alphaColor(Color.WHITE, 50))
    close.setOnClickListener {
        closeOverlay()
        renderHome()
    }
    header.addView(close, lp(dp(40), dp(40)))
    root.addView(header, lp(MATCH, WRAP))
    var gap = View(this)
    root.addView(gap, lp(MATCH, dp(18)))

    val row1 = hbox()
    row1.addView(controlButton("Wi-Fi", "≋", false) {
        if (android.os.Build.VERSION.SDK_INT >= 29) {
            openIntent(Intent(Settings.Panel.ACTION_WIFI), "Wi-Fi প্যানেল খোলা গেল না")
        } else {
            openIntent(Intent(Settings.ACTION_WIFI_SETTINGS), "Wi-Fi সেটিংস খোলা গেল না")
        }
    }, lpW(0, WRAP, 1f))
    row1.addView(controlButton("Bluetooth", "ᛒ", false) {
        openIntent(Intent(Settings.ACTION_BLUETOOTH_SETTINGS), "Bluetooth সেটিংস খোলা গেল না")
    }, lpW(0, WRAP, 1f))
    row1.addView(controlButton("বিমান মোড", "✈", false) {
        openIntent(Intent(Settings.ACTION_AIRPLANE_MODE_SETTINGS), "বিমান মোড সেটিংস খোলা গেল না")
    }, lpW(0, WRAP, 1f))
    row1.addView(controlButton("টর্চ", "☀", torchOn) { btn ->
        val on = toggleTorch()
        btn.background = circle(if (on) 0xFFFFC24B.toInt() else alphaColor(Color.WHITE, 60))
    }, lpW(0, WRAP, 1f))
    root.addView(row1, lp(MATCH, WRAP))
    gap = View(this)
    root.addView(gap, lp(MATCH, dp(16)))

    val row2 = hbox()
    row2.addView(controlButton("ক্যামেরা", "◎", false) {
        openIntent(Intent(MediaStore.ACTION_IMAGE_CAPTURE), "ক্যামেরা খোলা গেল না")
    }, lpW(0, WRAP, 1f))
    row2.addView(controlButton("ক্যালকুলেটর", "=", false) {
        val calc = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALCULATOR)
        openIntent(calc, "ক্যালকুলেটর পাওয়া গেল না")
    }, lpW(0, WRAP, 1f))
    row2.addView(controlButton("সেটিংস", "⚙", false) {
        openIntent(Intent(Settings.ACTION_SETTINGS), "সেটিংস খোলা গেল না")
    }, lpW(0, WRAP, 1f))
    row2.addView(controlButton("সব অ্যাপ", "▦", false) { openDrawer() }, lpW(0, WRAP, 1f))
    root.addView(row2, lp(MATCH, WRAP))
    gap = View(this)
    root.addView(gap, lp(MATCH, dp(22)))

    val card = vbox()
    card.background = rounded(alphaColor(Color.WHITE, 40), 22f, this)
    card.pad(this, 16, 14, 16, 14)
    card.addView(tv("এই স্ক্রিনের উজ্জ্বলতা", 14f, Color.WHITE, bold = true))
    val seek = SeekBar(this)
    seek.max = 100
    val current = window.attributes.screenBrightness
    seek.progress = if (current > 0) (current * 100).toInt() else 70
    seek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(bar: SeekBar?, progress: Int, fromUser: Boolean) {
            val attrs = window.attributes
            attrs.screenBrightness = (progress.coerceIn(5, 100)) / 100f
            window.attributes = attrs
        }
        override fun onStartTrackingTouch(bar: SeekBar?) {}
        override fun onStopTrackingTouch(bar: SeekBar?) {}
    })
    val seekLp = lp(MATCH, WRAP)
    seekLp.topMargin = dp(8)
    card.addView(seek, seekLp)
    card.addView(batteryView(13f, 0xFFD8DEEA.toInt()))
    root.addView(card, lp(MATCH, WRAP))

    val flex = View(this)
    root.addView(flex, lpW(MATCH, 0, 1f))
    val hint = tv("নিচে টানলে বন্ধ হবে • Back চাপলেও বন্ধ", 12f, 0xFFB9C2D6.toInt(), gravity = Gravity.CENTER)
    root.addView(hint, lp(MATCH, WRAP))
    showOverlay(root)
    updateClockViews()
}

/* ---------------- Customise ---------------- */

private fun MainActivity.choiceButton(label: String, selected: Boolean, onClick: () -> Unit): TextView {
    val btn = tv(
        label, 14f,
        if (selected) Color.WHITE else panelInk(),
        bold = selected, gravity = Gravity.CENTER
    )
    btn.background = rounded(
        if (selected) 0xFF2E7CF6.toInt() else alphaColor(panelInk(), 30),
        16f, this
    )
    btn.pad(this, 10, 11, 10, 11)
    btn.setOnClickListener { onClick() }
    return btn
}

fun MainActivity.openCustomise() {
    val root = panelShell("সাজান")
    val scroll = ScrollView(this)
    val col = vbox()
    scroll.addView(col, FrameLayout.LayoutParams(MATCH, WRAP))
    root.addView(scroll, lpW(MATCH, 0, 1f))

    fun section(title: String) {
        val t = tv(title, 15f, panelInk(), bold = true)
        val tLp = lp(MATCH, WRAP)
        tLp.topMargin = dp(16)
        tLp.bottomMargin = dp(8)
        col.addView(t, tLp)
    }

    section("ডিজাইন বেছে নাও")
    for (theme in listOf(1, 2, 3, 4)) {
        val btn = choiceButton(themeName(theme), store.theme == theme) {
            store.theme = theme
            jiggle = false
            closeOverlay()
            renderHome()
            toastBn(themeName(theme) + " চালু হলো")
        }
        val btnLp = lp(MATCH, WRAP)
        btnLp.bottomMargin = dp(8)
        col.addView(btn, btnLp)
    }

    section("ওয়ালপেপার")
    val wpRow = hbox()
    for (v in 0..3) {
        val btn = choiceButton(bnDigits((v + 1).toString()), store.wallpaper == v) {
            store.wallpaper = v
            wallpaper.variant = v
            wallpaper.invalidate()
            openCustomise()
        }
        val btnLp = lpW(0, WRAP, 1f)
        btnLp.setMargins(dp(4), 0, dp(4), 0)
        wpRow.addView(btn, btnLp)
    }
    col.addView(wpRow, lp(MATCH, WRAP))

    section("আইকনের মাপ")
    val sizeRow = hbox()
    for ((label, size) in listOf("ছোট" to 50, "মাঝারি" to 58, "বড়" to 66)) {
        val btn = choiceButton(label, store.iconSize == size) {
            store.iconSize = size
            openCustomise()
        }
        val btnLp = lpW(0, WRAP, 1f)
        btnLp.setMargins(dp(4), 0, dp(4), 0)
        sizeRow.addView(btn, btnLp)
    }
    col.addView(sizeRow, lp(MATCH, WRAP))

    section("এক সারিতে আইকন")
    val colRow = hbox()
    for (cols in listOf(4, 5)) {
        val btn = choiceButton(bnDigits(cols.toString()) + "টি", store.columns == cols) {
            store.columns = cols
            openCustomise()
        }
        val btnLp = lpW(0, WRAP, 1f)
        btnLp.setMargins(dp(4), 0, dp(4), 0)
        colRow.addView(btn, btnLp)
    }
    col.addView(colRow, lp(MATCH, WRAP))

    val labelRow = hbox()
    val labelLp = lp(MATCH, WRAP)
    labelLp.topMargin = dp(18)
    labelRow.addView(tv("আইকনের নাম দেখাও", 15f, panelInk(), bold = true), lpW(0, WRAP, 1f))
    val labelSwitch = Switch(this)
    labelSwitch.isChecked = store.showLabels
    labelSwitch.setOnCheckedChangeListener { _, checked ->
        store.showLabels = checked
    }
    labelRow.addView(labelSwitch)
    col.addView(labelRow, labelLp)

    val statusRow = hbox()
    val statusLp = lp(MATCH, WRAP)
    statusLp.topMargin = dp(14)
    statusRow.addView(
        tv("স্ট্যাটাস বার লুকাও (iPhone)", 15f, panelInk(), bold = true),
        lpW(0, WRAP, 1f)
    )
    val statusSwitch = Switch(this)
    statusSwitch.isChecked = store.hideStatusBar
    statusSwitch.setOnCheckedChangeListener { _, checked ->
        store.hideStatusBar = checked
        applyStatusBar()
    }
    statusRow.addView(statusSwitch)
    col.addView(statusRow, statusLp)

    section("লুকানো অ্যাপ")
    val hiddenEntries = store.hidden.mapNotNull { appById(it) }
    if (hiddenEntries.isEmpty()) {
        col.addView(tv("কোনো অ্যাপ লুকানো নেই", 13f, panelSub()))
    } else {
        for (entry in hiddenEntries) {
            val row = hbox()
            val iv = ImageView(this)
            iv.setImageBitmap(squircleBitmap(entry))
            row.addView(iv, lp(dp(34), dp(34)))
            val name = tv(entry.label, 15f, panelInk())
            val nameLp = lpW(0, WRAP, 1f)
            nameLp.leftMargin = dp(10)
            row.addView(name, nameLp)
            val restore = choiceButton("ফিরিয়ে আনো", false) {
                val hidden = store.hidden
                hidden.remove(entry.id)
                store.hidden = hidden
                openCustomise()
            }
            row.addView(restore)
            val rowLp = lp(MATCH, WRAP)
            rowLp.bottomMargin = dp(8)
            col.addView(row, rowLp)
        }
    }

    section("ডিফল্ট লঞ্চার")
    val isDefault = isDefaultLauncher()
    col.addView(
        tv(
            if (isDefault) "এই অ্যাপটাই এখন ডিফল্ট লঞ্চার ✓"
            else "এই অ্যাপটা এখনো ডিফল্ট লঞ্চার না",
            14f, panelSub()
        )
    )
    val defaultBtn = choiceButton("ডিফল্ট লঞ্চার করো", !isDefault) {
        requestDefaultLauncher()
    }
    val defaultLp = lp(MATCH, WRAP)
    defaultLp.topMargin = dp(10)
    col.addView(defaultBtn, defaultLp)

    val about = tv(
        "Launcher • লঞ্চার\nBUILD_ID " + bnDigits(BUILD_ID.toString()) +
            " • সংস্করণ ২.০\nসব অ্যাপ আসল, কোনো ভুয়া তথ্য নেই।",
        13f, panelSub()
    )
    val aboutLp = lp(MATCH, WRAP)
    aboutLp.topMargin = dp(26)
    aboutLp.bottomMargin = dp(20)
    col.addView(about, aboutLp)

    showOverlay(root)
}

/* ---------------- Long-press app menu ---------------- */

fun MainActivity.showAppMenu(entry: AppEntry) {
    val inFav = entry.id in store.favourites
    val inDock = entry.id in store.dock
    val items = arrayOf(
        if (inFav) "হোম থেকে সরাও" else "হোমে যোগ করো",
        if (inDock) "ডক থেকে সরাও" else "ডকে রাখো",
        "লুকাও",
        "অ্যাপের তথ্য",
        "আনইনস্টল"
    )
    AlertDialog.Builder(this)
        .setTitle(entry.label)
        .setItems(items) { _, which ->
            when (which) {
                0 -> {
                    val fav = store.favourites
                    if (inFav) fav.remove(entry.id) else if (entry.id !in fav) fav.add(entry.id)
                    store.favourites = fav
                    toastBn(if (inFav) "হোম থেকে সরানো হলো" else "হোমে যোগ হলো")
                    closeOverlay()
                    renderHome()
                }
                1 -> {
                    val dock = store.dock
                    if (inDock) {
                        dock.remove(entry.id)
                    } else {
                        if (dock.size >= 4) dock.removeAt(0)
                        dock.add(entry.id)
                    }
                    store.dock = dock
                    toastBn(if (inDock) "ডক থেকে সরানো হলো" else "ডকে রাখা হলো")
                    closeOverlay()
                    renderHome()
                }
                2 -> {
                    closeOverlay()
                    hideApp(entry)
                }
                3 -> appInfo(entry)
                4 -> uninstall(entry)
            }
        }
        .show()
}
