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
import java.net.HttpURLConnection
import java.net.URL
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
    private val allowed: () -> Boolean
) {
    private val blue = Color.rgb(106, 163, 255)
    private val blueBright = Color.rgb(138, 194, 255)
    private val bg = Color.rgb(5, 10, 18)
    private val surface = Color.rgb(10, 19, 32)
    private val surfaceSoft = Color.rgb(16, 29, 46)
    private val surfaceStrong = Color.rgb(20, 38, 63)
    private val muted = Color.rgb(157, 175, 198)
    private val white = Color.rgb(245, 249, 255)
    private val green = Color.rgb(118, 237, 185)
    private val amber = Color.rgb(255, 206, 104)
    private val red = Color.rgb(255, 129, 129)
    private val main = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor()
    private val content = column(dp(18), dp(18), dp(18), dp(28))
    val view = ScrollView(activity).apply { setBackgroundColor(bg); isFillViewport = true; addView(content) }
    private val list = column()
    private val status = text("", 12f, muted)
    private lateinit var catalogTab: TextView
    private lateinit var ordersTab: TextView
    private var busy = false
    private var closed = false
    private var ordersMode = false
    private var lastSnapshot = ""
    private var lastMode: Boolean? = null
    private val poll = object : Runnable { override fun run() { if (closed) return; if (view.isShown && activity.hasWindowFocus() && allowed()) refresh(); main.postDelayed(this, 20000L) } }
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
    private fun button(s: String, fill: Int = Color.rgb(35, 83, 163), action: () -> Unit) = Button(activity).apply {
        text = s
        isAllCaps = false
        textSize = 15f
        setTypeface(null, Typeface.BOLD)
        setTextColor(white)
        background = rounded(fill, 18, Color.argb(90, 255, 255, 255), 1)
        minHeight = dp(48)
        setPadding(dp(14), dp(10), dp(14), dp(10))
        elevation = dp(1).toFloat()
        setOnClickListener { if (!busy && allowed()) action() }
    }
    private fun subtleButton(s: String, action: () -> Unit) = button(s, Color.rgb(22, 41, 68), action)
    private fun add(parent: LinearLayout, child: View, top: Int = 8) {
        parent.addView(child, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(top) })
    }
    private fun card() = column(dp(14), dp(14), dp(14), dp(14)).apply { background = rounded(surfaceSoft, 22, Color.rgb(32, 69, 115), 1) }
    private fun money(n: Long) = "Rp" + String.format(Locale("id", "ID"), "%,d", n)
    private fun duration(p: String) = if (p == "permanent") l("Selamanya", "Permanent") else "$p " + l("hari", "days")
    private fun entries(o: JSONObject) = o.keys().asSequence().toList().mapNotNull { k -> o.optJSONObject(k)?.let { k to it } }
    private fun photo(url: String, height: Int, fit: Boolean = false) = ImageView(activity).apply {
        layoutParams = LinearLayout.LayoutParams(-1, dp(height))
        scaleType = if (fit) ImageView.ScaleType.FIT_CENTER else ImageView.ScaleType.CENTER_CROP
        adjustViewBounds = fit
        background = rounded(Color.rgb(14, 23, 37), 18, Color.rgb(32, 69, 115), 1)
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
        background = rounded(surfaceStrong, 16, Color.rgb(44, 85, 135), 1)
        setPadding(dp(14), dp(13), dp(14), dp(13))
    }
    private fun sectionLabel(title: String) = text(title, 12f, muted, true).apply { alpha = 0.95f }
    private fun chip(label: String, color: Int = blueBright, fill: Int = Color.rgb(17, 33, 54)) = TextView(activity).apply {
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
            background = rounded(surface, 24, Color.rgb(38, 78, 130), 1)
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
            background = rounded(surfaceStrong, 14, Color.rgb(45, 82, 127), 1)
            setPadding(dp(13), dp(10), dp(13), dp(10))
            setOnClickListener { (tag as? AlertDialog)?.dismiss() }
        })
        sheet.addView(header)
        sheet.addView(divider(), LinearLayout.LayoutParams(-1, dp(1)).apply { topMargin = dp(12); bottomMargin = dp(10) })
        sheet.addView(ScrollView(activity).apply { isFillViewport = true; addView(body) }, LinearLayout.LayoutParams(-1, -2))
        shell.addView(sheet)
        val dialog = AlertDialog.Builder(activity).setView(shell).create()
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.show()
        (header.getChildAt(1) as? TextView)?.tag = dialog
        return dialog
    }
    private fun styleTab(tab: TextView, active: Boolean) {
        tab.background = rounded(if (active) Color.rgb(29, 73, 141) else surfaceStrong, 18, Color.rgb(42, 84, 137), 1)
        tab.setTextColor(if (active) white else muted)
        tab.alpha = if (active) 1f else 0.92f
    }
    private fun setTabMode(mode: Boolean) {
        ordersMode = mode
        styleTab(catalogTab, !mode)
        styleTab(ordersTab, mode)
    }
    private fun <T> work(task: () -> T, done: (T) -> Unit) {
        if (busy || closed || !allowed()) return
        busy = true
        status.text = l("Memuat…", "Working…")
        worker.execute {
            val result = runCatching(task)
            main.post {
                busy = false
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
                        raw.contains("Download must be a direct HTTPS ZIP", true) -> raw
                        else -> raw
                    }
                    status.text = pretty
                    Toast.makeText(activity, pretty, Toast.LENGTH_LONG).show()
                })
            }
        }
    }

    init {
        add(content, text("VIP ARSENAL", 30f, blueBright, true), 2)
        add(content, text(l("Koleksi eksklusif • Pembayaran QRIS", "Exclusive collection • QRIS payments"), 14f, muted), 4)
        val switcher = LinearLayout(activity).apply {
            orientation = LinearLayout.HORIZONTAL
            background = rounded(surface, 22, Color.rgb(35, 73, 117), 1)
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

    fun close() { closed = true; main.removeCallbacksAndMessages(null); worker.shutdownNow() }
    fun refresh() {
        val mode = ordersMode
        work({ read(if (mode) "orders" else "vipCatalog") }) { data ->
            val snapshot = data.toString()
            if (mode || mode != lastMode || snapshot != lastSnapshot) {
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
            add(c, chip(l("VIP Exclusive", "VIP Exclusive"), blueBright, Color.rgb(14, 29, 48)), 10)
            add(c, text(p.optString("name"), 22f, white, true), 10)
            val desc = p.optString("description").ifBlank { l("Koleksi VIP dengan akses serial khusus.", "VIP collection with dedicated serial access.") }
            add(c, text(desc, 13.5f, muted), 4)
            val prices = p.optJSONObject("prices") ?: JSONObject()
            val startFrom = plans.map { prices.optLong(it, Long.MAX_VALUE) }.filter { it != Long.MAX_VALUE }.minOrNull() ?: 0L
            add(c, text(l("Mulai dari ", "Starts from ") + money(startFrom), 18f, blueBright, true), 10)
            add(c, button(l("Preview skin", "Preview skin")) { preview(id, p) }, 12)
            add(c, button(l("Beli sekarang", "Buy now"), Color.rgb(31, 96, 176)) { checkout(id, p) }, 8)
            add(c, subtleButton(l("Verifikasi serial VIP", "Verify VIP key")) { redeem(id, p.optString("name")) }, 8)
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
        val selector = Spinner(activity).apply {
            adapter = ArrayAdapter(activity, android.R.layout.simple_spinner_dropdown_item, plans.map { duration(it) + " • " + money(prices.optLong(it)) })
            background = rounded(surfaceStrong, 16, Color.rgb(44, 85, 135), 1)
            setPadding(dp(10), dp(4), dp(10), dp(4))
        }
        add(body, selector, 6)
        add(body, sectionLabel(l("Nama pelanggan", "Customer name")), 14)
        val name = field(l("Masukkan nama", "Enter your name"))
        add(body, name, 6)
        add(body, sectionLabel(l("WhatsApp / kontak", "WhatsApp / contact")), 14)
        val contact = field(l("Masukkan nomor aktif", "Enter active number"))
        add(body, contact, 6)
        add(body, text(l("Pesanan akan dibuat terlebih dahulu, lalu QRIS ditampilkan di langkah berikutnya.", "The order will be created first, then the QRIS screen will appear in the next step."), 12f, muted), 12)
        val dialog = popup(p.optString("name"), l("Checkout VIP", "VIP checkout"), body)
        add(body, button(l("Buat pesanan QRIS", "Create QRIS order")) {
            val n = name.text.toString().trim()
            val c = contact.text.toString().trim()
            if (n.isEmpty() || c.isEmpty()) {
                Toast.makeText(activity, l("Isi nama dan kontak", "Enter name and contact"), Toast.LENGTH_SHORT).show()
                return@button
            }
            val plan = plans[selector.selectedItemPosition.coerceIn(0, 4)]
            work({ api("vipCreateOrder", JSONObject().put("productId", id).put("plan", plan).put("name", n).put("contact", c)) }) { o ->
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
            val stateLabel = when (state) {
                "unpaid" -> l("Belum bayar", "Unpaid")
                "pending" -> l("Menunggu konfirmasi admin", "Awaiting admin confirmation")
                "active" -> if (expiry == 0L) l("Aktif • Selamanya", "Active • Permanent") else if (expiry <= System.currentTimeMillis()) l("Masa aktif berakhir", "Expired") else { val minutes = (expiry - System.currentTimeMillis()).coerceAtLeast(0L) / 60000L; l("Sisa waktu: ", "Remaining: ") + "${minutes / 1440}d ${(minutes % 1440) / 60}h ${minutes % 60}m" }
                else -> l("Dicabut", "Revoked")
            }
            val stateColor = when (state) {
                "unpaid" -> amber
                "pending" -> blueBright
                "active" -> if(expiry != 0L && expiry <= System.currentTimeMillis()) red else green
                else -> red
            }
            add(c, chip(stateLabel, stateColor, Color.rgb(16, 28, 44)), 10)
            if (state == "unpaid" || state == "pending") add(c, subtleButton(l("Pembayaran / bukti", "Payment / proof")) { payment(id, o) }, 12)
            if (state == "active") {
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
            work({ val result = api("vipVerify", JSONObject().put("productId", id).put("serial", serial)); download(result.optString("download"), id, name) }) { f ->
                dialog.dismiss()
                install(f)
            }
        }, 16)
    }

    private fun download(link: String, id: String, name: String): File {
        require(link.startsWith("https://")) { "HTTPS download required" }
        val dir = File(File(activity.cacheDir, "vip-zips"), java.util.UUID.randomUUID().toString()).apply { mkdirs() }
        val safe = name.replace(Regex("[^A-Za-z0-9._-]"), "_").take(70)
        val file = File(dir, "VIP_${id.take(40)}_${safe}.zip")
        val part = File(dir, file.name + ".part")
        var con: HttpURLConnection? = null
        try {
            val c = URL(link).openConnection() as HttpURLConnection
            con = c
            c.instanceFollowRedirects = false
            c.connectTimeout = 15000
            c.readTimeout = 30000
            require(c.responseCode == 200) { "Download must be a direct HTTPS ZIP (no redirects)" }
            c.inputStream.use { src ->
                part.outputStream().use { out ->
                    val buf = ByteArray(65536)
                    var total = 0L
                    while (true) {
                        val n = src.read(buf)
                        if (n < 0) break
                        total += n
                        require(total <= 512L * 1024 * 1024) { "ZIP exceeds 512 MB" }
                        out.write(buf, 0, n)
                    }
                }
            }
            java.util.zip.ZipFile(part).use { require(it.size() > 0) { "Empty ZIP" } }
            require(part.renameTo(file)) { "Cannot save ZIP" }
            return file
        } finally {
            con?.disconnect()
            part.delete()
            if (!file.exists()) dir.delete()
        }
    }
}
