package com.zipbuddy.extractor

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.net.Uri
import android.widget.*
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import rikka.shizuku.Shizuku
import java.util.zip.ZipInputStream
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import androidx.documentfile.provider.DocumentFile

class MainActivity : Activity() {
    private val pickZip = 10
    private val pickFolder = 11
    private var zipUri: Uri? = null
    private var folderUri: Uri? = null
    private lateinit var status: TextView
    private lateinit var folderLabel: TextView

    private val permissionListener = Shizuku.OnRequestPermissionResultListener { _, grantResult ->
        status.text = if (grantResult == android.content.pm.PackageManager.PERMISSION_GRANTED)
            "Shizuku tersambung • izin diberikan" else "Izin Shizuku belum diberikan"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Shizuku.addRequestPermissionResultListener(permissionListener)
        buildUi()
    }

    override fun onDestroy() {
        Shizuku.removeRequestPermissionResultListener(permissionListener)
        super.onDestroy()
    }

    private fun buildUi() {
        val page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 30, 24, 24)
            setBackgroundColor(Color.rgb(255, 247, 225))
        }
        val title = TextView(this).apply {
            text = "📦 ZipBuddy!"
            textSize = 30f
            setTextColor(Color.rgb(55, 48, 92))
            typeface = Typeface.DEFAULT_BOLD
        }
        page.addView(title)
        page.addView(TextView(this).apply {
            text = "ZIP Extractor • Android 16 • tanpa root"
            textSize = 14f; setTextColor(Color.DKGRAY)
        })
        status = TextView(this).apply {
            text = "Shizuku: belum diperiksa"; textSize = 14f
            setPadding(0, 18, 0, 18); setTextColor(Color.rgb(65, 75, 90))
        }
        page.addView(status)
        page.addView(makeButton("① Pilih file ZIP") { chooseZip() })
        folderLabel = TextView(this).apply {
            text = "Folder tujuan: belum dipilih"; textSize = 13f
            setTextColor(Color.DKGRAY); setPadding(4, 12, 4, 12)
        }
        page.addView(folderLabel)
        page.addView(makeButton("② Pilih folder tujuan") { chooseFolder() })
        page.addView(makeButton("③ Hubungkan Shizuku") { connectShizuku() })
        page.addView(makeButton("✨ Ekstrak mode BOTH") { extractBoth() })
        page.addView(TextView(this).apply {
            text = "Mode BOTH menyimpan hasil ke penyimpanan aplikasi dan folder pilihan. " +
                "Untuk Mobile Legends, pilih folder yang memang dapat diakses melalui pemilih folder Android. " +
                "Aplikasi tidak mengubah data privat game atau melewati izin Android secara paksa."
            textSize = 12f; setTextColor(Color.GRAY); setPadding(2, 18, 2, 0)
        })
        setContentView(ScrollView(this).apply { addView(page) })
    }

    private fun makeButton(label: String, action: () -> Unit): Button =
        Button(this).apply {
            text = label; textSize = 15f; isAllCaps = false
            setTextColor(Color.WHITE)
            background = GradientDrawable().apply {
                setColor(Color.rgb(111, 91, 205)); cornerRadius = 28f
            }
            setPadding(16, 12, 16, 12)
            val lp = LinearLayout.LayoutParams(-1, -2).apply { topMargin = 12 }
            layoutParams = lp
            setOnClickListener { action() }
        }

    private fun chooseZip() {
        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE); type = "application/zip"
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("application/zip", "application/octet-stream"))
        }, pickZip)
    }

    private fun chooseFolder() {
        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE), pickFolder)
    }

    @Deprecated("Legacy activity result for broad device compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data?.data == null) return
        when (requestCode) {
            pickZip -> { zipUri = data.data; status.text = "ZIP dipilih: ${data.data!!.lastPathSegment}" }
            pickFolder -> {
                folderUri = data.data
                try {
                    val grantedFlags = data.flags and
                        (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
                    contentResolver.takePersistableUriPermission(data.data!!, grantedFlags)
                } catch (_: SecurityException) {
                    // Some document providers do not offer persistable URI permissions.
                }
                folderLabel.text = "Folder tujuan: ${data.data!!.lastPathSegment}"
            }
        }
    }

    private fun connectShizuku() {
        try {
            if (!Shizuku.pingBinder()) {
                status.text = "Shizuku belum aktif. Jalankan aplikasi Shizuku terlebih dahulu."
                return
            }
            if (Shizuku.checkSelfPermission() == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                // Shizuku.newProcess is private in the public Shizuku API.
                // Binder availability + granted permission are sufficient for this connection check.
                status.text = "Shizuku aktif • izin diberikan"
            } else if (Shizuku.shouldShowRequestPermissionRationale()) {
                status.text = "Buka Shizuku dan berikan izin untuk ZipBuddy."
                Shizuku.requestPermission(200)
            } else {
                Shizuku.requestPermission(200)
            }
        } catch (e: Exception) {
            status.text = "Shizuku belum siap: ${e.message}"
        }
    }

    private fun extractBoth() {
        val source = zipUri
        val target = folderUri
        if (source == null || target == null) {
            status.text = "Pilih file ZIP dan folder tujuan dahulu."
            return
        }
        status.text = "Sedang mengekstrak…"
        Thread {
            try {
                val appDir = File(getExternalFilesDir(null), "Extracted").apply { mkdirs() }
                val dest = DocumentFile.fromTreeUri(this, target)
                    ?: throw IOException("Folder tujuan tidak valid")
                var count = 0
                contentResolver.openInputStream(source).use { raw ->
                    if (raw == null) throw IOException("File ZIP tidak dapat dibaca")
                    ZipInputStream(BufferedInputStream(raw)).use { zis ->
                        while (true) {
                            val entry = zis.nextEntry ?: break
                            val safeName = entry.name.replace('\\', '/')
                            if (safeName.startsWith("/") || safeName.split('/').any { it == ".." }) {
                                throw IOException("Arsip berisi jalur tidak aman: ${entry.name}")
                            }
                            val outputFile = File(appDir, safeName).canonicalFile
                            if (!outputFile.toPath().startsWith(appDir.canonicalFile.toPath()))
                                throw IOException("Jalur ZIP tidak aman")
                            val treeFile = safeName.split('/').filter { it.isNotBlank() }
                            if (entry.isDirectory) {
                                outputFile.mkdirs()
                                var parent = dest
                                treeFile.forEach { part -> parent = parent.findFile(part) ?: parent.createDirectory(part)
                                    ?: throw IOException("Gagal membuat folder") }
                            } else {
                                outputFile.parentFile?.mkdirs()
                                FileOutputStream(outputFile).use { out ->
                                    val buffer = ByteArray(8192)
                                    while (true) { val n = zis.read(buffer); if (n <= 0) break; out.write(buffer, 0, n) }
                                }
                                var parent = dest
                                treeFile.dropLast(1).forEach { part ->
                                    parent = parent.findFile(part) ?: parent.createDirectory(part)
                                        ?: throw IOException("Gagal membuat folder")
                                }
                                val name = treeFile.lastOrNull() ?: "file_$count"
                                parent.findFile(name)?.delete()
                                val doc = parent.createFile("application/octet-stream", name)
                                    ?: throw IOException("Gagal membuat file tujuan: $name")
                                contentResolver.openOutputStream(doc.uri, "w").use { out ->
                                    if (out == null) throw IOException("Gagal membuka file tujuan")
                                    outputFile.inputStream().use { it.copyTo(out) }
                                }
                                count++
                            }
                            zis.closeEntry()
                        }
                    }
                }
                runOnUiThread { status.text = "Selesai! $count file diekstrak ke dua lokasi." }
            } catch (e: Exception) {
                runOnUiThread { status.text = "Ekstraksi gagal: ${e.message}" }
            }
        }.start()
    }
}
