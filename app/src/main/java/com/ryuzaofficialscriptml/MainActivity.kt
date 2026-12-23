package com.ryuzaofficialscriptml

import android.Manifest
import android.animation.ValueAnimator
import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.DownloadManager
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.os.Environment
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.provider.OpenableColumns
import android.provider.Settings
import androidx.core.content.FileProvider
import android.graphics.BitmapFactory
import android.graphics.Bitmap
import android.util.LruCache
import android.util.Log
import android.util.Base64
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.ClipDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.TransitionDrawable
import android.view.Gravity
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.view.HapticFeedbackConstants
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.widget.*
import android.text.Editable
import android.text.TextWatcher
import org.json.JSONArray
import org.json.JSONObject
import rikka.shizuku.Shizuku
import java.io.File
import java.io.FileOutputStream
import java.io.FileInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private data class CatalogOption(val name: String, val url: String)
    private data class CatalogSkin(
        val id: String,
        val title: String,
        val image: String,
        val options: List<CatalogOption>
    )
    private data class AdminNotice(
        val id: String,
        val title: String,
        val body: String,
        val url: String,
        val createdAtMs: Long
    )

    private class RemoteControlException(
        val kind: String,
        val detail: String,
        val updateUrl: String,
        val requiredVersion: Long
    ) : Exception(detail)

    private val catalogSkins: List<CatalogSkin> by lazy { loadCatalogData() }
    private val catalogImageCache = object : LruCache<String, Bitmap>(12 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }
    private val catalogImageExecutor = Executors.newFixedThreadPool(4)
    private var catalogListContainer: LinearLayout? = null
    private var catalogCountText: TextView? = null
    private var catalogLoadMoreButton: Button? = null
    private var catalogSearchText = ""
    private var catalogCategory = "Semua kategori"
    private var catalogViewMode = "Semua skin"
    private var downloadZipListContainer: LinearLayout? = null
    private var downloadScanStatusText: TextView? = null
    private var downloadAccessButton: Button? = null
    @Volatile private var downloadScanInProgress = false
    private var scannerDownloadZipPath: String? = null
    private data class DownloadZipItem(val path: String, val name: String, val size: Long, val modified: Long, val parent: String)
    private var navigationScroll: HorizontalScrollView? = null
    private var catalogVisibleLimit = 24
    private val catalogFavorites = linkedSetOf<String>()
    private val catalogHistory = mutableListOf<String>()
    private var catalogLoadedState = false
    private val catalogCategories = listOf("Semua kategori", "Collector", "Starlight", "Luckybox", "Legend", "Epic", "Kolaborasi", "Lainnya")
    private val pickZip = 10
    private val downloadDirectoryPath = "/storage/emulated/0/Download"
    private val permissionRequest = 200
    private val notificationRequest = 301
    private val destination = "/storage/emulated/0/Android/data/com.mobile.legends/files/dragon2017/assets"
    private val firebaseApiKey = "AIzaSyBI4w2wOR94NQG3uuPbJzRIaomxKJP1ts8"
    private val firebaseDatabaseUrl = "https://skinml-8871f.firebaseio.com"
    private val licensePrefs by lazy { getSharedPreferences("ryuza_license", MODE_PRIVATE) }
    private val licenseKeyAlias = "ryuza_license_storage_v1"
    private val presenceSessionId: String by lazy {
        licensePrefs.getString("presence_session_id", null)?.takeIf { it.isNotBlank() }
            ?: UUID.randomUUID().toString().replace("-", "").also {
                licensePrefs.edit().putString("presence_session_id", it).apply()
            }
    }
    private val presenceExecutor = Executors.newSingleThreadExecutor()
    @Volatile private var activeLicenseUid: String? = null
    @Volatile private var activeLicenseIdToken: String? = null
    @Volatile private var activityInForeground = false
    @Volatile private var lastFirebaseServerDateMs = 0L
    @Volatile private var lastFirebaseServerElapsedMs = 0L
    @Volatile private var licenseVerified = false
    @Volatile private var licenseCheckInProgress = false
    @Volatile private var remoteControlBlocked = false
    private var remoteControlSerial = ""
    @Volatile private var remoteLatestVersionCode = 0L
    @Volatile private var remoteLatestVersionName = ""
    @Volatile private var remoteUpdateUrl = ""
    @Volatile private var remoteUpdateSha256 = ""
    private var updateSettingsStatus: TextView? = null
    private var updateSettingsButton: Button? = null
    private var activeUpdateDownloadId = -1L
    private var activeUpdateFileName = ""
    private var activeUpdateTargetCode = 0L
    private var activeUpdateTargetName = ""
    private var activeUpdateSha256 = ""
    private var updateProgressDialog: Dialog? = null
    private var updateProgressBar: ProgressBar? = null
    private var updateProgressPercent: TextView? = null
    private var updateProgressDetail: TextView? = null
    private var updateProgressSpeed: TextView? = null
    private var updateProgressStatus: TextView? = null
    private var updatePollRunnable: Runnable? = null
    private var updateLastBytes = 0L
    private var updateLastSampleAt = 0L
    private var pendingInstallFile: File? = null
    private var installLaunchInProgress = false
    private var notificationButton: TextView? = null
    private var adminNotices: List<AdminNotice> = emptyList()
    private var notificationsFetchInProgress = false
    private var lastNotificationFetchElapsed = 0L
    private var lastLicenseCheckAt = 0L
    private val presenceHeartbeat = object : Runnable {
        override fun run() {
            if (licenseVerified && activityInForeground) {
                queuePresenceUpdate(true)
                mainHandler.postDelayed(this, 45_000L)
            }
        }
    }
    private val periodicLicenseCheck = object : Runnable {
        override fun run() {
            if (licenseVerified && !licenseCheckInProgress) {
                val saved = readLicenseSecret("serial").orEmpty()
                if (saved.isNotBlank()) verifySerialKey(saved, automatic = true)
            }
            if (licenseVerified) mainHandler.postDelayed(this, 60_000L)
        }
    }
    private val adminNotificationPoll = object : Runnable {
        override fun run() {
            if (licenseVerified && activityInForeground) {
                refreshAdminNotifications()
                mainHandler.postDelayed(this, 60_000L)
            }
        }
    }
    private var licenseInput: EditText? = null
    private var licenseStatusText: TextView? = null
    private var licenseActionButton: Button? = null
    private val prefs by lazy { getSharedPreferences("zipbuddy_data", MODE_PRIVATE) }
    private var zipUri: Uri? = null
    private var zipName = "Belum ada file dipilih"
    private var extractService: IExtractService? = null
    private var isBinding = false
    private var pendingScan = false
    private var pendingPreview = false
    private var pendingDownloadScan = false
    private var pendingDownloadInstallAfterScan = false
    private var pendingExtraction = false
    private var pendingExtractionOverwrite = false
    private var permissionRequestInFlight = false
    private val selectedFolders = linkedSetOf<String>()
    private var isExtracting = false
    private var pendingNotification: Pair<String, String>? = null
    private var previewInProgress = false
    private var progressDialog: Dialog? = null
    private var resultPopupDialog: Dialog? = null
    private var progressPopupBar: ProgressBar? = null
    private var progressPopupPercent: TextView? = null
    private var progressPopupDetail: TextView? = null
    private var progressPopupStatus: TextView? = null
    private var progressPopupIllustration: ImageView? = null
    private var progressIllustrationRunnable: Runnable? = null
    private var progressIllustrationFrameIndex = 0
    private val mainHandler = Handler(Looper.getMainLooper())
    private var selectedPage = 0
    private val pageViews = mutableListOf<View>()
    private val navItems = mutableListOf<LinearLayout>()
    private lateinit var pageHost: FrameLayout
    private var homeLogoImage: ImageView? = null
    private var homeLogoRing: View? = null
    private var logoFloatAnimator: ValueAnimator? = null
    private var logoPulseAnimator: ValueAnimator? = null
    private lateinit var historyStatText: TextView
    private lateinit var errorStatText: TextView
    private lateinit var storageStatusText: TextView

    private lateinit var statusText: TextView
    private var presenceStatusText: TextView? = null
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

    /** Restore scanner controls after a permission/binding failure so the user can retry. */
    private fun restoreScannerControls() {
        if (::scanButton.isInitialized) scanButton.isEnabled = true
        if (::extractButton.isInitialized) {
            extractButton.isEnabled = selectedFolders.isNotEmpty() && !isExtracting && !previewInProgress
        }
        if (::folderContainer.isInitialized) {
            setFolderChecksEnabled(!isExtracting && !previewInProgress)
        }
    }

    private val bindTimeout: Runnable = Runnable {
        if (isBinding && extractService == null) {
            isBinding = false
            try { Shizuku.unbindUserService(serviceArgs, serviceConnection, true) } catch (_: Exception) { }
            setStatus("Server Shizuku aktif, tetapi extractor tidak merespons. Layanan lama dibersihkan; tekan CEK / HUBUNGKAN SHIZUKU untuk mencoba lagi.", false)
            restoreScannerControls()
            Toast.makeText(this, "Extractor timeout. Coba hubungkan ulang Shizuku.", Toast.LENGTH_LONG).show()
        }
    }
    private val binderReceivedListener: Shizuku.OnBinderReceivedListener = Shizuku.OnBinderReceivedListener {
        if (licenseVerified && ::statusText.isInitialized) checkShizuku()
    }
    private val binderDeadListener: Shizuku.OnBinderDeadListener = Shizuku.OnBinderDeadListener {
        extractService = null
        isBinding = false
        permissionRequestInFlight = false
        mainHandler.removeCallbacks(bindTimeout)
        if (::statusText.isInitialized) {
            setStatus("Server Shizuku terputus. Aktifkan kembali Shizuku.", false)
            restoreScannerControls()
        }
    }

    private val permissionListener: Shizuku.OnRequestPermissionResultListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == permissionRequest) {
            permissionRequestInFlight = false
            if (grantResult == PackageManager.PERMISSION_GRANTED) bindExtractService()
            else {
                pendingScan = false; pendingPreview = false; pendingDownloadScan = false; pendingExtraction = false
                setStatus("Izin Shizuku ditolak. Buka Shizuku → Aplikasi → Ryuza Official Script → Izinkan.", false)
                restoreScannerControls()
            }
        }
    }

    private val serviceConnection: ServiceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, binder: IBinder?) {
            val liveBinder = binder?.takeIf { it.isBinderAlive }
            val remote = liveBinder?.let { IExtractService.Stub.asInterface(it) }
            if (remote == null) {
                extractService = null
                isBinding = false
                mainHandler.removeCallbacks(bindTimeout)
                runOnUiThread {
                    setStatus("Layanan extractor Shizuku gagal dimulai (binder kosong). Coba hubungkan ulang.", false)
                    restoreScannerControls()
                }
                return
            }
            extractService = remote
            isBinding = false
            mainHandler.removeCallbacks(bindTimeout)
            runOnUiThread {
                setStatus("Shizuku aktif • layanan extractor siap", true)
                runPendingShizukuActions()
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            extractService = null
            isBinding = false
            mainHandler.removeCallbacks(bindTimeout)
            runOnUiThread {
                setStatus("Layanan extractor Shizuku terputus. Tekan Hubungkan Ulang.", false)
                restoreScannerControls()
            }
        }

        override fun onBindingDied(name: ComponentName?) {
            extractService = null
            isBinding = false
            mainHandler.removeCallbacks(bindTimeout)
            runOnUiThread {
                setStatus("Binding Shizuku mati. Hubungkan ulang layanan extractor.", false)
                restoreScannerControls()
            }
        }

        override fun onNullBinding(name: ComponentName?) {
            extractService = null
            isBinding = false
            mainHandler.removeCallbacks(bindTimeout)
            runOnUiThread {
                setStatus("Shizuku mengembalikan binder kosong. Periksa instalasi APK.", false)
                restoreScannerControls()
            }
        }
    }

    private val serviceArgs: Shizuku.UserServiceArgs by lazy {
        Shizuku.UserServiceArgs(ComponentName(packageName, ExtractUserService::class.java.name))
            .tag("ryuza_official_asset_extractor")
            .daemon(false)
            .processNameSuffix("ryuza_extract")
            .debuggable(false)
            // Increment UserService version so Shizuku discards any stale v24 process.
            .version(25)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Shizuku.addRequestPermissionResultListener(permissionListener)
        Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
        Shizuku.addBinderDeadListener(binderDeadListener)
        val savedSerial = readLicenseSecret("serial").orEmpty()
        showLicenseGate(savedSerial)
        if (savedSerial.isNotBlank()) {
            updateLicenseStatus("Memverifikasi serial key ke server…", false)
            verifySerialKey(savedSerial, automatic = true)
        }
    }

    @Deprecated("Back navigation is disabled while a mandatory app update or maintenance notice is active")
    override fun onBackPressed() {
        if (remoteControlBlocked) {
            Toast.makeText(this, "Ikuti informasi pembaruan untuk menggunakan aplikasi.", Toast.LENGTH_SHORT).show()
            return
        }
        super.onBackPressed()
    }

    override fun onDestroy() {
        stopHomeLogoAnimations()
        mainHandler.removeCallbacks(presenceHeartbeat)
        mainHandler.removeCallbacks(adminNotificationPoll)
        stopProgressIllustrationAnimation()
        if (licenseVerified) queuePresenceUpdate(false)
        mainHandler.removeCallbacksAndMessages(null)
        try { catalogImageExecutor.shutdownNow() } catch (_: Exception) { }
        progressDialog?.dismiss()
        progressDialog = null
        updatePollRunnable?.let { mainHandler.removeCallbacks(it) }
        updateProgressDialog?.dismiss()
        updateProgressDialog = null
        resultPopupDialog?.dismiss()
        resultPopupDialog = null
        Shizuku.removeRequestPermissionResultListener(permissionListener)
        Shizuku.removeBinderReceivedListener(binderReceivedListener)
        Shizuku.removeBinderDeadListener(binderDeadListener)
        mainHandler.removeCallbacks(bindTimeout)
        try { Shizuku.unbindUserService(serviceArgs, serviceConnection, false) } catch (_: Exception) { }
        try { presenceExecutor.shutdown() } catch (_: Exception) { }
        super.onDestroy()
    }


    override fun onResume() {
        super.onResume()
        activityInForeground = true
        applyImmersiveMode()
        restorePendingUpdateDownload()
        pendingInstallFile?.let { file ->
            if (file.exists() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && packageManager.canRequestPackageInstalls() && !installLaunchInProgress) {
                pendingInstallFile = null
                mainHandler.post { installDownloadedUpdate(file) }
            }
        }
        if (::pageHost.isInitialized && selectedPage == 0) startHomeLogoAnimations()
        if (licenseVerified) {
            startPresenceHeartbeat()
            refreshAdminNotifications()
            mainHandler.removeCallbacks(adminNotificationPoll)
            mainHandler.postDelayed(adminNotificationPoll, 60_000L)
        }
        val savedSerial = readLicenseSecret("serial").orEmpty()
        if (licenseVerified && savedSerial.isNotBlank() && !licenseCheckInProgress &&
            SystemClock.elapsedRealtime() - lastLicenseCheckAt > 60_000L) {
            verifySerialKey(savedSerial, automatic = true)
        }
        if (licenseVerified && ::statusText.isInitialized) checkShizuku()
    }

    override fun onPause() {
        activityInForeground = false
        mainHandler.removeCallbacks(presenceHeartbeat)
        mainHandler.removeCallbacks(adminNotificationPoll)
        stopProgressIllustrationAnimation()
        if (licenseVerified) queuePresenceUpdate(false)
        stopHomeLogoAnimations()
        super.onPause()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyImmersiveMode()
    }

    private fun immersiveFlags(): Int = (
        View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        )

    private fun applyImmersiveMode() {
        if (::pageHost.isInitialized || window.decorView != null) {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = immersiveFlags()
            window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
        }
    }

    private fun applyImmersiveToWindow(target: Window?) {
        if (target == null) return
        @Suppress("DEPRECATION")
        target.decorView.systemUiVisibility = immersiveFlags()
        target.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
    }

    /** Premium license gate: minimal copy, clear focus on serial activation. */
    private fun showLicenseGate(prefill: String = "") {
        licenseVerified = false
        mainHandler.removeCallbacks(periodicLicenseCheck)

        val root = ScrollView(this).apply {
            isFillViewport = true
            overScrollMode = View.OVER_SCROLL_NEVER
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(5, 8, 20), Color.rgb(13, 18, 39), Color.rgb(27, 20, 57)))
        }
        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(22), dp(28), dp(22), dp(28))
            clipChildren = false
            clipToPadding = false
        }
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(22), dp(25), dp(22), dp(22))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(24, 33, 57), Color.rgb(16, 23, 42))).apply {
                cornerRadius = dp(27).toFloat()
                setStroke(dp(1), Color.rgb(65, 79, 117))
            }
            elevation = dp(8).toFloat()
        }

        panel.addView(mascotBadge(82), LinearLayout.LayoutParams(dp(82), dp(82)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            bottomMargin = dp(15)
        })
        panel.addView(pill("NEBULA MEMBER ACCESS", Color.rgb(43, 38, 83), Color.rgb(205, 194, 255)))
        panel.addView(label("Selamat datang di\nRyuza Official", 25f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(11), 0, dp(5))
            letterSpacing = -0.025f
            setLineSpacing(dp(1).toFloat(), 1f)
        })
        panel.addView(label("Masukkan serial key untuk membuka semua fitur.", 12f, Color.rgb(173, 188, 218), false).apply {
            gravity = Gravity.CENTER
            setPadding(dp(4), 0, dp(4), dp(19))
            setLineSpacing(dp(2).toFloat(), 1f)
        })

        val inputLabel = label("MASUKKAN SERIAL KEY", 9f, Color.rgb(192, 183, 255), true).apply {
            letterSpacing = 0.13f
            setPadding(dp(2), 0, 0, dp(8))
        }
        panel.addView(inputLabel, LinearLayout.LayoutParams(-1, -2))

        val inputRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.rgb(10, 17, 32))
                cornerRadius = dp(16).toFloat()
                setStroke(dp(1), Color.rgb(73, 91, 130))
            }
            setPadding(dp(13), dp(3), dp(5), dp(3))
        }
        val input = EditText(this).apply {
            setSingleLine(true)
            hint = "XXXX-XXXX-XXXX-XXXX"
            setText(prefill)
            textSize = 15f
            letterSpacing = 0.055f
            setTextColor(Color.WHITE)
            setHintTextColor(Color.rgb(105, 122, 154))
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_DONE
            background = ColorDrawable(Color.TRANSPARENT)
            setPadding(dp(2), dp(13), dp(4), dp(13))
            filters = arrayOf<android.text.InputFilter>(android.text.InputFilter.LengthFilter(64))
        }
        licenseInput = input
        inputRow.addView(input, LinearLayout.LayoutParams(0, -2, 1f))
        val pasteButton = TextView(this).apply {
            text = "TEMPEL"
            textSize = 9f
            letterSpacing = 0.04f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(215, 207, 255))
            setPadding(dp(11), dp(12), dp(11), dp(12))
            background = rounded(Color.rgb(47, 49, 91), 12)
            isClickable = true
            isFocusable = true
            setOnClickListener {
                try {
                    val clipboard = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    val pasted = clipboard.primaryClip?.takeIf { it.itemCount > 0 }
                        ?.getItemAt(0)?.coerceToText(this@MainActivity)?.toString()?.trim()
                    if (!pasted.isNullOrBlank()) {
                        input.setText(pasted)
                        input.setSelection(input.text?.length ?: 0)
                        updateLicenseStatus("Serial key ditempel. Tekan Aktifkan untuk melanjutkan.", true)
                    } else updateLicenseStatus("Clipboard belum berisi serial key.", false)
                } catch (_: Exception) {
                    updateLicenseStatus("Tidak dapat membaca clipboard. Tempel serial key secara manual.", false)
                }
            }
        }
        inputRow.addView(pasteButton, LinearLayout.LayoutParams(-2, -2).apply { marginStart = dp(5) })
        panel.addView(inputRow, LinearLayout.LayoutParams(-1, -2))

        val status = label("Lisensi akan diverifikasi dengan aman melalui server.", 10f, Color.rgb(162, 178, 207), false).apply {
            gravity = Gravity.CENTER
            maxLines = 3
            setLineSpacing(dp(2).toFloat(), 1f)
            setPadding(dp(11), dp(11), dp(11), dp(11))
            background = rounded(Color.rgb(14, 27, 47), 12)
        }
        licenseStatusText = status
        panel.addView(status, LinearLayout.LayoutParams(-1, -2))

        val action = primaryButton("AKTIFKAN AKSES  →") {
            val serial = input.text?.toString().orEmpty().trim()
            if (serial.isBlank()) updateLicenseStatus("Serial key belum diisi.", false)
            else verifySerialKey(serial, automatic = false)
        }.apply { minHeight = dp(52); textSize = 13f }
        licenseActionButton = action
        panel.addView(action, LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(12) })

        val help = label("Belum punya serial key? Hubungi admin", 10f, Color.rgb(180, 170, 235), true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(17), 0, dp(5))
            isClickable = true
            isFocusable = true
            setOnClickListener { showSupportDialog() }
        }
        panel.addView(help, LinearLayout.LayoutParams(-1, -2))
        panel.addView(label("Lisensi diverifikasi secara online • Ryuza Official", 9f, Color.rgb(112, 129, 160), false).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, 0)
        })
        panel.addView(label(
            "Info perangkat dibatasi pada model HP, versi Android, baterai, dan versi aplikasi saat aplikasi aktif. Tidak mengirim IMEI atau lokasi.",
            8f, Color.rgb(132, 148, 177), false
        ).apply {
            gravity = Gravity.CENTER
            setLineSpacing(dp(2).toFloat(), 1f)
            setPadding(dp(8), dp(9), dp(8), 0)
        })

        outer.addView(panel, LinearLayout.LayoutParams(minOf(dp(460), resources.displayMetrics.widthPixels - dp(44)), -2))
        outer.addView(label("NEBULA STUDIO  ·  RYUZA OFFICIAL", 9f, Color.rgb(100, 117, 151), true).apply {
            gravity = Gravity.CENTER
            letterSpacing = 0.08f
            setPadding(0, dp(22), 0, 0)
        })
        root.addView(outer, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)
        applyImmersiveMode()
        panel.alpha = 0f
        panel.translationY = dp(18).toFloat()
        panel.scaleX = 0.985f
        panel.scaleY = 0.985f
        panel.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
            .setDuration(480L).setInterpolator(DecelerateInterpolator()).start()
        input.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_DONE) {
                val serial = input.text?.toString().orEmpty().trim()
                if (serial.isBlank()) updateLicenseStatus("Serial key belum diisi.", false)
                else verifySerialKey(serial, automatic = false)
                true
            } else false
        }
    }

    private fun updateLicenseStatus(message: String, success: Boolean) {
        runOnUiThread {
            licenseStatusText?.text = message
            licenseStatusText?.setTextColor(if (success) Color.rgb(112, 224, 177) else Color.rgb(255, 177, 161))
        }
    }

    private fun setLicenseBusy(busy: Boolean) {
        runOnUiThread {
            licenseActionButton?.isEnabled = !busy
            licenseActionButton?.text = if (busy) "MEMERIKSA LISENSI…" else "AKTIFKAN AKSES  →"
            licenseInput?.isEnabled = !busy
        }
    }

    private fun verifySerialKey(serialValue: String, automatic: Boolean) {
        val serial = serialValue.trim().uppercase().replace(Regex("\\s+"), "")
        if (licenseCheckInProgress) return
        if (!automatic) {
            try {
                val imm = getSystemService(INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
                licenseInput?.let { imm.hideSoftInputFromWindow(it.windowToken, 0); it.clearFocus() }
            } catch (_: Exception) { }
        }
        val appWasAlreadyOpen = licenseVerified
        licenseCheckInProgress = true
        setLicenseBusy(true)
        updateLicenseStatus("Memeriksa serial key ke Firebase…", false)
        Thread {
            try {
                val credentials = deriveLicenseCredentials(serial)
                val tokenAndUid = getLicenseAuth(serial, credentials.first, credentials.second)
                val idToken = tokenAndUid.first
                val uid = tokenAndUid.second
                val encodedUid = java.net.URLEncoder.encode(uid, "UTF-8")
                val record = firebaseGet("$firebaseDatabaseUrl/licenses/$encodedUid.json", idToken)
                if (record.length() == 0) throw IllegalStateException("LICENSE_NOT_FOUND")
                if (!record.optBoolean("active", false)) throw IllegalStateException("LICENSE_REVOKED")
                val expiresAt = record.optLong("expiresAtMs", 0L)
                val serverNow = lastFirebaseServerDateMs
                if (expiresAt <= 0L) throw IllegalStateException("LICENSE_EXPIRED")
                if (serverNow <= 0L) throw IllegalStateException("SERVER_TIME_UNAVAILABLE")
                if (serverNow >= expiresAt) throw IllegalStateException("LICENSE_EXPIRED")

                // Server-controlled maintenance and mandatory-update gate.
                // The node contains only public release metadata and is readable by active license users.
                val appControl = firebaseGet("$firebaseDatabaseUrl/appControl.json", idToken)
                val currentVersionCode = currentInstalledVersionCode()
                val latestVersionCode = appControl.optLong("latestVersionCode", 0L)
                val minimumVersionCode = appControl.optLong("minSupportedVersionCode", 0L)
                val updateUrl = appControl.optString("updateUrl", "").trim()
                val updateSha256 = appControl.optString("updateSha256", "").trim().lowercase(Locale.ROOT)
                val updateMessage = appControl.optString("updateMessage", "Versi aplikasi ini sudah tidak didukung. Perbarui untuk melanjutkan.")
                val maintenanceMessage = appControl.optString("maintenanceMessage", "Aplikasi sedang dalam pemeliharaan. Silakan coba lagi nanti.")
                remoteLatestVersionCode = latestVersionCode
                remoteLatestVersionName = appControl.optString("latestVersionName", "")
                remoteUpdateUrl = updateUrl
                remoteUpdateSha256 = updateSha256
                runOnUiThread { updateRemoteUpdateSettingsUi() }
                if (appControl.optBoolean("maintenanceEnabled", false)) {
                    throw RemoteControlException("MAINTENANCE", maintenanceMessage, updateUrl, latestVersionCode)
                }
                if (minimumVersionCode > 0L && currentVersionCode < minimumVersionCode) {
                    val latestName = appControl.optString("latestVersionName", "")
                    val detail = buildString {
                        append(updateMessage.ifBlank { "Versi aplikasi ini sudah tidak didukung. Perbarui untuk melanjutkan." })
                        if (latestName.isNotBlank()) append("\nVersi terbaru: ").append(latestName)
                        append("\nVersi minimum yang diizinkan: ").append(minimumVersionCode)
                    }
                    throw RemoteControlException("UPDATE_REQUIRED", detail, updateUrl, minimumVersionCode)
                }

                // Keep licence material encrypted with a non-exportable Android Keystore key.
                writeLicenseSecret("serial", serial)
                writeLicenseSecret("simple_auth_refresh_token", tokenAndUid.third)
                writeLicenseSecret("simple_auth_serial", serial)
                writeLicenseSecret("simple_auth_uid", uid)
                licensePrefs.edit().remove("expiresAtMs").apply()
                activeLicenseUid = uid
                activeLicenseIdToken = idToken
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    licenseCheckInProgress = false
                    licenseVerified = true
                    remoteControlBlocked = false
                    lastLicenseCheckAt = SystemClock.elapsedRealtime()
                    setLicenseBusy(false)
                    if (activityInForeground) startPresenceHeartbeat()
                    if (!appWasAlreadyOpen) openLicensedApp()
                    mainHandler.removeCallbacks(periodicLicenseCheck)
                    mainHandler.postDelayed(periodicLicenseCheck, 60_000L)
                }
            } catch (error: Exception) {
                queuePresenceUpdate(false)
                activeLicenseUid = null
                activeLicenseIdToken = null
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    licenseCheckInProgress = false
                    licenseVerified = false
                    mainHandler.removeCallbacks(periodicLicenseCheck)
                    mainHandler.removeCallbacks(presenceHeartbeat)
                    setLicenseBusy(false)
                    val remoteError = error as? RemoteControlException
                    if (remoteError != null) {
                        remoteControlSerial = serial
                        showRemoteControlScreen(remoteError)
                        return@runOnUiThread
                    }
                    remoteControlBlocked = false
                    val message = readableLicenseError(error.message)
                    if (appWasAlreadyOpen) showLicenseGate(serial)
                    updateLicenseStatus(message, false)
                    if (automatic) licenseInput?.setText(serial)
                }
            }
        }.start()
    }

    private fun installedVersionName(): String = try {
        packageManager.getPackageInfo(packageName, 0).versionName ?: "-"
    } catch (_: Exception) { "-" }

    @Suppress("DEPRECATION")
    private fun packageInfoVersionCode(info: android.content.pm.PackageInfo): Long =
        if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()

    private fun currentInstalledVersionCode(): Long =
        packageInfoVersionCode(packageManager.getPackageInfo(packageName, 0))

    private fun updateRemoteUpdateSettingsUi() {
    val status = updateSettingsStatus ?: return
    val button = updateSettingsButton ?: return
    val installed = try { currentInstalledVersionCode() } catch (_: Exception) { 0L }
    val latest = remoteLatestVersionCode
    val latestName = remoteLatestVersionName.ifBlank { if (latest > 0L) "build $latest" else "Belum dikonfigurasi" }
    val hasLink = remoteUpdateUrl.startsWith("https://", true)
    status.text = buildString {
        append("Versi terpasang: ${installedVersionName()} (build $installed)\n")
        if (latest > installed) {
            append("Pembaruan tersedia: $latestName (build $latest)")
            if (!hasLink) append("\nAdmin belum memasukkan link APK.")
        } else if (latest > 0L) {
            append("Aplikasi sudah menggunakan versi terbaru.")
        } else {
            append("Tekan tombol di bawah untuk memeriksa versi dari server.")
        }
    }
    button.text = "CEK PEMBARUAN TERBARU  ↻"
    button.isEnabled = licenseVerified && !licenseCheckInProgress
    button.setOnClickListener {
        tapFeedback(button)
        refreshUpdateMetadataAndOffer()
    }
}

    private fun refreshUpdateMetadataAndOffer() {
    val token = activeLicenseIdToken
    if (token.isNullOrBlank()) {
        showAnimatedResultPopup(false, "LOGIN DIPERLUKAN", "Masuk dengan serial key aktif sebelum memeriksa pembaruan.")
        return
    }
    updateSettingsButton?.isEnabled = false
    updateSettingsButton?.text = "MEMERIKSA UPDATE…"
    Toast.makeText(this, "Memeriksa versi terbaru…", Toast.LENGTH_SHORT).show()
    Thread {
        try {
            val config = firebaseGet("$firebaseDatabaseUrl/appControl.json", token)
            remoteLatestVersionCode = config.optLong("latestVersionCode", 0L)
            remoteLatestVersionName = config.optString("latestVersionName", "")
            remoteUpdateUrl = config.optString("updateUrl", "").trim()
            remoteUpdateSha256 = config.optString("updateSha256", "").trim().lowercase(Locale.ROOT)
            val minimumCode = config.optLong("minSupportedVersionCode", 0L)
            val updateMessage = config.optString("updateMessage", "Pembaruan Ryuza tersedia.")
            val installed = currentInstalledVersionCode()
            runOnUiThread {
                updateRemoteUpdateSettingsUi()
                when {
                    minimumCode > installed && remoteLatestVersionCode <= installed -> {
                        showAnimatedResultPopup(false, "KONFIGURASI UPDATE BELUM COCOK", "Versi minimum yang diwajibkan lebih tinggi daripada versi APK yang admin publikasikan.", "Samakan Version Code APK, Latest Version Code, dan Minimum Version Code di Admin.")
                    }
                    remoteLatestVersionCode > installed && remoteUpdateUrl.isBlank() -> {
                        showAnimatedResultPopup(false, "LINK APK BELUM DIATUR", updateMessage, "Buka Admin → Kontrol Aplikasi → Update Center, lalu masukkan link asset APK GitHub Release.")
                    }
                    remoteLatestVersionCode > installed -> {
                        val versionName = remoteLatestVersionName.ifBlank { "build ${remoteLatestVersionCode}" }
                        AlertDialog.Builder(this)
                            .setTitle("PEMBARUAN TERSEDIA")
                            .setMessage("${updateMessage.ifBlank { "Versi baru Ryuza sudah tersedia." }}\n\nTerpasang: ${installedVersionName()} (build $installed)\nTerbaru: $versionName (build $remoteLatestVersionCode)\n\nLink APK akan diperiksa sebelum installer dibuka.")
                            .setNegativeButton("NANTI", null)
                            .setPositiveButton("UNDUH & PERBARUI") { _, _ ->
                                startInAppUpdateDownload(remoteUpdateUrl, remoteLatestVersionCode, versionName, remoteUpdateSha256)
                            }
                            .show()
                    }
                    else -> showAnimatedResultPopup(true, "APLIKASI SUDAH TERBARU", "Ryuza Official sudah menggunakan versi terbaru.", "Versi ${installedVersionName()} • build $installed")
                }
            }
        } catch (error: Exception) {
            runOnUiThread {
                updateRemoteUpdateSettingsUi()
                showAnimatedResultPopup(false, "GAGAL MEMERIKSA UPDATE", "Ryuza tidak dapat mengambil informasi versi dari Firebase.", error.message.orEmpty())
            }
        }
    }.start()
}



private fun normalizeUpdateDownloadUrl(raw: String): String {
    val input = raw.trim()
    val uri = Uri.parse(input)
    require(uri.scheme.equals("https", true)) { "Link pembaruan harus menggunakan HTTPS." }
    val host = (uri.host ?: "").lowercase(Locale.ROOT)
    if (host == "drive.google.com" || host == "www.drive.google.com") {
        val segments = uri.pathSegments
        val fileIndex = segments.indexOf("d")
        val fileId = when {
            fileIndex >= 0 && fileIndex + 1 < segments.size -> segments[fileIndex + 1]
            !uri.getQueryParameter("id").isNullOrBlank() -> uri.getQueryParameter("id")
            else -> null
        }
        require(!fileId.isNullOrBlank()) { "Link Google Drive tidak berisi ID file. Gunakan link Bagikan file." }
        return Uri.parse("https://drive.google.com/uc")
            .buildUpon().appendQueryParameter("export", "download")
            .appendQueryParameter("id", fileId).appendQueryParameter("confirm", "t").build().toString()
    }
    if (host == "dropbox.com" || host == "www.dropbox.com") {
        return uri.buildUpon().clearQuery().apply {
            uri.queryParameterNames.filterNot { it == "dl" }.forEach { key ->
                uri.getQueryParameters(key).forEach { value -> appendQueryParameter(key, value) }
            }
            appendQueryParameter("dl", "1")
        }.build().toString()
    }
    if (host == "github.com") {
        val segments = uri.pathSegments
        require(segments.size >= 6 && segments[2] == "releases" && segments[3] == "download") {
            "Link GitHub harus berupa asset Release: github.com/pemilik/repo/releases/download/tag/nama.apk. Link Actions Artifact/ZIP tidak dapat dipasang sebagai APK."
        }
        val assetName = segments.last()
        require(assetName.endsWith(".apk", true)) {
            "Asset GitHub yang dipilih bukan file .apk. Upload file APK, bukan ZIP project atau Actions Artifact."
        }
    }
    require(!input.contains("/actions/runs/", true) && !input.contains("/suites/", true)) {
        "Link GitHub Actions Artifact tidak didukung. Gunakan link GitHub Releases untuk file APK langsung."
    }
    return uri.toString()
}

    private fun startInAppUpdateDownload(rawUrl: String, targetCode: Long, targetName: String, sha256: String) {
        if (activeUpdateDownloadId > 0L) {
            Toast.makeText(this, "Unduhan pembaruan sedang berjalan.", Toast.LENGTH_SHORT).show()
            showUpdateDownloadDialog()
            return
        }
        if (rawUrl.isBlank()) {
            showAnimatedResultPopup(false, "LINK UPDATE BELUM ADA", "Admin belum memasukkan link APK terbaru.", "Buka dashboard admin dan isi LINK DOWNLOAD APK.")
            return
        }
        try {
            val downloadUrl = normalizeUpdateDownloadUrl(rawUrl)
            val safeVersion = (targetName.ifBlank { "build$targetCode" }).replace(Regex("[^A-Za-z0-9._-]"), "_")
            val fileName = "Ryuza-Official-$safeVersion.apk"
            val destinationDir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                ?: throw IllegalStateException("Penyimpanan aplikasi tidak tersedia.")
            File(destinationDir, fileName).takeIf { it.exists() }?.delete()
            val request = DownloadManager.Request(Uri.parse(downloadUrl)).apply {
                setTitle("Ryuza Official $safeVersion")
                setDescription("Mengunduh pembaruan aplikasi Ryuza Official")
                setMimeType("application/vnd.android.package-archive")
                addRequestHeader("User-Agent", "RyuzaOfficial-Updater/2.4.6")
                addRequestHeader("Accept", "application/vnd.android.package-archive,application/octet-stream,*/*")
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setAllowedOverMetered(true)
                setAllowedOverRoaming(false)
                setDestinationInExternalFilesDir(this@MainActivity, Environment.DIRECTORY_DOWNLOADS, fileName)
            }
            val manager = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
            val queuedDownloadId = manager.enqueue(request)
            require(queuedDownloadId > 0L) { "Android Download Manager menolak permintaan unduhan." }
            activeUpdateDownloadId = queuedDownloadId
            activeUpdateFileName = fileName
            activeUpdateTargetCode = targetCode
            activeUpdateTargetName = targetName
            activeUpdateSha256 = sha256.trim().lowercase(Locale.ROOT)
            prefs.edit()
                .putLong("update_download_id", activeUpdateDownloadId)
                .putString("update_file_name", activeUpdateFileName)
                .putLong("update_target_code", activeUpdateTargetCode)
                .putString("update_target_name", activeUpdateTargetName)
                .putString("update_sha256", activeUpdateSha256)
                .apply()
            updateLastBytes = 0L
            updateLastSampleAt = SystemClock.elapsedRealtime()
            showUpdateDownloadDialog()
            pollUpdateDownload()
        } catch (error: Exception) {
            clearUpdateDownloadState()
            showAnimatedResultPopup(false, "GAGAL MEMULAI UPDATE", "Ryuza tidak dapat memulai unduhan APK.", error.message.orEmpty())
        }
    }

    private fun showUpdateDownloadDialog() {
        if (isFinishing || isDestroyed) return
        updateProgressDialog?.dismiss()
        val dialog = Dialog(this)
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(23), dp(24), dp(23), dp(20))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(25, 32, 61), Color.rgb(13, 23, 42))).apply {
                cornerRadius = dp(27).toFloat()
                setStroke(dp(1), Color.rgb(89, 102, 161))
            }
            elevation = dp(16).toFloat()
        }
        panel.addView(mascotBadge(66), LinearLayout.LayoutParams(dp(66), dp(66)).apply {
            gravity = Gravity.CENTER_HORIZONTAL; bottomMargin = dp(12)
        })
        panel.addView(label("RYUZA UPDATE CENTER", 9f, Color.rgb(177, 164, 255), true).apply {
            gravity = Gravity.CENTER; letterSpacing = .13f
        })
        panel.addView(label("Mengunduh pembaruan", 20f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(7), 0, dp(5))
        })
        panel.addView(label(activeUpdateTargetName.ifBlank { "Versi terbaru Ryuza Official" }, 11f, Color.rgb(176, 192, 222), false).apply {
            gravity = Gravity.CENTER; setPadding(0, 0, 0, dp(18))
        })
        val progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100; progress = 0; isIndeterminate = false
            progressTintList = android.content.res.ColorStateList.valueOf(Color.rgb(159, 132, 255))
            progressBackgroundTintList = android.content.res.ColorStateList.valueOf(Color.rgb(46, 59, 91))
        }
        panel.addView(progress, LinearLayout.LayoutParams(-1, dp(9)))
        val percent = label("0%", 23f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(13), 0, dp(4))
        }
        panel.addView(percent)
        val detail = label("Menyiapkan unduhan…", 10f, Color.rgb(164, 181, 214), false).apply { gravity = Gravity.CENTER }
        panel.addView(detail)
        val speed = label("Menghubungkan ke server", 9f, Color.rgb(125, 146, 184), false).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(5), 0, dp(17))
        }
        panel.addView(speed)
        val cancel = makeSecondaryButton("BATALKAN UNDUHAN") {
            AlertDialog.Builder(this).setTitle("Batalkan pembaruan?")
                .setMessage("Unduhan APK yang sedang berjalan akan dihentikan.")
                .setNegativeButton("LANJUTKAN", null)
                .setPositiveButton("BATALKAN") { _, _ -> cancelUpdateDownload() }
                .show()
        }
        panel.addView(cancel, LinearLayout.LayoutParams(-1, dp(46)))
        dialog.setContentView(panel)
        dialog.setCancelable(false)
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setLayout((resources.displayMetrics.widthPixels - dp(42)).coerceAtMost(dp(420)), WindowManager.LayoutParams.WRAP_CONTENT)
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            setDimAmount(.72f)
        }
        updateProgressDialog = dialog
        updateProgressBar = progress
        updateProgressPercent = percent
        updateProgressDetail = detail
        updateProgressSpeed = speed
        updateProgressStatus = detail
        dialog.show()
        dialog.window?.setLayout((resources.displayMetrics.widthPixels - dp(42)).coerceAtMost(dp(420)), WindowManager.LayoutParams.WRAP_CONTENT)
        panel.alpha = 0f; panel.translationY = dp(18).toFloat()
        panel.animate().alpha(1f).translationY(0f).setDuration(260L).setInterpolator(DecelerateInterpolator()).start()
    }

    private fun pollUpdateDownload() {
        updatePollRunnable?.let { mainHandler.removeCallbacks(it) }
        val runnable = object : Runnable {
            override fun run() {
                val id = activeUpdateDownloadId
                if (id <= 0L) return
                val manager = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
                val cursor = manager.query(DownloadManager.Query().setFilterById(id))
                if (cursor == null) {
                    failUpdateDownload("Data unduhan tidak ditemukan di Download Manager.")
                    return
                }
                var status = DownloadManager.STATUS_FAILED
                var reason = 0
                var downloaded = 0L
                var total = -1L
                cursor.use {
                    if (!it.moveToFirst()) {
                        failUpdateDownload("Unduhan pembaruan tidak ditemukan.")
                        return
                    }
                    status = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                    reason = it.getInt(it.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))
                    downloaded = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                    total = it.getLong(it.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                }
                val now = SystemClock.elapsedRealtime()
                val elapsed = (now - updateLastSampleAt).coerceAtLeast(1L)
                val speedBytes = ((downloaded - updateLastBytes).coerceAtLeast(0L) * 1000L) / elapsed
                updateLastBytes = downloaded
                updateLastSampleAt = now
                val percent = if (total > 0L) ((downloaded * 100L) / total).toInt().coerceIn(0, 100) else 0
                updateProgressBar?.isIndeterminate = total <= 0L
                updateProgressBar?.progress = percent
                updateProgressPercent?.text = if (total > 0L) "$percent%" else "…"
                updateProgressDetail?.text = if (total > 0L) "${formatBytes(downloaded)} dari ${formatBytes(total)}" else "${formatBytes(downloaded)} telah diterima"
                updateProgressSpeed?.text = "${formatBytes(speedBytes)}/detik  •  Unduhan aman di latar belakang"
                when (status) {
                    DownloadManager.STATUS_SUCCESSFUL -> {
                        updatePollRunnable = null
                        updateProgressDialog?.dismiss(); updateProgressDialog = null
                        val directory = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                        val file = if (directory != null) File(directory, activeUpdateFileName) else null
                        val expectedCode = activeUpdateTargetCode
                        val expectedName = activeUpdateTargetName
                        val expectedSha = activeUpdateSha256
                        clearUpdateDownloadState(keepFile = true)
                        if (file == null || !file.exists() || file.length() <= 0L) {
                            showAnimatedResultPopup(false, "FILE UPDATE TIDAK DITEMUKAN", "Unduhan selesai tetapi file APK tidak tersedia.", "Coba gunakan link download langsung atau hosting lain.")
                        } else {
                            verifyUpdateApkAndInstall(file, expectedCode, expectedName, expectedSha)
                        }
                        return
                    }
                    DownloadManager.STATUS_FAILED -> {
                        failUpdateDownload(downloadFailureReason(reason))
                        return
                    }
                    DownloadManager.STATUS_PAUSED -> updateProgressDetail?.text = "Unduhan dijeda oleh sistem. Menunggu jaringan…"
                    DownloadManager.STATUS_PENDING -> updateProgressDetail?.text = "Menunggu antrean Download Manager…"
                    DownloadManager.STATUS_RUNNING -> updateProgressStatus?.text = "Sedang mengunduh file APK…"
                }
                updatePollRunnable = this
                mainHandler.postDelayed(this, 400L)
            }
        }
        updatePollRunnable = runnable
        mainHandler.post(runnable)
    }

    private fun downloadFailureReason(reason: Int): String = when {
        reason in 400..599 -> "Server mengembalikan HTTP $reason. Periksa tag Release, nama asset APK, dan pastikan Release bersifat publik."
        reason == DownloadManager.ERROR_CANNOT_RESUME -> "Server memutus unduhan dan tidak mendukung resume. Coba ulangi."
        reason == DownloadManager.ERROR_DEVICE_NOT_FOUND -> "Penyimpanan tujuan tidak tersedia."
        reason == DownloadManager.ERROR_FILE_ALREADY_EXISTS -> "File update sudah ada. Hapus file lama atau ulangi unduhan."
        reason == DownloadManager.ERROR_FILE_ERROR -> "Terjadi kesalahan saat menyimpan file APK."
        reason == DownloadManager.ERROR_HTTP_DATA_ERROR -> "Server mengirim data yang bukan APK atau koneksi terputus. Gunakan link asset Release langsung."
        reason == DownloadManager.ERROR_INSUFFICIENT_SPACE -> "Penyimpanan HP tidak cukup untuk mengunduh pembaruan."
        reason == DownloadManager.ERROR_TOO_MANY_REDIRECTS -> "Link update terlalu banyak mengalihkan halaman. Gunakan link APK langsung."
        reason == DownloadManager.ERROR_UNHANDLED_HTTP_CODE -> "Server menolak unduhan. Pastikan GitHub Release atau file Drive dapat diakses publik tanpa login."
        reason == DownloadManager.ERROR_UNKNOWN -> "Unduhan gagal. Periksa link, koneksi, dan izin akses file."
        else -> "Unduhan gagal (kode $reason). Pastikan link mengarah ke file APK langsung, bukan halaman web atau ZIP."
    }

    private fun failUpdateDownload(message: String) {
        updatePollRunnable?.let { mainHandler.removeCallbacks(it) }
        updatePollRunnable = null
        updateProgressDialog?.dismiss(); updateProgressDialog = null
        clearUpdateDownloadState()
        showAnimatedResultPopup(false, "UNDUHAN UPDATE GAGAL", message, "Coba link APK langsung HTTPS, GitHub Releases, atau Google Drive dengan akses publik.")
    }

    private fun cancelUpdateDownload() {
        updatePollRunnable?.let { mainHandler.removeCallbacks(it) }
        updatePollRunnable = null
        if (activeUpdateDownloadId > 0L) {
            try { (getSystemService(DOWNLOAD_SERVICE) as DownloadManager).remove(activeUpdateDownloadId) } catch (_: Exception) { }
        }
        updateProgressDialog?.dismiss(); updateProgressDialog = null
        clearUpdateDownloadState()
        Toast.makeText(this, "Unduhan pembaruan dibatalkan.", Toast.LENGTH_SHORT).show()
    }

    private fun restorePendingUpdateDownload() {
        if (activeUpdateDownloadId > 0L) return
        val savedId = prefs.getLong("update_download_id", -1L)
        if (savedId <= 0L) return
        activeUpdateDownloadId = savedId
        activeUpdateFileName = prefs.getString("update_file_name", "Ryuza-Official-Update.apk").orEmpty()
        activeUpdateTargetCode = prefs.getLong("update_target_code", 0L)
        activeUpdateTargetName = prefs.getString("update_target_name", "").orEmpty()
        activeUpdateSha256 = prefs.getString("update_sha256", "").orEmpty()
        showUpdateDownloadDialog()
        pollUpdateDownload()
    }

    private fun clearUpdateDownloadState(keepFile: Boolean = false) {
        if (!keepFile && activeUpdateFileName.isNotBlank()) {
            getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)?.let { File(it, activeUpdateFileName).takeIf(File::exists)?.delete() }
        }
        activeUpdateDownloadId = -1L
        activeUpdateFileName = ""
        activeUpdateTargetCode = 0L
        activeUpdateTargetName = ""
        activeUpdateSha256 = ""
        prefs.edit().remove("update_download_id").remove("update_file_name")
            .remove("update_target_code").remove("update_target_name").remove("update_sha256").apply()
    }

    private fun formatBytes(value: Long): String {
        if (value < 1024L) return "$value B"
        val units = arrayOf("KB", "MB", "GB")
        var amount = value.toDouble()
        var index = -1
        do { amount /= 1024.0; index++ } while (amount >= 1024.0 && index < units.lastIndex)
        return String.format(Locale.US, "%.1f %s", amount, units[index.coerceIn(0, units.lastIndex)])
    }

    @Suppress("DEPRECATION")
    private fun signingCertificateDigests(info: android.content.pm.PackageInfo): Set<String> {
        val signatures = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            info.signingInfo?.apkContentsSigners
        } else {
            info.signatures
        } ?: return emptySet()
        return signatures.map { signature ->
            MessageDigest.getInstance("SHA-256").digest(signature.toByteArray())
                .joinToString("") { byte -> "%02x".format(byte) }
        }.toSet()
    }

    private fun verifyUpdateApkAndInstall(file: File, expectedCode: Long, expectedName: String, expectedSha256: String) {
        showAnimatedResultPopup(true, "UNDUHAN SELESAI", "File update berhasil diunduh. Memeriksa paket dan keamanannya…", file.name)
        Thread {
            try {
                require(file.extension.equals("apk", true)) { "File dari link bukan berformat .apk. Google Drive mungkin mengirim halaman konfirmasi HTML." }
                require(file.length() > 100_000L) { "Ukuran file terlalu kecil untuk APK yang valid." }
                val signingFlag = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) PackageManager.GET_SIGNING_CERTIFICATES else PackageManager.GET_SIGNATURES
                val archive = packageManager.getPackageArchiveInfo(file.absolutePath, signingFlag)
                    ?: throw IllegalStateException("File yang diunduh bukan APK Android yang valid. Server mungkin mengirim halaman HTML, 404, atau ZIP.")
                require(archive.packageName == packageName) {
                    "Package APK tidak cocok. Diharapkan $packageName, tetapi file berisi ${archive.packageName}. Build APK dengan applicationId $packageName."
                }
                val archiveCode = packageInfoVersionCode(archive)
                val installedCode = currentInstalledVersionCode()
                require(archiveCode > installedCode) {
                    "Version Code APK ($archiveCode) tidak lebih tinggi dari versi terpasang ($installedCode). Naikkan versionCode di app/build.gradle.kts lalu build ulang APK."
                }
                if (expectedCode > 0L) require(archiveCode == expectedCode) {
                    "Version Code APK adalah $archiveCode, tetapi Admin mengatur $expectedCode. Samakan Latest Version Code dengan versionCode di APK."
                }
                val installedInfo = packageManager.getPackageInfo(packageName, signingFlag)
                val installedSigners = signingCertificateDigests(installedInfo)
                val downloadedSigners = signingCertificateDigests(archive)
                require(installedSigners.isNotEmpty() && downloadedSigners.isNotEmpty()) {
                    "Sertifikat penandatangan APK tidak dapat dibaca. Build ulang APK dengan signing configuration yang valid."
                }
                require(installedSigners == downloadedSigners) {
                    "Tanda tangan APK berbeda dari aplikasi yang terpasang. GitHub Actions mungkin memakai debug keystore baru. Gunakan keystore tetap yang sama untuk setiap build. Jika aplikasi lama dibuat dengan debug key sementara, instal rilis stable-key pertama secara manual satu kali."
                }
                if (expectedSha256.isNotBlank()) {
                    require(expectedSha256.matches(Regex("^[a-fA-F0-9]{64}$"))) { "SHA-256 dari admin tidak valid." }
                    val actualSha = sha256Of(file)
                    require(actualSha.equals(expectedSha256, true)) { "Checksum SHA-256 tidak cocok. File update dibatalkan demi keamanan." }
                }
                runOnUiThread {
                    showAnimatedResultPopup(true, "APK TERVERIFIKASI", "Paket dan versi aplikasi cocok. Installer Android akan dibuka.", "${expectedName.ifBlank { "Ryuza Official" }} • build $archiveCode")
                    installDownloadedUpdate(file)
                }
            } catch (error: Exception) {
                runOnUiThread {
                    file.delete()
                    showAnimatedResultPopup(false, "APK UPDATE DITOLAK", "File pembaruan tidak lolos pemeriksaan.", error.message.orEmpty())
                }
            }
        }.start()
    }

    private fun sha256Of(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count <= 0) break
                digest.update(buffer, 0, count)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun installDownloadedUpdate(file: File) {
        if (!file.exists()) {
            showAnimatedResultPopup(false, "FILE UPDATE HILANG", "APK tidak ditemukan. Silakan unduh kembali.")
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !packageManager.canRequestPackageInstalls()) {
            pendingInstallFile = file
            AlertDialog.Builder(this)
                .setTitle("Izinkan instalasi pembaruan")
                .setMessage("Android perlu izin 'Izinkan dari sumber ini' untuk memasang pembaruan Ryuza. Setelah diaktifkan, kembali ke aplikasi untuk melanjutkan.")
                .setNegativeButton("NANTI", null)
                .setPositiveButton("BUKA PENGATURAN") { _, _ ->
                    try { startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName"))) }
                    catch (_: Exception) { pendingInstallFile = null; Toast.makeText(this, "Pengaturan sumber instalasi tidak dapat dibuka.", Toast.LENGTH_LONG).show() }
                }.show()
            return
        }
        try {
            val contentUri = FileProvider.getUriForFile(this, "$packageName.updateprovider", file)
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            installLaunchInProgress = true
            startActivity(installIntent)
            mainHandler.postDelayed({ installLaunchInProgress = false }, 2500L)
        } catch (error: Exception) {
            installLaunchInProgress = false
            showAnimatedResultPopup(false, "INSTALLER TIDAK DAPAT DIBUKA", "Android gagal membuka pemasang aplikasi.", error.message.orEmpty())
        }
    }

    private fun showRemoteControlScreen(remote: RemoteControlException) {
        remoteControlBlocked = true
        stopHomeLogoAnimations()
        mainHandler.removeCallbacks(presenceHeartbeat)
        mainHandler.removeCallbacks(periodicLicenseCheck)
        mainHandler.removeCallbacks(adminNotificationPoll)
        val updateRequired = remote.kind == "UPDATE_REQUIRED"
        val root = ScrollView(this).apply {
            isFillViewport = true
            overScrollMode = View.OVER_SCROLL_NEVER
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(6, 10, 22), Color.rgb(13, 19, 39), Color.rgb(24, 19, 48)))
        }
        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(22), dp(28), dp(22), dp(28))
        }
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(22), dp(24), dp(22), dp(22))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(24, 33, 57), Color.rgb(16, 23, 42))).apply {
                cornerRadius = dp(26).toFloat()
                setStroke(dp(1), Color.rgb(73, 84, 121))
            }
            elevation = dp(8).toFloat()
        }
        panel.addView(mascotBadge(88), LinearLayout.LayoutParams(dp(88), dp(88)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            bottomMargin = dp(15)
        })
        panel.addView(pill(if (updateRequired) "PEMBARUAN WAJIB" else "PEMELIHARAAN SISTEM",
            if (updateRequired) Color.rgb(63, 48, 94) else Color.rgb(65, 55, 36),
            if (updateRequired) Color.rgb(220, 207, 255) else Color.rgb(255, 221, 155)))
        panel.addView(label(if (updateRequired) "Perbarui Aplikasi" else "Sedang Maintenance",
            23f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(13), 0, dp(8))
        })
        panel.addView(label(remote.detail, 12f, Color.rgb(181, 194, 220), false).apply {
            gravity = Gravity.CENTER
            setLineSpacing(dp(3).toFloat(), 1f)
            setPadding(dp(2), 0, dp(2), dp(16))
        }, LinearLayout.LayoutParams(-1, -2))

        if (updateRequired) {
            val download = primaryButton(if (remote.updateUrl.startsWith("https://", true)) "UNDUH & PERBARUI APLIKASI  →" else "LINK UPDATE BELUM DISEDIAKAN") {
                if (remote.updateUrl.startsWith("https://", true)) {
                    startInAppUpdateDownload(remote.updateUrl, maxOf(remoteLatestVersionCode, remote.requiredVersion), remoteLatestVersionName, remoteUpdateSha256)
                } else {
                    showAnimatedResultPopup(false, "LINK UPDATE BELUM ADA", "Admin belum memasukkan link APK langsung.", "Hubungi admin untuk menerbitkan Release APK terlebih dahulu.")
                }
            }
            download.isEnabled = remote.updateUrl.startsWith("https://", true)
            panel.addView(download, LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(5) })
        } else if (remote.updateUrl.startsWith("https://", true)) {
            panel.addView(makeSecondaryButton("UNDUH PEMBARUAN DI DALAM APLIKASI") {
                startInAppUpdateDownload(remote.updateUrl, remoteLatestVersionCode, remoteLatestVersionName, remoteUpdateSha256)
            }, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(5) })
        }
        panel.addView(makeSecondaryButton("CEK KEMBALI") {
            val serial = remoteControlSerial.ifBlank { readLicenseSecret("serial").orEmpty() }
            if (serial.isBlank()) showLicenseGate() else verifySerialKey(serial, automatic = true)
        }, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(9) })
        panel.addView(label("RYUZA OFFICIAL  •  PEMERIKSAAN VERSI OTOMATIS", 9f,
            Color.rgb(114, 128, 164), true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(18), 0, 0)
        })
        outer.addView(panel, LinearLayout.LayoutParams(-1, -2))
        root.addView(outer, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)
    }

    /**
     * Encrypts cached licence data with an AES/GCM key generated inside Android Keystore.
     * Legacy plaintext values are migrated on first read and removed from preferences.
     */
    private fun licenseStorageKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = keyStore.getKey(licenseKeyAlias, null) as? SecretKey
        if (existing != null) return existing
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        val spec = KeyGenParameterSpec.Builder(
            licenseKeyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setRandomizedEncryptionRequired(true)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun encryptLicenseValue(value: String): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, licenseStorageKey())
        val encrypted = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
        val packed = cipher.iv + encrypted
        return Base64.encodeToString(packed, Base64.NO_WRAP)
    }

    private fun decryptLicenseValue(encoded: String): String {
        val packed = Base64.decode(encoded, Base64.NO_WRAP)
        if (packed.size <= 12) throw IllegalStateException("LICENSE_STORAGE_INVALID")
        val iv = packed.copyOfRange(0, 12)
        val ciphertext = packed.copyOfRange(12, packed.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, licenseStorageKey(), GCMParameterSpec(128, iv))
        return String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    }

    private fun readLicenseSecret(key: String): String? {
        val encryptedName = "enc_$key"
        val encrypted = licensePrefs.getString(encryptedName, null)
        if (!encrypted.isNullOrBlank()) {
            return try {
                decryptLicenseValue(encrypted)
            } catch (_: Exception) {
                // Keystore key may have been invalidated (e.g. after device security reset): fail closed.
                licensePrefs.edit().remove(encryptedName).remove(key).apply()
                null
            }
        }
        val legacy = licensePrefs.getString(key, null)
        if (!legacy.isNullOrBlank()) {
            try {
                writeLicenseSecret(key, legacy)
                licensePrefs.edit().remove(key).apply()
            } catch (_: Exception) {
                licensePrefs.edit().remove(key).apply()
                return null
            }
        }
        return legacy
    }

    private fun writeLicenseSecret(key: String, value: String) {
        val encrypted = encryptLicenseValue(value)
        licensePrefs.edit().putString("enc_$key", encrypted).remove(key).apply()
    }

    private fun removeLicenseSecret(key: String) {
        licensePrefs.edit().remove(key).remove("enc_$key").apply()
    }

    /** Derives a Firebase Auth account from the manually chosen serial key. */
    private fun deriveLicenseCredentials(serial: String): Pair<String, String> {
        if (serial.length < 10 || serial.length > 64 || !serial.matches(Regex("[A-Z0-9_-]+"))) {
            throw IllegalStateException("FORMAT_INVALID")
        }
        fun sha256(value: String): String {
            val bytes = java.security.MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
            return bytes.joinToString("") { "%02x".format(it) }
        }
        val emailHash = sha256("ryuza-license-email-v1:$serial")
        val passwordHash = sha256("ryuza-license-password-v1:$serial")
        return Pair("key-${emailHash.take(40)}@ryuza-license.app", "$passwordHash!Rz9")
    }

    private fun getLicenseAuth(serial: String, email: String, password: String): Triple<String, String, String> {
        val storedSerial = readLicenseSecret("simple_auth_serial")
        val savedRefresh = readLicenseSecret("simple_auth_refresh_token")
        if (storedSerial == serial && !savedRefresh.isNullOrBlank()) {
            try {
                val refreshed = firebaseRefreshToken(savedRefresh)
                val newIdToken = refreshed.optString("id_token")
                val newRefresh = refreshed.optString("refresh_token", savedRefresh)
                val uid = readLicenseSecret("simple_auth_uid").orEmpty()
                if (newIdToken.isNotBlank() && uid.isNotBlank()) return Triple(newIdToken, uid, newRefresh)
            } catch (_: Exception) {
                removeLicenseSecret("simple_auth_refresh_token")
            }
        }
        val signedIn = firebasePost(
            "https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=$firebaseApiKey",
            JSONObject().put("email", email).put("password", password).put("returnSecureToken", true),
            null
        )
        val idToken = signedIn.optString("idToken")
        val refreshToken = signedIn.optString("refreshToken")
        val uid = signedIn.optString("localId")
        if (idToken.isBlank() || refreshToken.isBlank() || uid.isBlank()) {
            throw IllegalStateException("LICENSE_NOT_FOUND")
        }
        return Triple(idToken, uid, refreshToken)
    }

    /** Start a foreground heartbeat so the admin dashboard can count currently-online licence users. */
    private fun startPresenceHeartbeat() {
        mainHandler.removeCallbacks(presenceHeartbeat)
        if (!licenseVerified || !activityInForeground) return
        queuePresenceUpdate(true)
        mainHandler.postDelayed(presenceHeartbeat, 45_000L)
    }

    private fun updatePresenceStatus(message: String, success: Boolean) {
        runOnUiThread {
            presenceStatusText?.text = message
            presenceStatusText?.setTextColor(if (success) Color.rgb(112, 224, 177) else Color.rgb(255, 177, 161))
        }
    }

    /** Presence writes are best-effort; a monitoring failure must never block ZIP extraction. */
    private fun queuePresenceUpdate(online: Boolean) {
        val uid = activeLicenseUid
        val idToken = activeLicenseIdToken
        if (uid.isNullOrBlank() || idToken.isNullOrBlank()) {
            if (online) updatePresenceStatus("Status online: belum ada sesi lisensi aktif", false)
            return
        }
        val sessionId = presenceSessionId
        try {
            presenceExecutor.execute {
                try {
                    firebaseWritePresence(uid, sessionId, idToken, online)
                    Log.i("RyuzaPresence", "Presence update OK (online=$online, uid=$uid)")
                    updatePresenceStatus(if (online) "Status online: TERHUBUNG" else "Status online: OFFLINE", true)
                } catch (error: Exception) {
                    val detail = (error.message ?: error.javaClass.simpleName).take(110)
                    Log.w("RyuzaPresence", "Presence update failed (online=$online): $detail", error)
                    updatePresenceStatus("Status online: GAGAL • $detail", false)
                }
            }
        } catch (error: Exception) {
            val detail = error.message ?: "executor tidak tersedia"
            Log.w("RyuzaPresence", "Presence executor is unavailable", error)
            if (online) updatePresenceStatus("Status online: GAGAL • $detail", false)
        }
    }

    /** Estimate Firebase server time from its HTTP Date header; avoids sending a .sv placeholder through strict validation. */
    private fun currentFirebaseServerTimeMs(): Long {
        val serverAnchor = lastFirebaseServerDateMs
        val elapsedAnchor = lastFirebaseServerElapsedMs
        return if (serverAnchor > 0L && elapsedAnchor > 0L) {
            val elapsed = (SystemClock.elapsedRealtime() - elapsedAnchor).coerceAtLeast(0L)
            serverAnchor + elapsed
        } else {
            // Fallback only until the first successful Firebase response supplies its Date header.
            System.currentTimeMillis()
        }
    }

    /**
     * Collects a small, transparent device snapshot for the admin's active-licence dashboard.
     * No hardware identifier, phone number, contacts, files, or location is collected.
     */
    private fun collectDevicePresenceInfo(): JSONObject {
        val batteryIntent = try {
            applicationContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        } catch (error: Exception) {
            Log.w("RyuzaPresence", "Unable to read battery status", error)
            null
        }

        val level = batteryIntent?.getIntExtra("level", -1) ?: -1
        val scale = batteryIntent?.getIntExtra("scale", -1) ?: -1
        val batteryPercent = if (level >= 0 && scale > 0) {
            ((level * 100f) / scale).toInt().coerceIn(0, 100)
        } else -1
        val batteryStatusCode = batteryIntent?.getIntExtra(android.os.BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = batteryStatusCode == android.os.BatteryManager.BATTERY_STATUS_CHARGING ||
            batteryStatusCode == android.os.BatteryManager.BATTERY_STATUS_FULL
        val batteryStatus = when (batteryStatusCode) {
            android.os.BatteryManager.BATTERY_STATUS_CHARGING -> "Mengisi"
            android.os.BatteryManager.BATTERY_STATUS_FULL -> "Penuh"
            android.os.BatteryManager.BATTERY_STATUS_DISCHARGING -> "Mengosongkan"
            android.os.BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Tidak mengisi"
            else -> "Tidak diketahui"
        }
        fun clean(value: String?, limit: Int): String = (value ?: "")
            .replace(Regex("[\\r\\n\\t]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(limit)
            .ifBlank { "Tidak diketahui" }

        val packageInfo = try {
            packageManager.getPackageInfo(packageName, 0)
        } catch (error: Exception) {
            Log.w("RyuzaPresence", "Unable to read app version", error)
            null
        }
        val appVersion = packageInfo?.versionName ?: "Tidak diketahui"
        val appVersionCode = packageInfo?.let {
            if (Build.VERSION.SDK_INT >= 28) it.longVersionCode else it.versionCode.toLong()
        } ?: 0L
        val manufacturer = clean(Build.MANUFACTURER, 40)
        val model = clean(Build.MODEL, 80)
        val androidRelease = clean(Build.VERSION.RELEASE, 30)
        val deviceName = clean("$manufacturer $model", 120)

        val info = JSONObject()
            // Canonical fields used by the admin dashboard.
            .put("brand", manufacturer)
            .put("model", model)
            .put("androidVersion", androidRelease)
            .put("androidSdk", Build.VERSION.SDK_INT)
            .put("batteryStatus", batteryStatus)
            .put("charging", charging)
            .put("appVersion", clean(appVersion, 32))
            // Explicit aliases make the record easier to inspect and migrate.
            .put("manufacturer", manufacturer)
            .put("deviceModel", model)
            .put("deviceName", deviceName)
            .put("androidRelease", androidRelease)
            .put("appVersionCode", appVersionCode)
            .put("deviceInfoVersion", 1)
        if (batteryPercent >= 0) info.put("batteryPercent", batteryPercent)
        return info
    }

    /** Writes only the current authenticated user's session. */
    private fun firebaseWritePresence(uid: String, sessionId: String, idToken: String, online: Boolean) {
        val encodedUid = java.net.URLEncoder.encode(uid, "UTF-8")
        val encodedSession = java.net.URLEncoder.encode(sessionId, "UTF-8")
        val encodedToken = java.net.URLEncoder.encode(idToken, "UTF-8")
        val endpoint = "$firebaseDatabaseUrl/presence/$encodedUid/$encodedSession.json?auth=$encodedToken"
        val body = JSONObject()
            .put("online", online)
            .put("lastSeenAtMs", currentFirebaseServerTimeMs())
        val deviceInfo = collectDevicePresenceInfo()
        val deviceKeys = deviceInfo.keys()
        while (deviceKeys.hasNext()) {
            val key = deviceKeys.next()
            body.put(key, deviceInfo.get(key))
        }
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "PUT"
                connectTimeout = 8000
                readTimeout = 10000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
            }
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            if (status !in 200..299) {
                val raw = connection.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                throw IllegalStateException("Firebase presence HTTP $status: ${raw.take(160)}")
            }
            val responseServerDate = connection.date
            if (responseServerDate > 0L) {
                lastFirebaseServerDateMs = responseServerDate
                lastFirebaseServerElapsedMs = SystemClock.elapsedRealtime()
            }
            connection.inputStream?.close()
        } finally {
            connection?.disconnect()
        }
    }

    private fun firebaseGet(endpoint: String, bearerToken: String): JSONObject {
        var connection: HttpURLConnection? = null
        try {
            val separator = if (endpoint.contains("?")) "&" else "?"
            val url = "$endpoint${separator}auth=${java.net.URLEncoder.encode(bearerToken, "UTF-8")}" 
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 12000
                readTimeout = 15000
                setRequestProperty("Accept", "application/json")
            }
            val status = connection.responseCode
            // The Date header is supplied by Firebase infrastructure, not by the handset clock.
            val responseServerDate = connection.date
            if (responseServerDate > 0L) {
                lastFirebaseServerDateMs = responseServerDate
                lastFirebaseServerElapsedMs = SystemClock.elapsedRealtime()
            }
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty().trim()
            if (status !in 200..299) {
                val error = try { JSONObject(raw).optString("error") } catch (_: Exception) { "HTTP $status" }
                throw IllegalStateException(if (error.isBlank()) "PERMISSION_DENIED" else error)
            }
            if (raw.isBlank() || raw == "null") return JSONObject()
            return JSONObject(raw)
        } finally {
            connection?.disconnect()
        }
    }

    private fun readableLicenseError(raw: String?): String {
        val value = raw.orEmpty()
        return when {
            value.contains("LICENSE_NOT_FOUND", true) || value.contains("EMAIL_NOT_FOUND", true) || value.contains("INVALID_PASSWORD", true) || value.contains("INVALID_LOGIN_CREDENTIALS", true) -> "Serial key tidak ditemukan. Periksa kembali kode kamu."
            value.contains("LICENSE_EXPIRED", true) -> "Masa aktif serial key sudah berakhir. Hubungi admin."
            value.contains("LICENSE_REVOKED", true) -> "Serial key telah dinonaktifkan oleh admin."
            value.contains("NETWORK", true) || value.contains("Unable to resolve", true) || value.contains("UnknownHost", true) || value.contains("SocketTimeout", true) || value.contains("timed out", true) || value.contains("Failed to connect", true) -> "Tidak dapat terhubung ke Firebase. Periksa internet lalu coba lagi."
            value.contains("FORMAT_INVALID", true) -> "Format key minimal 10 karakter dan hanya boleh berisi huruf, angka, tanda - atau _."
            value.contains("SERVER_TIME_UNAVAILABLE", true) -> "Waktu server Firebase tidak tersedia. Periksa koneksi lalu coba lagi."
            value.contains("PERMISSION_DENIED", true) || value.contains("permission denied", true) -> "Serial key tidak aktif/kedaluwarsa atau akses ditolak oleh Firebase. Periksa status key di admin."
            value.isBlank() -> "Verifikasi gagal. Periksa serial key dan koneksi internet."
            else -> value.take(180)
        }
    }

    private fun firebaseRefreshToken(refreshToken: String): JSONObject {
        var connection: HttpURLConnection? = null
        try {
            val encodedToken = java.net.URLEncoder.encode(refreshToken, "UTF-8")
            connection = (URL("https://securetoken.googleapis.com/v1/token?key=$firebaseApiKey").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 12000
                readTimeout = 15000
                doOutput = true
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                setRequestProperty("Accept", "application/json")
            }
            connection.outputStream.use { it.write("grant_type=refresh_token&refresh_token=$encodedToken".toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            val json = if (raw.isBlank()) JSONObject() else JSONObject(raw)
            if (status !in 200..299) throw IllegalStateException(json.optJSONObject("error")?.optString("message") ?: "Firebase token refresh failed")
            return json
        } finally {
            connection?.disconnect()
        }
    }

    private fun firebasePost(endpoint: String, body: JSONObject, bearerToken: String?): JSONObject {
        var connection: HttpURLConnection? = null
        try {
            connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 12000
                readTimeout = 15000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
                if (!bearerToken.isNullOrBlank()) setRequestProperty("Authorization", "Bearer $bearerToken")
            }
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            val json = if (raw.isBlank()) JSONObject() else JSONObject(raw)
            if (status !in 200..299) {
                val error = json.optJSONObject("error")
                val message = error?.optString("message") ?: json.optString("message")
                throw IllegalStateException(if (message.isNullOrBlank()) "HTTP $status" else message)
            }
            return json
        } finally {
            connection?.disconnect()
        }
    }

    private fun openLicensedApp() {
        createNotificationChannel()
        loadCatalogLocalState()
        buildUi()
        renderHistory()
        renderErrors()
        renderCatalogList()
        // Admin announcements are loaded only after a valid license session is established.
        refreshAdminNotifications(force = true)
        mainHandler.removeCallbacks(adminNotificationPoll)
        if (activityInForeground) mainHandler.postDelayed(adminNotificationPoll, 60_000L)
        // Build the diagnostic row first, then send an immediate heartbeat so its result is visible.
        if (activityInForeground && licenseVerified) startPresenceHeartbeat()
        mainHandler.postDelayed({ if (!isFinishing && licenseVerified) checkShizuku() }, 450L)
    }

    private fun buildUi() {
        // The UI can be rebuilt after a mandatory update or maintenance gate is cleared.
        stopHomeLogoAnimations()
        pageViews.clear()
        navItems.clear()
        notificationButton = null
        homeLogoImage = null
        homeLogoRing = null
        window.statusBarColor = Color.rgb(8, 11, 25)
        window.navigationBarColor = Color.rgb(8, 11, 25)
        applyImmersiveMode()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(8, 11, 25), Color.rgb(12, 15, 34)))
        }
        pageHost = FrameLayout(this).apply { setBackgroundColor(Color.rgb(8, 11, 25)) }
        root.addView(pageHost, LinearLayout.LayoutParams(-1, 0, 1f))

        val pages = listOf(
            createHomePage(),
            createCatalogPage(),
            createDownloadPage(),
            createScannerPage(),
            createHistoryPage(),
            createCommunityToolsPage(),
            createSettingsPage()
        )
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
        startHomeLogoAnimations()
    }

    private fun pageScroll(content: LinearLayout): ScrollView = ScrollView(this).apply {
        isFillViewport = true
        overScrollMode = View.OVER_SCROLL_NEVER
        background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
            intArrayOf(Color.rgb(8, 12, 27), Color.rgb(10, 17, 34), Color.rgb(12, 14, 31)))
        addView(content)
    }

    private fun pageContent(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(18), dp(20), dp(18), dp(30))
    }

    private fun addPageHeader(content: LinearLayout, eyebrow: String, title: String, subtitle: String) {
        val eyebrowPill = pill(eyebrow.uppercase(Locale.ROOT), Color.rgb(39, 35, 78), Color.rgb(190, 177, 255)).apply {
            textSize = 8.5f
            letterSpacing = 0.12f
            setPadding(dp(10), dp(6), dp(10), dp(6))
        }
        content.addView(eyebrowPill, LinearLayout.LayoutParams(-2, -2).apply { bottomMargin = dp(9) })
        content.addView(label(title, 28f, Color.rgb(247, 249, 255), true).apply {
            setPadding(0, 0, 0, dp(5)); letterSpacing = -0.025f
        })
        content.addView(label(subtitle, 12f, Color.rgb(157, 174, 205), false).apply {
            setLineSpacing(dp(3).toFloat(), 1f); maxLines = 3
        })
    }

    private fun mascotBadge(sizeDp: Int, animated: Boolean = false): FrameLayout {
        val frame = FrameLayout(this).apply {
            clipChildren = false
            clipToPadding = false
        }
        val ring = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(20, 164, 126, 255))
                setStroke(dp(2), Color.argb(190, 190, 159, 255))
            }
            alpha = 0.62f
        }
        frame.addView(ring, FrameLayout.LayoutParams(-1, -1))
        val avatar = ImageView(this).apply {
            setImageResource(R.drawable.ryuza_avatar)
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.WHITE)
                setStroke(dp(2), Color.rgb(220, 207, 255))
            }
            clipToOutline = true
            elevation = dp(4).toFloat()
            contentDescription = "Logo karakter Ryuza Official"
        }
        val inset = if (sizeDp >= 80) 7 else 3
        frame.addView(avatar, FrameLayout.LayoutParams(dp(sizeDp - inset * 2), dp(sizeDp - inset * 2), Gravity.CENTER))
        if (animated) {
            homeLogoImage = avatar
            homeLogoRing = ring
        }
        return frame
    }

    private fun brandHeader(): LinearLayout {
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        header.addView(mascotBadge(50), LinearLayout.LayoutParams(dp(50), dp(50)))
        val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), 0, 0, 0) }
        texts.addView(label("RYUZA OFFICIAL", 14f, Color.rgb(249, 250, 255), true).apply { letterSpacing = 0.015f })
        texts.addView(label("NEBULA SCRIPT STUDIO", 8f, Color.rgb(156, 169, 204), true).apply { letterSpacing = 0.13f; setPadding(0, dp(3), 0, 0) })
        header.addView(texts, LinearLayout.LayoutParams(0, -2, 1f))
        notificationButton = TextView(this).apply {
            text = "\uD83D\uDD14"
            textSize = 12f
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(222, 215, 255))
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.rgb(42, 40, 83), Color.rgb(26, 43, 69))).apply { cornerRadius = dp(15).toFloat(); setStroke(dp(1), Color.rgb(75, 78, 132)) }
            isClickable = true
            isFocusable = true
            contentDescription = "Notifikasi admin"
            setOnClickListener { tapFeedback(this); showAdminNotificationInbox() }
        }
        header.addView(notificationButton, LinearLayout.LayoutParams(-2, dp(42)).apply { marginEnd = dp(7) })
        header.addView(pill("OFFICIAL", Color.rgb(35, 50, 72), Color.rgb(166, 216, 255)))
        return header
    }

    private fun createHomePage(): View {
        val content = pageContent().apply { setPadding(dp(18), dp(15), dp(18), dp(30)) }
        val brand = brandHeader()
        content.addView(brand)

        val edition = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(16), 0, dp(10))
        }
        edition.addView(pill("NEBULA CONTROL CENTER", Color.rgb(45, 36, 91), Color.rgb(211, 199, 255)))
        edition.addView(label("  •  V2.4.4", 8f, Color.rgb(123, 146, 187), true))
        content.addView(edition)

        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(19), dp(19), dp(19), dp(17))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(83, 57, 167), Color.rgb(48, 44, 122), Color.rgb(18, 49, 82))).apply {
                cornerRadius = dp(27).toFloat()
                setStroke(dp(1), Color.rgb(128, 111, 221))
            }
            elevation = dp(8).toFloat()
            clipToOutline = true
        }
        val heroTop = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; clipChildren = false }
        val heroCopy = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        heroCopy.addView(label("SCRIPT • ASSET • INSTALL", 8f, Color.rgb(220, 211, 255), true).apply { letterSpacing = 0.13f })
        heroCopy.addView(label("Semua asset.\nSatu tempat.", 27f, Color.WHITE, true).apply {
            setPadding(0, dp(9), 0, 0); setLineSpacing(dp(1).toFloat(), 1f); letterSpacing = -0.025f
        })
        heroCopy.addView(label("Kelola skin dan pasang file dengan lebih praktis.", 10f, Color.rgb(220, 226, 250), false).apply {
            setPadding(0, dp(8), 0, 0); setLineSpacing(dp(2).toFloat(), 1f); maxLines = 3
        })
        heroTop.addView(heroCopy, LinearLayout.LayoutParams(0, -2, 1f))
        heroTop.addView(mascotBadge(94, animated = true), LinearLayout.LayoutParams(dp(94), dp(94)).apply { marginStart = dp(7) })
        hero.addView(heroTop)

        val heroActions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val startButton = primaryButton("MULAI SCAN  →") {
            selectPage(3)
            if (zipUri == null) chooseZip()
        }.apply { textSize = 10.5f; minHeight = dp(47) }
        heroActions.addView(startButton, LinearLayout.LayoutParams(0, dp(47), 1f).apply { marginEnd = dp(6) })
        val catalogButton = makeSecondaryButton("KATALOG") { selectPage(1) }.apply {
            minHeight = dp(47); textSize = 10f
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.rgb(54, 66, 124), Color.rgb(35, 61, 100))).apply {
                cornerRadius = dp(15).toFloat(); setStroke(dp(1), Color.rgb(133, 139, 217))
            }
        }
        heroActions.addView(catalogButton, LinearLayout.LayoutParams(dp(112), dp(47)).apply { marginStart = dp(6) })
        hero.addView(heroActions, params(top = 16))
        val targetLine = label("TARGET INSTALL  •  MOBILE LEGENDS / ASSETS", 8f, Color.rgb(190, 204, 238), true).apply {
            letterSpacing = 0.045f; setPadding(0, dp(13), 0, 0)
        }
        hero.addView(targetLine)
        content.addView(hero)

        val connectionHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(22), 0, dp(9))
        }
        connectionHeader.addView(label("STATUS PERANGKAT", 10f, Color.rgb(222, 228, 249), true))
        connectionHeader.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        connectionHeader.addView(pill("LIVE", Color.rgb(24, 69, 61), Color.rgb(130, 235, 195)))
        content.addView(connectionHeader)

        val statusCard = card().apply {
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(22, 34, 61), Color.rgb(14, 26, 47))).apply {
                cornerRadius = dp(21).toFloat(); setStroke(dp(1), Color.rgb(63, 80, 119))
            }
        }
        val statusRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val statusIcon = TextView(this).apply {
            text = "◈"; textSize = 21f; gravity = Gravity.CENTER
            setTextColor(Color.rgb(181, 163, 255))
            background = rounded(Color.rgb(49, 45, 94), 13)
            setPadding(dp(9), dp(8), dp(9), dp(8))
        }
        statusRow.addView(statusIcon)
        val statusCopy = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), 0, 0, 0) }
        statusCopy.addView(label("LAYANAN SHIZUKU", 8f, Color.rgb(145, 162, 197), true).apply { letterSpacing = 0.08f })
        statusText = label("Memeriksa koneksi Shizuku…", 12f, Color.rgb(229, 235, 250), true).apply { setPadding(0, dp(3), 0, 0); maxLines = 2 }
        statusCopy.addView(statusText)
        statusRow.addView(statusCopy, LinearLayout.LayoutParams(0, -2, 1f))
        statusRow.addView(pill("DETAIL", Color.rgb(39, 51, 82), Color.rgb(187, 202, 232)))
        statusCard.addView(statusRow)
        presenceStatusText = label("Firebase: menunggu status online…", 9f, Color.rgb(153, 171, 204), false).apply {
            setPadding(dp(2), dp(11), 0, 0); maxLines = 2
        }
        statusCard.addView(presenceStatusText)
        content.addView(statusCard)

        val metricHeader = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(21), 0, dp(9)) }
        metricHeader.addView(label("RINGKASAN AKTIVITAS", 10f, Color.rgb(222, 228, 249), true))
        content.addView(metricHeader)
        val stats = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val historyCard = homeMetric("✓", "PEMASANGAN", "0", "Berhasil", Color.rgb(112, 226, 187)).also { historyStatText = it.tag as TextView }
        val errorCard = homeMetric("!", "KENDALA", "0", "Tercatat", Color.rgb(255, 157, 164)).also { errorStatText = it.tag as TextView }
        stats.addView(historyCard, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(6) })
        stats.addView(errorCard, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(6) })
        content.addView(stats)

        val quickHeader = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(23), 0, dp(10)) }
        val quickTitle = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        quickTitle.addView(label("AKSES CEPAT", 10f, Color.rgb(222, 228, 249), true))
        quickTitle.addView(label("Pilih fitur untuk melanjutkan", 9f, Color.rgb(137, 154, 189), false).apply { setPadding(0, dp(3), 0, 0) })
        quickHeader.addView(quickTitle, LinearLayout.LayoutParams(0, -2, 1f))
        quickHeader.addView(pill("6 FITUR", Color.rgb(38, 43, 79), Color.rgb(190, 179, 255)))
        content.addView(quickHeader)

        fun addTileRow(left: View, right: View) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            row.addView(left, LinearLayout.LayoutParams(0, dp(112), 1f).apply { marginEnd = dp(6) })
            row.addView(right, LinearLayout.LayoutParams(0, dp(112), 1f).apply { marginStart = dp(6) })
            content.addView(row, params(top = 8))
        }
        addTileRow(
            homeActionTile("▦", "Katalog Skin", "Cari dan pilih replace", Color.rgb(125, 99, 255)) { selectPage(1) },
            homeActionTile("⇩", "Folder Download", "Pasang ZIP langsung", Color.rgb(57, 153, 222)) { selectPage(2) }
        )
        addTileRow(
            homeActionTile("⌕", "Scanner ZIP", "Validasi dan ekstrak", Color.rgb(47, 186, 157)) { selectPage(3) },
            homeActionTile("◷", "Riwayat", "Lihat aktivitas", Color.rgb(206, 143, 83)) { selectPage(4) }
        )
        addTileRow(
            homeActionTile("✦", "Komunitas", "Bantuan dan tools", Color.rgb(194, 102, 174)) { selectPage(5) },
            homeActionTile("⚙", "Pengaturan", "Akun dan koneksi", Color.rgb(121, 139, 184)) { selectPage(6) }
        )

        content.addView(label("RYUZA OFFICIAL  •  NEBULA PREMIUM", 8f, Color.rgb(98, 117, 155), true).apply {
            gravity = Gravity.CENTER; letterSpacing = 0.10f; setPadding(0, dp(25), 0, dp(8))
        })

        val homeScroll = pageScroll(content)
        homeScroll.post {
            listOf(brand, edition, hero, connectionHeader, statusCard, metricHeader, stats, quickHeader).forEachIndexed { index, view ->
                view.alpha = 0f
                view.translationY = dp(11).toFloat()
                view.postDelayed({
                    if (view.isAttachedToWindow) view.animate().alpha(1f).translationY(0f).setDuration(360L)
                        .setInterpolator(DecelerateInterpolator()).start()
                }, 35L + index * 55L)
            }
        }
        return homeScroll
    }

    private fun homeMetric(symbol: String, title: String, value: String, caption: String, accent: Int): LinearLayout {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(13), dp(14), dp(13))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(24, 34, 60), Color.rgb(15, 25, 44))).apply {
                cornerRadius = dp(20).toFloat(); setStroke(dp(1), Color.rgb(53, 68, 103))
            }
            elevation = dp(2).toFloat()
        }
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        top.addView(label(symbol, 18f, accent, true))
        top.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        top.addView(label(title, 8f, Color.rgb(156, 171, 202), true))
        container.addView(top)
        val valueView = label(value, 27f, Color.WHITE, true).apply { setPadding(0, dp(6), 0, 0) }
        container.addView(valueView)
        container.tag = valueView
        container.addView(label(caption, 9f, Color.rgb(147, 164, 197), false).apply { setPadding(0, dp(1), 0, 0) })
        return container
    }

    private fun homeActionTile(symbol: String, title: String, subtitle: String, accent: Int, action: () -> Unit): View {
        val tile = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(12), dp(13), dp(12))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(25, 36, 63), Color.rgb(14, 25, 45))).apply {
                cornerRadius = dp(20).toFloat(); setStroke(dp(1), Color.rgb(54, 70, 106))
            }
            elevation = dp(2).toFloat()
            isClickable = true; isFocusable = true
        }
        val iconRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val iconBadge = TextView(this).apply {
            text = symbol; textSize = 19f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(accent, Color.rgb(Color.red(accent) / 2, Color.green(accent) / 2, Color.blue(accent) / 2))).apply { cornerRadius = dp(13).toFloat() }
            setPadding(dp(9), dp(7), dp(9), dp(7))
        }
        iconRow.addView(iconBadge)
        iconRow.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        iconRow.addView(label("↗", 15f, Color.rgb(130, 149, 184), true))
        tile.addView(iconRow)
        tile.addView(label(title, 12f, Color.WHITE, true).apply { setPadding(0, dp(9), 0, dp(3)); maxLines = 1 })
        tile.addView(label(subtitle, 9f, Color.rgb(151, 169, 202), false).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
        tile.setOnTouchListener { view, event ->
            when (event.action) {
                android.view.MotionEvent.ACTION_DOWN -> view.animate().scaleX(0.975f).scaleY(0.975f).setDuration(75L).start()
                android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> view.animate().scaleX(1f).scaleY(1f).setDuration(165L).setInterpolator(DecelerateInterpolator()).start()
            }
            false
        }
        tile.setOnClickListener { tapFeedback(tile); action() }
        return tile
    }

    private fun startHomeLogoAnimations() {
        val avatar = homeLogoImage ?: return
        val ring = homeLogoRing ?: return
        if (logoFloatAnimator?.isRunning == true || logoPulseAnimator?.isRunning == true) return

        logoFloatAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 3600L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener { animator ->
                val phase = (animator.animatedFraction * Math.PI * 2.0)
                val wave = kotlin.math.sin(phase).toFloat()
                avatar.translationY = wave * dp(3).toFloat()
                avatar.rotation = wave * 1.15f
                val scale = 1f + (kotlin.math.cos(phase).toFloat() * 0.012f)
                avatar.scaleX = scale
                avatar.scaleY = scale
            }
            start()
        }
        logoPulseAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 2500L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener { animator ->
                val progress = animator.animatedFraction
                val scale = 0.91f + (0.20f * progress)
                ring.scaleX = scale
                ring.scaleY = scale
                ring.alpha = 0.68f * (1f - progress)
            }
            start()
        }
    }

    private fun stopHomeLogoAnimations() {
        logoFloatAnimator?.cancel()
        logoFloatAnimator = null
        logoPulseAnimator?.cancel()
        logoPulseAnimator = null
        homeLogoImage?.apply {
            translationY = 0f
            rotation = 0f
            scaleX = 1f
            scaleY = 1f
        }
        homeLogoRing?.apply {
            scaleX = 1f
            scaleY = 1f
            alpha = 0.62f
        }
    }

    private fun createScannerPage(): View {
        val content = pageContent()
        addPageHeader(content, "PUSAT PEMASANGAN", "Scanner ZIP", "Pilih arsip, periksa isinya, lalu pasang dengan aman.")

        val stepsCard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(10), dp(10), dp(10))
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.rgb(25, 34, 63), Color.rgb(16, 29, 51))).apply {
                cornerRadius = dp(17).toFloat(); setStroke(dp(1), Color.rgb(55, 71, 110))
            }
        }
        listOf("01  PILIH ZIP", "02  PERIKSA", "03  PASANG").forEachIndexed { index, step ->
            val item = pill(step,
                if (index == 0) Color.rgb(61, 49, 115) else Color.rgb(31, 46, 69),
                if (index == 0) Color.rgb(217, 207, 255) else Color.rgb(166, 184, 216)
            ).apply { textSize = 7.2f; setPadding(dp(7), dp(8), dp(7), dp(8)) }
            stepsCard.addView(item, LinearLayout.LayoutParams(0, -2, 1f).apply {
                marginStart = dp(if (index == 0) 0 else 3); marginEnd = dp(if (index == 2) 0 else 3)
            })
        }
        content.addView(stepsCard, params(top = 15))

        val chooseCard = card()
        chooseCard.addView(sectionTitle("SUMBER ARSIP"))
        zipNameText = label(zipName, 13f, Color.WHITE, true).apply { setPadding(0, dp(12), 0, dp(12)) }
        chooseCard.addView(zipNameText)
        scanButton = primaryButton("PILIH ZIP  →") { chooseZip() }
        chooseCard.addView(scanButton, params())
        chooseCard.addView(makeSecondaryButton("PERIKSA KONEKSI SHIZUKU") { checkShizuku() }, params(top = 8))
        chooseCard.addView(makeSecondaryButton("PILIH DARI FOLDER DOWNLOAD") {
            selectPage(2)
        }, params(top = 8))
        content.addView(chooseCard, params(top = 17))

        validatorText = label("Belum ada file yang diperiksa.", 11f, Color.rgb(167, 178, 204), false)
        val validatorCard = card()
        validatorCard.addView(sectionTitle("VALIDASI ARSIP"))
        validatorCard.addView(validatorText.apply { setPadding(0, dp(9), 0, 0) })
        content.addView(validatorCard, params(top = 12))

        folderCard = card()
        folderCard.addView(sectionTitle("KONTEN YANG TERDETEKSI"))
        folderSummary = label("Pilih ZIP untuk melihat asset yang tersedia.", 11f, Color.rgb(167, 178, 204), false)
        folderCard.addView(folderSummary.apply { setPadding(0, dp(9), 0, dp(6)) })
        folderContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        folderCard.addView(folderContainer)
        extractButton = primaryButton("LANJUTKAN PEMASANGAN  →") { previewAndConfirmExtraction() }
        extractButton.isEnabled = false
        folderCard.addView(extractButton, params(top = 12))
        content.addView(folderCard, params(top = 12))

        progressCard = card()
        progressCard.addView(sectionTitle("PROGRES LANGSUNG"))
        progressText = label("Belum ada proses berjalan.", 11f, Color.rgb(193, 202, 225), false)
        progressCard.addView(progressText.apply { setPadding(0, dp(10), 0, dp(10)) })
        progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100; progress = 0
            progressTintList = android.content.res.ColorStateList.valueOf(Color.rgb(151, 112, 255))
            progressBackgroundTintList = android.content.res.ColorStateList.valueOf(Color.rgb(55, 63, 91))
        }
        progressCard.addView(progressBar, params())
        content.addView(progressCard, params(top = 12))

        storageStatusText = label("Ruang penyimpanan akan diperiksa sebelum pemasangan.", 11f, Color.rgb(169, 179, 204), false)
        val storageCard = card()
        storageCard.addView(sectionTitle("RUANG PENYIMPANAN"))
        storageCard.addView(storageStatusText.apply { setPadding(0, dp(8), 0, 0) })
        content.addView(storageCard, params(top = 12))

        content.addView(label("FOLDER TUJUAN", 9f, Color.rgb(169, 145, 255), true).apply { setPadding(0, dp(17), 0, dp(5)) })
        content.addView(label(destination, 10f, Color.rgb(181, 192, 217), false))
        return pageScroll(content)
    }

    private fun createCatalogPage(): View {
        val content = pageContent()
        addPageHeader(content, "KOLEKSI ASSET", "Katalog Skin", "Jelajahi koleksi, tentukan replace, lalu unduh file.")

        val searchCard = card()
        val searchInput = EditText(this).apply {
            hint = "Cari nama hero atau skin…"
            setSingleLine(true)
            textSize = 13f
            setTextColor(Color.WHITE)
            setHintTextColor(Color.rgb(139, 153, 183))
            background = rounded(Color.rgb(13, 22, 40), 14).apply { setStroke(dp(1), Color.rgb(55, 71, 102)) }
            setPadding(dp(13), dp(11), dp(13), dp(11))
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) { }
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    catalogSearchText = s?.toString().orEmpty()
                    catalogVisibleLimit = 24
                    renderCatalogList()
                }
                override fun afterTextChanged(s: Editable?) { }
            })
        }
        searchCard.addView(searchInput, params())
        searchInput.setCompoundDrawablesWithIntrinsicBounds(android.R.drawable.ic_menu_search, 0, 0, 0)
        searchInput.compoundDrawablePadding = dp(9)
        val filterRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val categorySpinner = Spinner(this)
        categorySpinner.adapter = spinnerAdapter(catalogCategories)
        categorySpinner.setSelection(0)
        categorySpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) { }
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) {
                catalogCategory = catalogCategories.getOrElse(position) { "Semua kategori" }
                catalogVisibleLimit = 24
                renderCatalogList()
            }
        }
        val viewModes = listOf("Semua skin", "★ Favorit", "◷ Riwayat")
        val viewSpinner = Spinner(this)
        viewSpinner.adapter = spinnerAdapter(viewModes)
        viewSpinner.onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
            override fun onNothingSelected(parent: android.widget.AdapterView<*>?) { }
            override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: View?, position: Int, id: Long) {
                catalogViewMode = viewModes.getOrElse(position) { viewModes.first() }
                catalogVisibleLimit = 24
                renderCatalogList()
            }
        }
        filterRow.addView(categorySpinner, LinearLayout.LayoutParams(0, dp(46), 1f).apply { marginEnd = dp(5) })
        filterRow.addView(viewSpinner, LinearLayout.LayoutParams(0, dp(46), 1f).apply { marginStart = dp(5) })
        searchCard.addView(filterRow, params(top = 9))
        val countView = label("Memuat katalog…", 10f, Color.rgb(159, 174, 205), true).apply { setPadding(0, dp(10), 0, 0) }
        catalogCountText = countView
        searchCard.addView(countView)
        content.addView(searchCard, params(top = 16))

        val listView = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        catalogListContainer = listView
        content.addView(listView, params(top = 12))
        val loadMore = primaryButton("TAMPILKAN LEBIH BANYAK") { catalogVisibleLimit += 24; renderCatalogList() }
        catalogLoadMoreButton = loadMore
        content.addView(loadMore, params(top = 10))
        content.addView(label("Pilih skin untuk melihat pilihan replace.", 9f, Color.rgb(128, 145, 176), false).apply { setPadding(0, dp(13), 0, 0) }, params(top = 7))
        return pageScroll(content)
    }

    private fun createDownloadPage(): View {
        val content = pageContent()
        addPageHeader(content, "PASANG CEPAT", "Folder Download", "Temukan ZIP yang tersimpan dan pasang langsung.")

        val scanCard = card()
        scanCard.addView(sectionTitle("ARSIP TERSEDIA"))
        downloadScanStatusText = label("Memeriksa folder Download…", 11f, Color.rgb(164, 180, 211), false).apply {
            setPadding(0, dp(9), 0, dp(10))
        }
        scanCard.addView(downloadScanStatusText)
        downloadAccessButton = primaryButton("PINDAI ULANG" ) { scanDownloadZipFiles() }
        scanCard.addView(downloadAccessButton, params())
        downloadZipListContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scanCard.addView(downloadZipListContainer, params(top = 10))
        content.addView(scanCard, params(top = 15))

        val infoCard = card()
        infoCard.addView(sectionTitle("PANDUAN SINGKAT"))
        infoCard.addView(label(
            "Simpan ZIP di folder Download, pilih file, lalu tekan Pasang Script. Ikuti konfirmasi jika ada file yang perlu ditimpa.",
            11f, Color.rgb(174, 187, 214), false
        ).apply { setPadding(0, dp(9), 0, 0); setLineSpacing(dp(3).toFloat(), 1f) })
        infoCard.addView(label("Tujuan: Mobile Legends / assets", 9f, Color.rgb(169, 180, 215), true).apply {
            setPadding(0, dp(11), 0, 0)
        })
        content.addView(infoCard, params(top = 12))
        return pageScroll(content)
    }

    private fun createCommunityToolsPage(): View {
        val content = pageContent()
        addPageHeader(content, "RUANG KOMUNITAS", "Komunitas", "Kabar terbaru, bantuan, dan tools pendukung Ryuza.")

        val community = card()
        community.addView(sectionTitle("TERHUBUNG DENGAN RYUZA"))
        community.addView(label("Update, tutorial, dan bantuan Ryuza Official.", 11f, Color.rgb(167, 179, 207), false).apply { setPadding(0, dp(8), 0, dp(10)) })
        community.addView(makeSecondaryButton("▶   YouTube") { openExternalUrl("https://youtube.com/@ryuzaofficialreal77?si=q3cWCpm3o_OmvV8M") }, params(top = 5))
        community.addView(makeSecondaryButton("◉   WhatsApp Channel") { openExternalUrl("https://whatsapp.com/channel/0029VbAR6qO8kyyWG2te832B") }, params(top = 8))
        community.addView(makeSecondaryButton("♡   Dukung Ryuza") { openExternalUrl("https://saweria.co/Ryuzareal") }, params(top = 8))
        community.addView(primaryButton("✦   Lihat Paket VIP") { showVipOrderDialog("") }, params(top = 12))
        content.addView(community, params(top = 16))

        val vip = card()
        vip.addView(sectionTitle("KEUNTUNGAN VIP"))
        vip.addView(label("Pengiriman file oleh admin • Efek dan voice sesuai paket • Full UI • Tanpa watermark.", 11f, Color.rgb(217, 224, 244), false).apply { setPadding(0, dp(9), 0, dp(8)) })
        vip.addView(label("Kompatibilitas mengikuti versi game dan perangkat. File pihak ketiga dapat memiliki risiko; gunakan sesuai ketentuan game.", 9f, Color.rgb(157, 169, 197), false))
        content.addView(vip, params(top = 12))

        val tools = card()
        tools.addView(sectionTitle("TOOLS PENDUKUNG"))
        tools.addView(label("Unduh alat bantu untuk mengelola file dan koneksi Shizuku.", 11f, Color.rgb(167, 179, 207), false).apply { setPadding(0, dp(8), 0, dp(10)) })
        tools.addView(makeSecondaryButton("📁   MT Manager") { openExternalUrl("https://sfile.co/AAFgBrePYcR") }, params(top = 5))
        tools.addView(makeSecondaryButton("🛠   Shizuku") { openExternalUrl("https://sfile.co/gz0amJSWtHz") }, params(top = 8))
        tools.addView(makeSecondaryButton("🗂   ZArchiver") { openExternalUrl("https://play.google.com/store/apps/details?id=ru.zdevs.zarchiver&pcampaignid=web_share") }, params(top = 8))
        content.addView(tools, params(top = 12))
        content.addView(label("Unduh aplikasi hanya dari sumber resmi atau tepercaya.", 9f, Color.rgb(112, 128, 160), false).apply { setPadding(0, dp(14), 0, 0) }, params(top = 5))
        return pageScroll(content)
    }

    private fun spinnerAdapter(items: List<String>): ArrayAdapter<String> = object : ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, items) {
        override fun getView(position: Int, convertView: View?, parent: android.view.ViewGroup): View {
            val view = (convertView as? TextView) ?: TextView(this@MainActivity)
            view.text = getItem(position).orEmpty()
            view.textSize = 10f
            view.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            view.setTextColor(Color.rgb(226, 232, 249))
            view.gravity = Gravity.CENTER_VERTICAL
            view.setPadding(dp(12), dp(10), dp(24), dp(10))
            view.background = GradientDrawable().apply {
                setColor(Color.rgb(25, 35, 60)); cornerRadius = dp(13).toFloat()
                setStroke(dp(1), Color.rgb(59, 75, 112))
            }
            return view
        }
        override fun getDropDownView(position: Int, convertView: View?, parent: android.view.ViewGroup): View {
            val view = (convertView as? TextView) ?: TextView(this@MainActivity)
            view.text = getItem(position).orEmpty()
            view.textSize = 11f
            view.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            view.setTextColor(Color.rgb(232, 237, 250))
            view.setPadding(dp(15), dp(12), dp(15), dp(12))
            view.setBackgroundColor(Color.rgb(20, 29, 49))
            return view
        }
    }

    private fun loadCatalogData(): List<CatalogSkin> {
        return try {
            val json = assets.open("catalog.json").bufferedReader().use { it.readText() }
            val array = JSONArray(json)
            buildList {
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    val optionArray = item.optJSONArray("options") ?: JSONArray()
                    val options = buildList {
                        for (j in 0 until optionArray.length()) {
                            val option = optionArray.optJSONObject(j) ?: continue
                            add(CatalogOption(option.optString("name", "Replace ${j + 1}"), option.optString("url", "")))
                        }
                    }
                    add(CatalogSkin(item.optString("id", "skin-$i"), item.optString("title", "Skin ${i + 1}"), item.optString("image", ""), options))
                }
            }
        } catch (e: Exception) {
            addError("Katalog skin", e.message ?: "catalog.json tidak dapat dibaca")
            emptyList()
        }
    }

    private fun allCatalogSkins(): List<CatalogSkin> = catalogSkins

    /**
     * Scan public Download directly through the Shizuku UserService (shell identity).
     * This avoids ACTION_OPEN_DOCUMENT_TREE, which Android 11+ blocks for /Download.
     */
    private fun scanDownloadZipFiles() {
        val list = downloadZipListContainer ?: return
        val service = extractService
        if (service == null) {
            pendingDownloadScan = true
            downloadScanStatusText?.text = "Menghubungkan layanan Shizuku untuk memindai /storage/emulated/0/Download…"
            downloadAccessButton?.visibility = View.VISIBLE
            downloadAccessButton?.text = "HUBUNGKAN SHIZUKU & SCAN"
            list.removeAllViews()
            list.addView(label("Hubungkan Shizuku untuk memindai folder Download.", 10f, Color.rgb(145, 160, 190), false).apply { setPadding(0, dp(5), 0, dp(4)) })
            checkShizuku()
            return
        }

        if (downloadScanInProgress) return
        downloadScanInProgress = true
        pendingDownloadScan = false
        downloadScanStatusText?.text = "Memindai ZIP di /storage/emulated/0/Download dan subfolder…"
        downloadAccessButton?.visibility = View.VISIBLE
        downloadAccessButton?.text = "SCAN ULANG DOWNLOAD"
        list.removeAllViews()
        list.addView(label("Memindai arsip ZIP…", 10f, Color.rgb(164, 180, 211), false))

        Thread {
            var scanError: String? = null
            val found = mutableListOf<DownloadZipItem>()
            try {
                val result = JSONObject(service.listDownloadZipFiles(downloadDirectoryPath))
                val files = result.optJSONArray("files") ?: JSONArray()
                for (i in 0 until files.length()) {
                    val item = files.optJSONObject(i) ?: continue
                    val path = item.optString("path")
                    if (path.isBlank()) continue
                    found.add(DownloadZipItem(
                        path = path,
                        name = item.optString("name", File(path).name),
                        size = item.optLong("size"),
                        modified = item.optLong("modified"),
                        parent = item.optString("parent", "Download")
                    ))
                }
            } catch (error: Exception) {
                scanError = error.message ?: "Gagal memindai folder Download"
            }

            runOnUiThread {
                downloadScanInProgress = false
                if (isFinishing || isDestroyed) return@runOnUiThread
                list.removeAllViews()
                if (scanError != null) {
                    downloadScanStatusText?.text = "Pemindaian Download gagal. Periksa status Shizuku."
                    list.addView(label(scanError!!, 10f, Color.rgb(255, 153, 153), false).apply { setPadding(0, dp(5), 0, dp(5)) })
                    list.addView(catalogMiniButton("HUBUNGKAN ULANG SHIZUKU", false) { checkShizuku() }, params(top = 6))
                    showAnimatedResultPopup(false, "SCAN DOWNLOAD GAGAL", "Ryuza tidak dapat membaca daftar ZIP di folder Download.", scanError.orEmpty())
                    runPendingShizukuActions()
                    return@runOnUiThread
                }
                downloadScanStatusText?.text = "${found.size} file ZIP ditemukan • $downloadDirectoryPath • hingga 5 tingkat subfolder"
                if (found.isEmpty()) {
                    list.addView(label("Belum ada file ZIP. Simpan file di Download lalu pindai ulang.", 10f, Color.rgb(153, 166, 196), false).apply { setPadding(0, dp(6), 0, dp(4)) })
                    showAnimatedResultPopup(false, "ZIP TIDAK DITEMUKAN", "Pemindaian folder Download selesai, tetapi belum ada file ZIP yang ditemukan.", downloadDirectoryPath)
                    runPendingShizukuActions()
                    return@runOnUiThread
                }
                found.forEach { item ->
                    val row = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(dp(11), dp(10), dp(11), dp(10))
                        background = rounded(Color.rgb(23, 34, 57), 12).apply { setStroke(dp(1), Color.rgb(54, 70, 101)) }
                    }
                    row.addView(label("▣  ${item.name}", 11f, Color.WHITE, true))
                    val detail = buildString {
                        append(if (item.size > 0L) formatBytes(item.size) else "Ukuran tidak diketahui")
                        if (item.parent.isNotBlank()) append(" • ${item.parent}")
                        if (item.modified > 0L) append(" • ${DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(item.modified))}")
                    }
                    row.addView(label(detail, 9f, Color.rgb(151, 169, 201), false).apply { setPadding(0, dp(4), 0, dp(7)) })
                    row.addView(primaryButton("PASANG SCRIPT  →") {
                        installDownloadZip(item)
                    }, params(top = 4))
                    list.addView(row, params(top = 7))
                }
                val truncated = found.size >= 500
                if (truncated) list.addView(label("Maksimal 500 ZIP ditampilkan. Gunakan subfolder untuk memilah file.", 9f, Color.rgb(255, 190, 120), false).apply { setPadding(0, dp(7), 0, 0) })
                showAnimatedResultPopup(true, "SCAN SELESAI", "Berhasil menemukan ${found.size} file ZIP di folder Download.", if (truncated) "Daftar ditampilkan hingga 500 ZIP.\n$downloadDirectoryPath" else downloadDirectoryPath)
                runPendingShizukuActions()
            }
        }.start()
    }

    private var autoInstallFromDownload = false

    private fun installDownloadZip(item: DownloadZipItem) {
        if (isExtracting || previewInProgress || pendingDownloadInstallAfterScan) {
            Toast.makeText(this, "Proses pemasangan lain masih berjalan.", Toast.LENGTH_SHORT).show()
            return
        }
        openDownloadZipInScanner(item, autoInstall = true)
        Toast.makeText(this, "Memeriksa ${item.name} untuk pemasangan…", Toast.LENGTH_SHORT).show()
    }

    private fun openDownloadZipInScanner(item: DownloadZipItem, autoInstall: Boolean = false) {
        scannerDownloadZipPath = item.path
        zipUri = Uri.fromFile(File(item.path))
        zipName = item.name
        zipNameText.text = zipName
        selectedFolders.clear()
        folderContainer.removeAllViews()
        folderSummary.text = "ZIP Download dipilih • pemindaian otomatis dimulai…"
        validatorText.text = "Menunggu hasil validasi…"
        extractButton.isEnabled = false
        pendingDownloadInstallAfterScan = autoInstall
        autoInstallFromDownload = autoInstall
        selectPage(3)
        if (extractService != null) scanZip() else { pendingScan = true; checkShizuku() }
    }

    private fun loadCatalogLocalState() {
        if (catalogLoadedState) return
        catalogLoadedState = true
        try {
            val favorites = JSONArray(prefs.getString("catalog_favorites", "[]"))
            for (i in 0 until favorites.length()) catalogFavorites.add(favorites.optString(i))
            val history = JSONArray(prefs.getString("catalog_history", "[]"))
            for (i in 0 until history.length()) catalogHistory.add(history.optString(i))
        } catch (_: Exception) { }
    }

    private fun saveCatalogLocalState() {
        prefs.edit()
            .putString("catalog_favorites", JSONArray(catalogFavorites.toList()).toString())
            .putString("catalog_history", JSONArray(catalogHistory.take(50)).toString())
            .apply()
    }

    private fun rememberCatalogSkin(id: String) {
        catalogHistory.remove(id)
        catalogHistory.add(0, id)
        while (catalogHistory.size > 50) catalogHistory.removeAt(catalogHistory.lastIndex)
        saveCatalogLocalState()
    }

    private fun selectedCatalogOption(skin: CatalogSkin): CatalogOption {
        val index = prefs.getInt("catalog_replace_${skin.id}", 0).coerceIn(0, (skin.options.size - 1).coerceAtLeast(0))
        return skin.options.getOrNull(index) ?: CatalogOption("Default", "")
    }

    private fun catalogCategoryOf(skin: CatalogSkin): String {
        val title = skin.title.lowercase(Locale.ROOT)
        return when {
            "collector" in title -> "Collector"
            "starlight" in title -> "Starlight"
            "luckybox" in title || "lucky box" in title -> "Luckybox"
            "legend" in title -> "Legend"
            "epic" in title -> "Epic"
            Regex("jjk|jujutsu|kof|star wars|attack of titan|\\baot\\b|transformer|neymar|m world|all.?star", RegexOption.IGNORE_CASE).containsMatchIn(title) -> "Kolaborasi"
            else -> "Lainnya"
        }
    }

    private fun renderCatalogList() {
        val container = catalogListContainer ?: return
        loadCatalogLocalState()
        container.removeAllViews()
        val query = catalogSearchText.trim().lowercase(Locale.ROOT)
        val allSkins = allCatalogSkins()
        val filtered = allSkins.filter { skin ->
            (query.isBlank() || skin.title.lowercase(Locale.ROOT).contains(query)) &&
                (catalogCategory == "Semua kategori" || catalogCategoryOf(skin) == catalogCategory) &&
                when (catalogViewMode) {
                    "★ Favorit" -> catalogFavorites.contains(skin.id)
                    "◷ Riwayat dilihat" -> catalogHistory.contains(skin.id)
                    else -> true
                }
        }
        catalogCountText?.text = "${filtered.size} ditampilkan dari ${allSkins.size} skin • ${catalogFavorites.size} favorit"
        val shown = filtered.take(catalogVisibleLimit)
        if (shown.isEmpty()) {
            container.addView(card().apply {
                addView(label(if (query.isBlank()) "Belum ada skin pada filter ini." else "Skin tidak ditemukan.", 12f, Color.rgb(163, 175, 202), false))
            })
        } else {
            shown.forEachIndexed { index, skin ->
                val item = createCatalogSkinCard(skin)
                container.addView(item, params(top = 9))
                // Subtle staggered entrance; short and lightweight on lower-end devices.
                item.alpha = 0f
                item.translationY = dp(9).toFloat()
                item.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setStartDelay((index * 18L).coerceAtMost(144L))
                    .setDuration(220L)
                    .setInterpolator(DecelerateInterpolator())
                    .start()
            }
        }
        val button = catalogLoadMoreButton
        button?.visibility = if (filtered.size > shown.size) View.VISIBLE else View.GONE
        button?.text = "MUAT LEBIH BANYAK (${filtered.size - shown.size} TERSISA)"
    }

    private fun createCatalogSkinCard(skin: CatalogSkin): View {
        val outer = card().apply { setPadding(dp(13), dp(13), dp(13), dp(13)) }
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.TOP }
        val poster = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            setImageResource(R.drawable.ryuza_avatar)
            setBackgroundColor(Color.rgb(13, 20, 35))
            contentDescription = "Gambar ${skin.title}"
            tag = skin.image
            clipToOutline = true
            background = rounded(Color.rgb(17, 25, 45), 16)
        }
        top.addView(poster, LinearLayout.LayoutParams(dp(116), dp(140)))
        loadCatalogImage(skin.image, poster)
        val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), dp(2), 0, 0) }
        info.addView(pill(catalogCategoryOf(skin).uppercase(Locale.ROOT), Color.rgb(48, 39, 82), Color.rgb(190, 170, 255)))
        info.addView(label(skin.title, 14f, Color.WHITE, true).apply { setPadding(0, dp(7), 0, dp(6)) })
        info.addView(label("${skin.options.size} pilihan replace", 10f, Color.rgb(159, 174, 204), false))
        val selected = selectedCatalogOption(skin)
        val linkStatusPill = pill(
            if (selected.url.isNotBlank()) "LINK TERSEDIA" else "LINK KOSONG",
            if (selected.url.isNotBlank()) Color.rgb(25, 65, 58) else Color.rgb(69, 48, 41),
            if (selected.url.isNotBlank()) Color.rgb(126, 232, 194) else Color.rgb(255, 190, 139)
        ).apply { setPadding(dp(8), dp(5), dp(8), dp(5)) }
        info.addView(linkStatusPill, LinearLayout.LayoutParams(-2, -2).apply { topMargin = dp(9) })
        top.addView(info, LinearLayout.LayoutParams(0, -2, 1f))
        outer.addView(top)

        val toolRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val favoriteButton = catalogMiniButton(if (catalogFavorites.contains(skin.id)) "★ FAVORIT" else "☆ FAVORIT", catalogFavorites.contains(skin.id)) {
            if (!catalogFavorites.add(skin.id)) catalogFavorites.remove(skin.id)
            saveCatalogLocalState(); renderCatalogList()
        }
        val shareButton = catalogMiniButton("↗ BAGIKAN") {
            val option = selectedCatalogOption(skin)
            val detail = "${skin.title} — ${option.name}\n${option.url}"
            val send = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "${skin.title} • Ryuza Official")
                putExtra(Intent.EXTRA_TEXT, detail)
            }
            startActivity(Intent.createChooser(send, "Bagikan skin"))
        }
        toolRow.addView(favoriteButton, LinearLayout.LayoutParams(0, dp(38), 1f).apply { marginEnd = dp(4) })
        toolRow.addView(shareButton, LinearLayout.LayoutParams(0, dp(38), 1f).apply { marginStart = dp(4); marginEnd = dp(4) })
        val reportButton = catalogMiniButton("⚑ LAPOR") {
            val option = selectedCatalogOption(skin)
            val message = "Halo Admin Ryuza, saya ingin melaporkan link replace yang bermasalah.\n\nSkin: ${skin.title}\nReplace: ${option.name}\nLink: ${option.url.ifBlank { "-" }}\n\nMohon diperiksa. Terima kasih."
            openExternalUrl("https://wa.me/6283194327298?text=${Uri.encode(message)}")
        }
        toolRow.addView(reportButton, LinearLayout.LayoutParams(0, dp(38), 1f).apply { marginStart = dp(4) })
        outer.addView(toolRow, params(top = 12))

        val initialSelectedIndex = skin.options.indexOfFirst { it == selected }.coerceAtLeast(0)
        var selectedIndex = initialSelectedIndex

        val replaceHeading = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(13), 0, dp(7))
        }
        replaceHeading.addView(label("PILIH REPLACE", 9f, Color.rgb(177, 188, 218), true))
        val optionCount = label("${selectedIndex + 1} / ${skin.options.size}", 8f, Color.rgb(160, 171, 205), true).apply {
            background = rounded(Color.rgb(35, 43, 69), 20)
            setPadding(dp(9), dp(5), dp(9), dp(5))
        }
        replaceHeading.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        replaceHeading.addView(optionCount)
        outer.addView(replaceHeading)

        val selectedReplacePanel = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(13), dp(12), dp(13), dp(12))
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.rgb(45, 42, 91), Color.rgb(24, 48, 78))).apply {
                cornerRadius = dp(17).toFloat()
                setStroke(dp(1), Color.rgb(105, 103, 183))
            }
            isClickable = true
            isFocusable = true
            elevation = dp(2).toFloat()
        }
        val selectedAccent = View(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.rgb(164, 126, 255), Color.rgb(86, 164, 255))).apply {
                cornerRadius = dp(3).toFloat()
            }
        }
        selectedReplacePanel.addView(selectedAccent, LinearLayout.LayoutParams(dp(4), dp(42)))
        val selectedTextGroup = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(11), 0, dp(8), 0)
        }
        selectedTextGroup.addView(label("REPLACE TERPILIH", 8f, Color.rgb(170, 180, 215), true))
        val selectedReplaceName = label(skin.options.getOrNull(selectedIndex)?.name ?: "Default", 13f, Color.WHITE, true).apply {
            setPadding(0, dp(3), 0, 0)
            maxLines = 2
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        selectedTextGroup.addView(selectedReplaceName)
        selectedReplacePanel.addView(selectedTextGroup, LinearLayout.LayoutParams(0, -2, 1f))
        val selectedReplaceArrow = label("⌄", 25f, Color.rgb(194, 185, 255), true).apply { gravity = Gravity.CENTER }
        selectedReplacePanel.addView(selectedReplaceArrow, LinearLayout.LayoutParams(dp(28), dp(36)))
        outer.addView(selectedReplacePanel, params())

        fun updateSelectedReplace(position: Int, animateChange: Boolean) {
            selectedIndex = position.coerceIn(0, (skin.options.size - 1).coerceAtLeast(0))
            val chosen = skin.options.getOrNull(selectedIndex) ?: CatalogOption("Default", "")
            prefs.edit().putInt("catalog_replace_${skin.id}", selectedIndex).apply()
            selectedReplaceName.text = chosen.name
            optionCount.text = "${selectedIndex + 1} / ${skin.options.size}"
            val available = chosen.url.isNotBlank()
            linkStatusPill.text = if (available) "LINK TERSEDIA" else "LINK KOSONG"
            linkStatusPill.setTextColor(if (available) Color.rgb(126, 232, 194) else Color.rgb(255, 190, 139))
            linkStatusPill.background = rounded(if (available) Color.rgb(25, 65, 58) else Color.rgb(69, 48, 41), 20)
            if (animateChange) {
                selectedReplacePanel.animate().cancel()
                selectedReplacePanel.scaleX = 0.985f
                selectedReplacePanel.scaleY = 0.985f
                selectedReplacePanel.alpha = 0.88f
                selectedReplacePanel.animate().scaleX(1f).scaleY(1f).alpha(1f)
                    .setDuration(210L).setInterpolator(DecelerateInterpolator()).start()
            }
        }

        selectedReplacePanel.setOnTouchListener { view, event ->
            when (event.action) {
                android.view.MotionEvent.ACTION_DOWN -> view.animate().scaleX(0.985f).scaleY(0.985f).setDuration(85L).start()
                android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> view.animate()
                    .scaleX(1f).scaleY(1f).setDuration(145L).setInterpolator(DecelerateInterpolator()).start()
            }
            false
        }
        selectedReplacePanel.setOnClickListener {
            tapFeedback(selectedReplacePanel)
            showCatalogReplacePicker(skin, selectedIndex) { newIndex -> updateSelectedReplace(newIndex, true) }
        }

        outer.addView(primaryButton("DOWNLOAD REPLACE  ↓") {
            val option = skin.options.getOrNull(selectedIndex) ?: CatalogOption("Default", "")
            rememberCatalogSkin(skin.id)
            openCatalogDownloadDialog(skin, option)
        }, params(top = 9))
        return outer
    }

    private fun showCatalogReplacePicker(skin: CatalogSkin, currentIndex: Int, onSelected: (Int) -> Unit) {
        if (skin.options.isEmpty()) return

        val dialog = Dialog(this)
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(15))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(22, 29, 52), Color.rgb(14, 25, 45))).apply {
                cornerRadius = dp(25).toFloat()
                setStroke(dp(1), Color.rgb(74, 83, 132))
            }
            elevation = dp(18).toFloat()
        }

        var isClosing = false
        fun closePicker() {
            if (isClosing) return
            isClosing = true
            panel.animate().alpha(0f).translationY(dp(22).toFloat()).scaleX(0.985f).scaleY(0.985f)
                .setDuration(145L).setInterpolator(DecelerateInterpolator())
                .withEndAction { dialog.dismiss() }.start()
        }

        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val headerText = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        headerText.addView(label("PILIH REPLACE", 9f, Color.rgb(173, 158, 255), true))
        headerText.addView(label(skin.title, 17f, Color.WHITE, true).apply { setPadding(0, dp(4), 0, 0); maxLines = 2 })
        header.addView(headerText, LinearLayout.LayoutParams(0, -2, 1f))
        val closeButton = TextView(this).apply {
            text = "×"; textSize = 25f; gravity = Gravity.CENTER; setTextColor(Color.rgb(200, 210, 235))
            background = rounded(Color.rgb(39, 49, 74), 24)
        }
        header.addView(closeButton, LinearLayout.LayoutParams(dp(38), dp(38)))
        closeButton.setOnClickListener { tapFeedback(closeButton); closePicker() }
        panel.addView(header)
        panel.addView(label("Pilih opsi yang ingin digunakan. Pilihan tersimpan otomatis.", 10f,
            Color.rgb(156, 172, 202), false).apply { setPadding(0, dp(8), 0, dp(13)) })

        val optionsScroll = ScrollView(this).apply {
            isFillViewport = false
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
            clipToPadding = false
            setPadding(0, dp(2), dp(2), dp(2))
        }
        val optionsContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        optionsScroll.addView(optionsContainer, FrameLayout.LayoutParams(-1, -2))
        val selectedPosition = currentIndex.coerceIn(0, skin.options.lastIndex)

        skin.options.forEachIndexed { index, option ->
            val isSelected = index == selectedPosition
            val optionRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), dp(10), dp(12), dp(10))
                background = if (isSelected) GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(Color.rgb(62, 53, 105), Color.rgb(34, 57, 87))).apply {
                    cornerRadius = dp(15).toFloat(); setStroke(dp(1), Color.rgb(143, 119, 255))
                } else rounded(Color.rgb(27, 39, 61), 15).apply { setStroke(dp(1), Color.rgb(48, 63, 91)) }
                isClickable = true
                isFocusable = true
            }
            val number = TextView(this).apply {
                text = (index + 1).toString().padStart(2, '0')
                textSize = 10f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
                setTextColor(if (isSelected) Color.WHITE else Color.rgb(155, 171, 202))
                background = rounded(if (isSelected) Color.rgb(112, 91, 201) else Color.rgb(42, 55, 80), 10)
                setPadding(dp(9), dp(8), dp(9), dp(8))
            }
            optionRow.addView(number)
            val optionTexts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(11), 0, dp(7), 0) }
            optionTexts.addView(label(option.name, 12f, if (isSelected) Color.WHITE else Color.rgb(218, 226, 243), true).apply { maxLines = 2 })
            optionTexts.addView(label(if (option.url.isBlank()) "Link belum tersedia" else "Siap dipilih • Link tersedia", 9f,
                if (option.url.isBlank()) Color.rgb(255, 185, 145) else Color.rgb(132, 215, 190), false).apply { setPadding(0, dp(3), 0, 0) })
            optionRow.addView(optionTexts, LinearLayout.LayoutParams(0, -2, 1f))
            val mark = TextView(this).apply {
                text = if (isSelected) "✓" else "›"
                textSize = if (isSelected) 17f else 22f
                typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
                setTextColor(if (isSelected) Color.rgb(157, 233, 202) else Color.rgb(129, 148, 182))
            }
            optionRow.addView(mark, LinearLayout.LayoutParams(dp(24), dp(34)))
            optionsContainer.addView(optionRow, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })

            optionRow.alpha = 0f
            optionRow.translationY = dp(7).toFloat()
            optionRow.setOnTouchListener { view, event ->
                when (event.action) {
                    android.view.MotionEvent.ACTION_DOWN -> view.animate().scaleX(0.988f).scaleY(0.988f).setDuration(75L).start()
                    android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> view.animate()
                        .scaleX(1f).scaleY(1f).setDuration(135L).setInterpolator(DecelerateInterpolator()).start()
                }
                false
            }
            optionRow.setOnClickListener {
                tapFeedback(optionRow)
                onSelected(index)
                closePicker()
            }
        }

        val maxScrollHeight = minOf(dp(430), (resources.displayMetrics.heightPixels - dp(270)).coerceAtLeast(dp(190)))
        panel.addView(optionsScroll, LinearLayout.LayoutParams(-1, maxScrollHeight))
        panel.addView(label("Tip: opsi dengan link tersedia siap dibuka.", 9f, Color.rgb(138, 154, 184), false)
            .apply { setPadding(0, dp(9), 0, 0) })

        dialog.setContentView(panel)
        dialog.setCancelable(true)
        dialog.setOnCancelListener { panel.animate().cancel() }
        dialog.show()
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            attributes = attributes.apply { dimAmount = 0.62f; gravity = Gravity.BOTTOM }
            setLayout(minOf(dp(440), resources.displayMetrics.widthPixels - dp(24)), -2)
        }
        panel.alpha = 0f
        panel.translationY = dp(34).toFloat()
        panel.scaleX = 0.985f
        panel.scaleY = 0.985f
        panel.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
            .setDuration(235L).setInterpolator(DecelerateInterpolator()).start()

        for (index in 0 until optionsContainer.childCount) {
            val row = optionsContainer.getChildAt(index)
            row.animate().alpha(1f).translationY(0f)
                .setStartDelay((index * 20L).coerceAtMost(180L))
                .setDuration(190L).setInterpolator(DecelerateInterpolator()).start()
        }
    }

    private fun catalogMiniButton(text: String, selected: Boolean = false, action: () -> Unit): TextView = TextView(this).apply {
        this.text = text
        textSize = 8f
        gravity = Gravity.CENTER
        maxLines = 1
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(if (selected) Color.rgb(255, 217, 125) else Color.rgb(195, 207, 229))
        background = rounded(if (selected) Color.rgb(70, 58, 37) else Color.rgb(35, 45, 70), 10)
        setPadding(dp(3), dp(7), dp(3), dp(7))
        setOnClickListener { tapFeedback(this); action() }
    }

    /**
     * Disk cache lives in filesDir (not cacheDir), so it survives closing/reopening the app
     * and normal Android cache cleanup. It is removed only when app data is cleared/uninstalled.
     */
    private val catalogDiskCacheDir: File by lazy {
        File(filesDir, "catalog_image_cache").apply { if (!exists()) mkdirs() }
    }

    private fun catalogImageCacheFile(imageUrl: String): File {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(imageUrl.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return File(catalogDiskCacheDir, "$digest.img")
    }

    private fun loadCatalogImage(imageUrl: String, target: ImageView) {
        if (imageUrl.isBlank()) return
        target.tag = imageUrl

        // Fast path: in-memory cache for images already shown in this app session.
        catalogImageCache.get(imageUrl)?.let {
            target.setImageBitmap(it)
            return
        }

        catalogImageExecutor.execute {
            var connection: HttpURLConnection? = null
            var bitmap: Bitmap? = null
            try {
                val diskFile = catalogImageCacheFile(imageUrl)

                // Persistent cache first: reopening the catalog does not download again.
                if (diskFile.isFile && diskFile.length() > 0L) {
                    bitmap = BitmapFactory.decodeFile(diskFile.absolutePath)
                    if (bitmap == null) diskFile.delete() // Corrupt/incomplete cache: redownload once.
                }

                if (bitmap == null) {
                    connection = (URL(imageUrl).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 10000
                        readTimeout = 20000
                        instanceFollowRedirects = true
                        setRequestProperty("User-Agent", "Mozilla/5.0 RyuzaOfficialScript")
                    }
                    val tempFile = File(catalogDiskCacheDir, "${diskFile.name}.part")
                    try {
                        connection.inputStream.use { input ->
                            FileOutputStream(tempFile).use { output -> input.copyTo(output) }
                        }
                        // Only promote a complete, decodable image into the persistent cache.
                        bitmap = BitmapFactory.decodeFile(tempFile.absolutePath)
                        if (bitmap != null) {
                            if (!tempFile.renameTo(diskFile)) {
                                tempFile.copyTo(diskFile, overwrite = true)
                                tempFile.delete()
                            }
                            catalogImageCache.put(imageUrl, bitmap!!)
                            trimCatalogDiskCache(maxBytes = 180L * 1024L * 1024L)
                        } else {
                            tempFile.delete()
                        }
                    } catch (e: Exception) {
                        tempFile.delete()
                        throw e
                    }
                } else {
                    catalogImageCache.put(imageUrl, bitmap!!)
                }

                val loadedBitmap = bitmap
                if (loadedBitmap != null) {
                    runOnUiThread {
                        if (!isFinishing && !isDestroyed && target.tag == imageUrl) {
                            target.setImageBitmap(loadedBitmap)
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w("RyuzaCatalog", "Gagal memuat gambar katalog: ${e.message}")
            } finally {
                connection?.disconnect()
            }
        }
    }

    /** Keep the persistent catalog cache bounded without expiring images on every app exit. */
    private fun trimCatalogDiskCache(maxBytes: Long) {
        try {
            val files = catalogDiskCacheDir.listFiles()?.filter { it.isFile && it.extension == "img" }
                ?.sortedBy { it.lastModified() } ?: return
            var total = files.sumOf { it.length() }
            for (file in files) {
                if (total <= maxBytes) break
                val size = file.length()
                if (file.delete()) total -= size
            }
        } catch (e: Exception) {
            Log.w("RyuzaCatalog", "Cache cleanup dilewati: ${e.message}")
        }
    }

    private fun openCatalogDownloadDialog(skin: CatalogSkin, option: CatalogOption) {
        if (option.url.isBlank()) {
            AlertDialog.Builder(this).setTitle("Link belum tersedia")
                .setMessage("Link ${option.name} untuk ${skin.title} belum tersedia. Coba pilihan replace lainnya.")
                .setPositiveButton("TUTUP", null).show()
            return
        }
        var chooserDialog: AlertDialog? = null
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(20), dp(20), dp(18))
            background = rounded(Color.rgb(18, 26, 45), 22)
        }
        panel.addView(label("RYUZA OFFICIAL  /  DOWNLOAD", 9f, Color.rgb(166, 177, 215), true))
        panel.addView(label("Pilih akses file", 20f, Color.WHITE, true).apply { setPadding(0, dp(7), 0, dp(5)) })
        panel.addView(label("${skin.title} • ${option.name}", 12f, Color.rgb(183, 197, 223), true).apply { setPadding(0, 0, 0, dp(12)) })
        panel.addView(primaryButton("⚡  AKSES CEPAT  •  Rp2.000") {
            chooserDialog?.dismiss()
            showCatalogPaymentDialog(skin, option)
        }, params(top = 4))
        panel.addView(makeSecondaryButton("🔗  AKSES GRATIS") {
            chooserDialog?.dismiss()
            addCatalogDownloadCount(skin.id)
            openExternalUrl(option.url)
        }, params(top = 9))
        panel.addView(makeSecondaryButton("✦  PAKET VIP") {
            chooserDialog?.dismiss()
            showVipOrderDialog(skin.title)
        }, params(top = 9))
        chooserDialog = AlertDialog.Builder(this).setView(panel).create()
        chooserDialog?.show(); chooserDialog?.window?.setBackgroundDrawableResource(android.R.color.transparent)
        chooserDialog?.window?.setLayout(minOf(dp(430), resources.displayMetrics.widthPixels - dp(28)), -2)
        applyImmersiveToWindow(chooserDialog?.window)
    }

    private fun showCatalogPaymentDialog(skin: CatalogSkin, option: CatalogOption) {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(18), dp(18), dp(18), dp(18)); background = rounded(Color.rgb(18, 25, 42), 22)
        }
        panel.addView(pill("✓ PEMBAYARAN QRIS", Color.rgb(23, 65, 54), Color.rgb(126, 232, 194)))
        panel.addView(label("Akses tanpa link perantara", 18f, Color.WHITE, true).apply { gravity = Gravity.CENTER; setPadding(0, dp(9), 0, dp(4)) })
        panel.addView(label("${skin.title} • ${option.name} • Rp2.000", 11f, Color.rgb(173, 188, 214), false).apply { gravity = Gravity.CENTER; setPadding(0, 0, 0, dp(12)) })
        val qr = ImageView(this).apply {
            setImageResource(R.drawable.ryuza_qris)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setBackgroundColor(Color.WHITE)
            contentDescription = "QRIS pembayaran Ryuza Official"
        }
        // Keep the entire user-provided QRIS card visible without cropping.
        panel.addView(qr, LinearLayout.LayoutParams(dp(228), dp(321)).apply { bottomMargin = dp(12) })
        panel.addView(label("Setelah pembayaran, tekan tombol WhatsApp dan kirim bukti pembayaran kepada admin.", 10f, Color.rgb(177, 190, 216), false).apply { gravity = Gravity.CENTER; setPadding(0, 0, 0, dp(11)) })
        panel.addView(primaryButton("SUDAH BAYAR  •  CHAT WHATSAPP") {
            val message = "Halo Admin Ryuza, saya sudah melakukan pembayaran QRIS Rp2.000.\n\nNama Skin: ${skin.title}\nReplace: ${option.name}\nLink replace: ${option.url}\n\nBerikut saya kirimkan bukti pembayarannya. Mohon bantu proses akses file tanpa link."
            openExternalUrl("https://wa.me/6283194327298?text=${Uri.encode(message)}")
        }, params())
        panel.addView(makeSecondaryButton("TUTUP") { }, params(top = 8))
        val dialog = AlertDialog.Builder(this).setView(panel).create()
        panel.getChildAt(panel.childCount - 1).setOnClickListener { dialog.dismiss() }
        dialog.show(); dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.window?.setLayout(minOf(dp(390), resources.displayMetrics.widthPixels - dp(24)), -2)
        applyImmersiveToWindow(dialog.window)
    }

    private fun showVipOrderDialog(prefillSkin: String) {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(19), dp(19), dp(19), dp(17))
            background = rounded(Color.rgb(18, 26, 45), 22)
        }
        panel.addView(label("RYUZA OFFICIAL  •  VIP ACCESS", 9f, Color.rgb(174, 177, 235), true))
        panel.addView(label("Paket Script VIP", 21f, Color.WHITE, true).apply { setPadding(0, dp(6), 0, dp(4)) })
        panel.addView(label("Benefit member", 12f, Color.rgb(220, 226, 245), true).apply { setPadding(0, dp(9), 0, dp(5)) })
        panel.addView(label("✓ File dikirim oleh admin\n✓ Efek dan voice sesuai paket\n✓ Full UI\n✓ Tanpa watermark", 11f, Color.rgb(191, 204, 228), false))
        panel.addView(label("Kompatibilitas bergantung pada versi game dan perangkat. File pihak ketiga dapat memiliki risiko; gunakan sesuai ketentuan game.", 9f, Color.rgb(157, 169, 197), false).apply { setPadding(0, dp(6), 0, 0) })
        panel.addView(label("Daftar harga", 12f, Color.rgb(220, 226, 245), true).apply { setPadding(0, dp(12), 0, dp(5)) })
        val prices = listOf("Starlight Tahunan" to "Rp5.000", "Starlight Bulanan" to "Rp5.000", "Luckybox" to "Rp10.000", "Epic" to "Rp10.000", "Collector" to "Rp10.000", "Legend" to "Rp10.000", "Neobeast" to "Rp10.000", "Kishin Densetsu" to "Rp10.000", "All Star" to "Rp10.000", "Dawning Stars" to "Rp10.000", "Abyss" to "Rp10.000", "Aspirant" to "Rp10.000", "Star Wars • Diskon" to "Rp10.000", "Colleb Skin" to "Rp15.000")
        prices.forEach { (name, price) ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(3), 0, dp(3)) }
            row.addView(label(name, 10f, Color.rgb(184, 197, 220), false), LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(label(price, 10f, Color.rgb(145, 190, 255), true))
            panel.addView(row)
        }
        panel.addView(label("Favorit pembeli: YSS Collector • Ling Collector • Lancelot Dawning • Granger Collector • Julian JJK/HXH", 10f, Color.rgb(175, 190, 216), false).apply { setPadding(0, dp(11), 0, dp(10)) })
        val skinInput = EditText(this).apply {
            hint = "Nama skin atau hero (opsional)"; setSingleLine(true); textSize = 12f
            setTextColor(Color.WHITE); setHintTextColor(Color.rgb(139, 153, 181))
            background = rounded(Color.rgb(11, 19, 34), 12).apply { setStroke(dp(1), Color.rgb(55, 72, 103)) }
            setPadding(dp(12), dp(10), dp(12), dp(10)); setText(prefillSkin)
        }
        panel.addView(skinInput, params(top = 5))
        panel.addView(primaryButton("LANJUTKAN KE WHATSAPP  →") {
            val name = skinInput.text?.toString().orEmpty().trim().ifBlank { "Belum ditentukan" }
            val message = "Halo Admin Ryuza! Saya ingin memesan Script VIP.\n\nNama skin/hero: $name\n\nMohon informasikan harga dan langkah pemesanannya. Terima kasih."
            openExternalUrl("https://wa.me/6283194327298?text=${Uri.encode(message)}")
        }, params(top = 10))
        val scroll = ScrollView(this).apply { isFillViewport = true; addView(panel) }
        val dialog = AlertDialog.Builder(this).setView(scroll).create()
        dialog.show(); dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.window?.setLayout(minOf(dp(430), resources.displayMetrics.widthPixels - dp(24)), minOf(resources.displayMetrics.heightPixels - dp(50), dp(680)))
        applyImmersiveToWindow(dialog.window)
    }

    private fun addCatalogDownloadCount(id: String) {
        val key = "catalog_download_$id"
        prefs.edit().putInt(key, prefs.getInt(key, 0) + 1).apply()
    }

    private fun openExternalUrl(url: String) {
        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        catch (_: Exception) { Toast.makeText(this, "Tidak ada aplikasi yang dapat membuka tautan ini.", Toast.LENGTH_LONG).show() }
    }

    private fun createHistoryPage(): View {
        val content = pageContent()
        addPageHeader(content, "AKTIVITAS APLIKASI", "Riwayat", "Pantau pemasangan selesai dan laporan masalah.")
        val historyCard = card()
        val historyHeader = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        historyHeader.addView(sectionTitle("RIWAYAT PEMASANGAN"), LinearLayout.LayoutParams(0, -2, 1f))
        historyHeader.addView(smallAction("BERSIHKAN") { prefs.edit().remove("history").apply(); renderHistory() })
        historyCard.addView(historyHeader)
        historyContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        historyCard.addView(historyContainer)
        content.addView(historyCard, params(top = 17))

        val errorCard = card()
        val errorHeader = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        errorHeader.addView(sectionTitle("LAPORAN MASALAH"), LinearLayout.LayoutParams(0, -2, 1f))
        errorHeader.addView(smallAction("BERSIHKAN") { prefs.edit().remove("errors").apply(); renderErrors() })
        errorCard.addView(errorHeader)
        errorContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        errorCard.addView(errorContainer)
        content.addView(errorCard, params(top = 12))
        return pageScroll(content)
    }

    private fun createSettingsPage(): View {
        val content = pageContent()
        addPageHeader(content, "AKUN & PREFERENSI", "Pengaturan", "Atur lisensi, koneksi, dan kenyamanan aplikasi.")

        val accountCard = card().apply {
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(47, 43, 103), Color.rgb(24, 43, 73))).apply {
                cornerRadius = dp(22).toFloat()
                setStroke(dp(1), Color.rgb(101, 98, 171))
            }
        }
        val accountHeader = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        accountHeader.addView(mascotBadge(44), LinearLayout.LayoutParams(dp(44), dp(44)))
        val accountCopy = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(11), 0, 0, 0) }
        accountCopy.addView(label("RYUZA MEMBER", 9f, Color.rgb(206, 197, 255), true).apply { letterSpacing = 0.12f })
        accountCopy.addView(label("Akses lisensi", 16f, Color.WHITE, true).apply { setPadding(0, dp(3), 0, 0) })
        accountHeader.addView(accountCopy, LinearLayout.LayoutParams(0, -2, 1f))
        accountHeader.addView(pill(if (licenseVerified) "AKTIF" else "BELUM AKTIF",
            if (licenseVerified) Color.rgb(25, 83, 70) else Color.rgb(77, 59, 54),
            if (licenseVerified) Color.rgb(139, 240, 199) else Color.rgb(255, 199, 160)))
        accountCard.addView(accountHeader)
        val savedSerialForUi = readLicenseSecret("serial").orEmpty()
        val maskedSerialForUi = if (savedSerialForUi.length >= 4) "•••• •••• ${savedSerialForUi.takeLast(4)}" else "Belum ada serial key tersimpan"
        accountCard.addView(label(maskedSerialForUi, 13f, Color.rgb(232, 237, 255), true).apply {
            letterSpacing = 0.08f; setPadding(0, dp(15), 0, dp(4))
        })
        accountCard.addView(label("Serial key disimpan secara terenkripsi di perangkat ini.", 10f, Color.rgb(166, 181, 211), false))
        accountCard.addView(makeSecondaryButton("VERIFIKASI ULANG LISENSI") {
            val serial = readLicenseSecret("serial").orEmpty()
            if (serial.isNotBlank()) verifySerialKey(serial, automatic = true) else showLicenseGate()
        }, params(top = 12))
        content.addView(accountCard, params(top = 16))

        val updateCard = card().apply {
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(28, 35, 74), Color.rgb(17, 36, 60))).apply {
                cornerRadius = dp(21).toFloat()
                setStroke(dp(1), Color.rgb(79, 91, 151))
            }
        }
        updateCard.addView(sectionTitle("UPDATE CENTER"))
        val currentBuild = currentInstalledVersionCode()
        updateSettingsStatus = label("Versi terpasang: ${installedVersionName()} · build $currentBuild", 10f, Color.rgb(174, 190, 221), false).apply {
            setPadding(0, dp(8), 0, dp(10)); maxLines = 2
        }
        updateCard.addView(updateSettingsStatus)
        updateSettingsButton = primaryButton("PERIKSA PEMBARUAN") {
            refreshUpdateMetadataAndOffer()
        }
        updateCard.addView(updateSettingsButton, params())
        content.addView(updateCard, params(top = 12))
        updateRemoteUpdateSettingsUi()

        val appearanceCard = card()
        appearanceCard.addView(sectionTitle("TAMPILAN"))
        appearanceCard.addView(label("Nebula Studio aktif • navigasi adaptif • animasi lembut.", 11f, Color.rgb(212, 221, 244), false).apply { setPadding(0, dp(10), 0, dp(12)) })
        val hapticRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val hapticLabel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        hapticLabel.addView(label("Getaran tombol", 13f, Color.WHITE, true))
        hapticLabel.addView(label("Respons ringan saat tombol disentuh", 10f, Color.rgb(151, 165, 197), false))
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
        accessCard.addView(sectionTitle("KONEKSI SHIZUKU"))
        accessCard.addView(label("Hubungkan Shizuku untuk memasang asset ke folder game.", 11f, Color.rgb(175, 187, 213), false).apply { setPadding(0, dp(9), 0, dp(10)) })
        accessCard.addView(makeSecondaryButton("PERIKSA KONEKSI") { checkShizuku() })
        content.addView(accessCard, params(top = 12))

        val storageCard = card()
        storageCard.addView(sectionTitle("LOKASI ASSET"))
        storageCard.addView(label(destination, 10f, Color.WHITE, false).apply { setPadding(0, dp(9), 0, dp(7)) })
        storageCard.addView(label("Ruang tersedia diperiksa sebelum pemasangan.", 10f, Color.rgb(151, 165, 197), false))
        content.addView(storageCard, params(top = 12))

        val supportCard = card()
        supportCard.addView(sectionTitle("TENTANG & DUKUNGAN"))
        supportCard.addView(label("Terima kasih sudah menggunakan Ryuza Official.", 11f, Color.rgb(175, 187, 213), false).apply { setPadding(0, dp(9), 0, dp(10)) })
        supportCard.addView(makeSecondaryButton("♡   Dukung Ryuza Official") { showSupportDialog() })
        supportCard.addView(label("RYUZA OFFICIAL  •  NEBULA STUDIO  •  v2.4.4", 9f, Color.rgb(139, 151, 190), true).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(15), 0, 0)
        })
        content.addView(supportCard, params(top = 12))
        return pageScroll(content)
    }

    private fun createBottomNavigation(): View {
        val host = FrameLayout(this).apply {
            setBackgroundColor(Color.rgb(8, 11, 25))
            setPadding(dp(11), dp(5), dp(11), dp(9))
        }
        val scroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            isFillViewport = true
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(24, 29, 56), Color.rgb(12, 22, 40))).apply {
                cornerRadius = dp(23).toFloat()
                setStroke(dp(1), Color.rgb(65, 70, 118))
            }
            elevation = dp(9).toFloat()
        }
        navigationScroll = scroll
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(6), dp(6), dp(6), dp(6))
        }
        val items = listOf(
            "⌂" to "HOME", "▦" to "SKIN", "⇩" to "ZIP", "⌕" to "SCAN",
            "◷" to "RIWAYAT", "✦" to "INFO", "⚙" to "SET"
        )
        items.forEachIndexed { index, pair ->
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(2), dp(5), dp(2), dp(5))
                isClickable = true
                isFocusable = true
                background = rounded(Color.TRANSPARENT, 16)
                setOnClickListener { tapFeedback(this); selectPage(index) }
            }
            item.addView(label(pair.first, 21f, Color.rgb(145, 157, 187), true).apply { gravity = Gravity.CENTER })
            item.addView(label(pair.second, 7.2f, Color.rgb(145, 157, 187), true).apply {
                gravity = Gravity.CENTER; setPadding(0, dp(3), 0, 0); letterSpacing = 0.045f
            })
            bar.addView(item, LinearLayout.LayoutParams(0, dp(58), 1f).apply {
                marginStart = dp(1); marginEnd = dp(1)
            })
            navItems.add(item)
        }
        scroll.addView(bar, FrameLayout.LayoutParams(-1, -2))
        host.addView(scroll, FrameLayout.LayoutParams(-1, dp(68), Gravity.CENTER))
        return host
    }

    private fun selectPage(index: Int) {
        if (index !in pageViews.indices) return
        if (index == selectedPage && pageViews.getOrNull(index)?.visibility == View.VISIBLE) {
            if (index == 2) scanDownloadZipFiles()
            return
        }
        val oldIndex = selectedPage
        val oldPage = pageViews.getOrNull(oldIndex)
        val newPage = pageViews[index]
        selectedPage = index
        oldPage?.let { old ->
            old.animate().cancel()
            old.animate().alpha(0f).translationY(-dp(5).toFloat())
                .setDuration(125L).setInterpolator(DecelerateInterpolator())
                .withEndAction {
                    if (selectedPage != oldIndex) {
                        old.visibility = View.GONE
                        old.alpha = 1f
                        old.translationY = 0f
                    }
                }.start()
        }
        newPage.animate().cancel()
        newPage.visibility = View.VISIBLE
        newPage.alpha = 0f
        newPage.translationY = dp(12).toFloat()
        newPage.animate().alpha(1f).translationY(0f).setDuration(285L)
            .setInterpolator(DecelerateInterpolator()).start()
        updateNavigationSelection()
        if (index == 0) startHomeLogoAnimations() else stopHomeLogoAnimations()
        if (index == 2) scanDownloadZipFiles()
    }

    private fun updateNavigationSelection() {
        navItems.forEachIndexed { index, item ->
            val selected = index == selectedPage
            item.background = if (selected) GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(91, 67, 178), Color.rgb(39, 87, 139))).apply {
                cornerRadius = dp(16).toFloat()
                setStroke(dp(1), Color.rgb(151, 132, 244))
            } else rounded(Color.TRANSPARENT, 16)
            item.animate().scaleX(if (selected) 1.035f else 1f).scaleY(if (selected) 1.035f else 1f)
                .alpha(if (selected) 1f else 0.82f)
                .setDuration(190L).setInterpolator(DecelerateInterpolator()).start()
            val icon = item.getChildAt(0) as TextView
            val caption = item.getChildAt(1) as TextView
            icon.setTextColor(if (selected) Color.WHITE else Color.rgb(132, 148, 179))
            caption.setTextColor(if (selected) Color.rgb(231, 224, 255) else Color.rgb(132, 148, 179))
        }
        navigationScroll?.post {
            navItems.getOrNull(selectedPage)?.let { item ->
                val target = (item.left + item.width / 2 - (navigationScroll?.width ?: 0) / 2).coerceAtLeast(0)
                navigationScroll?.smoothScrollTo(target, 0)
            }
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
        val source = zipUri ?: run {
            setStatus("Pilih ZIP dari tombol PILIH FILE ZIP atau folder Download.", false)
            return
        }
        val service = extractService
        if (service == null) {
            pendingScan = true
            setStatus("Layanan extractor belum siap. Menghubungkan Shizuku…", true)
            checkShizuku()
            return
        }
        scanButton.isEnabled = false
        extractButton.isEnabled = false
        setStatus("Memindai folder dan memvalidasi ZIP…", true)
        validatorText.text = "Sedang memeriksa struktur arsip, folder, dan file ZIP…"
        Thread {
            var pfd: ParcelFileDescriptor? = null
            try {
                pfd = openZipFileDescriptor(source) ?: throw IllegalStateException("File ZIP tidak dapat dibuka")
                val result = JSONObject(service.scan(pfd))
                    runOnUiThread {
                    renderScan(result)
                    scanButton.isEnabled = true
                    setStatus("Scan selesai • ${result.optInt("totalFiles")} file asset ditemukan", true)
                    if (!pendingDownloadInstallAfterScan) {
                        val assetCount = result.optInt("totalFiles")
                        if (assetCount > 0) {
                            showAnimatedResultPopup(true, "ZIP BERHASIL DIBACA", "Validasi selesai. Ditemukan $assetCount file asset yang didukung.", "${result.optInt("entries")} item arsip diperiksa.")
                        } else {
                            showAnimatedResultPopup(false, "ASSET TIDAK DITEMUKAN", "ZIP berhasil dibaca, tetapi tidak berisi folder asset yang didukung Ryuza.", "Pastikan arsip memuat folder Art, Audio, UI, atau pack gabungan yang didukung.")
                        }
                    }
                    if (pendingDownloadInstallAfterScan) {
                        pendingDownloadInstallAfterScan = false
                        if (selectedFolders.isNotEmpty()) {
                            folderSummary.text = "ZIP Download tervalidasi • menyiapkan pemasangan otomatis…"
                            previewAndConfirmExtraction()
                        } else {
                            autoInstallFromDownload = false
                            showAnimatedResultPopup(false, "ASSET TIDAK DITEMUKAN", "ZIP berhasil dibuka, tetapi tidak ditemukan folder asset yang bisa dipasang.", "Pastikan isi ZIP memuat folder Art, Audio, UI, atau pack gabungan yang didukung.")
                            Toast.makeText(this, "ZIP tidak berisi folder asset yang didukung.", Toast.LENGTH_LONG).show()
                        }
                    }
                    runPendingShizukuActions()
                }
            } catch (e: Exception) {
                val message = e.message ?: "Format ZIP tidak dikenali"
                runOnUiThread {
                    pendingDownloadInstallAfterScan = false
                    autoInstallFromDownload = false
                    validatorText.text = "ZIP tidak valid / gagal dibaca: $message"
                    folderSummary.text = "Tidak ada folder yang bisa dipilih."
                    folderContainer.removeAllViews(); extractButton.isEnabled = false
                    addError("Validasi ZIP", message)
                    if (isLikelyZipReadError(message)) showZipRepairInstructions(message)
                    else showAnimatedResultPopup(false, "VALIDASI ZIP GAGAL", "Ryuza tidak dapat menyelesaikan pemeriksaan arsip.", message)
                    scanButton.isEnabled = true
                    setStatus("Validasi ZIP gagal", false)
                    runPendingShizukuActions()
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
        val service = extractService ?: run {
            pendingPreview = true
            extractButton.isEnabled = false
            scanButton.isEnabled = true
            setStatus("Menghubungkan layanan Shizuku sebelum preview…", true)
            checkShizuku()
            return
        }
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
                pfd = openZipFileDescriptor(source)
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
                    val conflicts = result.optInt("conflicts")
                    if (autoInstallFromDownload && conflicts == 0) {
                        autoInstallFromDownload = false
                        checkSpaceAndExtract(result, overwriteExisting = false)
                    } else {
                        autoInstallFromDownload = false
                        showPreviewConfirmation(result)
                    }
                    runPendingShizukuActions()
                }
            } catch (e: Exception) {
                val message = e.message ?: "Preview gagal dilakukan"
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    previewInProgress = false
                    autoInstallFromDownload = false
                    scanButton.isEnabled = true
                    setFolderChecksEnabled(true)
                    extractButton.isEnabled = selectedFolders.isNotEmpty() && !isExtracting
                    storageStatusText.text = "Storage Checker gagal: $message"
                    setStatus("Preview ekstraksi gagal", false)
                    addError("Preview / Storage Checker", message)
                    if (isLikelyZipReadError(message)) showZipRepairInstructions(message)
                    else showAnimatedResultPopup(false, "PEMERIKSAAN GAGAL", "Ryuza tidak dapat menyiapkan preview pemasangan script.", message)
                    runPendingShizukuActions()
                }
            } finally {
                try { pfd?.close() } catch (_: Exception) { }
            }
        }.start()
    }

    private fun showPreviewConfirmation(result: JSONObject) {
        val files = result.optInt("files")
        val required = result.optLong("requiredBytes")
        val requiredIfSkipping = result.optLong("requiredBytesIfSkipping", required)
        val available = result.optLong("availableBytes")
        val conflicts = result.optInt("conflicts")
        val paths = result.optJSONArray("previewPaths") ?: JSONArray()
        val conflictPaths = result.optJSONArray("conflictPaths") ?: JSONArray()

        val dialog = Dialog(this)
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        dialog.setCancelable(true)

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(19), dp(18), dp(19), dp(16))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(24, 29, 52), Color.rgb(14, 19, 37))).apply {
                cornerRadius = dp(27).toFloat()
                setStroke(dp(1), Color.rgb(83, 70, 137))
            }
            elevation = dp(16).toFloat()
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titleBlock = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        titleBlock.addView(label("TINJAUAN PEMASANGAN", 9f, Color.rgb(184, 159, 255), true).apply { letterSpacing = 0.13f })
        titleBlock.addView(label("Konfirmasi pemasangan", 21f, Color.WHITE, true).apply { setPadding(0, dp(3), 0, 0) })
        header.addView(titleBlock, LinearLayout.LayoutParams(0, -2, 1f))
        val close = TextView(this).apply {
            text = "×"; textSize = 26f; gravity = Gravity.CENTER
            setTextColor(Color.rgb(211, 216, 238)); background = rounded(Color.rgb(41, 47, 72), 22)
            isClickable = true; isFocusable = true
            setOnClickListener { tapFeedback(this); dialog.dismiss() }
        }
        header.addView(close, LinearLayout.LayoutParams(dp(38), dp(38)))
        panel.addView(header)

        val selectedLabel = selectedFolders.joinToString("  •  ")
        val selectedChip = TextView(this).apply {
            text = "FOLDER TERPILIH   $selectedLabel"
            textSize = 10f; typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.rgb(218, 207, 255)); setPadding(dp(11), dp(10), dp(11), dp(10))
            background = rounded(Color.rgb(48, 39, 88), 13)
        }
        panel.addView(selectedChip, params(top = 13))

        val metrics = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun metric(title: String, value: String, accent: Int): LinearLayout {
            return LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(11), dp(12), dp(8), dp(11))
                background = rounded(Color.rgb(31, 39, 66), 15)
                addView(label(title, 9f, Color.rgb(153, 166, 198), true))
                addView(label(value, 17f, accent, true).apply { setPadding(0, dp(5), 0, 0) })
            }
        }
        metrics.addView(metric("TOTAL FILE", files.toString(), Color.WHITE), LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(5) })
        metrics.addView(metric("UKURAN", formatBytes(required), Color.rgb(190, 169, 255)), LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(3); marginEnd = dp(3) })
        metrics.addView(metric("KONFLIK", conflicts.toString(), if (conflicts > 0) Color.rgb(255, 190, 132) else Color.rgb(103, 224, 177)), LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(5) })
        panel.addView(metrics, params(top = 11))

        val scroll = ScrollView(this).apply {
            isFillViewport = false
            overScrollMode = View.OVER_SCROLL_NEVER
            clipToPadding = false
            setPadding(0, dp(12), 0, dp(4))
        }
        val body = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        val storageCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(13), dp(14), dp(13))
            background = GradientDrawable().apply {
                setColor(Color.rgb(25, 47, 54)); cornerRadius = dp(17).toFloat()
                setStroke(dp(1), Color.rgb(44, 105, 91))
            }
        }
        val storageHead = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val storageIcon = TextView(this).apply {
            text = "◈"; textSize = 20f; gravity = Gravity.CENTER
            setTextColor(Color.rgb(101, 231, 185)); background = rounded(Color.rgb(31, 76, 69), 12)
        }
        storageHead.addView(storageIcon, LinearLayout.LayoutParams(dp(38), dp(38)))
        val storageTitles = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(10), 0, 0, 0) }
        storageTitles.addView(label("PEMERIKSAAN PENYIMPANAN", 9f, Color.rgb(123, 225, 190), true))
        storageTitles.addView(label("Pemeriksaan ruang tujuan", 12f, Color.WHITE, true).apply { setPadding(0, dp(2), 0, 0) })
        storageHead.addView(storageTitles)
        storageCard.addView(storageHead)
        val overwriteFits = available <= 0L || required <= available
        val skipFits = available <= 0L || requiredIfSkipping <= available
        val storageDesc = if (available > 0L && conflicts > 0) {
            "Jika timpa: ${formatBytes(required)}  •  Jika lewati: ${formatBytes(requiredIfSkipping)}\nTersedia: ${formatBytes(available)}"
        } else if (available > 0L) {
            "Butuh ${formatBytes(required)}  •  Tersedia ${formatBytes(available)}"
        } else "Ruang tersedia belum dapat dibaca. Pastikan ruang penyimpanan mencukupi."
        storageCard.addView(label(storageDesc, 11f, Color.rgb(205, 220, 219), false).apply { setPadding(0, dp(10), 0, dp(7)) })
        val storageState = when {
            available <= 0L -> "CEK MANUAL"
            overwriteFits -> "RUANG MENCUKUPI"
            skipFits -> "CUKUP JIKA LEWATI"
            else -> "RUANG TIDAK CUKUP"
        }
        val storageOkay = available > 0L && (overwriteFits || skipFits)
        storageCard.addView(pill(storageState,
            if (storageOkay) Color.rgb(31, 86, 70) else Color.rgb(94, 55, 49),
            if (storageOkay) Color.rgb(145, 255, 211) else Color.rgb(255, 193, 161)))
        body.addView(storageCard)

        body.addView(label("FILE YANG AKAN DIPASANG", 9f, Color.rgb(184, 159, 255), true).apply {
            letterSpacing = 0.1f; setPadding(0, dp(15), 0, dp(7))
        })
        val pathCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(5), dp(12), dp(5))
            background = rounded(Color.rgb(29, 36, 60), 15)
        }
        if (paths.length() == 0) {
            pathCard.addView(label("Tidak ada contoh path tersedia.", 11f, Color.rgb(160, 172, 201), false).apply { setPadding(0, dp(7), 0, dp(7)) })
        } else {
            for (i in 0 until minOf(paths.length(), 10)) {
                val pathRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                pathRow.addView(label("↳", 13f, Color.rgb(166, 137, 255), true).apply { setPadding(0, 0, dp(8), 0) })
                pathRow.addView(label(paths.optString(i), 10f, Color.rgb(218, 225, 244), false), LinearLayout.LayoutParams(0, -2, 1f))
                pathCard.addView(pathRow, params(top = 5))
            }
            if (paths.length() > 10) pathCard.addView(label("+ ${paths.length() - 10} file lainnya", 10f, Color.rgb(155, 168, 197), true).apply { setPadding(0, dp(8), 0, dp(6)) })
        }
        body.addView(pathCard)

        if (conflicts > 0 && conflictPaths.length() > 0) {
            body.addView(label("KONFLIK FILE", 9f, Color.rgb(255, 190, 132), true).apply { setPadding(0, dp(14), 0, dp(7)) })
            val conflictCard = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; setPadding(dp(12), dp(6), dp(12), dp(6))
                background = rounded(Color.rgb(57, 39, 43), 14)
            }
            for (i in 0 until minOf(conflictPaths.length(), 5)) {
                conflictCard.addView(label("!  ${conflictPaths.optString(i)}", 10f, Color.rgb(255, 209, 178), false).apply { setPadding(0, dp(5), 0, dp(5)) })
            }
            if (conflicts > 5) conflictCard.addView(label("+ ${conflicts - 5} konflik lainnya", 10f, Color.rgb(220, 173, 149), true).apply { setPadding(0, dp(5), 0, dp(5)) })
            body.addView(conflictCard)
        }
        body.addView(label("LOKASI PEMASANGAN", 9f, Color.rgb(184, 159, 255), true).apply { setPadding(0, dp(14), 0, dp(6)) })
        body.addView(label(destination, 10f, Color.rgb(167, 181, 210), false))
        scroll.addView(body)
        panel.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val footer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(12), 0, 0)
        }
        if (conflicts > 0) {
            val actionRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            val skipButton = dialogActionButton("LEWATI FILE LAMA", false) {
                tapFeedback(it); dialog.dismiss(); checkSpaceAndExtract(result, overwriteExisting = false)
            }
            val overwriteButton = dialogActionButton("TIMPA FILE LAMA", true) {
                tapFeedback(it); dialog.dismiss(); checkSpaceAndExtract(result, overwriteExisting = true)
            }
            actionRow.addView(skipButton, LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginEnd = dp(5) })
            actionRow.addView(overwriteButton, LinearLayout.LayoutParams(0, dp(48), 1f).apply { marginStart = dp(5) })
            footer.addView(actionRow)
        } else {
            footer.addView(dialogActionButton("EKSTRAK SEKARANG  →", true) {
                tapFeedback(it); dialog.dismiss(); checkSpaceAndExtract(result, overwriteExisting = false)
            }, LinearLayout.LayoutParams(-1, dp(48)))
        }
        footer.addView(label("BATAL", 10f, Color.rgb(159, 171, 199), true).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(12), 0, dp(2)); isClickable = true
            setOnClickListener { tapFeedback(this); dialog.dismiss() }
        })
        panel.addView(footer)

        dialog.setContentView(panel)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.window?.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        dialog.window?.setDimAmount(0.68f)
        dialog.show()
        val width = minOf(dp(430), resources.displayMetrics.widthPixels - dp(28))
        val height = minOf((resources.displayMetrics.heightPixels * 0.84f).toInt(), dp(680))
        dialog.window?.setLayout(width, height)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        applyImmersiveToWindow(dialog.window)
        panel.alpha = 0.94f
        panel.scaleX = 0.97f
        panel.scaleY = 0.97f
        panel.animate().alpha(1f).scaleX(1f).scaleY(1f)
            .setDuration(220).setInterpolator(DecelerateInterpolator()).start()
        setStatus("Preview siap • $files file • ${if (conflicts > 0) "$conflicts konflik ditemukan" else "tidak ada konflik"}", true)
    }

    private fun dialogActionButton(value: String, primary: Boolean, action: (View) -> Unit): Button {
        return Button(this).apply {
            text = value; textSize = 10f; isAllCaps = false; typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            background = if (primary) GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.rgb(111, 88, 246), Color.rgb(158, 82, 225))).apply { cornerRadius = dp(14).toFloat() }
            else GradientDrawable().apply {
                setColor(Color.rgb(42, 49, 75)); cornerRadius = dp(14).toFloat()
                setStroke(dp(1), Color.rgb(82, 91, 127))
            }
            setPadding(dp(7), dp(5), dp(7), dp(5))
            setOnClickListener { action(this) }
        }
    }


    private fun checkSpaceAndExtract(preview: JSONObject, overwriteExisting: Boolean) {
        val available = preview.optLong("availableBytes")
        val needed = if (overwriteExisting) preview.optLong("requiredBytes")
            else preview.optLong("requiredBytesIfSkipping", preview.optLong("requiredBytes"))
        if (available > 0 && needed > available) {
            setStatus("Ruang penyimpanan tidak mencukupi", false)
            showAnimatedResultPopup(false, "PENYIMPANAN TIDAK CUKUP", "Pemasangan dibatalkan agar file game tidak terpasang setengah jalan.", "Dibutuhkan: ${formatBytes(needed)}\nTersedia: ${formatBytes(available)}\nKosongkan penyimpanan lalu coba lagi.")
            return
        }
        if (available <= 0) {
            storageStatusText.text = "Peringatan: ruang kosong tidak dapat dibaca oleh sistem. Lanjutkan dengan memastikan penyimpanan mencukupi."
        }
        startExtraction(overwriteExisting)
    }

    private fun progressIllustrationFrames(): IntArray = intArrayOf(
        R.drawable.anim_loading_red,
        R.drawable.anim_loading_sign,
        R.drawable.anim_wait_clock,
        R.drawable.anim_loading_blue,
        R.drawable.anim_loading_spinner_card,
        R.drawable.anim_processing_character
    )

    /** Cross-fade two transparent sticker frames instead of fading to an empty view. */
    private fun crossfadeIllustration(imageView: ImageView, fromRes: Int, toRes: Int, durationMs: Long = 620L) {
        if (fromRes == toRes) {
            imageView.setImageResource(toRes)
            return
        }
        val from = resources.getDrawable(fromRes, theme).mutate()
        val to = resources.getDrawable(toRes, theme).mutate()
        val transition = TransitionDrawable(arrayOf(from, to)).apply {
            isCrossFadeEnabled = true
        }
        imageView.setImageDrawable(transition)
        transition.startTransition(durationMs.toInt().coerceAtLeast(1))
    }

    private fun startProgressIllustrationAnimation(imageView: ImageView) {
        stopProgressIllustrationAnimation()
        val frames = progressIllustrationFrames()
        progressIllustrationFrameIndex = 0
        imageView.setImageResource(frames.first())
        imageView.alpha = 1f
        imageView.scaleX = 1f
        imageView.scaleY = 1f
        val frameTask = object : Runnable {
            override fun run() {
                if (progressPopupIllustration !== imageView || progressDialog?.isShowing != true) return
                val nextIndex = (progressIllustrationFrameIndex + 1) % frames.size
                crossfadeIllustration(imageView, frames[progressIllustrationFrameIndex], frames[nextIndex], 620L)
                progressIllustrationFrameIndex = nextIndex
                // Let each illustration remain visible after the 620 ms cross-fade.
                mainHandler.postDelayed(this, 1850L)
            }
        }
        progressIllustrationRunnable = frameTask
        mainHandler.postDelayed(frameTask, 1850L)
    }

    private fun stopProgressIllustrationAnimation() {
        progressIllustrationRunnable?.let { mainHandler.removeCallbacks(it) }
        progressIllustrationRunnable = null
        progressPopupIllustration?.animate()?.cancel()
    }

    private fun showExtractionProgressPopup() {
        stopProgressIllustrationAnimation()
        progressDialog?.dismiss()
        val dialog = Dialog(this)
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        dialog.setCancelable(false)

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(23), dp(23), dp(23), dp(22))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(29, 33, 61), Color.rgb(15, 20, 39))).apply {
                cornerRadius = dp(27).toFloat()
                setStroke(dp(1), Color.rgb(91, 76, 151))
            }
            elevation = dp(16).toFloat()
        }
        val illustration = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            setImageResource(R.drawable.anim_loading_red)
            background = ColorDrawable(Color.TRANSPARENT)
            clipToOutline = false
            contentDescription = "Animasi proses ekstraksi Ryuza"
            alpha = 1f
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
        }
        panel.addView(illustration, LinearLayout.LayoutParams(-1, dp(166)).apply {
            bottomMargin = dp(7)
        })
        panel.addView(label("RYUZA INSTALLER", 9f, Color.rgb(183, 163, 255), true).apply {
            gravity = Gravity.CENTER; letterSpacing = 0.13f; setPadding(0, dp(17), 0, dp(5))
        })
        panel.addView(label("Sedang mengekstrak", 20f, Color.WHITE, true).apply { gravity = Gravity.CENTER })
        val status = label("Menyiapkan file asset…", 11f, Color.rgb(165, 178, 207), false).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(6), 0, dp(17))
        }
        panel.addView(status)

        val progressTrack = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(13), dp(13), dp(13), dp(13))
            background = rounded(Color.rgb(35, 42, 70), 17)
        }
        val percentRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val percent = label("0%", 27f, Color.WHITE, true)
        percentRow.addView(percent, LinearLayout.LayoutParams(0, -2, 1f))
        percentRow.addView(pill("LIVE", Color.rgb(39, 68, 73), Color.rgb(124, 237, 202)))
        progressTrack.addView(percentRow)
        val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100; progress = 0
            val track = GradientDrawable().apply {
                setColor(Color.rgb(66, 71, 100))
                cornerRadius = dp(12).toFloat()
            }
            val fill = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.rgb(142, 119, 255), Color.rgb(193, 128, 255))).apply {
                cornerRadius = dp(12).toFloat()
            }
            progressDrawable = LayerDrawable(arrayOf(
                track,
                ClipDrawable(fill, Gravity.START, ClipDrawable.HORIZONTAL)
            )).apply {
                setId(0, android.R.id.background)
                setId(1, android.R.id.progress)
            }
        }
        progressTrack.addView(bar, LinearLayout.LayoutParams(-1, dp(7)).apply { topMargin = dp(12); bottomMargin = dp(10) })
        val detail = label("0 / 0 file  •  0 B ditulis", 10f, Color.rgb(174, 185, 210), false)
        progressTrack.addView(detail)
        panel.addView(progressTrack, params(top = 2))

        val foot = label("Jangan tutup aplikasi selama proses berlangsung.", 10f, Color.rgb(132, 147, 180), false).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(15), 0, 0)
        }
        panel.addView(foot)
        dialog.setContentView(panel)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.window?.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        dialog.window?.setDimAmount(0.72f)
        dialog.show()
        dialog.window?.setLayout(minOf(dp(370), resources.displayMetrics.widthPixels - dp(38)), -2)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        applyImmersiveToWindow(dialog.window)

        progressDialog = dialog
        progressPopupBar = bar
        progressPopupPercent = percent
        progressPopupDetail = detail
        progressPopupStatus = status
        progressPopupIllustration = illustration
        dialog.setOnDismissListener { stopProgressIllustrationAnimation() }
        startProgressIllustrationAnimation(illustration)
        panel.alpha = 0.92f
        panel.scaleX = 0.96f
        panel.scaleY = 0.96f
        panel.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(220).setInterpolator(DecelerateInterpolator()).start()
    }

    private fun updateExtractionProgressPopup(percent: Int, currentFile: Int, totalFiles: Int, bytesProcessed: Long, totalBytes: Long) {
        // 100% is reserved for a successful return from the Shizuku extraction call.
        val safePercent = percent.coerceIn(0, 99)
        progressPopupBar?.let { it.setProgress(safePercent, true) }
        progressPopupPercent?.text = "$safePercent%"
        val byteDetail = if (totalBytes > 0L) "${formatBytes(bytesProcessed)} / ${formatBytes(totalBytes)}" else formatBytes(bytesProcessed)
        progressPopupDetail?.text = "$currentFile / $totalFiles file  •  $byteDetail diproses"
        progressPopupStatus?.text = if (safePercent >= 99) "Menyelesaikan file terakhir…" else "Sedang menyalin asset ke folder tujuan…"
    }

    private fun finishExtractionProgressPopup(success: Boolean, detail: String) {
        stopProgressIllustrationAnimation()
        val finalIllustration = if (success) R.drawable.anim_success_sukses
            else if (isLikelyZipReadError(detail)) R.drawable.anim_error_word else R.drawable.anim_failed_word
        val activeProgressFrames = progressIllustrationFrames()
        val previousIllustration = activeProgressFrames.getOrElse(progressIllustrationFrameIndex) { activeProgressFrames.first() }
        if (success) {
            progressPopupBar?.setProgress(100, true)
            progressPopupPercent?.text = "100%"
            progressPopupStatus?.text = "Ekstraksi berhasil diselesaikan"
            progressPopupDetail?.text = detail
        } else {
            progressPopupStatus?.text = "Ekstraksi tidak selesai"
            progressPopupDetail?.text = detail.take(150)
        }
        progressPopupIllustration?.let { crossfadeIllustration(it, previousIllustration, finalIllustration, 560L) }
        progressPopupIllustration?.animate()?.cancel()
        progressPopupIllustration?.alpha = 0.78f
        progressPopupIllustration?.scaleX = 0.94f
        progressPopupIllustration?.scaleY = 0.94f
        progressPopupIllustration?.animate()?.alpha(1f)?.scaleX(1f)?.scaleY(1f)?.setDuration(380)?.start()

        // Leave the progress card visible briefly, then show a dedicated animated result popup.
        mainHandler.postDelayed({
            progressDialog?.dismiss()
            progressDialog = null
            progressPopupBar = null
            progressPopupPercent = null
            progressPopupDetail = null
            progressPopupStatus = null
            progressPopupIllustration = null
            applyImmersiveMode()
            if (isFinishing || isDestroyed) return@postDelayed
            if (!success && isLikelyZipReadError(detail)) {
                showZipRepairInstructions(detail)
            } else if (success) {
                showAnimatedResultPopup(true, "PEMASANGAN BERHASIL", "Script berhasil dipasang ke folder assets Mobile Legends.", detail)
            } else {
                showAnimatedResultPopup(false, "PEMASANGAN GAGAL", "Ryuza tidak dapat menyelesaikan pemasangan script.", detail)
            }
        }, 850L)
    }

    private fun startExtraction(overwriteExisting: Boolean) {
        val source = zipUri ?: return
        val service = extractService ?: run {
            pendingExtraction = true
            pendingExtractionOverwrite = overwriteExisting
            extractButton.isEnabled = false
            scanButton.isEnabled = true
            setStatus("Layanan Shizuku terputus. Menghubungkan ulang sebelum ekstraksi…", true)
            checkShizuku()
            return
        }
        if (selectedFolders.isEmpty()) { setStatus("Pilih minimal satu folder.", false); return }
        isExtracting = true
        extractButton.isEnabled = false
        scanButton.isEnabled = false
        setFolderChecksEnabled(false)
        progressBar.progress = 0
        progressText.text = "Menyiapkan ekstraksi…"
        showExtractionProgressPopup()
        setStatus(if (overwriteExisting) "Mengekstrak dan mengganti file yang sama…" else "Mengekstrak dan melewati file yang sudah ada…", true)
        tapFeedback(extractButton)
        val selectedJson = JSONArray().apply { selectedFolders.forEach { put(it) } }.toString()
        Thread {
            var countPfd: ParcelFileDescriptor? = null
            var extractPfd: ParcelFileDescriptor? = null
            try {
                countPfd = openZipFileDescriptor(source)
                    ?: throw IllegalStateException("File ZIP tidak dapat dibuka untuk validasi")
                extractPfd = openZipFileDescriptor(source)
                    ?: throw IllegalStateException("File ZIP tidak dapat dibuka untuk ekstraksi")
                var lastUiUpdate = 0L
                val callback = object : IExtractCallback.Stub() {
                    override fun onProgress(currentFile: Int, totalFiles: Int, bytesProcessed: Long, totalBytes: Long) {
                        val now = SystemClock.elapsedRealtime()
                        if (now - lastUiUpdate < 150L) return
                        lastUiUpdate = now
                        // Use uncompressed bytes so a single large final file does not jump to 100% early.
                        // Keep callbacks capped at 99%; only a returned service result means done.
                        val rawPercent = when {
                            totalBytes > 0L -> ((bytesProcessed * 100.0) / totalBytes).toInt()
                            totalFiles > 0 -> ((currentFile * 100f) / totalFiles).toInt()
                            else -> 0
                        }
                        val percent = rawPercent.coerceIn(0, 99)
                        runOnUiThread {
                            if (isFinishing || isDestroyed) return@runOnUiThread
                            progressBar.progress = percent
                            val byteDetail = if (totalBytes > 0L) "${formatBytes(bytesProcessed)} / ${formatBytes(totalBytes)}" else formatBytes(bytesProcessed)
                            progressText.text = "$percent%  •  $currentFile / $totalFiles file  •  $byteDetail diproses"
                            updateExtractionProgressPopup(percent, currentFile, totalFiles, bytesProcessed, totalBytes)
                        }
                    }
                }
                // The service return is the authoritative completion signal. Avoid walking the entire
                // existing assets tree here: large installations can make that second scan look frozen at 100%.
                val finalResult = service.extract(countPfd!!, extractPfd!!, destination, selectedJson, overwriteExisting, callback)
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    progressBar.progress = 100
                    progressText.text = "100% • $finalResult"
                    finishExtractionProgressPopup(true, finalResult)
                    setStatus("Ekstraksi selesai", true)
                    addHistory(zipName, finalResult)
                    showFinishedNotification("Ekstraksi selesai", "$zipName berhasil diproses.")
                    isExtracting = false
                    scanButton.isEnabled = true
                    setFolderChecksEnabled(true)
                    extractButton.isEnabled = selectedFolders.isNotEmpty()
                    runPendingShizukuActions()
                }
            } catch (e: Exception) {
                val message = e.message ?: e.javaClass.simpleName.ifBlank { "Kesalahan tidak diketahui" }
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    progressText.text = "Ekstraksi gagal: $message"
                    finishExtractionProgressPopup(false, message)
                    setStatus("Ekstraksi gagal", false)
                    addError("Ekstraksi", message)
                    if (!isLikelyZipReadError(message)) showFinishedNotification("Ekstraksi gagal", message)
                    isExtracting = false
                    scanButton.isEnabled = true
                    setFolderChecksEnabled(true)
                    extractButton.isEnabled = selectedFolders.isNotEmpty()
                    runPendingShizukuActions()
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
            scannerDownloadZipPath = null
            zipUri = data.data
            try { contentResolver.takePersistableUriPermission(data.data!!, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) { }
            zipName = queryDisplayName(data.data!!) ?: data.data!!.lastPathSegment ?: "File ZIP"
            zipNameText.text = zipName
            selectPage(3)
            selectedFolders.clear(); folderContainer.removeAllViews()
            folderSummary.text = "ZIP dipilih • pemindaian otomatis dimulai…"
            validatorText.text = "Menunggu hasil validasi…"
            if (extractService != null) scanZip() else { pendingScan = true; checkShizuku() }
        }
    }

    private fun openZipFileDescriptor(uri: Uri): ParcelFileDescriptor? {
        val downloadPath = scannerDownloadZipPath
        if (!downloadPath.isNullOrBlank() && uri.scheme == "file" && uri.path == downloadPath) {
            val remote = extractService ?: throw IllegalStateException("Layanan Shizuku belum siap untuk membuka ZIP Download")
            return remote.openDownloadZip(downloadPath)
        }
        return if (uri.scheme == "file") {
            val path = uri.path ?: throw IllegalArgumentException("Path ZIP lokal tidak valid")
            ParcelFileDescriptor.open(File(path), ParcelFileDescriptor.MODE_READ_ONLY)
        } else {
            contentResolver.openFileDescriptor(uri, "r")
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        var cursor: Cursor? = null
        return try {
            cursor = contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            if (cursor != null && cursor.moveToFirst()) cursor.getString(0) else null
        } catch (_: Exception) { null } finally { cursor?.close() }
    }

    private fun runPendingShizukuActions() {
        when {
            pendingExtraction -> {
                val overwrite = pendingExtractionOverwrite
                pendingExtraction = false
                startExtraction(overwrite)
            }
            pendingPreview -> {
                pendingPreview = false
                previewAndConfirmExtraction()
            }
            pendingScan -> {
                pendingScan = false
                scanZip()
            }
            pendingDownloadScan -> {
                pendingDownloadScan = false
                scanDownloadZipFiles()
            }
        }
    }

    private fun checkShizuku() {
        try {
            if (!Shizuku.pingBinder()) {
                extractService = null
                isBinding = false
                permissionRequestInFlight = false
                mainHandler.removeCallbacks(bindTimeout)
                setStatus("Shizuku Manager belum tersambung. Jalankan Shizuku terlebih dahulu.", false)
                restoreScannerControls()
                return
            }
            val existing = extractService
            if (existing != null && existing.asBinder().isBinderAlive) {
                isBinding = false
                setStatus("Shizuku aktif • layanan extractor siap", true)
                runPendingShizukuActions()
                return
            }
            extractService = null
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                bindExtractService()
            } else if (!permissionRequestInFlight) {
                permissionRequestInFlight = true
                setStatus("Shizuku aktif • menunggu izin Ryuza Official Script…", true)
                Shizuku.requestPermission(permissionRequest)
            }
        } catch (e: Exception) {
            permissionRequestInFlight = false
            setStatus("Shizuku belum siap: ${e.message ?: e.javaClass.simpleName}", false)
            restoreScannerControls()
        }
    }

    private fun bindExtractService() {
        val existing = extractService
        if (existing != null && existing.asBinder().isBinderAlive) return
        if (isBinding) return
        try {
            isBinding = true
            setStatus("Shizuku aktif • memulai layanan extractor…", true)
            mainHandler.removeCallbacks(bindTimeout)
            Shizuku.bindUserService(serviceArgs, serviceConnection)
            mainHandler.postDelayed(bindTimeout, 12_000L)
        } catch (e: Exception) {
            isBinding = false
            mainHandler.removeCallbacks(bindTimeout)
            setStatus("Gagal memulai layanan extractor Shizuku: ${e.message ?: e.javaClass.simpleName}", false)
            restoreScannerControls()
        }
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
        if (array.length() == 0) historyContainer.addView(label("Belum ada riwayat pemasangan.", 12f, Color.rgb(150, 161, 190), false).apply { setPadding(0, dp(10), 0, 0) })
        for (i in 0 until array.length()) {
            val item = array.getJSONObject(i)
            val time = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(item.optLong("time")))
            historyContainer.addView(label("✓  ${item.optString("file")}\n    $time", 12f, Color.rgb(220, 226, 245), false).apply { setPadding(0, dp(9), 0, dp(4)) })
        }
    }

    private fun isLikelyZipReadError(message: String): Boolean {
        val value = message.lowercase(Locale.ROOT)
        return listOf(
            "zip tidak dapat dibuka", "zip tidak valid", "gagal membaca item",
            "gagal mendekompresi", "gagal mengekstrak", "arsip tidak memiliki item",
            "format zip tidak dikenali", "central directory", "end of central directory",
            "unsupported compression", "metode kompresi", "encrypted", "terenkripsi",
            "unexpected end of zip", "invalid zip", "zip end header"
        ).any { value.contains(it) }
    }

    private fun showZipRepairInstructions(detail: String) {
        val shortDetail = detail.replace('\n', ' ').take(260)
        val message = "File ZIP ini tidak bisa dibaca oleh Ryuza Official Script.\n\n" +
            "Silakan perbaiki melalui ZArchiver:\n" +
            "1. Buka file ZIP yang error di ZArchiver.\n" +
            "2. Pilih Ekstrak ke… lalu tunggu sampai selesai. Jika diminta password, masukkan password yang benar.\n" +
            "3. Tekan lama folder hasil ekstrak.\n" +
            "4. Pilih Kompresi / Compress.\n" +
            "5. Pilih format ZIP biasa (bukan RAR/7z), lalu buat arsip baru.\n" +
            "6. Kembali ke Ryuza, pindai dan pasang file ZIP yang baru."

        val notificationAllowed = Build.VERSION.SDK_INT < 33 ||
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        if (notificationAllowed) {
            postNotification("ZIP error", "Ekstrak di ZArchiver, lalu kompres ulang folder menjadi ZIP.")
        }
        if (isFinishing || isDestroyed) return
        showAnimatedResultPopup(false, "ZIP ERROR", message, "Detail error: $shortDetail")
    }

    private fun resultIllustrationFrames(success: Boolean, title: String): IntArray {
        val normalized = title.uppercase(Locale.ROOT)
        return when {
            success -> intArrayOf(
                R.drawable.anim_success_sukses,
                R.drawable.anim_success_ok,
                R.drawable.anim_success_card,
                R.drawable.anim_thank_you
            )
            normalized.contains("PERINGATAN") || normalized.contains("TIDAK DITEMUKAN") ||
                normalized.contains("TIDAK CUKUP") -> intArrayOf(
                    R.drawable.anim_warning_word,
                    R.drawable.anim_info_card
                )
            normalized.contains("ERROR") || normalized.contains("ZIP") || normalized.contains("VALIDASI") -> intArrayOf(
                R.drawable.anim_error_word,
                R.drawable.anim_error_card
            )
            else -> intArrayOf(R.drawable.anim_failed_word)
        }
    }

    /** Animated, reusable result dialog for completed or failed workflows. */
    private fun showAnimatedResultPopup(success: Boolean, title: String, message: String, detail: String = "") {
        if (isFinishing || isDestroyed) return
        resultPopupDialog?.dismiss()

        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setCancelable(true)
        dialog.setCanceledOnTouchOutside(true)

        val accent = if (success) Color.rgb(111, 235, 190) else Color.rgb(255, 139, 143)
        val panelColors = if (success) intArrayOf(Color.rgb(24, 58, 58), Color.rgb(15, 24, 42))
            else intArrayOf(Color.rgb(67, 35, 53), Color.rgb(22, 23, 43))

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(18), dp(18), dp(18), dp(18))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, panelColors).apply {
                cornerRadius = dp(27).toFloat()
                setStroke(dp(1), if (success) Color.rgb(66, 151, 132) else Color.rgb(151, 78, 103))
            }
            elevation = dp(18).toFloat()
            alpha = 0f
            scaleX = 0.86f
            scaleY = 0.86f
            translationY = dp(18).toFloat()
        }

        val illustrationFrames = resultIllustrationFrames(success, title)
        val illustration = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            setImageResource(illustrationFrames.first())
            background = ColorDrawable(Color.TRANSPARENT)
            clipToOutline = false
            contentDescription = if (success) "Ilustrasi proses berhasil" else "Ilustrasi proses gagal atau error"
            alpha = 0f
            scaleX = 0.94f
            scaleY = 0.94f
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
        }
        panel.addView(illustration, LinearLayout.LayoutParams(-1, dp(158)).apply {
            bottomMargin = dp(7)
        })

        panel.addView(label("RYUZA OFFICIAL  •  ${if (success) "STATUS BERHASIL" else "PEMBERITAHUAN SISTEM"}", 9f, accent, true).apply {
            gravity = Gravity.CENTER
            letterSpacing = 0.15f
            setPadding(0, dp(9), 0, dp(5))
        })
        panel.addView(label(title, 20f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            textAlignment = View.TEXT_ALIGNMENT_CENTER
            setPadding(0, 0, 0, dp(6))
        })

        val messageScroll = ScrollView(this).apply {
            isFillViewport = false
            overScrollMode = View.OVER_SCROLL_NEVER
            addView(label(message, 11f, Color.rgb(207, 216, 235), false).apply {
                gravity = Gravity.CENTER
                textAlignment = View.TEXT_ALIGNMENT_CENTER
                setLineSpacing(dp(3).toFloat(), 1.05f)
                setPadding(dp(3), dp(3), dp(3), dp(5))
            })
        }
        panel.addView(messageScroll, LinearLayout.LayoutParams(-1, dp(if (message.length > 210) 145 else 108)))

        if (detail.isNotBlank()) {
            val detailBox = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), dp(9), dp(12), dp(9))
                background = rounded(Color.rgb(12, 20, 36), 14).apply {
                    setStroke(dp(1), Color.rgb(59, 70, 96))
                }
            }
            detailBox.addView(label(detail, 9.5f, Color.rgb(162, 179, 207), false).apply {
                setLineSpacing(dp(2).toFloat(), 1.02f)
            })
            panel.addView(detailBox, params(top = 7))
        }

        val closeButton = Button(this).apply {
            text = if (success) "MANTAP, TUTUP" else "MENGERTI, TUTUP"
            isAllCaps = false
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.rgb(14, 27, 39))
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                if (success) intArrayOf(Color.rgb(120, 244, 201), Color.rgb(102, 206, 209))
                else intArrayOf(Color.rgb(255, 164, 157), Color.rgb(239, 132, 176))).apply {
                cornerRadius = dp(15).toFloat()
            }
            setOnClickListener { dialog.dismiss() }
        }
        panel.addView(closeButton, LinearLayout.LayoutParams(-1, dp(46)).apply { topMargin = dp(12) })

        var frameIndex = 0
        lateinit var illustrationCycle: Runnable
        illustrationCycle = object : Runnable {
            override fun run() {
                if (!dialog.isShowing || illustrationFrames.size <= 1) return
                val nextFrame = (frameIndex + 1) % illustrationFrames.size
                crossfadeIllustration(illustration, illustrationFrames[frameIndex], illustrationFrames[nextFrame], 680L)
                frameIndex = nextFrame
                // Relaxed cadence + long cross-fade avoids flicker and sudden image swaps.
                mainHandler.postDelayed(this, 2050L)
            }
        }

        dialog.setContentView(panel)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.window?.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        dialog.window?.setDimAmount(0.76f)
        dialog.setOnDismissListener {
            mainHandler.removeCallbacks(illustrationCycle)
            illustration.animate().cancel()
            if (resultPopupDialog === dialog) resultPopupDialog = null
            applyImmersiveMode()
        }
        dialog.show()
        dialog.window?.setLayout(minOf(dp(390), resources.displayMetrics.widthPixels - dp(34)), -2)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        applyImmersiveToWindow(dialog.window)
        resultPopupDialog = dialog

        panel.animate().alpha(1f).scaleX(1f).scaleY(1f).translationY(0f)
            .setDuration(260).setInterpolator(DecelerateInterpolator()).start()
        illustration.animate().alpha(1f).scaleX(1f).scaleY(1f)
            .setDuration(560).setInterpolator(DecelerateInterpolator()).start()
        if (illustrationFrames.size > 1) mainHandler.postDelayed(illustrationCycle, 2050L)
        if (!success) {
            panel.postDelayed({
                if (dialog.isShowing) {
                    panel.animate().translationX(dp(-5).toFloat()).setDuration(45).withEndAction {
                        panel.animate().translationX(dp(5).toFloat()).setDuration(75).withEndAction {
                            panel.animate().translationX(0f).setDuration(55).start()
                        }.start()
                    }.start()
                }
            }, 250L)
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
        panel.addView(label("DUKUNGAN RYUZA", 10f, Color.rgb(176, 160, 255), true).apply {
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
            contentDescription = "QRIS pembayaran Ryuza Official"
            scaleType = ImageView.ScaleType.FIT_CENTER
            setBackgroundColor(Color.WHITE)
            // QRIS is packaged in the APK, so it is available instantly and offline.
            setImageResource(R.drawable.ryuza_qris)
        }
        qrFrame.addView(qrImage, LinearLayout.LayoutParams(dp(218), dp(307)))
        panel.addView(qrFrame, LinearLayout.LayoutParams(-2, -2).apply {
            topMargin = dp(15)
            bottomMargin = dp(7)
        })

        val qrStatus = label("QRIS Ryuza Official • Scan untuk mendukung", 10f, Color.rgb(180, 231, 211), false).apply {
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
        applyImmersiveToWindow(dialog.window)

    }

    private fun updateNotificationButton() {
        val unread = adminNotices.count { !isAdminNoticeSeen(it.id) }
        notificationButton?.text = if (unread > 0) "\uD83D\uDD14  $unread" else "\uD83D\uDD14"
        notificationButton?.contentDescription = if (unread > 0) "$unread notifikasi belum dibaca" else "Notifikasi admin"
    }

    private fun seenAdminNoticeIds(): MutableSet<String> {
        return licensePrefs.getString("seen_admin_notice_ids", "").orEmpty()
            .split('|').filter { it.isNotBlank() }.toMutableSet()
    }

    private fun isAdminNoticeSeen(id: String): Boolean = seenAdminNoticeIds().contains(id)

    private fun markAdminNoticesSeen(ids: List<String>) {
        val all = seenAdminNoticeIds()
        all.addAll(ids)
        val bounded = all.toList().takeLast(250)
        licensePrefs.edit().putString("seen_admin_notice_ids", bounded.joinToString("|")).apply()
        updateNotificationButton()
    }

    private fun refreshAdminNotifications(force: Boolean = false) {
        val uid = activeLicenseUid ?: return
        val token = activeLicenseIdToken ?: return
        if (!licenseVerified || !activityInForeground || notificationsFetchInProgress) return
        val now = SystemClock.elapsedRealtime()
        if (!force && now - lastNotificationFetchElapsed < 30_000L) return
        notificationsFetchInProgress = true
        lastNotificationFetchElapsed = now
        Thread {
            try {
                val raw = firebaseGet("$firebaseDatabaseUrl/appNotifications.json", token)
                val loaded = mutableListOf<AdminNotice>()
                val keys = raw.keys()
                while (keys.hasNext()) {
                    val id = keys.next()
                    val item = raw.optJSONObject(id) ?: continue
                    if (!item.optBoolean("active", false)) continue
                    val title = item.optString("title", "Informasi Ryuza Official").take(80)
                    val body = item.optString("body", "").take(1000)
                    val url = item.optString("url", "").trim().take(500)
                    val created = item.optLong("createdAtMs", 0L)
                    loaded.add(AdminNotice(id, title, body, url, created))
                }
                loaded.sortByDescending { it.createdAtMs }
                runOnUiThread {
                    adminNotices = loaded.take(50)
                    notificationsFetchInProgress = false
                    updateNotificationButton()
                    val announced = licensePrefs.getString("announced_admin_notice_ids", "").orEmpty()
                        .split('|').filter { it.isNotBlank() }.toMutableSet()
                    val fresh = adminNotices.firstOrNull { !isAdminNoticeSeen(it.id) && !announced.contains(it.id) }
                    if (fresh != null && activityInForeground && !isFinishing && !isDestroyed) {
                        announced.add(fresh.id)
                        licensePrefs.edit().putString("announced_admin_notice_ids", announced.toList().takeLast(250).joinToString("|")).apply()
                        showFinishedNotification(fresh.title, fresh.body)
                    }
                }
            } catch (error: Exception) {
                Log.w("RyuzaNotices", "Unable to load admin notifications", error)
                runOnUiThread { notificationsFetchInProgress = false }
            }
        }.start()
    }

    private fun showAdminNotificationInbox() {
        val items = adminNotices
        if (items.isEmpty()) {
            AlertDialog.Builder(this)
                .setTitle("Notifikasi Ryuza")
                .setMessage(if (licenseVerified) "Belum ada pengumuman dari admin." else "Login dengan serial key aktif untuk melihat notifikasi.")
                .setPositiveButton("TUTUP", null)
                .show()
            if (licenseVerified) refreshAdminNotifications(force = true)
            return
        }
        val scroll = ScrollView(this)
        val list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(17), dp(8), dp(17), dp(8))
        }
        items.take(25).forEach { notice ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(14), dp(12), dp(14), dp(12))
                background = rounded(Color.rgb(22, 31, 54), 15)
            }
            card.addView(label(notice.title, 14f, Color.WHITE, true))
            card.addView(label(notice.body, 11f, Color.rgb(184, 196, 221), false).apply {
                setPadding(0, dp(6), 0, dp(5)); setLineSpacing(dp(2).toFloat(), 1f)
            })
            if (notice.createdAtMs > 0L) card.addView(label(DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, Locale("id", "ID")).format(Date(notice.createdAtMs)), 9f, Color.rgb(139, 154, 185), false))
            if (notice.url.startsWith("https://", true)) {
                card.addView(makeSecondaryButton("BUKA TAUTAN  ↗") {
                    try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(notice.url))) }
                    catch (_: Exception) { Toast.makeText(this, "Tautan tidak dapat dibuka.", Toast.LENGTH_SHORT).show() }
                }, params(top = 8))
            }
            list.addView(card, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(9) })
        }
        scroll.addView(list)
        val dialog = AlertDialog.Builder(this)
            .setTitle("Notifikasi Admin")
            .setView(scroll)
            .setPositiveButton("TUTUP", null)
            .create()
        dialog.setOnDismissListener {
            markAdminNoticesSeen(items.map { it.id })
        }
        dialog.show()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.window?.setLayout(minOf(dp(390), resources.displayMetrics.widthPixels - dp(32)), minOf(dp(560), resources.displayMetrics.heightPixels - dp(90)))
        markAdminNoticesSeen(items.map { it.id })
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
        if (!::statusText.isInitialized) return
        statusText.text = message
        statusText.setTextColor(if (success) Color.rgb(180, 231, 211) else Color.rgb(255, 171, 158))
    }


    private fun card() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(17), dp(16), dp(17), dp(16))
        background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
            intArrayOf(Color.rgb(25, 36, 63), Color.rgb(15, 25, 45))).apply {
            cornerRadius = dp(23).toFloat()
            setStroke(dp(1), Color.rgb(58, 74, 111))
        }
        elevation = dp(4).toFloat()
        clipToOutline = true
    }
    private fun label(textValue: String, size: Float, color: Int, bold: Boolean) = TextView(this).apply {
        text = textValue; textSize = size; setTextColor(color); if (bold) typeface = Typeface.DEFAULT_BOLD
    }
    private fun sectionTitle(value: String) = label(value, 9f, Color.rgb(184, 177, 255), true).apply { letterSpacing = 0.14f }
    private fun pill(value: String, bg: Int, fg: Int) = TextView(this).apply {
        text = value; textSize = 9f; typeface = Typeface.DEFAULT_BOLD; setTextColor(fg); gravity = Gravity.CENTER
        setPadding(dp(11), dp(7), dp(11), dp(7)); background = rounded(bg, 20)
    }
    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(radius).toFloat() }
    private fun primaryButton(value: String, action: () -> Unit) = Button(this).apply {
        text = value; textSize = 12f; isAllCaps = false; typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL); setTextColor(Color.WHITE)
        minHeight = dp(48)
        background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(Color.rgb(128, 91, 255), Color.rgb(112, 105, 247), Color.rgb(68, 151, 235))).apply {
            cornerRadius = dp(17).toFloat()
            setStroke(dp(1), Color.argb(110, 213, 205, 255))
        }
        elevation = dp(3).toFloat()
        setPadding(dp(13), dp(10), dp(13), dp(10))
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
        text = value; textSize = 11f; isAllCaps = false
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setTextColor(Color.rgb(221, 229, 246))
        minHeight = dp(46)
        background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(Color.rgb(36, 49, 77), Color.rgb(24, 37, 61))).apply {
            cornerRadius = dp(14).toFloat()
            setStroke(dp(1), Color.rgb(61, 78, 115))
        }
        setOnTouchListener { view, event ->
            when (event.action) {
                android.view.MotionEvent.ACTION_DOWN -> view.animate().scaleX(0.99f).scaleY(0.99f).setDuration(80L).start()
                android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> view.animate().scaleX(1f).scaleY(1f)
                    .setDuration(150L).setInterpolator(DecelerateInterpolator()).start()
            }
            false
        }
        setOnClickListener { tapFeedback(this); action() }
    }
    private fun smallAction(value: String, action: () -> Unit) = TextView(this).apply {
        text = value; textSize = 9f; typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.rgb(180, 170, 255)); setPadding(dp(8), dp(5), dp(2), dp(5)); setOnClickListener { tapFeedback(this); action() }
    }
    private fun params(top: Int = 0) = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(top) }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
