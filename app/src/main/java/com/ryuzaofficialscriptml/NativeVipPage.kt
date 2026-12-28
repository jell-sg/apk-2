package com.ryuzaofficialscriptml

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.*
import org.json.JSONObject
import java.io.File
import java.util.Locale
import java.util.concurrent.Executors

/** Native views only. All price, payment approval and entitlement decisions belong to the server. */
internal class NativeVipPage(
    private val activity: Activity,
    private val english: Boolean,
    private val api: (String, JSONObject) -> JSONObject,
    private val read: (String) -> JSONObject,
    private val image: (String, ImageView) -> Unit,
    private val whatsapp: (String) -> Unit,
    private val install: (File) -> Unit,
    private val allowed: () -> Boolean,
    private val accent: Int,
    private val backgroundColor: Int,
    private val panelColor: Int,
    private val borderColor: Int,
    private val animations: () -> Boolean,
    private val serverNow: () -> Long
) {
    private val blueBright = accent
    private val bg = backgroundColor
    private val surface = panelColor
    private val surfaceSoft = blend(bg, panelColor, .72f)
    private val surfaceStrong = blend(panelColor, accent, .12f)
    private val muted = Color.rgb(172, 181, 191)
    private val white = Color.rgb(243, 246, 250)
    private val green = Color.rgb(118, 237, 185)
    private val amber = Color.rgb(255, 206, 104)
    private val red = Color.rgb(255, 129, 129)
    private fun blend(a: Int, b: Int, t: Float): Int = Color.rgb(
        (Color.red(a)*(1-t)+Color.red(b)*t).toInt(),
        (Color.green(a)*(1-t)+Color.green(b)*t).toInt(),
        (Color.blue(a)*(1-t)+Color.blue(b)*t).toInt())
    private val main = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()
    private val content = column(dp(18), dp(18), dp(18), dp(28))
    val view = ScrollView(activity).apply { setBackgroundColor(bg); isFillViewport = true; addView(content) }
    private val list = column()
    private val status = text("", 12f, muted)
    private lateinit var catalogTab: TextView
    private lateinit var ordersTab: TextView
    private var busy = false
    private var refreshQueued = false
    private var activeDialog: AlertDialog? = null
    private var dialogStatus: TextView? = null
    private var lastRenderMinute = -1L
    private var closed = false
    private var ordersMode = false
    private var lastSnapshot = ""
    private var lastMode: Boolean? = null
    private val poll = object : Runnable { override fun run() { if (closed) return; if (view.isShown && activity.hasWindowFocus() && allowed() && activeDialog == null) refresh(); main.postDelayed(this, 20000L) } }
    private val plans = listOf("1", "7", "30", "90", "permanent")

    private fun l(id: String, en: String) = if (english) en else id
    private fun dp(v: Int) = (v * activity.resources.displayMetrics.density + 0.5f).toInt()
    private fun rounded(color: Int, radius: Int = 18, strokeColor: Int? = null, stroke: Int = 1) = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        setColor(color)
        cornerRadius = dp(radius).toFloat()
        if (strokeColor != null) setStroke(dp(stroke), strokeColor)
    }
    private fun column(left: Int = dp(12), top: Int = dp(10), right: Int = dp(12), bottom: Int = dp(10)) = LinearLayout(activity).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(left, top, right, bottom)
    }
    private fun text(s: String, size: Float = 14f, color: Int = white, bold: Boolean = false) = TextView(activity).apply {
        text = s
        textSize = size
        setTextColor(color)
        if (bold) setTypeface(null, Typeface.BOLD)
        setPadding(0, dp(2), 0, dp(2))
    }
    private fun button(s: String, fill: Int = blend(bg, accent, .72f), action: () -> Unit) = Button(activity).apply {
        text = s
        isAllCaps = false
        textSize = 15f
        setTypeface(null, Typeface.BOLD)
        setTextColor(if (fill == blend(bg, accent, .72f)) bg else white)
        background = rounded(fill, 14, borderColor, 1)
        minHeight = dp(48)
        setPadding(dp(14), dp(10), dp(14), dp(10))
        elevation = dp(1).toFloat()
        stateListAnimator = null
        setOnTouchListener { v, event ->
            if (animations()) when(event.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN -> v.animate().scaleX(.98f).scaleY(.98f).setDuration(85L).start()
                android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> v.animate().scaleX(1f).scaleY(1f).setDuration(160L).start()
            }
            false
        }
        setOnClickListener { if (!busy && allowed()) action() }
    }
    private fun subtleButton(s: String, action: () -> Unit) = button(s, surfaceStrong, action)
    private fun add(parent: LinearLayout, child: View, top: Int = 8) {
        parent.addView(child, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(top) })
    }
    private fun card() = column(dp(14), dp(14), dp(14), dp(14)).apply { background = rounded(surfaceSoft, 22, borderColor, 1) }
    private fun money(n: Long) = "Rp" + String.format(Locale("id", "ID"), "%,d", n)
    private fun duration(p: String) = if (p == "permanent") l("Selamanya", "Permanent") else "$p " + l("hari", if(p == "1") "day" else "days")
    private fun entries(o: JSONObject) = o.keys().asSequence().toList().mapNotNull { k -> o.optJSONObject(k)?.let { k to it } }
    private fun photo(url: String, height: Int, fit: Boolean = false) = ImageView(activity).apply {
        layoutParams = LinearLayout.LayoutParams(-1, dp(height))
        scaleType = if (fit) ImageView.ScaleType.FIT_CENTER else ImageView.ScaleType.CENTER_CROP
        adjustViewBounds = fit
        background = rounded(bg, 18, borderColor, 1)
        if (url.startsWith("https://")) image(url, this)
    }
    private fun images(p: JSONObject): List<String> {
        val a = p.optJSONArray("images") ?: return emptyList()
        return (0 until minOf(4, a.length())).map { a.optString(it) }.filter { it.startsWith("https://") }
    }
    private fun field(h: String, lines: Int = 1) = EditText(activity).apply {
        hint = h
        setSingleLine(lines == 1)
        maxLines = lines
        setTextColor(white)
        setHintTextColor(muted)
        background = rounded(surfaceStrong, 16, borderColor, 1)
        setPadding(dp(14), dp(13), dp(14), dp(13))
    }
    private fun sectionLabel(title: String) = text(title, 12f, muted, true).apply { alpha = 0.95f }
    private fun chip(label: String, color: Int = blueBright, fill: Int = surfaceStrong) = TextView(activity).apply {
        text = label
        textSize = 11f
        setTextColor(color)
        setTypeface(null, Typeface.BOLD)
        gravity = Gravity.CENTER
        background = rounded(fill, 999, Color.argb(100, 111, 176, 255), 1)
        setPadding(dp(12), dp(7), dp(12), dp(7))
    }
    private fun divider() = View(activity).apply { setBackgroundColor(Color.argb(45, 145, 179, 220)) }
    private fun popup(title: String, subtitle: String? = null, body: LinearLayout): AlertDialog {
        val shell = column(dp(0), dp(0), dp(0), dp(0)).apply { setBackgroundColor(Color.TRANSPARENT) }
        val sheet = column(dp(16), dp(16), dp(16), dp(12)).apply {
            background = rounded(surface, 24, borderColor, 1)
            elevation = dp(10).toFloat()
        }
        val header = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val titleWrap = column(dp(0), dp(0), dp(8), dp(0)).apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f) }
        titleWrap.addView(text(title, 24f, white, true))
        if (!subtitle.isNullOrBlank()) titleWrap.addView(text(subtitle, 12f, muted))
        header.addView(titleWrap)
        header.addView(TextView(activity).apply {
            text = "✕"
            textSize = 18f
            gravity = Gravity.CENTER
            setTextColor(muted)
            background = rounded(surfaceStrong, 14, borderColor, 1)
            setPadding(dp(13), dp(10), dp(13), dp(10))
            contentDescription = l("Tutup", "Close")
            setOnClickListener { if (!busy) (tag as? AlertDialog)?.dismiss() }
        })
        sheet.addView(header)
        sheet.addView(divider(), LinearLayout.LayoutParams(-1, dp(1)).apply { topMargin = dp(12); bottomMargin = dp(10) })
        val inlineStatus = text("", 12f, muted).apply { visibility = View.GONE; accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE }
        sheet.addView(inlineStatus, LinearLayout.LayoutParams(-1, -2))
        sheet.addView(ScrollView(activity).apply { isFillViewport = false; addView(body); overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS }, LinearLayout.LayoutParams(-1, -2))
        shell.addView(sheet)
        val dialog = AlertDialog.Builder(activity).setView(shell).create()
        dialog.show()
        activeDialog = dialog
        dialogStatus = inlineStatus
        dialog.setCanceledOnTouchOutside(false)
        dialog.setOnDismissListener { if (activeDialog === dialog) { activeDialog = null; dialogStatus = null; if (refreshQueued && !busy && !closed) main.post { if(activeDialog == null) refresh() } } }
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setLayout(minOf(dp(440), activity.resources.displayMetrics.widthPixels-dp(28)), -2)
            setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
            setDimAmount(.62f)
        }
        if (animations()) { sheet.alpha = 0f; sheet.translationY = dp(12).toFloat(); sheet.animate().alpha(1f).translationY(0f).setDuration(220L).setInterpolator(android.view.animation.DecelerateInterpolator()).start() }
        (header.getChildAt(1) as? TextView)?.tag = dialog
        return dialog
    }
    private fun styleTab(tab: TextView, active: Boolean) {
        tab.background = rounded(if (active) blend(surface, accent, .25f) else surfaceStrong, 18, borderColor, 1)
        tab.setTextColor(if (active) white else muted)
        tab.alpha = if (active) 1f else 0.92f
    }
    private fun setTabMode(mode: Boolean) {
        if (ordersMode != mode) { list.removeAllViews(); lastMode = null }
        ordersMode = mode
        styleTab(catalogTab, !mode)
        styleTab(ordersTab, mode)
    }
    private fun <T> work(task: () -> T, done: (T) -> Unit) {
        if (busy || closed || !allowed()) return
        busy = true
        val modal = activeDialog
        val inline = dialogStatus
        modal?.setCancelable(false)
        status.text = l("Memuat…", "Working…")
        inline?.apply { text = l("Memproses…", "Processing…"); setTextColor(blueBright); visibility = View.VISIBLE }
        worker.execute {
            val result = runCatching(task)
            main.post {
                busy = false
                modal?.setCancelable(true)
                inline?.visibility = View.GONE
                if (closed || activity.isFinishing || activity.isDestroyed || !allowed()) return@post
                status.text = ""
                result.fold({ done(it) }, {
                    val raw = it.message ?: l("Gagal", "Request failed")
                    val pretty = when {
                        raw.contains("<html>", true) || raw.contains("cannot be converted to JSONObject", true) -> l(
                            "Respons Firebase tidak valid. Periksa koneksi dan konfigurasi Rules Spark.",
                            "Invalid Firebase response. Check connection and Spark Rules configuration."
                        )
                        raw.contains("PERMISSION_DENIED", true) -> l("Akses ditolak oleh Firebase. Periksa Rules Spark, status lisensi, dan akun VIP.", "Access denied by Firebase. Check Spark Rules, license status and VIP account.")
                        it is VipZipDownload.Failure -> downloadError(it)
                        it is java.net.SocketTimeoutException -> l("Koneksi unduhan timeout. Coba lagi.", "Download timed out. Try again.")
                        it is java.net.UnknownHostException -> l("Host unduhan tidak ditemukan. Periksa internet dan link.", "Download host not found. Check connection and link.")
                        else -> raw
                    }
                    status.text = pretty
                    inline?.apply { text = pretty; setTextColor(red); visibility = View.VISIBLE }
                    Toast.makeText(activity, pretty, Toast.LENGTH_LONG).show()
                })
                if (refreshQueued && !busy && activeDialog == null) { refreshQueued = false; refresh() }
            }
        }
    }

    init {
        val hero = card()
        hero.background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(surfaceStrong, bg)).apply { cornerRadius=dp(20).toFloat(); setStroke(dp(1),borderColor) }
        add(hero, text("RYUZA / VIP", 11f, blueBright, true), 0)
        add(hero, text(l("Koleksi eksklusif", "Exclusive arsenal"), 27f, white, true), 8)
        add(hero, text(l("Skin premium. Pembayaran QRIS. Akses terverifikasi.", "Premium skins. QRIS checkout. Verified access."), 13f, muted), 4)
        add(content, hero, 0)
        val switcher = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            background = rounded(surface, 22, borderColor, 1)
            setPadding(dp(6), dp(6), dp(6), dp(6))
        }
        catalogTab = TextView(activity).apply {
            text = l("Katalog", "Collection")
            gravity = Gravity.CENTER
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(14), dp(13), dp(14), dp(13))
            setOnClickListener { setTabMode(false); refresh() }
        }
        ordersTab = TextView(activity).apply {
            text = l("Pesanan saya", "My orders")
            gravity = Gravity.CENTER
            textSize = 15f
            setTypeface(null, Typeface.BOLD)
            setPadding(dp(14), dp(13), dp(14), dp(13))
            setOnClickListener { setTabMode(true); refresh() }
        }
        switcher.addView(catalogTab, LinearLayout.LayoutParams(0, -2, 1f))
        switcher.addView(ordersTab, LinearLayout.LayoutParams(0, -2, 1f).apply { leftMargin = dp(6) })
        setTabMode(false)
        add(content, switcher, 14)
        add(content, subtleButton(l("Segarkan", "Refresh")) { refresh() }, 10)
        add(content, status, 8)
        add(content, list, 8)
        main.postDelayed(poll, 20000L)
    }

    fun close() { closed = true; activeDialog?.dismiss(); main.removeCallbacksAndMessages(null); worker.shutdownNow() }
    fun refresh() {
        if (busy || activeDialog != null) { refreshQueued = true; return }
        refreshQueued = false
        val mode = ordersMode
        work({ read(if (mode) "orders" else "vipCatalog") }) { data ->
            val snapshot = data.toString()
            if (mode != ordersMode) { refreshQueued = true; return@work }
            val minute = serverNow() / 60000L
            if (mode != lastMode || snapshot != lastSnapshot || (mode && minute != lastRenderMinute)) {
                lastRenderMinute = minute
                lastMode = mode
                lastSnapshot = snapshot
                if (mode) renderOrders(data) else renderCatalog(data)
            }
        }
    }

    private fun renderCatalog(data: JSONObject) {
        list.removeAllViews()
        val products = entries(data).filter { it.second.optBoolean("active") }
        if (products.isEmpty()) add(list, text(l("Belum ada skin VIP aktif.", "No active VIP skins yet."), 14f, muted))
        products.forEach { (id, p) ->
            val c = card()
            images(p).firstOrNull()?.let { c.addView(photo(it, 185)) }
            add(c, text("VIP / COLLECTION", 10f, blueBright, true), 10)
            add(c, text(p.optString("name"), 22f, white, true), 10)
            val desc = p.optString("description").ifBlank { l("Koleksi VIP dengan akses serial khusus.", "VIP collection with dedicated serial access.") }
            add(c, text(desc, 13.5f, muted), 4)
            val prices = p.optJSONObject("prices") ?: JSONObject()
            val startFrom = plans.map { prices.optLong(it, Long.MAX_VALUE) }.filter { it != Long.MAX_VALUE }.minOrNull() ?: 0L
            add(c, text(l("Mulai dari ", "Starts from ") + money(startFrom), 18f, blueBright, true), 10)
            val row = LinearLayout(activity).apply { orientation=LinearLayout.HORIZONTAL }
            row.addView(subtleButton(l("Preview", "Preview")) { preview(id,p) }, LinearLayout.LayoutParams(0,-2,1f).apply { marginEnd=dp(4) })
            row.addView(button(l("Beli", "Buy now")) { checkout(id,p) }, LinearLayout.LayoutParams(0,-2,1f).apply { marginStart=dp(4) })
            add(c,row,12)
            add(c, subtleButton(l("Sudah punya serial?", "Already have a key?")) { redeem(id, p.optString("name")) }, 6)
            add(list, c, 12)
        }
    }

    private fun preview(id: String, p: JSONObject) {
        val body = column(dp(0), dp(0), dp(0), dp(0)).apply { setBackgroundColor(Color.TRANSPARENT) }
        val urls = images(p)
        if (urls.isNotEmpty()) {
            var index = 0
            val target = photo(urls[0], 270, true)
            body.addView(target)
            if (urls.size > 1) add(body, subtleButton(l("Gambar berikutnya", "Next image")) { index = (index + 1) % urls.size; target.setImageDrawable(null); image(urls[index], target) }, 12)
        }
        add(body, text(p.optString("description"), 14f, muted), 12)
        val dialog = popup(p.optString("name"), l("Detail produk VIP", "VIP product details"), body)
        add(body, button(l("Beli sekarang", "Buy now")) { dialog.dismiss(); checkout(id, p) }, 14)
    }

    private fun checkout(id: String, p: JSONObject) {
        val body = column(dp(0), dp(0), dp(0), dp(0)).apply { setBackgroundColor(Color.TRANSPARENT) }
        val prices = p.optJSONObject("prices") ?: JSONObject()
        add(body, sectionLabel(l("Durasi akses", "Access duration")), 0)
        var selectedPlan = plans.firstOrNull { prices.optLong(it) > 0 } ?: return
        val total = text(money(prices.optLong(selectedPlan)), 25f, blueBright, true)
        val choices = mutableListOf<Pair<String, TextView>>()
        fun refreshPlans() { choices.forEach { (plan, tile) ->
            val chosen = plan == selectedPlan
            tile.background = rounded(if(chosen) surfaceStrong else bg, 12, if(chosen) accent else borderColor)
            tile.setTextColor(if(chosen) blueBright else muted)
            tile.isSelected = chosen
        }; total.text = money(prices.optLong(selectedPlan)) }
        plans.filter { prices.optLong(it) > 0 }.forEach { plan ->
            val tile = text(duration(plan) + "   ·   " + money(prices.optLong(plan)), 14f, white, true).apply {
                setPadding(dp(12),dp(11),dp(12),dp(11))
                setOnClickListener { if(!busy) { selectedPlan=plan; refreshPlans() } }
            }
            choices.add(plan to tile); add(body,tile,5)
        }
        refreshPlans()
        add(body, sectionLabel(l("Total pembayaran", "Total payment")), 10)
        add(body,total,2)
        add(body, sectionLabel(l("Nama pelanggan", "Customer name")), 14)
        val name = field(l("Masukkan nama", "Enter your name"))
        add(body, name, 6)
        add(body, sectionLabel(l("WhatsApp / kontak", "WhatsApp / contact")), 14)
        val contact = field(l("Masukkan nomor aktif", "Enter active number")).apply { inputType=android.text.InputType.TYPE_CLASS_PHONE }
        add(body, contact, 6)
        add(body, text(l("Pesanan akan dibuat terlebih dahulu, lalu QRIS ditampilkan di langkah berikutnya.", "The order will be created first, then the QRIS screen will appear in the next step."), 12f, muted), 12)
        val dialog = popup(p.optString("name"), l("Checkout VIP", "VIP checkout"), body)
        add(body, button(l("Buat pesanan QRIS", "Create QRIS order")) {
            val n = name.text.toString().trim()
            val c = contact.text.toString().trim()
            if (n.length !in 1..80 || !c.replace(Regex("[+ ()-]"), "").matches(Regex("[0-9]{8,15}"))) {
                Toast.makeText(activity, l("Isi nama dan nomor WhatsApp yang valid", "Enter a name and valid WhatsApp number"), Toast.LENGTH_SHORT).show()
                return@button
            }
            val plan = selectedPlan
            work({ api("vipCreateOrder", JSONObject().put("productId", id).put("plan", plan).put("expectedAmount", prices.optLong(plan)).put("name", n).put("contact", c)) }) { o ->
                dialog.dismiss()
                payment(o.optString("id"), o)
            }
        }, 16)
    }

    private fun payment(id: String, o: JSONObject) {
        val body = column(dp(0), dp(0), dp(0), dp(0)).apply { setBackgroundColor(Color.TRANSPARENT) }
        val pay = o.optJSONObject("payment") ?: JSONObject()
        val topRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val meta = column(dp(0), dp(0), dp(8), dp(0)).apply { layoutParams = LinearLayout.LayoutParams(0, -2, 1f) }
        meta.addView(text(o.optString("productName"), 21f, white, true))
        meta.addView(text(id, 11f, muted))
        topRow.addView(meta)
        topRow.addView(chip(l("Menunggu bukti", "Awaiting proof"), amber, Color.rgb(42, 34, 12)))
        body.addView(topRow)
        add(body, text(money(o.optLong("amount")), 30f, blueBright, true), 10)
        add(body, text(duration(o.optString("plan")), 14f, muted), 2)
        val qrWrap = FrameLayout(activity).apply {
            background = rounded(Color.WHITE, 20)
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }
        qrWrap.addView(ImageView(activity).apply {
            setImageResource(R.drawable.vip_qris_ryuza)
            adjustViewBounds = true
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = FrameLayout.LayoutParams(-1, -2)
        })
        add(body, qrWrap, 16)
        add(body, text(l("Penerima: RYUZA OFFICIAL. Periksa nama penerima sebelum membayar.", "Recipient: RYUZA OFFICIAL. Check the recipient before paying."), 13f, muted), 10)
        add(body, text(l("Bayar dengan nominal yang tepat. Setelah transfer, tekan tombol WhatsApp dan kirim bukti pembayaran ke admin.", "Pay the exact amount. After the transfer, press the WhatsApp button and send proof of payment to the admin."), 13f, muted), 4)
        val dialog = popup("QRIS", l("Pembayaran VIP", "VIP payment"), body)
        add(body, button(l("Saya sudah bayar • Kirim ke WhatsApp", "I have paid • Send to WhatsApp"), Color.rgb(30, 109, 88)) {
            work({ api("vipMarkPaid", JSONObject().put("id", id)) }) {
                dialog.dismiss()
                ordersMode = true
                setTabMode(true)
                refresh()
                val number = pay.optString("whatsapp")
                if (number.matches(Regex("[1-9][0-9]{7,14}"))) {
                    val msg = "VIP payment confirmation\nID: $id\nSkin: ${o.optString("productName")}\nDuration: ${duration(o.optString("plan"))}\nTotal: ${money(o.optLong("amount"))}\nCustomer: ${o.optString("name")}\nPlease attach payment proof."
                    whatsapp("https://wa.me/$number?text=" + Uri.encode(msg))
                } else {
                    Toast.makeText(activity, l("Nomor WhatsApp admin belum diatur.", "Admin WhatsApp number is not configured."), Toast.LENGTH_LONG).show()
                }
            }
        }, 18)
    }

    private fun renderOrders(data: JSONObject) {
        list.removeAllViews()
        val all = entries(data).sortedByDescending { it.second.optLong("createdAt") }
        if (all.isEmpty()) add(list, text(l("Belum ada pesanan", "No orders yet"), 14f, muted))
        all.forEach { (id, o) ->
            val c = card()
            add(c, text(o.optString("productName"), 20f, white, true), 0)
            add(c, text(id, 11f, muted), 4)
            add(c, text(duration(o.optString("plan")) + " • " + money(o.optLong("amount")), 15f, blueBright, true), 8)
            val state = o.optString("status")
            val expiry = o.optLong("expiresAt", -1)
            val now = serverNow()
            val stateLabel = when (state) {
                "unpaid" -> l("Belum bayar", "Unpaid")
                "pending" -> l("Menunggu konfirmasi admin", "Awaiting admin confirmation")
                "active" -> if (expiry == 0L) l("Aktif • Selamanya", "Active • Permanent") else if (expiry <= now) l("Masa aktif berakhir", "Expired") else { val minutes = (expiry - now).coerceAtLeast(0L) / 60000L; l("Sisa waktu: ", "Remaining: ") + "${minutes / 1440}d ${(minutes % 1440) / 60}h ${minutes % 60}m" }
                else -> l("Dicabut", "Revoked")
            }
            val stateColor = when (state) {
                "unpaid" -> amber
                "pending" -> blueBright
                "active" -> if(expiry != 0L && expiry <= now) red else green
                else -> red
            }
            add(c, chip(stateLabel, stateColor, surfaceStrong), 10)
            if (state == "unpaid" || state == "pending") add(c, subtleButton(l("Pembayaran / bukti", "Payment / proof")) { payment(id, o) }, 12)
            if (state == "active" && (expiry == 0L || expiry > now)) {
                val key = o.optString("serial")
                add(c, text(key, 12f, white), 12)
                add(c, subtleButton(l("Salin serial", "Copy key")) { (activity.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("VIP key", key)) }, 10)
                add(c, button(l("Verifikasi & unduh", "Verify & download")) { redeem(o.optString("productId"), o.optString("productName"), key) }, 8)
            }
            add(list, c, 12)
        }
    }

    private fun redeem(id: String, name: String, key: String = "") {
        val body = column(dp(0), dp(0), dp(0), dp(0)).apply { setBackgroundColor(Color.TRANSPARENT) }
        add(body, sectionLabel(l("Serial VIP", "VIP serial key")), 0)
        val input = field("VIP serial key")
        input.setText(key)
        add(body, input, 8)
        add(body, text(l("Serial harus cocok dengan skin yang dipilih dan masih aktif.", "The key must match the selected skin and still be active."), 12f, muted), 10)
        val dialog = popup(name, l("Verifikasi dan unduh ZIP", "Verify and download ZIP"), body)
        add(body, button(l("Verifikasi & pasang ZIP", "Verify & install ZIP")) {
            val serial = input.text.toString().trim()
            work({
                val result = api("vipVerify", JSONObject().put("productId", id).put("serial", serial))
                val f = download(result.optString("download"), id, name)
                // Recheck server-side entitlement after download, before handing the ZIP to Shizuku.
                try { api("vipVerify", JSONObject().put("productId", id).put("serial", serial)) }
                catch (e: Exception) { f.delete(); f.parentFile?.delete(); throw e }
                f
            }) { f ->
                dialog.dismiss()
                install(f)
            }
        }, 16)
    }

    private fun downloadError(e: VipZipDownload.Failure): String = when (e.code) {
        "VIP_HTTP" -> when(e.status) {
            401, 403 -> l("Host file menolak akses (HTTP ${e.status}). Admin perlu memperbarui link ZIP.", "File host denied access (HTTP ${e.status}). Ask admin to update the ZIP link.")
            404, 410 -> l("File VIP tidak ditemukan (HTTP ${e.status}). Hubungi admin.", "VIP file not found (HTTP ${e.status}). Contact admin.")
            else -> l("Host unduhan gagal (HTTP ${e.status}). Coba lagi atau hubungi admin.", "Download host failed (HTTP ${e.status}). Retry or contact admin.")
        }
        "VIP_NOT_ZIP" -> l("Link membuka halaman web atau bukan file ZIP. Admin harus memasukkan link unduhan ZIP asli.", "The link opens a web page or is not a ZIP. Admin must provide the actual ZIP download link.")
        "VIP_REDIRECT_LIMIT", "VIP_REDIRECT_INVALID" -> l("Pengalihan link bermasalah. Hubungi admin.", "Invalid or excessive download redirects. Contact admin.")
        "VIP_LINK_INVALID" -> l("Link harus HTTPS yang valid tanpa kredensial. Hubungi admin.", "A valid HTTPS link without credentials is required. Contact admin.")
        "VIP_ZIP_TOO_LARGE" -> l("File ZIP melebihi batas 512 MB.", "ZIP exceeds the 512 MB limit.")
        "VIP_ZIP_EXPANDED_TOO_LARGE" -> l("Isi ZIP melebihi batas 2 GB setelah ekstraksi.", "Uncompressed ZIP exceeds the 2 GB limit.")
        "VIP_ZIP_TOO_MANY_ENTRIES" -> l("ZIP berisi lebih dari 100.000 item.", "ZIP contains more than 100,000 entries.")
        "VIP_DOWNLOAD_INCOMPLETE", "VIP_ZIP_CORRUPT" -> l("ZIP rusak atau unduhan belum lengkap. Coba lagi.", "ZIP is corrupt or download incomplete. Retry.")
        else -> l("Gagal menyimpan file ZIP. Periksa penyimpanan.", "Unable to save ZIP. Check storage.")
    }

    private fun download(link: String, id: String, name: String): File {
        val dir = File(File(activity.cacheDir, "vip-zips"), java.util.UUID.randomUUID().toString())
        require(dir.mkdirs()) { l("Folder unduhan gagal dibuat.", "Cannot create download folder.") }
        val safe = name.replace(Regex("[^A-Za-z0-9._-]"), "_").take(70)
        val safeId = id.replace(Regex("[^A-Za-z0-9_-]"), "_").take(40)
        val file = File(dir, "VIP_${safeId}_${safe}.zip")
        val inline = dialogStatus
        try {
            VipZipDownload.fetch(link, file, progress = { received, total ->
                main.post {
                    if (!closed && busy && dialogStatus === inline) {
                        val bytes = String.format(Locale.US, "%.1f MB", received / 1048576.0)
                        val amount = if (total > 0) "${(received * 100 / total).coerceIn(0, 100)}% · $bytes" else bytes
                        inline?.text = l("Mengunduh ZIP… ", "Downloading ZIP… ") + amount
                    }
                }
            }, verifying = {
                main.post {
                    if (!closed && busy && dialogStatus === inline) inline?.text = l("Memeriksa integritas CRC ZIP…", "Checking ZIP CRC integrity…")
                }
            })
            return file
        } finally { if (!file.exists()) dir.delete() }
    }
}
