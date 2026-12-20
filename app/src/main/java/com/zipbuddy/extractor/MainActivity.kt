package com.zipbuddy.extractor

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.provider.OpenableColumns
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.HapticFeedbackConstants
import android.view.animation.DecelerateInterpolator
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject
import rikka.shizuku.Shizuku
import java.net.HttpURLConnection
import java.net.URL
import java.text.DateFormat
import java.util.Date

class MainActivity : Activity() {
    private val pickZip = 10
    private val permissionRequest = 200
    private val notificationRequest = 301
    private val destination = "/storage/emulated/0/Android/data/com.mobile.legends/files/dragon2017/assets"
    private val prefs by lazy { getSharedPreferences("zipbuddy_data", MODE_PRIVATE) }
    private var zipUri: Uri? = null
    private var zipName = "Belum ada file dipilih"
    private var extractService: IExtractService? = null
    private var isBinding = false
    private var pendingScan = false
    private val selectedFolders = linkedSetOf<String>()
    private var isExtracting = false
    private var pendingNotification: Pair<String, String>? = null
    private var previewInProgress = false
    private var selectedPage = 0
    private val pageViews = mutableListOf<View>()
    private val navItems = mutableListOf<LinearLayout>()
    private lateinit var pageHost: FrameLayout
    private lateinit var historyStatText: TextView
    private lateinit var errorStatText: TextView
    private lateinit var storageStatusText: TextView

    private lateinit var statusText: TextView
    private lateinit var zipNameText: TextView
    private lateinit var scanButton: Button
    private lateinit var extractButton: Button
    private lateinit var progressBar: ProgressBar
    private lateinit var progressText: TextView
    private lateinit var progressCard: LinearLayout
    private lateinit var folderContainer: LinearLayout
    private lateinit var folderCard: LinearLayout
    private lateinit var historyContainer: LinearLayout
    private lateinit var errorContainer: LinearLayout
    private lateinit var validatorText: TextView
    private lateinit var folderSummary: TextView

    private val permissionListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == permissionRequest) {
            if (grantResult == PackageManager.PERMISSION_GRANTED) bindExtractService()
            else setStatus("Izin Shizuku ditolak. Izinkan Ryuza Official Script di aplikasi Shizuku.", false)
        }
    }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            extractService = IExtractService.Stub.asInterface(binder)
            isBinding = false
            runOnUiThread {
                setStatus("Shizuku terhubung • siap memindai", true)
                if (pendingScan) { pendingScan = false; scanZip() }
            }
        }
        override fun onServiceDisconnected(name: ComponentName?) {
            extractService = null
            isBinding = false
            runOnUiThread { setStatus("Koneksi Shizuku terputus", false) }
        }
    }

    private val serviceArgs by lazy {
        Shizuku.UserServiceArgs(ComponentName(packageName, ExtractUserService::class.java.name))
            .daemon(false).processNameSuffix("zipbuddy_extract").debuggable(false).version(10)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Shizuku.addRequestPermissionResultListener(permissionListener)
        createNotificationChannel()
        buildUi()
        renderHistory()
        renderErrors()
        showSupportDialog()
    }

    override fun onDestroy() {
        Shizuku.removeRequestPermissionResultListener(permissionListener)
        try { Shizuku.unbindUserService(serviceArgs, serviceConnection, false) } catch (_: Exception) { }
        super.onDestroy()
    }

    private fun buildUi() {
        window.statusBarColor = Color.rgb(9, 12, 27)
        window.navigationBarColor = Color.rgb(9, 12, 27)
        window.decorView.systemUiVisibility = 0

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(9, 12, 27))
        }
        pageHost = FrameLayout(this).apply { setBackgroundColor(Color.rgb(9, 12, 27)) }
        root.addView(pageHost, LinearLayout.LayoutParams(-1, 0, 1f))

        val pages = listOf(createHomePage(), createScannerPage(), createHistoryPage(), createSettingsPage())
        pages.forEachIndexed { index, page ->
            page.visibility = if (index == 0) View.VISIBLE else View.GONE
            page.alpha = if (index == 0) 1f else 0f
            pageHost.addView(page, FrameLayout.LayoutParams(-1, -1))
            pageViews.add(page)
        }
        root.addView(createBottomNavigation(), LinearLayout.LayoutParams(-1, -2))
        setContentView(root)
        updateHomeStats()
        updateNavigationSelection()
    }

    private fun pageScroll(content: LinearLayout): ScrollView = ScrollView(this).apply {
        isFillViewport = true
        overScrollMode = View.OVER_SCROLL_NEVER
        setBackgroundColor(Color.rgb(9, 12, 27))
        addView(content)
    }

    private fun pageContent(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(19), dp(20), dp(19), dp(26))
    }

    private fun addPageHeader(content: LinearLayout, eyebrow: String, title: String, subtitle: String) {
        content.addView(label(eyebrow, 10f, Color.rgb(169, 145, 255), true).apply { letterSpacing = 0.14f })
        content.addView(label(title, 27f, Color.WHITE, true).apply { setPadding(0, dp(4), 0, dp(5)) })
        content.addView(label(subtitle, 12f, Color.rgb(153, 165, 196), false))
    }

    private fun brandHeader(): LinearLayout {
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val mark = TextView(this).apply {
            text = "R"; textSize = 22f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(137, 103, 255), Color.rgb(79, 54, 174))).apply { cornerRadius = dp(15).toFloat() }
            elevation = dp(5).toFloat()
        }
        header.addView(mark, LinearLayout.LayoutParams(dp(46), dp(46)))
        val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(11), 0, 0, 0) }
        texts.addView(label("RYUZA OFFICIAL", 13f, Color.WHITE, true))
        texts.addView(label("SCRIPT  •  NEBULA EDITION", 9f, Color.rgb(153, 165, 196), true))
        header.addView(texts, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(pill("PREMIUM", Color.rgb(42, 34, 81), Color.rgb(201, 185, 255)))
        return header
    }

    private fun createHomePage(): View {
        val content = pageContent()
        content.addView(brandHeader())

        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(19), dp(20), dp(19), dp(18))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(65, 48, 137), Color.rgb(35, 32, 78), Color.rgb(23, 29, 54))).apply {
                cornerRadius = dp(25).toFloat()
                setStroke(dp(1), Color.rgb(104, 85, 176))
            }
            elevation = dp(4).toFloat()
        }
        hero.addView(label("ASSET MANAGEMENT SYSTEM", 9f, Color.rgb(213, 202, 255), true).apply { letterSpacing = 0.16f })
        hero.addView(label("Make your assets\nready to use.", 27f, Color.WHITE, true).apply { setPadding(0, dp(9), 0, dp(7)) })
        hero.addView(label("Deteksi folder ZIP dan ekstrak asset Mobile Legends dengan satu alur yang praktis.", 12f, Color.rgb(211, 209, 238), false))
        val heroButton = primaryButton("BUKA SMART SCANNER  →") {
            selectPage(1)
            if (zipUri == null) chooseZip()
        }
        hero.addView(heroButton, params(top = 17))
        content.addView(hero, params(top = 23))

        val statusCard = card()
        val statusRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val statusDot = TextView(this).apply { text = "●"; textSize = 13f; setTextColor(Color.rgb(87, 220, 163)) }
        statusRow.addView(statusDot)
        statusText = label("Memeriksa koneksi Shizuku…", 12f, Color.rgb(225, 230, 248), true).apply { setPadding(dp(9), 0, 0, 0) }
        statusRow.addView(statusText)
        statusCard.addView(statusRow)
        content.addView(statusCard, params(top = 13))

        val stats = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val historyCard = card().apply {
            addView(label("TOTAL EKSTRAK", 9f, Color.rgb(157, 169, 199), true))
            historyStatText = label("0", 25f, Color.WHITE, true).apply { setPadding(0, dp(4), 0, 0) }
            addView(historyStatText)
            addView(label("Riwayat tersimpan", 10f, Color.rgb(157, 169, 199), false))
        }
        val errorCard = card().apply {
            addView(label("ERROR TERCATAT", 9f, Color.rgb(157, 169, 199), true))
            errorStatText = label("0", 25f, Color.rgb(255, 177, 164), true).apply { setPadding(0, dp(4), 0, 0) }
            addView(errorStatText)
            addView(label("Laporan masalah", 10f, Color.rgb(157, 169, 199), false))
        }
        stats.addView(historyCard, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(6) })
        stats.addView(errorCard, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(6) })
        content.addView(stats, params(top = 12))

        val quickCard = card()
        quickCard.addView(sectionTitle("QUICK ACCESS"))
        quickCard.addView(makeSecondaryButton("◷   LIHAT RIWAYAT EKSTRAK") { selectPage(2) }, params(top = 10))
        quickCard.addView(makeSecondaryButton("⚙   PENGATURAN APLIKASI") { selectPage(3) }, params(top = 8))
        content.addView(quickCard, params(top = 12))

        content.addView(label("RYUZA OFFICIAL SCRIPT  •  NEBULA X", 9f, Color.rgb(101, 115, 151), true).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(22), 0, dp(5))
        })
        return pageScroll(content)
    }

    private fun createScannerPage(): View {
        val content = pageContent()
        addPageHeader(content, "NEBULA SCANNER", "Asset Scanner", "Pilih ZIP, tinjau folder yang ditemukan, lalu ekstrak dengan aman.")

        val chooseCard = card()
        chooseCard.addView(sectionTitle("01  •  PILIH FILE ZIP"))
        zipNameText = label(zipName, 13f, Color.WHITE, true).apply { setPadding(0, dp(12), 0, dp(12)) }
        chooseCard.addView(zipNameText)
        scanButton = primaryButton("PILIH ZIP & MULAI SCAN") { chooseZip() }
        chooseCard.addView(scanButton, params())
        content.addView(chooseCard, params(top = 17))

        validatorText = label("ZIP Validator akan memeriksa struktur arsip setelah file dipilih.", 12f, Color.rgb(167, 178, 204), false)
        val validatorCard = card()
        validatorCard.addView(sectionTitle("02  •  ZIP VALIDATOR"))
        validatorCard.addView(validatorText.apply { setPadding(0, dp(9), 0, 0) })
        content.addView(validatorCard, params(top = 12))

        folderCard = card()
        folderCard.addView(sectionTitle("03  •  FOLDER PREVIEW"))
        folderSummary = label("Belum ada hasil scan. Pilih ZIP untuk mendeteksi folder asset.", 12f, Color.rgb(167, 178, 204), false)
        folderCard.addView(folderSummary.apply { setPadding(0, dp(9), 0, dp(6)) })
        folderContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        folderCard.addView(folderContainer)
        extractButton = primaryButton("PREVIEW & EKSTRAK  →") { previewAndConfirmExtraction() }
        extractButton.isEnabled = false
        folderCard.addView(extractButton, params(top = 12))
        content.addView(folderCard, params(top = 12))

        progressCard = card()
        progressCard.addView(sectionTitle("04  •  LIVE EXTRACTION"))
        progressText = label("Menunggu proses ekstraksi…", 12f, Color.rgb(193, 202, 225), false)
        progressCard.addView(progressText.apply { setPadding(0, dp(10), 0, dp(10)) })
        progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100; progress = 0
            progressTintList = android.content.res.ColorStateList.valueOf(Color.rgb(151, 112, 255))
            progressBackgroundTintList = android.content.res.ColorStateList.valueOf(Color.rgb(55, 63, 91))
        }
        progressCard.addView(progressBar, params())
        content.addView(progressCard, params(top = 12))

        storageStatusText = label("Storage Checker akan menghitung ruang tersedia saat preview ekstraksi.", 11f, Color.rgb(169, 179, 204), false)
        val storageCard = card()
        storageCard.addView(sectionTitle("05  •  STORAGE CHECKER"))
        storageCard.addView(storageStatusText.apply { setPadding(0, dp(8), 0, 0) })
        content.addView(storageCard, params(top = 12))

        content.addView(label("TARGET OTOMATIS", 9f, Color.rgb(169, 145, 255), true).apply { setPadding(0, dp(17), 0, dp(5)) })
        content.addView(label(destination, 10f, Color.rgb(181, 192, 217), false))
        return pageScroll(content)
    }

    private fun createHistoryPage(): View {
        val content = pageContent()
        addPageHeader(content, "YOUR ACTIVITY", "Extraction History", "Riwayat proses ekstraksi dan laporan error tersimpan di perangkat.")
        val historyCard = card()
        val historyHeader = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        historyHeader.addView(sectionTitle("RIWAYAT EKSTRAK"), LinearLayout.LayoutParams(0, -2, 1f))
        historyHeader.addView(smallAction("HAPUS") { prefs.edit().remove("history").apply(); renderHistory() })
        historyCard.addView(historyHeader)
        historyContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        historyCard.addView(historyContainer)
        content.addView(historyCard, params(top = 17))

        val errorCard = card()
        val errorHeader = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        errorHeader.addView(sectionTitle("ERROR REPORT"), LinearLayout.LayoutParams(0, -2, 1f))
        errorHeader.addView(smallAction("HAPUS") { prefs.edit().remove("errors").apply(); renderErrors() })
        errorCard.addView(errorHeader)
        errorContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        errorCard.addView(errorContainer)
        content.addView(errorCard, params(top = 12))
        return pageScroll(content)
    }

    private fun createSettingsPage(): View {
        val content = pageContent()
        addPageHeader(content, "PERSONALIZE", "Settings", "Atur pengalaman penggunaan Ryuza Official Script.")

        val appearanceCard = card()
        appearanceCard.addView(sectionTitle("NEBULA EXPERIENCE"))
        appearanceCard.addView(label("Tema Nebula Purple • Smooth transitions • Bottom navigation", 12f, Color.rgb(212, 218, 239), false).apply { setPadding(0, dp(10), 0, dp(12)) })
        val hapticRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val hapticLabel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        hapticLabel.addView(label("Haptic Feedback", 13f, Color.WHITE, true))
        hapticLabel.addView(label("Getaran ringan saat tombol ditekan", 10f, Color.rgb(151, 165, 197), false))
        hapticRow.addView(hapticLabel, LinearLayout.LayoutParams(0, -2, 1f))
        val hapticSwitch = Switch(this).apply {
            isChecked = prefs.getBoolean("haptic_enabled", true)
            thumbTintList = android.content.res.ColorStateList.valueOf(Color.rgb(218, 207, 255))
            trackTintList = android.content.res.ColorStateList.valueOf(Color.rgb(100, 79, 172))
            setOnCheckedChangeListener { button, checked ->
                prefs.edit().putBoolean("haptic_enabled", checked).apply()
                if (checked) tapFeedback(button)
            }
        }
        hapticRow.addView(hapticSwitch)
        appearanceCard.addView(hapticRow)
        content.addView(appearanceCard, params(top = 17))

        val accessCard = card()
        accessCard.addView(sectionTitle("SHIZUKU CONNECTION"))
        accessCard.addView(label("Shizuku diperlukan untuk mengakses folder Android/data dan menulis asset ke lokasi tujuan.", 11f, Color.rgb(175, 187, 213), false).apply { setPadding(0, dp(9), 0, dp(10)) })
        accessCard.addView(makeSecondaryButton("CEK / HUBUNGKAN SHIZUKU") { checkShizuku() })
        content.addView(accessCard, params(top = 12))

        val storageCard = card()
        storageCard.addView(sectionTitle("STORAGE DESTINATION"))
        storageCard.addView(label(destination, 10f, Color.WHITE, false).apply { setPadding(0, dp(9), 0, dp(7)) })
        storageCard.addView(label("Kapasitas ruang tujuan akan diperiksa sebelum proses ekstraksi.", 10f, Color.rgb(151, 165, 197), false))
        content.addView(storageCard, params(top = 12))

        val supportCard = card()
        supportCard.addView(sectionTitle("SUPPORT & ABOUT"))
        supportCard.addView(label("Terima kasih telah menggunakan Ryuza Official Script.", 11f, Color.rgb(175, 187, 213), false).apply { setPadding(0, dp(9), 0, dp(10)) })
        supportCard.addView(makeSecondaryButton("♡   SUPPORT RYUZA OFFICIAL") { showSupportDialog() })
        supportCard.addView(label("RYUZA OFFICIAL SCRIPT  •  NEBULA EDITION", 9f, Color.rgb(114, 128, 164), true).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(15), 0, 0)
        })
        content.addView(supportCard, params(top = 12))
        return pageScroll(content)
    }

    private fun createBottomNavigation(): View {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(dp(7), dp(7), dp(7), dp(8))
            background = GradientDrawable().apply {
                setColor(Color.rgb(17, 22, 42))
                setCornerRadii(floatArrayOf(dp(18).toFloat(), dp(18).toFloat(), dp(18).toFloat(), dp(18).toFloat(), 0f, 0f, 0f, 0f))
                setStroke(dp(1), Color.rgb(39, 47, 76))
            }
        }
        val items = listOf("⌂" to "HOME", "⌕" to "SCANNER", "↶" to "HISTORY", "⚙" to "SETTINGS")
        items.forEachIndexed { index, pair ->
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(3), dp(5), dp(3), dp(4))
                isClickable = true
                isFocusable = true
                setOnClickListener { tapFeedback(this); selectPage(index) }
            }
            item.addView(label(pair.first, 21f, Color.rgb(145, 157, 187), true).apply { gravity = Gravity.CENTER })
            item.addView(label(pair.second, 8f, Color.rgb(145, 157, 187), true).apply { gravity = Gravity.CENTER; setPadding(0, dp(2), 0, 0) })
            bar.addView(item, LinearLayout.LayoutParams(0, -2, 1f))
            navItems.add(item)
        }
        return bar
    }

    private fun selectPage(index: Int) {
        if (index !in pageViews.indices) return
        selectedPage = index
        pageViews.forEachIndexed { i, view ->
            if (i == index) {
                view.visibility = View.VISIBLE
                view.alpha = 0f
                view.translationY = dp(8).toFloat()
                view.animate().alpha(1f).translationY(0f).setDuration(210)
                    .setInterpolator(DecelerateInterpolator()).start()
            } else {
                view.animate().cancel()
                view.visibility = View.GONE
                view.alpha = 1f
                view.translationY = 0f
            }
        }
        updateNavigationSelection()
    }

    private fun updateNavigationSelection() {
        navItems.forEachIndexed { index, item ->
            val selected = index == selectedPage
            item.background = if (selected) rounded(Color.rgb(43, 34, 82), 14) else null
            val icon = item.getChildAt(0) as TextView
            val caption = item.getChildAt(1) as TextView
            icon.setTextColor(if (selected) Color.rgb(194, 170, 255) else Color.rgb(125, 139, 172))
            caption.setTextColor(if (selected) Color.rgb(208, 192, 255) else Color.rgb(125, 139, 172))
        }
    }

    private fun updateHomeStats() {
        if (::historyStatText.isInitialized) historyStatText.text = JSONArray(prefs.getString("history", "[]")).length().toString()
        if (::errorStatText.isInitialized) errorStatText.text = JSONArray(prefs.getString("errors", "[]")).length().toString()
    }

    private fun tapFeedback(view: View?) {
        if (!prefs.getBoolean("haptic_enabled", true)) return
        view?.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    }

    private fun scanZip() {
        val source = zipUri ?: return
        val service = extractService
        if (service == null) { pendingScan = true; checkShizuku(); return }
        scanButton.isEnabled = false
        extractButton.isEnabled = false
        setStatus("Memindai folder dan memvalidasi ZIP…", true)
        validatorText.text = "Sedang memeriksa struktur arsip, folder, dan file ZIP…"
        Thread {
            var pfd: ParcelFileDescriptor? = null
            try {
                pfd = contentResolver.openFileDescriptor(source, "r") ?: throw IllegalStateException("File ZIP tidak dapat dibuka")
                val result = JSONObject(service.scan(pfd))
                    runOnUiThread {
                    renderScan(result)
                    scanButton.isEnabled = true
                    setStatus("Scan selesai • ${result.optInt("totalFiles")} file asset ditemukan", true)
                }
            } catch (e: Exception) {
                val message = e.message ?: "Format ZIP tidak dikenali"
                runOnUiThread {
                    validatorText.text = "ZIP tidak valid / gagal dibaca: $message"
                    folderSummary.text = "Tidak ada folder yang bisa dipilih."
                    folderContainer.removeAllViews(); extractButton.isEnabled = false
                    addError("Validasi ZIP", message)
                    scanButton.isEnabled = true
                    setStatus("Validasi ZIP gagal", false)
                }
            } finally { try { pfd?.close() } catch (_: Exception) { } }
        }.start()
    }

    private fun renderScan(result: JSONObject) {
        val total = result.optInt("totalFiles")
        val folders = result.optJSONArray("folders") ?: JSONArray()
        val unknown = result.optInt("unknownSizes")
        validatorText.text = if (total > 0) "✓ ZIP terbaca • ${result.optInt("entries")} item diperiksa • $total file asset ditemukan" else "ZIP terbaca, tetapi folder asset yang didukung tidak ditemukan."
        folderSummary.text = if (total > 0) "$total file ditemukan • pilih folder yang ingin diekstrak:" else "Folder Art, Audio, UI, atau pack gabungan tidak ditemukan."
        folderContainer.removeAllViews(); selectedFolders.clear()
        for (i in 0 until folders.length()) {
            val item = folders.getJSONObject(i)
            val name = item.getString("name")
            val count = item.optInt("count")
            val bytes = item.optLong("bytes")
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(11), dp(8), dp(11), dp(8)); background = rounded(Color.rgb(25, 32, 57), 13)
            }
            val check = CheckBox(this).apply {
                text = "$name  •  $count file${if (bytes > 0) "  •  ${formatBytes(bytes)}" else ""}"
                textSize = 12f; setTextColor(Color.WHITE); buttonTintList = android.content.res.ColorStateList.valueOf(Color.rgb(157, 135, 255))
                isChecked = true
                setOnCheckedChangeListener { button, checked ->
                    tapFeedback(button)
                    if (checked) selectedFolders.add(name) else selectedFolders.remove(name)
                    extractButton.isEnabled = selectedFolders.isNotEmpty() && !isExtracting
                }
            }
            selectedFolders.add(name)
            row.addView(check, LinearLayout.LayoutParams(-1, -2))
            folderContainer.addView(row, params(top = 6))
        }
        if (unknown > 0) folderSummary.text = folderSummary.text.toString() + "\nSebagian ukuran file tidak tersedia dari metadata ZIP."
        extractButton.isEnabled = selectedFolders.isNotEmpty()
        if (total == 0) {
            folderContainer.addView(label("Tidak ditemukan folder target. Coba ZIP lain.", 12f, Color.rgb(255, 179, 128), false))
        }
    }

    private fun previewAndConfirmExtraction() {
        val source = zipUri ?: run { setStatus("Pilih file ZIP terlebih dahulu.", false); return }
        val service = extractService ?: run { checkShizuku(); return }
        if (selectedFolders.isEmpty()) { setStatus("Pilih minimal satu folder asset.", false); return }
        if (previewInProgress || isExtracting) return

        previewInProgress = true
        extractButton.isEnabled = false
        scanButton.isEnabled = false
        setFolderChecksEnabled(false)
        setStatus("Memeriksa file bentrok dan ruang penyimpanan…", true)
        storageStatusText.text = "Storage Checker sedang menghitung kebutuhan ruang…"
        val selectedJson = JSONArray().apply { selectedFolders.forEach { put(it) } }.toString()
        Thread {
            var pfd: ParcelFileDescriptor? = null
            try {
                pfd = contentResolver.openFileDescriptor(source, "r")
                    ?: throw IllegalStateException("File ZIP tidak dapat dibuka untuk preview")
                val result = JSONObject(service.preview(pfd, destination, selectedJson))
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    previewInProgress = false
                    scanButton.isEnabled = true
                    setFolderChecksEnabled(true)
                    extractButton.isEnabled = selectedFolders.isNotEmpty() && !isExtracting
                    val required = result.optLong("requiredBytes")
                    val requiredIfSkipping = result.optLong("requiredBytesIfSkipping", required)
                    val available = result.optLong("availableBytes")
                    storageStatusText.text = "Kebutuhan: ${formatBytes(required)}  •  Jika skip konflik: ${formatBytes(requiredIfSkipping)}  •  Tersedia: ${if (available > 0) formatBytes(available) else "tidak terdeteksi"}"
                    showPreviewConfirmation(result)
                }
            } catch (e: Exception) {
                val message = e.message ?: "Preview gagal dilakukan"
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    previewInProgress = false
                    scanButton.isEnabled = true
                    setFolderChecksEnabled(true)
                    extractButton.isEnabled = selectedFolders.isNotEmpty() && !isExtracting
                    storageStatusText.text = "Storage Checker gagal: $message"
                    setStatus("Preview ekstraksi gagal", false)
                    addError("Preview / Storage Checker", message)
                }
            } finally {
                try { pfd?.close() } catch (_: Exception) { }
            }
        }.start()
    }

    private fun showPreviewConfirmation(result: JSONObject) {
        val files = result.optInt("files")
        val required = result.optLong("requiredBytes")
        val available = result.optLong("availableBytes")
        val conflicts = result.optInt("conflicts")
        val paths = result.optJSONArray("previewPaths") ?: JSONArray()
        val conflictPaths = result.optJSONArray("conflictPaths") ?: JSONArray()
        val details = StringBuilder()
            .append("Folder dipilih: ${selectedFolders.joinToString(", ")}\n")
            .append("Jumlah file: $files\n")
            .append("Ukuran asset: ${formatBytes(required)}\n")
            .append("Ruang tersedia: ${if (available > 0) formatBytes(available) else "tidak terdeteksi"}\n")
            .append("File yang sudah ada / duplikat: $conflicts\n\n")
            .append("Contoh isi yang akan diekstrak:\n")
        for (i in 0 until minOf(paths.length(), 12)) details.append("• ").append(paths.optString(i)).append('\n')
        if (paths.length() > 12) details.append("• dan ${paths.length() - 12} file lainnya…\n")
        if (conflicts > 0 && conflictPaths.length() > 0) {
            details.append("\nContoh file bentrok:\n")
            for (i in 0 until minOf(conflictPaths.length(), 6)) details.append("• ").append(conflictPaths.optString(i)).append('\n')
            if (conflicts > 6) details.append("• dan file bentrok lainnya…\n")
        }
        details.append("\nTujuan: ").append(destination)

        val builder = AlertDialog.Builder(this)
            .setTitle("Preview Folder & Storage")
            .setMessage(details.toString())
            .setNegativeButton("BATAL", null)
        if (conflicts > 0) {
            builder.setPositiveButton("TIMPA FILE LAMA") { _, _ -> tapFeedback(window.decorView); checkSpaceAndExtract(result, overwriteExisting = true) }
                .setNeutralButton("LEWATI FILE LAMA") { _, _ -> tapFeedback(window.decorView); checkSpaceAndExtract(result, overwriteExisting = false) }
        } else {
            builder.setPositiveButton("EKSTRAK SEKARANG") { _, _ -> tapFeedback(window.decorView); checkSpaceAndExtract(result, overwriteExisting = false) }
        }
        builder.show()
        setStatus("Preview siap • $files file • ${if (conflicts > 0) "$conflicts konflik ditemukan" else "tidak ada konflik"}", true)
    }


    private fun checkSpaceAndExtract(preview: JSONObject, overwriteExisting: Boolean) {
        val available = preview.optLong("availableBytes")
        val needed = if (overwriteExisting) preview.optLong("requiredBytes")
            else preview.optLong("requiredBytesIfSkipping", preview.optLong("requiredBytes"))
        if (available > 0 && needed > available) {
            setStatus("Ruang penyimpanan tidak mencukupi", false)
            AlertDialog.Builder(this)
                .setTitle("Penyimpanan tidak cukup")
                .setMessage("Pilihan ini membutuhkan sekitar ${formatBytes(needed)}, sedangkan ruang tersedia hanya ${formatBytes(available)}. Kosongkan penyimpanan lalu coba lagi.")
                .setPositiveButton("MENGERTI", null)
                .show()
            return
        }
        if (available <= 0) {
            storageStatusText.text = "Peringatan: ruang kosong tidak dapat dibaca oleh sistem. Lanjutkan dengan memastikan penyimpanan mencukupi."
        }
        startExtraction(overwriteExisting)
    }

    private fun startExtraction(overwriteExisting: Boolean) {
        val source = zipUri ?: return
        val service = extractService ?: run { checkShizuku(); return }
        if (selectedFolders.isEmpty()) { setStatus("Pilih minimal satu folder.", false); return }
        isExtracting = true
        extractButton.isEnabled = false
        scanButton.isEnabled = false
        setFolderChecksEnabled(false)
        progressBar.progress = 0
        progressText.text = "Menyiapkan ekstraksi…"
        setStatus(if (overwriteExisting) "Mengekstrak dan mengganti file yang sama…" else "Mengekstrak dan melewati file yang sudah ada…", true)
        tapFeedback(extractButton)
        val selectedJson = JSONArray().apply { selectedFolders.forEach { put(it) } }.toString()
        Thread {
            var countPfd: ParcelFileDescriptor? = null
            var extractPfd: ParcelFileDescriptor? = null
            try {
                countPfd = contentResolver.openFileDescriptor(source, "r")
                    ?: throw IllegalStateException("File ZIP tidak dapat dibuka untuk validasi")
                extractPfd = contentResolver.openFileDescriptor(source, "r")
                    ?: throw IllegalStateException("File ZIP tidak dapat dibuka untuk ekstraksi")
                var lastUiUpdate = 0L
                val callback = object : IExtractCallback.Stub() {
                    override fun onProgress(currentFile: Int, totalFiles: Int, bytesWritten: Long, totalBytes: Long) {
                        val now = SystemClock.elapsedRealtime()
                        if (now - lastUiUpdate < 150L && currentFile < totalFiles) return
                        lastUiUpdate = now
                        val percent = if (totalFiles > 0) ((currentFile * 100f) / totalFiles).toInt().coerceIn(0, 100) else 0
                        runOnUiThread {
                            if (isFinishing || isDestroyed) return@runOnUiThread
                            progressBar.progress = percent
                            progressText.text = "$percent%  •  $currentFile / $totalFiles file  •  ${formatBytes(bytesWritten)} telah ditulis"
                        }
                    }
                }
                val result = service.extract(countPfd!!, extractPfd!!, destination, selectedJson, overwriteExisting, callback)
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    progressBar.progress = 100
                    progressText.text = "100% • $result"
                    setStatus("Ekstraksi berhasil diselesaikan", true)
                    addHistory(zipName, result)
                    showFinishedNotification("Ekstraksi selesai", "$zipName berhasil diproses.")
                    isExtracting = false
                    scanButton.isEnabled = true
                    setFolderChecksEnabled(true)
                    extractButton.isEnabled = selectedFolders.isNotEmpty()
                }
            } catch (e: Exception) {
                val message = e.message ?: e.javaClass.simpleName.ifBlank { "Kesalahan tidak diketahui" }
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    progressText.text = "Ekstraksi gagal: $message"
                    setStatus("Ekstraksi gagal", false)
                    addError("Ekstraksi", message)
                    showFinishedNotification("Ekstraksi gagal", message)
                    isExtracting = false
                    scanButton.isEnabled = true
                    setFolderChecksEnabled(true)
                    extractButton.isEnabled = selectedFolders.isNotEmpty()
                }
            } finally {
                try { countPfd?.close() } catch (_: Exception) { }
                try { extractPfd?.close() } catch (_: Exception) { }
            }
        }.start()
    }

    private fun setFolderChecksEnabled(enabled: Boolean) {
        if (!::folderContainer.isInitialized) return
        for (i in 0 until folderContainer.childCount) {
            val row = folderContainer.getChildAt(i) as? LinearLayout ?: continue
            for (j in 0 until row.childCount) row.getChildAt(j).isEnabled = enabled
        }
    }

    private fun chooseZip() {
        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE); type = "*/*"
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("application/zip", "application/octet-stream", "application/x-zip-compressed"))
        }, pickZip)
    }

    @Deprecated("Legacy result callback for broad Android compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == pickZip && resultCode == RESULT_OK && data?.data != null) {
            zipUri = data.data
            try { contentResolver.takePersistableUriPermission(data.data!!, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) { }
            zipName = queryDisplayName(data.data!!) ?: data.data!!.lastPathSegment ?: "File ZIP"
            zipNameText.text = zipName
            selectPage(1)
            selectedFolders.clear(); folderContainer.removeAllViews()
            folderSummary.text = "ZIP dipilih • pemindaian otomatis dimulai…"
            validatorText.text = "Menunggu hasil validasi…"
            if (extractService != null) scanZip() else { pendingScan = true; checkShizuku() }
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        var cursor: Cursor? = null
        return try {
            cursor = contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            if (cursor != null && cursor.moveToFirst()) cursor.getString(0) else null
        } catch (_: Exception) { null } finally { cursor?.close() }
    }

    private fun checkShizuku() {
        try {
            if (!Shizuku.pingBinder()) { setStatus("Shizuku belum aktif. Aktifkan Shizuku lalu coba lagi.", false); return }
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) bindExtractService()
            else Shizuku.requestPermission(permissionRequest)
        } catch (e: Exception) { setStatus("Shizuku belum siap: ${e.message}", false) }
    }

    private fun bindExtractService() {
        if (extractService != null || isBinding) return
        try { isBinding = true; setStatus("Menghubungkan layanan Shizuku…", true); Shizuku.bindUserService(serviceArgs, serviceConnection) }
        catch (e: Exception) { isBinding = false; setStatus("Gagal menghubungkan Shizuku: ${e.message}", false) }
    }

    private fun addHistory(file: String, result: String) {
        val array = JSONArray(prefs.getString("history", "[]"))
        val item = JSONObject().put("file", file).put("result", result).put("time", System.currentTimeMillis())
        val updated = JSONArray().put(item)
        for (i in 0 until minOf(array.length(), 19)) updated.put(array.getJSONObject(i))
        prefs.edit().putString("history", updated.toString()).apply()
        renderHistory()
        updateHomeStats()
    }

    private fun renderHistory() {
        updateHomeStats()
        if (!::historyContainer.isInitialized) return
        historyContainer.removeAllViews()
        val array = JSONArray(prefs.getString("history", "[]"))
        if (array.length() == 0) historyContainer.addView(label("Belum ada riwayat ekstraksi.", 12f, Color.rgb(150, 161, 190), false).apply { setPadding(0, dp(10), 0, 0) })
        for (i in 0 until array.length()) {
            val item = array.getJSONObject(i)
            val time = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(item.optLong("time")))
            historyContainer.addView(label("✓  ${item.optString("file")}\n    $time", 12f, Color.rgb(220, 226, 245), false).apply { setPadding(0, dp(9), 0, dp(4)) })
        }
    }

    private fun addError(title: String, message: String) {
        val old = JSONArray(prefs.getString("errors", "[]"))
        val updated = JSONArray().put(JSONObject().put("title", title).put("message", message).put("time", System.currentTimeMillis()))
        for (i in 0 until minOf(old.length(), 9)) updated.put(old.getJSONObject(i))
        prefs.edit().putString("errors", updated.toString()).apply()
        renderErrors()
    }

    private fun renderErrors() {
        updateHomeStats()
        if (!::errorContainer.isInitialized) return
        errorContainer.removeAllViews()
        val array = JSONArray(prefs.getString("errors", "[]"))
        if (array.length() == 0) {
            errorContainer.addView(label("Tidak ada error yang tercatat.", 12f, Color.rgb(150, 161, 190), false).apply { setPadding(0, dp(9), 0, 0) })
            return
        }
        for (i in 0 until array.length()) {
            val item = array.getJSONObject(i)
            val time = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(item.optLong("time")))
            errorContainer.addView(label("!  ${item.optString("title")} • $time\n    ${item.optString("message")}", 12f, Color.rgb(255, 174, 153), false).apply { setPadding(0, dp(9), 0, dp(4)) })
        }
    }

    private fun showSupportDialog() {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(19), dp(19), dp(19), dp(17))
            background = GradientDrawable().apply {
                setColor(Color.rgb(19, 25, 46))
                cornerRadius = dp(23).toFloat()
                setStroke(dp(1), Color.rgb(73, 66, 125))
            }
        }

        panel.addView(label("RYUZA OFFICIAL SCRIPT", 17f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
        })
        panel.addView(label("SUPPORT & THANK YOU", 10f, Color.rgb(176, 160, 255), true).apply {
            gravity = Gravity.CENTER
            letterSpacing = 0.12f
            setPadding(0, dp(5), 0, dp(11))
        })
        panel.addView(label(
            "Terima kasih sudah menggunakan Ryuza Official Script!\n\n" +
                "Aplikasi ini dibuat untuk membantu proses pengelolaan dan ekstraksi asset dengan lebih mudah. " +
                "Dukungan kamu sangat berarti untuk pengembangan, perbaikan, dan pembaruan aplikasi berikutnya.\n\n" +
                "Bagi yang ingin mendukung, kamu bisa scan QRIS di bawah ini. Dukungan bersifat sukarela dan tidak wajib. Terima kasih!",
            12f, Color.rgb(207, 215, 238), false
        ).apply {
            gravity = Gravity.CENTER
            setLineSpacing(dp(2).toFloat(), 1f)
        })

        val qrFrame = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(7), dp(7), dp(7), dp(7))
            background = rounded(Color.WHITE, 15)
        }
        val qrImage = ImageView(this).apply {
            contentDescription = "QRIS Ryuza Official"
            scaleType = ImageView.ScaleType.FIT_CENTER
            setBackgroundColor(Color.WHITE)
        }
        qrFrame.addView(qrImage, LinearLayout.LayoutParams(dp(218), dp(307)))
        panel.addView(qrFrame, LinearLayout.LayoutParams(-2, -2).apply {
            topMargin = dp(15)
            bottomMargin = dp(7)
        })

        val qrStatus = label("Memuat gambar QRIS…", 10f, Color.rgb(163, 174, 202), false).apply {
            gravity = Gravity.CENTER
        }
        panel.addView(qrStatus)

        val closeButton = Button(this).apply {
            text = "TUTUP"
            textSize = 12f
            isAllCaps = false
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.rgb(108, 91, 255), Color.rgb(158, 77, 229))
            ).apply { cornerRadius = dp(15).toFloat() }
        }
        panel.addView(closeButton, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(13) })

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            addView(panel)
        }
        val dialog = AlertDialog.Builder(this).setView(scroll).create()
        closeButton.setOnClickListener { dialog.dismiss() }
        dialog.setOnDismissListener { checkShizuku() }
        dialog.show()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        val maxWidth = resources.displayMetrics.widthPixels - dp(32)
        dialog.window?.setLayout(minOf(dp(360), maxWidth), -2)

        Thread {
            var connection: HttpURLConnection? = null
            try {
                connection = (URL("https://i.ibb.co.com/yBg7SsKZ/image.png").openConnection() as HttpURLConnection).apply {
                    connectTimeout = 12000
                    readTimeout = 15000
                    instanceFollowRedirects = true
                    setRequestProperty("User-Agent", "Mozilla/5.0 RyuzaOfficialScript")
                }
                if (connection.responseCode !in 200..299) {
                    throw IllegalStateException("HTTP ${connection.responseCode}")
                }
                val bitmap = connection.inputStream.use { BitmapFactory.decodeStream(it) }
                    ?: throw IllegalStateException("Gambar QRIS tidak dapat dibaca")
                runOnUiThread {
                    if (!isFinishing && !isDestroyed && dialog.isShowing) {
                        qrImage.setImageBitmap(bitmap)
                        qrStatus.text = "QRIS Ryuza Official • Scan untuk mendukung"
                        qrStatus.setTextColor(Color.rgb(180, 231, 211))
                    }
                }
            } catch (_: Exception) {
                runOnUiThread {
                    if (!isFinishing && !isDestroyed && dialog.isShowing) {
                        qrStatus.text = "QRIS gagal dimuat. Periksa koneksi internet."
                        qrStatus.setTextColor(Color.rgb(255, 174, 153))
                    }
                }
            } finally {
                connection?.disconnect()
            }
        }.start()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel("zipbuddy_status", "Status Ryuza Official Script", NotificationManager.IMPORTANCE_DEFAULT)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun showFinishedNotification(title: String, message: String) {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            pendingNotification = Pair(title, message)
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), notificationRequest)
            return
        }
        postNotification(title, message)
    }

    private fun postNotification(title: String, message: String) {
        try {
            val builder = if (Build.VERSION.SDK_INT >= 26) android.app.Notification.Builder(this, "zipbuddy_status")
                else android.app.Notification.Builder(this)
            val notification = builder.setSmallIcon(android.R.drawable.stat_sys_download_done).setContentTitle(title)
                .setContentText(message).setAutoCancel(true).build()
            getSystemService(NotificationManager::class.java).notify(71, notification)
        } catch (_: Exception) { }
    }

    @Deprecated("Permission callback for Android notification permission")
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == notificationRequest) {
            val pending = pendingNotification
            pendingNotification = null
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED && pending != null) {
                postNotification(pending.first, pending.second)
            }
        }
    }

    private fun setStatus(message: String, success: Boolean) {
        statusText.text = message
        statusText.setTextColor(if (success) Color.rgb(180, 231, 211) else Color.rgb(255, 171, 158))
    }

    private fun formatBytes(value: Long): String = when {
        value >= 1024L * 1024L * 1024L -> String.format("%.2f GB", value / (1024.0 * 1024.0 * 1024.0))
        value >= 1024L * 1024L -> String.format("%.1f MB", value / (1024.0 * 1024.0))
        value >= 1024L -> String.format("%.0f KB", value / 1024.0)
        else -> "$value B"
    }

    private fun card() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(15), dp(16), dp(15))
        background = GradientDrawable().apply { setColor(Color.rgb(25, 32, 57)); cornerRadius = dp(19).toFloat(); setStroke(dp(1), Color.rgb(49, 59, 91)) }
    }
    private fun label(textValue: String, size: Float, color: Int, bold: Boolean) = TextView(this).apply {
        text = textValue; textSize = size; setTextColor(color); if (bold) typeface = Typeface.DEFAULT_BOLD
    }
    private fun sectionTitle(value: String) = label(value, 10f, Color.rgb(165, 151, 255), true).apply { letterSpacing = 0.08f }
    private fun pill(value: String, bg: Int, fg: Int) = TextView(this).apply {
        text = value; textSize = 9f; typeface = Typeface.DEFAULT_BOLD; setTextColor(fg); gravity = Gravity.CENTER
        setPadding(dp(11), dp(7), dp(11), dp(7)); background = rounded(bg, 20)
    }
    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat() }
    private fun primaryButton(value: String, action: () -> Unit) = Button(this).apply {
        text = value; textSize = 12f; isAllCaps = false; typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.WHITE)
        background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(Color.rgb(108, 91, 255), Color.rgb(158, 77, 229))).apply { cornerRadius = dp(15).toFloat() }
        elevation = dp(2).toFloat()
        setPadding(dp(10), dp(8), dp(10), dp(8))
        setOnTouchListener { view, event ->
            when (event.action) {
                android.view.MotionEvent.ACTION_DOWN -> view.animate().scaleX(0.985f).scaleY(0.985f).setDuration(80).start()
                android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> view.animate().scaleX(1f).scaleY(1f).setDuration(130).setInterpolator(DecelerateInterpolator()).start()
            }
            false
        }
        setOnClickListener { tapFeedback(this); action() }
    }
    private fun makeSecondaryButton(value: String, action: () -> Unit) = Button(this).apply {
        text = value; textSize = 11f; isAllCaps = false; setTextColor(Color.rgb(220, 224, 246))
        background = rounded(Color.rgb(37, 45, 73), 14)
        setOnClickListener { tapFeedback(this); action() }
    }
    private fun smallAction(value: String, action: () -> Unit) = TextView(this).apply {
        text = value; textSize = 9f; typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.rgb(180, 170, 255)); setPadding(dp(8), dp(5), dp(2), dp(5)); setOnClickListener { tapFeedback(this); action() }
    }
    private fun params(top: Int = 0) = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(top) }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
