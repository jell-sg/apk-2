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
import android.widget.*
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import rikka.shizuku.Shizuku

class MainActivity : Activity() {
    private val pickZip = 10
    private val permissionRequest = 200
    private val destination = "/storage/emulated/0/Android/data/com.mobile.legends"
    private var zipUri: Uri? = null
    private var extractService: IExtractService? = null
    private var isBinding = false
    private lateinit var status: TextView
    private lateinit var zipLabel: TextView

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
            runOnUiThread { status.text = "Shizuku siap • tujuan otomatis aktif" }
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
            .version(2)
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
            setPadding(24, 30, 24, 24)
            setBackgroundColor(Color.rgb(255, 247, 225))
        }
        page.addView(TextView(this).apply {
            text = "📦 ZipBuddy!"; textSize = 30f
            setTextColor(Color.rgb(55, 48, 92)); typeface = Typeface.DEFAULT_BOLD
        })
        page.addView(TextView(this).apply {
            text = "ZIP Extractor • Ekstrak langsung ke data Mobile Legends"
            textSize = 14f; setTextColor(Color.DKGRAY)
        })
        status = TextView(this).apply {
            text = "Memeriksa Shizuku…"; textSize = 14f
            setPadding(0, 18, 0, 18); setTextColor(Color.rgb(65, 75, 90))
        }
        page.addView(status)
        page.addView(makeButton("① Pilih file ZIP") { chooseZip() })
        zipLabel = TextView(this).apply {
            text = "File ZIP: belum dipilih"; textSize = 13f
            setTextColor(Color.DKGRAY); setPadding(4, 12, 4, 12)
        }
        page.addView(zipLabel)
        page.addView(TextView(this).apply {
            text = "Folder tujuan otomatis:\n$destination"
            textSize = 13f; setTextColor(Color.rgb(45, 75, 55)); setPadding(4, 12, 4, 12)
        })
        page.addView(makeButton("② Hubungkan / beri izin Shizuku") { checkShizuku() })
        page.addView(makeButton("③ EKSTRAK SEKARANG") { extractZip() })
        page.addView(TextView(this).apply {
            text = "Tidak perlu memilih folder tujuan. Shizuku harus aktif dan izin ZipBuddy harus diberikan. " +
                "Jika Shizuku tidak aktif, ekstraksi ke Android/data tidak dapat dilakukan karena pembatasan Android. " +
                "Pastikan Mobile Legends sudah terpasang dan nama folder tujuannya benar."
            textSize = 12f; setTextColor(Color.GRAY); setPadding(2, 18, 2, 0)
        })
        setContentView(ScrollView(this).apply { addView(page) })
    }

    private fun makeButton(label: String, action: () -> Unit): Button = Button(this).apply {
        text = label; textSize = 15f; isAllCaps = false; setTextColor(Color.WHITE)
        background = GradientDrawable().apply { setColor(Color.rgb(111, 91, 205)); cornerRadius = 28f }
        setPadding(16, 12, 16, 12)
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = 12 }
        setOnClickListener { action() }
    }

    private fun chooseZip() {
        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "application/zip"
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("application/zip", "application/octet-stream", "application/x-zip-compressed"))
        }, pickZip)
    }

    @Deprecated("Legacy activity result for broad device compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == pickZip && resultCode == RESULT_OK && data?.data != null) {
            zipUri = data.data
            zipLabel.text = "File ZIP: ${data.data!!.lastPathSegment ?: "dipilih"}"
        }
    }

    private fun checkShizuku() {
        try {
            if (!Shizuku.pingBinder()) {
                status.text = "Shizuku belum aktif. Jalankan Shizuku terlebih dahulu."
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
            status.text = "Menghubungkan layanan ekstraksi Shizuku…"
            Shizuku.bindUserService(serviceArgs, serviceConnection)
        } catch (e: Exception) {
            isBinding = false
            status.text = "Gagal menghubungkan Shizuku: ${e.message}"
        }
    }

    private fun extractZip() {
        val source = zipUri
        if (source == null) {
            status.text = "Pilih file ZIP terlebih dahulu."
            return
        }
        if (!Shizuku.pingBinder() || Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED) {
            status.text = "Hubungkan Shizuku dan berikan izin terlebih dahulu."
            checkShizuku()
            return
        }
        val service = extractService
        if (service == null) {
            bindExtractService()
            status.text = "Layanan Shizuku sedang disiapkan. Tekan Ekstrak lagi sebentar."
            return
        }
        status.text = "Sedang mengekstrak langsung ke data Mobile Legends…"
        Thread {
            var pfd: ParcelFileDescriptor? = null
            try {
                pfd = contentResolver.openFileDescriptor(source, "r")
                    ?: throw IllegalStateException("File ZIP tidak dapat dibuka")
                val result = service.extract(pfd, destination)
                runOnUiThread { status.text = result }
            } catch (e: Exception) {
                runOnUiThread { status.text = "Ekstraksi gagal: ${e.message}" }
            } finally {
                try { pfd?.close() } catch (_: Exception) {}
            }
        }.start()
    }
}
