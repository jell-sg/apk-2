package com.zipbuddy.extractor

import android.app.Activity
import android.os.Bundle
import android.content.ComponentName
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.net.Uri
import android.os.IBinder
import android.os.ParcelFileDescriptor
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.*
import rikka.shizuku.Shizuku

class MainActivity : Activity() {
    private val pickZip = 10
    private val permissionRequest = 200
    private val destination = "/storage/emulated/0/Android/data/com.mobile.legends/files/dragon2017/assets"
    private var zipUri: Uri? = null
    private var extractService: IExtractService? = null
    private var isBinding = false
    private var pendingAutoExtract = false
    private lateinit var status: TextView
    private lateinit var zipLabel: TextView
    private lateinit var extractButton: Button

    private val permissionListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == permissionRequest) {
            if (grantResult == PackageManager.PERMISSION_GRANTED) bindExtractService()
            else status.text = "Izin Shizuku ditolak. Izinkan ZipBuddy di aplikasi Shizuku."
        }
    }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            extractService = IExtractService.Stub.asInterface(binder)
            isBinding = false
            runOnUiThread {
                status.text = "Shizuku terhubung • siap mencari asset"
                if (pendingAutoExtract) {
                    pendingAutoExtract = false
                    extractZip()
                }
            }
        }
        override fun onServiceDisconnected(name: ComponentName?) {
            extractService = null
            isBinding = false
            runOnUiThread { status.text = "Koneksi Shizuku terputus" }
        }
    }

    private val serviceArgs by lazy {
        Shizuku.UserServiceArgs(ComponentName(packageName, ExtractUserService::class.java.name))
            .daemon(false)
            .processNameSuffix("zipbuddy_extract")
            .debuggable(false)
            .version(4)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Shizuku.addRequestPermissionResultListener(permissionListener)
        buildUi()
        checkShizuku()
    }

    override fun onDestroy() {
        Shizuku.removeRequestPermissionResultListener(permissionListener)
        try { Shizuku.unbindUserService(serviceArgs, serviceConnection, false) } catch (_: Exception) {}
        super.onDestroy()
    }

    private fun buildUi() {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(22), dp(28), dp(22), dp(28))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(12, 17, 35), Color.rgb(25, 31, 62), Color.rgb(35, 22, 67)))
        }

        page.addView(TextView(this).apply {
            text = "ZIPBUDDY"
            textSize = 12f
            letterSpacing = 0.22f
            setTextColor(Color.rgb(157, 145, 255))
            typeface = Typeface.DEFAULT_BOLD
        })
        page.addView(TextView(this).apply {
            text = "Asset Extractor"
            textSize = 31f
            setTextColor(Color.WHITE)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            setPadding(0, dp(5), 0, dp(2))
        })
        page.addView(TextView(this).apply {
            text = "Pencarian otomatis file asset Mobile Legends"
            textSize = 14f
            setTextColor(Color.rgb(183, 190, 215))
        })

        val statusCard = card()
        status = TextView(this).apply {
            text = "Memeriksa koneksi Shizuku…"
            textSize = 13f
            setTextColor(Color.rgb(212, 220, 244))
            setPadding(dp(14), dp(13), dp(14), dp(13))
        }
        statusCard.addView(status)
        page.addView(statusCard, matchWrap(top = 22))

        val scanCard = card()
        scanCard.addView(TextView(this).apply {
            text = "MODE AUTO SCAN"
            textSize = 11f
            letterSpacing = 0.12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.rgb(160, 150, 255))
        })
        scanCard.addView(TextView(this).apply {
            text = "Cari nama asset berikut di dalam ZIP:"
            textSize = 14f
            setTextColor(Color.WHITE)
            setPadding(0, dp(10), 0, dp(8))
        })
        scanCard.addView(chip("art_ui_audio_astcinpack"))
        scanCard.addView(chip("art_ui_audio"))
        scanCard.addView(TextView(this).apply {
            text = "Hanya file yang cocok yang akan diekstrak. Isi ZIP lainnya dilewati."
            textSize = 12f
            setTextColor(Color.rgb(170, 180, 205))
            setPadding(0, dp(10), 0, 0)
        })
        page.addView(scanCard, matchWrap(top = 16))

        val targetCard = card()
        targetCard.addView(TextView(this).apply {
            text = "FOLDER TUJUAN OTOMATIS"
            textSize = 11f
            letterSpacing = 0.1f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.rgb(160, 150, 255))
        })
        targetCard.addView(TextView(this).apply {
            text = destination
            textSize = 12f
            setTextColor(Color.WHITE)
            setPadding(0, dp(9), 0, 0)
        })
        page.addView(targetCard, matchWrap(top = 12))

        zipLabel = TextView(this).apply {
            text = "Belum ada file ZIP dipilih"
            textSize = 12f
            setTextColor(Color.rgb(190, 198, 220))
            setPadding(dp(4), dp(14), dp(4), dp(8))
        }
        page.addView(zipLabel)

        extractButton = Button(this).apply {
            text = "PILIH ZIP  •  SCAN & EKSTRAK OTOMATIS"
            textSize = 13f
            isAllCaps = false
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.rgb(108, 91, 255), Color.rgb(160, 75, 230))).apply { cornerRadius = dp(18).toFloat() }
            setPadding(dp(12), dp(10), dp(12), dp(10))
            setOnClickListener { chooseZip() }
        }
        page.addView(extractButton, matchWrap(top = 8))

        page.addView(TextView(this).apply {
            text = "Cara kerja: pilih ZIP satu kali. ZipBuddy langsung memindai nama asset dan mengekstrak hasil yang cocok ke folder assets tanpa meminta folder tujuan."
            textSize = 12f
            setTextColor(Color.rgb(155, 165, 192))
            setPadding(dp(3), dp(16), dp(3), 0)
        })
        page.addView(makeButton("CEK / HUBUNGKAN SHIZUKU") { checkShizuku() }, matchWrap(top = 16))

        setContentView(ScrollView(this).apply {
            isFillViewport = true
            setBackgroundColor(Color.rgb(12, 17, 35))
            addView(page)
        })
    }

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(15), dp(16), dp(15))
        background = GradientDrawable().apply {
            setColor(Color.rgb(34, 41, 72))
            cornerRadius = dp(18).toFloat()
            setStroke(dp(1), Color.rgb(63, 70, 111))
        }
    }

    private fun chip(value: String): TextView = TextView(this).apply {
        text = "⌕  $value"
        textSize = 12f
        typeface = Typeface.MONOSPACE
        setTextColor(Color.rgb(225, 222, 255))
        setPadding(dp(10), dp(8), dp(10), dp(8))
        background = GradientDrawable().apply {
            setColor(Color.rgb(54, 52, 100))
            cornerRadius = dp(10).toFloat()
        }
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(5) }
    }

    private fun makeButton(label: String, action: () -> Unit): Button = Button(this).apply {
        text = label
        textSize = 13f
        isAllCaps = false
        setTextColor(Color.WHITE)
        background = GradientDrawable().apply {
            setColor(Color.rgb(57, 66, 103))
            cornerRadius = dp(15).toFloat()
            setStroke(dp(1), Color.rgb(91, 101, 151))
        }
        setOnClickListener { action() }
    }

    private fun matchWrap(top: Int = 0): LinearLayout.LayoutParams =
        LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(top) }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun chooseZip() {
        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("application/zip", "application/octet-stream", "application/x-zip-compressed"))
        }, pickZip)
    }

    @Deprecated("Legacy activity result for broad device compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == pickZip && resultCode == RESULT_OK && data?.data != null) {
            zipUri = data.data
            try { contentResolver.takePersistableUriPermission(data.data!!, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
            zipLabel.text = "ZIP dipilih: ${data.data!!.lastPathSegment ?: "file ZIP"}"
            pendingAutoExtract = true
            status.text = "ZIP dipilih • menyiapkan pemindaian otomatis…"
            checkShizuku()
            if (extractService != null) {
                pendingAutoExtract = false
                extractZip()
            }
        }
    }

    private fun checkShizuku() {
        try {
            if (!Shizuku.pingBinder()) {
                status.text = "Shizuku belum aktif. Aktifkan Shizuku lalu coba lagi."
                return
            }
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) bindExtractService()
            else Shizuku.requestPermission(permissionRequest)
        } catch (e: Exception) {
            status.text = "Shizuku belum siap: ${e.message}"
        }
    }

    private fun bindExtractService() {
        if (extractService != null || isBinding) return
        try {
            isBinding = true
            status.text = "Menghubungkan layanan scan & ekstrak…"
            Shizuku.bindUserService(serviceArgs, serviceConnection)
        } catch (e: Exception) {
            isBinding = false
            status.text = "Gagal menghubungkan Shizuku: ${e.message}"
        }
    }

    private fun extractZip() {
        val source = zipUri ?: return
        if (!Shizuku.pingBinder() || Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            pendingAutoExtract = true
            status.text = "Menunggu izin Shizuku…"
            checkShizuku()
            return
        }
        val service = extractService
        if (service == null) {
            pendingAutoExtract = true
            bindExtractService()
            status.text = "Layanan disiapkan. Pemindaian akan berjalan otomatis."
            return
        }
        extractButton.isEnabled = false
        status.text = "Memindai ZIP untuk art_ui_audio_astcinpack / art_ui_audio…"
        Thread {
            var pfd: ParcelFileDescriptor? = null
            try {
                pfd = contentResolver.openFileDescriptor(source, "r")
                    ?: throw IllegalStateException("File ZIP tidak dapat dibuka")
                val result = service.extract(pfd, destination)
                runOnUiThread { status.text = result }
            } catch (e: Exception) {
                runOnUiThread { status.text = "Gagal scan / ekstrak: ${e.message}" }
            } finally {
                try { pfd?.close() } catch (_: Exception) {}
                runOnUiThread { extractButton.isEnabled = true }
            }
        }.start()
    }
}
