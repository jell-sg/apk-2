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
            .daemon(false).processNameSuffix("zipbuddy_extract").debuggable(false).version(9)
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
        window.statusBarColor = Color.rgb(10, 14, 29)
        window.navigationBarColor = Color.rgb(10, 14, 29)
        val background = Color.rgb(10, 14, 29)
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(26), dp(20), dp(30))
            setBackgroundColor(background)
        }
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val brandIcon = TextView(this).apply {
            text = "R"; textSize = 22f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            this.background = rounded(Color.rgb(112, 91, 255), 16)
        }
        header.addView(brandIcon, LinearLayout.LayoutParams(dp(48), dp(48)))
        val brandTexts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), 0, 0, 0) }
        brandTexts.addView(label("RYUZA OFFICIAL SCRIPT", 12f, Color.rgb(220, 213, 255), true))
        brandTexts.addView(label("MOBILE LEGENDS ASSET EXTRACTOR", 9f, Color.rgb(143, 153, 181), true))
        header.addView(brandTexts, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(pill("PREMIUM", Color.rgb(46, 38, 91), Color.rgb(195, 181, 255)))
        page.addView(header)

        page.addView(label("Extract assets.\nThe smart way.", 29f, Color.WHITE, true).apply { setPadding(0, dp(22), 0, dp(6)) })
        page.addView(label("Scan folder ZIP Mobile Legends dan ekstrak langsung ke lokasi assets.", 13f, Color.rgb(163, 174, 202), false))

        val statusCard = card()
        val statusRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val statusDot = TextView(this).apply { text = "●"; textSize = 15f; setTextColor(Color.rgb(87, 220, 163)) }
        statusRow.addView(statusDot)
        statusText = label("Memeriksa koneksi Shizuku…", 12f, Color.rgb(225, 230, 248), true).apply { setPadding(dp(9), 0, 0, 0) }
        statusRow.addView(statusText)
        statusCard.addView(statusRow)
        page.addView(statusCard, params(top = 18))

        val chooseCard = card()
        chooseCard.addView(sectionTitle("01  •  PILIH FILE ZIP"))
        zipNameText = label(zipName, 13f, Color.WHITE, true).apply { setPadding(0, dp(12), 0, dp(12)) }
        chooseCard.addView(zipNameText)
        scanButton = primaryButton("PILIH ZIP & MULAI SCAN") { chooseZip() }
        chooseCard.addView(scanButton, params())
        page.addView(chooseCard, params(top = 14))

        validatorText = label("ZIP Validator akan memeriksa struktur arsip setelah file dipilih.", 12f, Color.rgb(167, 178, 204), false)
        val validatorCard = card()
        validatorCard.addView(sectionTitle("02  •  ZIP VALIDATOR"))
        validatorCard.addView(validatorText.apply { setPadding(0, dp(9), 0, 0) })
        page.addView(validatorCard, params(top = 12))

        folderCard = card()
        folderCard.addView(sectionTitle("03  •  PREVIEW FOLDER"))
        folderSummary = label("Belum ada hasil scan. Pilih ZIP untuk mendeteksi folder asset.", 12f, Color.rgb(167, 178, 204), false)
        folderCard.addView(folderSummary.apply { setPadding(0, dp(9), 0, dp(6)) })
        folderContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        folderCard.addView(folderContainer)
        extractButton = primaryButton("EKSTRAK FOLDER TERPILIH") { startExtraction() }
        extractButton.isEnabled = false
        folderCard.addView(extractButton, params(top = 12))
        page.addView(folderCard, params(top = 12))

        progressCard = card()
        progressCard.addView(sectionTitle("04  •  LIVE PROGRESS"))
        progressText = label("Menunggu proses ekstraksi…", 12f, Color.rgb(193, 202, 225), false)
        progressCard.addView(progressText.apply { setPadding(0, dp(10), 0, dp(10)) })
        progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100; progress = 0
            progressTintList = android.content.res.ColorStateList.valueOf(Color.rgb(133, 105, 255))
            progressBackgroundTintList = android.content.res.ColorStateList.valueOf(Color.rgb(55, 63, 91))
        }
        progressCard.addView(progressBar, params())
        page.addView(progressCard, params(top = 12))

        val destinationCard = card()
        destinationCard.addView(sectionTitle("FOLDER TUJUAN OTOMATIS"))
        destinationCard.addView(label(destination, 11f, Color.WHITE, false).apply { setPadding(0, dp(9), 0, 0) })
        page.addView(destinationCard, params(top = 12))

        val historyCard = card()
        val historyHeader = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        historyHeader.addView(sectionTitle("05  •  RIWAYAT EKSTRAK"), LinearLayout.LayoutParams(0, -2, 1f))
        historyHeader.addView(smallAction("HAPUS") { prefs.edit().remove("history").apply(); renderHistory() })
        historyCard.addView(historyHeader)
        historyContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        historyCard.addView(historyContainer)
        page.addView(historyCard, params(top = 12))

        val errorCard = card()
        val errorHeader = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        errorHeader.addView(sectionTitle("06  •  LAPORAN ERROR"), LinearLayout.LayoutParams(0, -2, 1f))
        errorHeader.addView(smallAction("HAPUS") { prefs.edit().remove("errors").apply(); renderErrors() })
        errorCard.addView(errorHeader)
        errorContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        errorCard.addView(errorContainer)
        page.addView(errorCard, params(top = 12))

        page.addView(makeSecondaryButton("CEK / HUBUNGKAN SHIZUKU") { checkShizuku() }, params(top = 14))
        page.addView(label("Ryuza Official Script • Smart asset extraction", 10f, Color.rgb(104, 116, 149), false).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(22), 0, 0)
        })
        setContentView(ScrollView(this).apply { isFillViewport = true; setBackgroundColor(background); addView(page) })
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
                setOnCheckedChangeListener { _, checked ->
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

    private fun startExtraction() {
        val source = zipUri ?: return
        val service = extractService ?: run { checkShizuku(); return }
        if (selectedFolders.isEmpty()) { setStatus("Pilih minimal satu folder.", false); return }
        isExtracting = true
        extractButton.isEnabled = false; scanButton.isEnabled = false
        progressBar.progress = 0
        progressText.text = "Menyiapkan ekstraksi…"
        setStatus("Mengekstrak folder terpilih…", true)
        val selectedJson = JSONArray().apply { selectedFolders.forEach { put(it) } }.toString()
        Thread {
            var countPfd: ParcelFileDescriptor? = null
            var extractPfd: ParcelFileDescriptor? = null
            try {
                // Use two independently opened descriptors. Counting consumes the first ZIP stream;
                // extraction must start again from byte zero using the second descriptor.
                val countDescriptor = contentResolver.openFileDescriptor(source, "r")
                    ?: throw IllegalStateException("File ZIP tidak dapat dibuka untuk validasi")
                countPfd = countDescriptor
                val extractionDescriptor = contentResolver.openFileDescriptor(source, "r")
                    ?: throw IllegalStateException("File ZIP tidak dapat dibuka untuk ekstraksi")
                extractPfd = extractionDescriptor
                var lastUiUpdate = 0L
                val callback = object : IExtractCallback.Stub() {
                    override fun onProgress(currentFile: Int, totalFiles: Int, bytesWritten: Long, totalBytes: Long) {
                        val now = SystemClock.elapsedRealtime()
                        if (now - lastUiUpdate < 150L && currentFile < totalFiles) return
                        lastUiUpdate = now
                        val percent = if (totalBytes > 0) ((bytesWritten * 100L) / totalBytes).toInt().coerceIn(0, 100)
                            else if (totalFiles > 0) ((currentFile * 100f) / totalFiles).toInt().coerceIn(0, 100) else 0
                        runOnUiThread {
                            if (isFinishing || isDestroyed) return@runOnUiThread
                            progressBar.progress = percent
                            progressText.text = "$percent%  •  $currentFile / $totalFiles file  •  ${formatBytes(bytesWritten)}${if (totalBytes > 0) " / ${formatBytes(totalBytes)}" else ""}"
                        }
                    }
                }
                val result = service.extract(countDescriptor, extractionDescriptor, destination, selectedJson, callback)
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    progressBar.progress = 100
                    progressText.text = "100% • $result"
                    setStatus("Ekstraksi berhasil diselesaikan", true)
                    addHistory(zipName, result)
                    showFinishedNotification("Ekstraksi selesai", "$zipName berhasil diproses.")
                    isExtracting = false; scanButton.isEnabled = true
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
                    isExtracting = false; scanButton.isEnabled = true
                    extractButton.isEnabled = selectedFolders.isNotEmpty()
                }
            } finally {
                try { countPfd?.close() } catch (_: Exception) { }
                try { extractPfd?.close() } catch (_: Exception) { }
            }
        }.start()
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
    }

    private fun renderHistory() {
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
        setPadding(dp(10), dp(8), dp(10), dp(8)); setOnClickListener { action() }
    }
    private fun makeSecondaryButton(value: String, action: () -> Unit) = Button(this).apply {
        text = value; textSize = 11f; isAllCaps = false; setTextColor(Color.rgb(220, 224, 246))
        background = rounded(Color.rgb(37, 45, 73), 14); setOnClickListener { action() }
    }
    private fun smallAction(value: String, action: () -> Unit) = TextView(this).apply {
        text = value; textSize = 9f; typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.rgb(180, 170, 255)); setPadding(dp(8), dp(5), dp(2), dp(5)); setOnClickListener { action() }
    }
    private fun params(top: Int = 0) = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(top) }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
