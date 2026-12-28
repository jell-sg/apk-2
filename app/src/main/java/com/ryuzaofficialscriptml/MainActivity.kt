package com.ryuzaofficialscriptml

import android.Manifest
import android.animation.ValueAnimator
import android.app.Activity
import android.app.ActivityManager
import android.app.AlertDialog
import android.app.Dialog
import android.app.NotificationChannel
import android.app.NotificationManager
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
import android.os.StatFs
import android.os.Environment
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.provider.OpenableColumns
import android.provider.Settings
import android.graphics.BitmapFactory
import android.graphics.Bitmap
import android.util.LruCache
import android.util.Log
import android.util.Base64
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.ClipDrawable
import android.graphics.drawable.LayerDrawable
import android.graphics.drawable.TransitionDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.view.HapticFeedbackConstants
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.widget.*
import android.text.Editable
import android.text.TextWatcher
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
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
import java.util.Calendar
import java.util.Locale
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicReference

class MainActivity : Activity() {
    private data class RemoteAnnouncement(
        val id: String,
        val title: String,
        val body: String,
        val createdAtMs: Long
    )
    private data class CommunityScriptActivity(
        val id: String,
        val fileName: String,
        val createdAtMs: Long
    )
    /** Metadata signature for a backup ZIP. The uncompressed byte total is used as a
     * fast size check; per-entry path, length and CRC prevent same-size different data
     * from being incorrectly treated as a duplicate.
     */
    private data class BackupZipEntrySignature(val size: Long, val crc: Long)
    private data class BackupZipManifest(
        val entryCount: Int,
        val totalUncompressedBytes: Long,
        val entries: Map<String, BackupZipEntrySignature>
    )

    private data class CatalogOption(val name: String, val url: String)
    private data class CatalogSkin(
        val id: String,
        val title: String,
        val image: String,
        val options: List<CatalogOption>
    )
    private data class CyberTheme(val name: String, val accent: Int, val bg: Int, val surface: Int, val border: Int)
    private val cyberThemes = listOf(
        CyberTheme("Emerald Cyber", Color.rgb(112,227,174), Color.rgb(9,15,18), Color.rgb(20,34,34), Color.rgb(54,83,77)),
        CyberTheme("Electric Blue", Color.rgb(120,188,255), Color.rgb(11,19,34), Color.rgb(23,44,67), Color.rgb(53,81,111)),
        CyberTheme("Royal Purple", Color.rgb(195,161,255), Color.rgb(21,16,33), Color.rgb(43,32,64), Color.rgb(88,69,117)),
        CyberTheme("Crimson Red", Color.rgb(255,119,135), Color.rgb(27,16,19), Color.rgb(59,34,40), Color.rgb(112,65,75)),
        CyberTheme("Obsidian Gold", Color.rgb(232,204,133), Color.rgb(22,21,17), Color.rgb(50,45,32), Color.rgb(101,89,56)))
    private val activeCyberTheme: CyberTheme by lazy { cyberThemes.firstOrNull { it.name == prefs.getString("cyber_theme", "Emerald Cyber") } ?: cyberThemes.first() }
    private fun cyberTheme(): CyberTheme = activeCyberTheme
    private val gamingAccent: Int get() = cyberTheme().accent
    private val gamingBg: Int get() = cyberTheme().bg
    private val gamingSurface: Int get() = cyberTheme().surface
    private val gamingBorder: Int get() = cyberTheme().border
    private val gamingText = Color.rgb(235, 249, 239)
    private val gamingMuted = Color.rgb(153, 183, 169)
    private var catalogSearchTask: Runnable? = null
    private val catalogSkins: List<CatalogSkin> by lazy { loadCatalogData() }
    private val catalogImageCache = object : LruCache<String, Bitmap>(12 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }
    private val catalogImageExecutor = Executors.newFixedThreadPool(4)
    private var catalogListContainer: LinearLayout? = null
    private var catalogCountText: TextView? = null
    private var catalogLoadMoreButton: Button? = null
    private var catalogCategoryChipContainer: LinearLayout? = null
    private var catalogSearchText = ""
    private var catalogCategory = "Semua kategori"
    private var catalogViewMode = "Semua skin"
    private var downloadZipListContainer: LinearLayout? = null
    private var downloadScanStatusText: TextView? = null
    private var downloadAccessButton: Button? = null
    @Volatile private var downloadScanInProgress = false
    private var scannerDownloadZipPath: String? = null
    private data class DownloadZipItem(val path: String, val name: String, val size: Long, val modified: Long, val parent: String)
    private val patchDownloadUrl = "https://github.com/jell-sg/apk-2/releases/download/12/Fix_HeadIcon_Atlas_PatchSekarang_revisi2_full.SFILE.MOBI.zip"
    private val patchDownloadFileName = "Fix_HeadIcon_Atlas_PatchSekarang_revisi2_full.SFILE.MOBI.zip"
    private val patchDownloadExecutor = Executors.newSingleThreadExecutor()
    @Volatile private var patchDownloadInProgress = false
    private var patchProgressDialog: Dialog? = null
    private var patchProgressBar: ProgressBar? = null
    private var patchProgressPercent: TextView? = null
    private var patchProgressStatus: TextView? = null
    private var patchProgressDetail: TextView? = null

    // Dedicated, image-free installation sheet inspired by the supplied reference.
    // It replaces the old small progress area while an actual script installation runs.
    private var installProgressDialog: Dialog? = null
    private var installProgressStatusBadge: TextView? = null
    private var installProgressTimerText: TextView? = null
    private var installProgressFileTitle: TextView? = null
    private var installProgressHeadline: TextView? = null
    private var installProgressDetail: TextView? = null
    private var installProgressPercent: TextView? = null
    private var installProgressBar: ProgressBar? = null
    private var installProgressLogText: TextView? = null
    private var installProgressLogScroll: ScrollView? = null
    private var installProgressCloseButton: Button? = null
    private data class InstallLogLine(val elapsed: Float, val tag: String, val message: String, val path: String?)
    private val installLogLock = Any()
    private val installProgressLogLines = java.util.ArrayDeque<InstallLogLine>()
    private var installLogOmitted = 0L
    private var installLogActive = false
    private var installLogRenderQueued = false
    private val installLogRender = Runnable { renderInstallLog() }
    private var installVisualAnimator: ValueAnimator? = null
    private var installVisualPercent = 0
    private var installVisualTarget = -1
    private var installProgressStartedAt = 0L
    private var installCurrentStageIndex = 0
    private var installProgressTimerRunnable: Runnable? = null
    // A persistent Dynamic Island-style activity pill. It is a normal in-app overlay,
    // not an Android status-bar replacement or a privileged system overlay.
    private var dynamicIslandContainer: LinearLayout? = null
    private var dynamicIslandIcon: TextView? = null
    private var dynamicIslandTitle: TextView? = null
    private var dynamicIslandDetail: TextView? = null
    private var dynamicIslandProgress: ProgressBar? = null
    private var dynamicIslandHideRunnable: Runnable? = null
    private var dynamicIslandSizeAnimator: ValueAnimator? = null
    private var dynamicIslandExpandedWidthPx = 0
    private var dynamicIslandToken = 0
    private var lastDynamicIslandTitle = "RYUZA"
    private var lastDynamicIslandDetail = "READY"
    private var lastDynamicIslandPercent: Int? = null
    private var lastDynamicIslandKind = "idle"
    private var externalDynamicBarView: LinearLayout? = null
    private var externalDynamicBarIcon: TextView? = null
    private var externalDynamicBarTitle: TextView? = null
    private var externalDynamicBarDetail: TextView? = null
    private var externalDynamicBarProgress: ProgressBar? = null
    private var externalDynamicBarLayoutParams: WindowManager.LayoutParams? = null
    private var externalDynamicBarAttached = false
    @Volatile private var activePatchConnection: HttpURLConnection? = null
    private var navigationScroll: HorizontalScrollView? = null
    private var backupListContainer: LinearLayout? = null
    private var backupSummaryText: TextView? = null
    private var backupGuideDialog: Dialog? = null
    private val backupExecutor = Executors.newFixedThreadPool(2)
    @Volatile private var backupOperationInProgress = false
    @Volatile private var backupListGeneration = 0
    private var pendingRestoreBackupName: String? = null
    private var catalogVisibleLimit = 24
    private val catalogFavorites = linkedSetOf<String>()
    private val catalogHistory = mutableListOf<String>()
    private var catalogLoadedState = false
    private val catalogCategories = listOf("Semua kategori", "Collector", "Starlight", "Luckybox", "Legend", "Epic", "Kolaborasi", "Lainnya")
    private val pickZip = 10
    private val exportBackupRequest = 403
    private var exportBackupName: String? = null
    private val downloadDirectoryPath = "/storage/emulated/0/Download"
    private val permissionRequest = 200
    private val notificationRequest = 301
    private val permissionOnboardingPreference = "permission_onboarding_completed_v1"
    private var permissionOnboardingActive = false
    private var permissionOnboardingWantsShizuku = false
    private var permissionNotificationStatusText: TextView? = null
    private var permissionShizukuStatusText: TextView? = null
    private var permissionNotificationButton: Button? = null
    private var permissionShizukuButton: Button? = null
    private var permissionWelcomeAnimator: ValueAnimator? = null
    private val dynamicBarOverlayRequest = 402
    private var permissionOverlayStatusText: TextView? = null
    private var permissionOverlayButton: Button? = null
    private var settingsDynamicBarStatusText: TextView? = null
    private val destination = "/storage/emulated/0/Android/data/com.mobile.legends/files/dragon2017/assets"
    private val storageClientPackage = "com.mobile.legends"
    private var storageSetupActive = false
    private var storageSetupApproved = false
    private var storageSetupVerifiedRemote: IExtractService? = null
    private var storageSetupProbeRunning = false
    private var storageSetupProbeToken = 0
    private var storageSetupMessage = "Periksa client dan hubungkan Shizuku."
    private var storageSetupClientText: TextView? = null
    private var storageSetupEngineText: TextView? = null
    private var storageSetupEngineDetail: TextView? = null
    private var storageSetupActionButton: Button? = null
    private var storageSetupSaveButton: Button? = null
    private var storageSetupResultText: TextView? = null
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
    @Volatile private var diagnosticAppHealth = "unknown"
    @Volatile private var diagnosticExtractorStatus = "unknown"
    @Volatile private var diagnosticStage = "app_start"
    @Volatile private var diagnosticMessage = "Belum ada pemeriksaan diagnostik"
    @Volatile private var diagnosticLastErrorTitle = ""
    @Volatile private var diagnosticLastErrorMessage = ""
    @Volatile private var diagnosticLastErrorAtMs = 0L
    @Volatile private var diagnosticErrorCount = 0
    @Volatile private var diagnosticLastExtractDurationMs = 0L
    @Volatile private var extractionStartedAtMs = 0L
    @Volatile private var licenseVerified = false
    @Volatile private var licenseCheckInProgress = false
    @Volatile private var latestKnownVersionCode = 0L
    @Volatile private var minimumSupportedVersionCode = 0L
    @Volatile private var latestKnownVersionName = ""
    @Volatile private var latestKnownVersionMessage = ""
    private var versionNoticeShownThisLaunch = false
    private var notificationsFetchInProgress = false
    private var lastNotificationFetchElapsed = 0L
    private var communityActivityFetchInProgress = false
    private var lastCommunityActivityFetchElapsed = 0L
    private var pendingNotificationId = 71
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
    private val announcementPoll = object : Runnable {
        override fun run() {
            if (licenseVerified && activityInForeground) {
                refreshRemoteAnnouncements()
                refreshCommunityScriptActivity()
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
    private var permissionRequestGeneration = 0
    private var installProgressFloor = 0
    private var shizukuSetupPromptShownThisLaunch = false
    private var shizukuSetupDialog: AlertDialog? = null
    private var lastShizukuPermissionRequestAt = 0L
    private val selectedFolders = linkedSetOf<String>()
    private var isExtracting = false
    private var pendingNotification: Pair<String, String>? = null
    private var previewInProgress = false
    private var resultPopupDialog: Dialog? = null
    private val mainHandler = Handler(Looper.getMainLooper())
    private var homeGreetingText: TextView? = null
    private val homeGreetingUpdater = object : Runnable {
        override fun run() {
            updateHomeGreeting()
            if (activityInForeground && selectedPage == 0 && !isFinishing && !isDestroyed) {
                mainHandler.postDelayed(this, 60_000L)
            }
        }
    }
    private val extractorHealthExecutor = Executors.newCachedThreadPool()
    @Volatile private var extractorHealthCheckInProgress = false
    @Volatile private var extractorHealthCheckToken = 0
    private var extractorHealthTimeout: Runnable? = null
    private var extractorReconnectAttempts = 0
    private var extractorReconnectScheduled = false
    private val homeMotionTargets = mutableListOf<View>()
    private val homeMotionAnimators = mutableListOf<ValueAnimator>()
    private var selectedPage = 0
    private val pageViews = mutableListOf<View>()
    private val navItems = mutableListOf<LinearLayout>()
    // Page 3 is an internal ZIP validation workspace, intentionally hidden from navigation.
    private val navigationPageIndices = listOf(0, 1, 8, 2, 7, -1)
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
            Log.w("RyuzaShizuku", "Extractor UserService did not connect within 30 seconds; starting bounded recovery.")
            recoverExtractorService(
                "Server Shizuku aktif, tetapi layanan extractor belum selesai terhubung dalam 30 detik.",
                allowAutoRetry = true
            )
        }
    }
    private val binderReceivedListener: Shizuku.OnBinderReceivedListener = Shizuku.OnBinderReceivedListener {
        runOnUiThread {
            shizukuSetupDialog?.dismiss()
            shizukuSetupDialog = null
            shizukuSetupPromptShownThisLaunch = false
            if (storageSetupActive) {
                refreshStorageSetupUi()
                if (activityInForeground) connectStorageSetup(explicit = false)
            } else if (permissionOnboardingActive) {
                refreshPermissionOnboardingStatus()
                if (permissionOnboardingWantsShizuku && activityInForeground) requestShizukuPermissionFromOnboarding()
            } else if (licenseVerified && ::statusText.isInitialized) {
                checkShizuku()
            }
        }
    }
    private val binderDeadListener: Shizuku.OnBinderDeadListener = Shizuku.OnBinderDeadListener {
        extractService = null
        isBinding = false
        permissionRequestInFlight = false
        extractorHealthCheckToken++
        extractorHealthCheckInProgress = false
        extractorHealthTimeout?.let { mainHandler.removeCallbacks(it) }
        extractorHealthTimeout = null
        mainHandler.removeCallbacks(bindTimeout)
        reportDeviceDiagnostic(
            appHealth = "error",
            extractorStatus = "offline",
            stage = "shizuku_binder_dead",
            message = "Server Shizuku terputus.",
            errorTitle = "Shizuku",
            isError = true
        )
        runOnUiThread {
            if (storageSetupActive) {
                storageSetupProbeToken++
                storageSetupProbeRunning = false
                storageSetupVerifiedRemote = null
                storageSetupApproved = false
                storageSetupMessage = "Server Shizuku terputus. Aktifkan kembali server."
                refreshStorageSetupUi()
            }
        }
        if (::statusText.isInitialized) {
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                setStatus("Server Shizuku terputus. Aktifkan kembali Shizuku.", false)
                showDynamicIsland("Shizuku terputus", "Aktifkan server untuk melanjutkan", kind = "error", hideAfterMs = 5_000L)
                restoreScannerControls()
            }
        }
    }

    private val permissionListener: Shizuku.OnRequestPermissionResultListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == permissionRequest) {
            permissionRequestInFlight = false
            if (grantResult == PackageManager.PERMISSION_GRANTED) {
                runOnUiThread {
                    if (!isFinishing && !isDestroyed) {
                        if (permissionOnboardingActive) {
                            permissionOnboardingWantsShizuku = false
                            refreshPermissionOnboardingStatus()
                        }
                        bindExtractService()
                    }
                }
            } else {
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    pendingScan = false; pendingPreview = false; pendingDownloadScan = false; pendingExtraction = false
                    setStatus("Izin Shizuku belum diberikan. Buka Shizuku → Aplikasi → Ryuza Official Script → Izinkan.", false)
                    showDynamicIsland("Izin Shizuku diperlukan", "Izinkan Ryuza di aplikasi Shizuku", kind = "error", hideAfterMs = 5_000L)
                    if (permissionOnboardingActive) {
                        permissionOnboardingWantsShizuku = false
                        refreshPermissionOnboardingStatus()
                    }
                    restoreScannerControls()
                }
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
                    recoverExtractorService("Layanan extractor Shizuku gagal dimulai karena binder kosong.", allowAutoRetry = true)
                }
                return
            }
            extractService = remote
            isBinding = false
            extractorReconnectScheduled = false
            mainHandler.removeCallbacks(bindTimeout)
            reportDeviceDiagnostic(
                appHealth = "working",
                extractorStatus = "checking",
                stage = "extractor_bind",
                message = "Binder terhubung; memeriksa respons extractor."
            )
            runOnUiThread {
                setStatus("Shizuku aktif • memeriksa respons layanan extractor…", true)
                showDynamicIsland("Memeriksa extractor", "Menghubungi layanan Shizuku", kind = "shizuku")
                verifyExtractorHealth(remote)
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            runOnUiThread {
                recoverExtractorService("Layanan extractor Shizuku terputus.", allowAutoRetry = true)
            }
        }

        override fun onBindingDied(name: ComponentName?) {
            runOnUiThread {
                recoverExtractorService("Binding Shizuku mati.", allowAutoRetry = true)
            }
        }

        override fun onNullBinding(name: ComponentName?) {
            runOnUiThread {
                recoverExtractorService("Shizuku mengembalikan binder kosong.", allowAutoRetry = true)
            }
        }
    }

    private val serviceArgs: Shizuku.UserServiceArgs by lazy {
        Shizuku.UserServiceArgs(ComponentName(packageName, ExtractUserService::class.java.name))
            .tag("ryuza_official_asset_extractor")
            .daemon(false)
            .processNameSuffix("ryuza_extract")
            .debuggable(false)
            // Bump the UserService version so Shizuku replaces older extractor processes after this release.
            .version(40)
    }

    /**
     * Compare the installed APK signer with the fingerprint embedded at release
     * build time from the persistent Ryuza release keystore.
     * APK Editor must re-sign a modified APK; a different signer is rejected.
     */
    private fun hasOfficialSigningCertificate(): Boolean {
        if (BuildConfig.DEBUG) return true // Debug builds are CI-only and must never be distributed.
        val expected = BuildConfig.OFFICIAL_SIGNING_CERT_SHA256.trim().uppercase(Locale.US)
        if (expected.isBlank()) return false
        return try {
            val signatures = if (Build.VERSION.SDK_INT >= 28) {
                val info = packageManager.getPackageInfo(
                    packageName,
                    PackageManager.GET_SIGNING_CERTIFICATES
                )
                val signingInfo = info.signingInfo ?: return false
                if (signingInfo.hasMultipleSigners()) {
                    signingInfo.apkContentsSigners ?: return false
                } else {
                    val currentSigner = signingInfo.signingCertificateHistory?.lastOrNull() ?: return false
                    arrayOf(currentSigner)
                }
            } else {
                @Suppress("DEPRECATION")
                packageManager.getPackageInfo(packageName, PackageManager.GET_SIGNATURES).signatures ?: return false
            }
            signatures.any { signature ->
                val actual = MessageDigest.getInstance("SHA-256")
                    .digest(signature.toByteArray())
                    .joinToString("") { byte -> "%02X".format(byte.toInt() and 0xff) }
                actual == expected
            }
        } catch (error: Exception) {
            Log.e("RyuzaSecurity", "Unable to verify APK signing certificate", error)
            false
        }
    }

    /** Shared premium presentation for every modal: softened dim, rounded surface, and a calm entrance. */
    private fun motionQuality(): String = prefs.getString("motion_quality", "Smooth") ?: "Smooth"
    private fun motionEnabled(): Boolean = motionQuality() != "Lite" && ValueAnimator.areAnimatorsEnabled()
    private fun motionHud(kind: String, status: String = "idle"): MotionHudView = MotionHudView(this, { motionQuality() }, { gamingAccent }).apply { configure(kind, status); importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }
    private var installHud: MotionHudView? = null
    private var restoreProgressDialog: Dialog? = null
    private var homeHud: MotionHudView? = null
    private var navMotionIndicator: View? = null
    private fun revealMotion(view: View, index: Int = 0) {
        view.animate().cancel(); view.alpha = 1f; view.translationY = 0f
        if (!motionEnabled() || !activityInForeground) return
        view.alpha = .72f; view.translationY = dp(9).toFloat()
        view.animate().alpha(1f).translationY(0f).setStartDelay((index * 28L).coerceAtMost(150L)).setDuration(230L).setInterpolator(DecelerateInterpolator()).start()
    }
    private fun motionPopup(dialog: Dialog, body: LinearLayout, footer: LinearLayout, heightDp: Int = 600) {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(15), dp(16), dp(15))
            background = rounded(gamingSurface, 22).apply { setStroke(dp(1), gamingBorder) }
        }
        val scroll = ScrollView(this).apply { isFillViewport = false; overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS; addView(body, ViewGroup.LayoutParams(-1,-2)) }
        panel.addView(scroll, LinearLayout.LayoutParams(-1,0,1f))
        panel.addView(footer, params(top=9))
        dialog.setContentView(panel)
        presentPremiumDialog(dialog, panel, widthDp=420, heightPx=minOf(dp(heightDp),(resources.displayMetrics.heightPixels-dp(44)).coerceAtLeast(dp(220))), dimAmount=.76f, animate=motionEnabled())
    }
    private fun backupPopupHeader(body: LinearLayout, eyebrow: String, title: String, detail: String, kind: String = "shield"): MotionHudView {
        val row = LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL }
        val hud = motionHud(kind)
        row.addView(hud, LinearLayout.LayoutParams(dp(78),dp(78)))
        val copy = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(dp(10),0,0,0) }
        copy.addView(sectionTitle(eyebrow)); copy.addView(label(title,20f,gamingText,true),params(top=4)); copy.addView(label(detail,11f,gamingMuted,false),params(top=4))
        row.addView(copy,LinearLayout.LayoutParams(0,-2,1f)); body.addView(row)
        return hud
    }

    private fun presentPremiumDialog(
        dialog: Dialog,
        panel: View? = null,
        widthDp: Int = 400,
        heightPx: Int = -2,
        dimAmount: Float = 0.74f,
        gravity: Int = Gravity.CENTER,
        animate: Boolean = true
    ) {
        dialog.show()
        val window = dialog.window ?: return
        window.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        window.setDimAmount(dimAmount)
        window.attributes = window.attributes.apply {
            this.gravity = gravity
            this.dimAmount = dimAmount
            this.windowAnimations = android.R.style.Animation_Dialog
        }
        val availableWidth = (resources.displayMetrics.widthPixels - dp(32)).coerceAtLeast(dp(270))
        window.setLayout(minOf(dp(widthDp), availableWidth), heightPx)
        applyImmersiveToWindow(window)

        // Give every custom modal the same iOS-inspired graphite glass surface,
        // regardless of which workflow created it (preview, download, install, result, or help).
        panel?.apply {
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(gamingSurface, gamingBg)).apply {
                cornerRadius = dp(28).toFloat()
                setStroke(dp(1), gamingBorder)
            }
            elevation = dp(22).toFloat()
        }

        if (dialog is AlertDialog) {
            intArrayOf(AlertDialog.BUTTON_POSITIVE, AlertDialog.BUTTON_NEGATIVE, AlertDialog.BUTTON_NEUTRAL)
                .forEachIndexed { index, buttonType ->
                    dialog.getButton(buttonType)?.apply {
                        isAllCaps = false
                        textSize = 12f
                        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                        setTextColor(if (index == 0) gamingBg else gamingText)
                        background = if (index == 0) GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                            intArrayOf(gamingAccent, gamingAccent)).apply { cornerRadius = dp(18).toFloat() }
                        else rounded(Color.rgb(20, 36, 34), 18).apply { setStroke(dp(1), gamingAccent) }
                        minHeight = dp(46)
                    }
                }
            val alertTitleId = window.context.resources.getIdentifier("alertTitle", "id", "android")
            if (alertTitleId != 0) {
                window.decorView.findViewById<TextView>(alertTitleId)?.apply {
                    setTextColor(Color.rgb(248, 250, 255))
                    textSize = 17f
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                }
            }
            window.decorView.findViewById<TextView>(android.R.id.message)?.apply {
                setTextColor(Color.rgb(220, 239, 226))
                textSize = 13f
                setLineSpacing(dp(3).toFloat(), 1.04f)
            }
        }

        if (animate && motionEnabled()) {
            val surface = panel ?: window.decorView.findViewById<ViewGroup>(android.R.id.content)?.getChildAt(0)
            surface?.let {
                it.animate().cancel()
                it.alpha = 0f
                it.scaleX = 0.975f
                it.scaleY = 0.975f
                it.translationY = dp(12).toFloat()
                it.animate().alpha(1f).scaleX(1f).scaleY(1f).translationY(0f)
                    .setDuration(265L).setInterpolator(DecelerateInterpolator()).start()
            }
        }
    }

    private fun showUntrustedInstallDialog() {
        val dialog = AlertDialog.Builder(this)
            .setTitle("APLIKASI TIDAK RESMI")
            .setMessage(
                "Tanda tangan APK tidak cocok dengan versi resmi Ryuza Official.\n\n" +
                    "Aplikasi mungkin telah diubah menggunakan APK Editor atau dipasang dari sumber tidak resmi. " +
                    "Hapus aplikasi yang dimodifikasi dan pasang APK resmi dari Saluran WhatsApp Ryuza Official."
            )
            .setPositiveButton("BUKA WHATSAPP") { _, _ ->
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://whatsapp.com/channel/0029VbAR6qO8kyyWG2te832B")))
                } catch (_: Exception) { }
                finishAffinity()
            }
            .setNegativeButton("TUTUP") { _, _ -> finishAffinity() }
            .create()
        dialog.setCancelable(false)
        dialog.setCanceledOnTouchOutside(false)
        presentPremiumDialog(dialog, widthDp = 370, dimAmount = 0.82f)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!hasOfficialSigningCertificate()) {
            showUntrustedInstallDialog()
            return
        }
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

    override fun onDestroy() {
        nativeVipPage?.close()
        storageSetupActive = false
        storageSetupApproved = false
        storageSetupProbeToken++
        storageSetupVerifiedRemote = null
        stopHomeLogoAnimations()
        permissionWelcomeAnimator?.cancel()
        permissionWelcomeAnimator = null
        permissionOnboardingActive = false
        mainHandler.removeCallbacks(homeGreetingUpdater)
        mainHandler.removeCallbacks(presenceHeartbeat)
        mainHandler.removeCallbacks(announcementPoll)
        dynamicIslandHideRunnable?.let { mainHandler.removeCallbacks(it) }
        dynamicIslandHideRunnable = null
        dynamicIslandSizeAnimator?.cancel()
        dynamicIslandSizeAnimator = null
        dynamicIslandContainer?.animate()?.cancel()
        removeExternalDynamicBar()
        if (licenseVerified) queuePresenceUpdate(false)
        mainHandler.removeCallbacksAndMessages(null)
        catalogSearchTask?.let { mainHandler.removeCallbacks(it) }
        try { catalogImageExecutor.shutdownNow() } catch (_: Exception) { }
        try { backupExecutor.shutdownNow() } catch (_: Exception) { }
        try { activePatchConnection?.disconnect() } catch (_: Exception) { }
        activePatchConnection = null
        try { patchDownloadExecutor.shutdownNow() } catch (_: Exception) { }
        patchProgressDialog?.dismiss()
        patchProgressDialog = null
        installProgressTimerRunnable?.let { mainHandler.removeCallbacks(it) }
        installProgressTimerRunnable = null
        installProgressDialog?.dismiss()
        installProgressDialog = null
        restoreProgressDialog?.dismiss(); restoreProgressDialog=null
        backupGuideDialog?.dismiss(); backupGuideDialog=null
        resultPopupDialog?.dismiss()
        resultPopupDialog = null
        Shizuku.removeRequestPermissionResultListener(permissionListener)
        Shizuku.removeBinderReceivedListener(binderReceivedListener)
        Shizuku.removeBinderDeadListener(binderDeadListener)
        mainHandler.removeCallbacks(bindTimeout)
        extractorHealthTimeout?.let { mainHandler.removeCallbacks(it) }
        extractorHealthCheckToken++
        try { Shizuku.unbindUserService(serviceArgs, serviceConnection, false) } catch (_: Exception) { }
        try { extractorHealthExecutor.shutdownNow() } catch (_: Exception) { }
        try { presenceExecutor.shutdown() } catch (_: Exception) { }
        super.onDestroy()
    }


    override fun onResume() {
        super.onResume()
        activityInForeground = true
        if(selectedPage==8) nativeVipPage?.refresh()
        removeExternalDynamicBar()
        settingsDynamicBarStatusText?.text = if (canUseDynamicBarOverlay()) {
            "Dynamic Bar mengambang aktif. Status proses dapat tampil di atas aplikasi lain."
        } else {
            "Izin belum aktif. Aktifkan agar pill Ryuza dapat terlihat saat kamu berpindah aplikasi."
        }
        if (permissionOnboardingActive && permissionWelcomeAnimator?.isPaused == true) {
            permissionWelcomeAnimator?.resume()
        }
        applyImmersiveMode()
        if (::pageHost.isInitialized && selectedPage == 0) {
            startHomeLogoAnimations()
            scheduleHomeGreetingUpdate()
        }
        if (permissionOnboardingActive) {
            refreshPermissionOnboardingStatus()
            val onboardingBinderReady = try { Shizuku.pingBinder() } catch (_: Exception) { false }
            if (permissionOnboardingWantsShizuku && onboardingBinderReady) {
                requestShizukuPermissionFromOnboarding()
            }
        }
        if (licenseVerified) {
            startPresenceHeartbeat()
            if (!permissionOnboardingActive) maybeShowVersionNotice()
            refreshRemoteAnnouncements()
            refreshCommunityScriptActivity(force = true)
            mainHandler.removeCallbacks(announcementPoll)
            mainHandler.postDelayed(announcementPoll, 60_000L)
        }
        val savedSerial = readLicenseSecret("serial").orEmpty()
        if (licenseVerified && savedSerial.isNotBlank() && !licenseCheckInProgress &&
            SystemClock.elapsedRealtime() - lastLicenseCheckAt > 60_000L) {
            verifySerialKey(savedSerial, automatic = true)
        }
        if (storageSetupActive && licenseVerified) {
            refreshStorageSetupUi()
            connectStorageSetup(explicit = false)
        } else if (licenseVerified && !permissionOnboardingActive && ::statusText.isInitialized) checkShizuku()
    }

    override fun onPause() {
        activityInForeground = false
        showExternalDynamicBar(lastDynamicIslandTitle, lastDynamicIslandDetail, lastDynamicIslandPercent, lastDynamicIslandKind)
        if (permissionOnboardingActive) permissionWelcomeAnimator?.pause()
        mainHandler.removeCallbacks(presenceHeartbeat)
        mainHandler.removeCallbacks(announcementPoll)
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
        nativeVipPage?.close()
        nativeVipPage=null
        storageSetupActive = false
        storageSetupApproved = false
        storageSetupVerifiedRemote = null
        storageSetupProbeRunning = false
        storageSetupProbeToken++
        licenseVerified = false
        mainHandler.removeCallbacks(periodicLicenseCheck)

        val root = ScrollView(this).apply {
            isFillViewport = true
            overScrollMode = View.OVER_SCROLL_NEVER
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(gamingBg, gamingSurface, gamingBg))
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
                intArrayOf(gamingSurface, gamingBg)).apply {
                cornerRadius = dp(27).toFloat()
                setStroke(dp(1), gamingAccent)
            }
            elevation = dp(8).toFloat()
        }

        panel.addView(motionHud("energy"), LinearLayout.LayoutParams(-1, dp(116)).apply {
            gravity = Gravity.CENTER_HORIZONTAL
            bottomMargin = dp(15)
        })
        panel.addView(pill("SECURE GATEWAY  /  AUTH", Color.rgb(23, 39, 37), Color.rgb(220, 239, 226)))
        panel.addView(label("R Y U Z A\nUnlock your arsenal.", 25f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(11), 0, dp(5))
            letterSpacing = -0.025f
            setLineSpacing(dp(1).toFloat(), 1f)
        })
        panel.addView(label("Masukkan serial key untuk membuka semua fitur.", 12f, Color.rgb(220, 239, 226), false).apply {
            gravity = Gravity.CENTER
            setPadding(dp(4), 0, dp(4), dp(19))
            setLineSpacing(dp(2).toFloat(), 1f)
        })

        panel.addView(languageControl(true), params(top = 5))
        val inputLabel = label("SERIAL LICENSE KEY", 9f, gamingAccent, true).apply {
            letterSpacing = 0.13f
            setPadding(dp(2), 0, 0, dp(8))
        }
        panel.addView(inputLabel, LinearLayout.LayoutParams(-1, -2))

        val inputRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.rgb(14, 30, 28))
                cornerRadius = dp(16).toFloat()
                setStroke(dp(1), Color.rgb(34, 50, 48))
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
            setHintTextColor(Color.rgb(153, 183, 169))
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
            text = tr("TEMPEL")
            textSize = 9f
            letterSpacing = 0.04f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.rgb(220, 239, 226))
            setPadding(dp(11), dp(12), dp(11), dp(12))
            background = rounded(Color.rgb(25, 41, 39), 12)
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

        val status = label("[WAIT] Menunggu serial key…", 11f, gamingMuted, false).apply {
            gravity = Gravity.CENTER
            typeface = Typeface.MONOSPACE
            maxLines = 5
            setLineSpacing(dp(2).toFloat(), 1f)
            setPadding(dp(11), dp(11), dp(11), dp(11))
            background = rounded(Color.rgb(18, 34, 32), 12)
        }
        panel.addView(label("AUTHENTICATION LOG", 9f, gamingAccent, true), params(top = 14))
        licenseStatusText = status
        panel.addView(status, LinearLayout.LayoutParams(-1, -2))

        val action = primaryButton("AKTIFKAN AKSES  →") {
            val serial = input.text?.toString().orEmpty().trim()
            if (serial.isBlank()) updateLicenseStatus("Serial key belum diisi.", false)
            else verifySerialKey(serial, automatic = false)
        }.apply { minHeight = dp(52); textSize = 13f }
        licenseActionButton = action
        panel.addView(action, LinearLayout.LayoutParams(-1, dp(52)).apply { topMargin = dp(12) })

        val help = label("Belum punya serial key? Hubungi admin", 10f, Color.rgb(220, 239, 226), true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(17), 0, dp(5))
            isClickable = true
            isFocusable = true
            setOnClickListener { showSupportDialog() }
        }
        panel.addView(help, LinearLayout.LayoutParams(-1, -2))
        panel.addView(label("Lisensi diverifikasi secara online • Ryuza Official", 9f, Color.rgb(153, 183, 169), false).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(8), 0, 0)
        })
        panel.addView(label(
            "Info perangkat dibatasi pada model HP, versi Android, baterai, dan versi aplikasi saat aplikasi aktif. Tidak mengirim IMEI atau lokasi.",
            8f, Color.rgb(153, 183, 169), false
        ).apply {
            gravity = Gravity.CENTER
            setLineSpacing(dp(2).toFloat(), 1f)
            setPadding(dp(8), dp(9), dp(8), 0)
        })

        outer.addView(panel, LinearLayout.LayoutParams(minOf(dp(460), resources.displayMetrics.widthPixels - dp(44)), -2))
        outer.addView(label("SECURE ACCESS  ·  RYUZA OFFICIAL", 9f, Color.rgb(153, 183, 169), true).apply {
            gravity = Gravity.CENTER
            letterSpacing = 0.08f
            setPadding(0, dp(22), 0, 0)
        })
        root.addView(outer, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)
        applyImmersiveMode()
        if (motionEnabled()) {
        panel.alpha = 0f
        panel.translationY = dp(18).toFloat()
        panel.scaleX = 0.985f
        panel.scaleY = 0.985f
        panel.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f)
            .setDuration(480L).setInterpolator(DecelerateInterpolator()).start()
        }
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
            licenseStatusText?.text = (if (success) "[OK] " else if (licenseCheckInProgress) "[AUTH] " else "[ERROR] ") + tr(message)
            licenseStatusText?.setTextColor(if (success) gamingAccent else if (licenseCheckInProgress) Color.rgb(125, 189, 245) else Color.rgb(255, 177, 161))
        }
    }

    private fun setLicenseBusy(busy: Boolean) {
        runOnUiThread {
            licenseActionButton?.isEnabled = !busy
            licenseActionButton?.text = tr(if (busy) "MEMERIKSA LISENSI…" else "AKTIFKAN AKSES  →")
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

                // Version notice only: do not download/install an APK from inside the app.
                // The existing Firebase project controls the latest build number.
                val appControl = firebaseGet("$firebaseDatabaseUrl/appControl.json", idToken)
                val latestVersionCode = appControl.optLong("latestVersionCode", 0L)
                val latestVersionName = appControl.optString("latestVersionName", "").trim()
                val minSupportedVersionCode = appControl.optLong("minSupportedVersionCode", 0L).coerceAtLeast(0L)
                val updateMessage = appControl.optString("updateMessage", "").trim()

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
                    latestKnownVersionCode = latestVersionCode
                    minimumSupportedVersionCode = minSupportedVersionCode
                    latestKnownVersionName = latestVersionName
                    latestKnownVersionMessage = updateMessage
                    lastLicenseCheckAt = SystemClock.elapsedRealtime()
                    setLicenseBusy(false)
                    if (!appWasAlreadyOpen) updateLicenseStatus("Lisensi valid. Menyiapkan pemeriksaan perangkat…", true)
                    if (activityInForeground) startPresenceHeartbeat()
                    if (!appWasAlreadyOpen) openLicensedApp()
                    if (!permissionOnboardingActive) maybeShowVersionNotice()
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

    private fun formatBytes(value: Long): String {
        if (value < 1024L) return "$value B"
        val units = arrayOf("KB", "MB", "GB")
        var amount = value.toDouble()
        var index = -1
        do { amount /= 1024.0; index++ } while (amount >= 1024.0 && index < units.lastIndex)
        return String.format(Locale.US, "%.1f %s", amount, units[index.coerceIn(0, units.lastIndex)])
    }

    private fun maybeShowVersionNotice() {
        if (!licenseVerified || !activityInForeground || versionNoticeShownThisLaunch || isFinishing || isDestroyed) return
        val installedCode = try { currentInstalledVersionCode() } catch (_: Exception) { return }
        val latestCode = latestKnownVersionCode
        val minimumCode = minimumSupportedVersionCode
        val mandatory = minimumCode > 0L && installedCode < minimumCode
        if (!mandatory && latestCode <= installedCode) return
        versionNoticeShownThisLaunch = true
        val latestName = latestKnownVersionName.ifBlank { "build $latestCode" }
        val customMessage = latestKnownVersionMessage.ifBlank {
            if (mandatory) "Versi APK kamu sudah terlalu lama dan tidak lagi didukung." else "Versi APK terbaru sudah tersedia."
        }
        val message = buildString {
            append(customMessage)
            append("\n\nVersi terpasang: ${installedVersionName()} (build $installedCode)")
            if (minimumCode > 0L) append("\nVersi minimum: build $minimumCode")
            if (latestCode > 0L) append("\nVersi terbaru: $latestName (build $latestCode)")
            append("\n\nTekan tombol UNDUH VERSI TERBARU untuk membuka Saluran WhatsApp Ryuza Official.")
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle(if (mandatory) "UPDATE WAJIB DIPERLUKAN" else "PEMBARUAN APK TERSEDIA")
            .setMessage(message)
            .setPositiveButton("UNDUH VERSI TERBARU") { _, _ ->
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://whatsapp.com/channel/0029VbAR6qO8kyyWG2te832B")))
                    if (mandatory) finishAffinity()
                } catch (_: Exception) {
                    Toast.makeText(this, "Saluran WhatsApp tidak dapat dibuka.", Toast.LENGTH_LONG).show()
                }
            }
        if (mandatory) {
            dialog.setNegativeButton("KELUAR") { _, _ -> finishAffinity() }
        } else {
            dialog.setNegativeButton("NANTI", null)
        }
        val shown = dialog.create()
        shown.setCancelable(!mandatory)
        shown.setCanceledOnTouchOutside(!mandatory)
        presentPremiumDialog(shown, widthDp = 390, dimAmount = 0.78f)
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
            presenceStatusText?.text = tr(message)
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
    private fun sanitizeDiagnosticText(value: String?, limit: Int): String = (value ?: "")
        .replace(Regex("[\\r\\n\\t]+"), " ")
        .replace(Regex("/storage/emulated/0/[^\\s]+"), "<path>")
        .replace(Regex("\\s+"), " ")
        .trim()
        .take(limit)

    /** Updates lightweight device diagnostics. Only hardware/system specs and app-service status are sent. */
    private fun reportDeviceDiagnostic(
        appHealth: String? = null,
        extractorStatus: String? = null,
        stage: String? = null,
        message: String? = null,
        errorTitle: String? = null,
        isError: Boolean = false
    ) {
        val now = currentFirebaseServerTimeMs()
        if (appHealth != null) diagnosticAppHealth = appHealth
        if (extractorStatus != null) diagnosticExtractorStatus = extractorStatus
        if (stage != null) diagnosticStage = sanitizeDiagnosticText(stage, 48)
        if (message != null) diagnosticMessage = sanitizeDiagnosticText(message, 180)
        if (isError) {
            val safeTitle = sanitizeDiagnosticText(errorTitle ?: "Error aplikasi", 60)
            val safeMessage = sanitizeDiagnosticText(message ?: "Terjadi kesalahan tanpa pesan tambahan.", 240)
            val duplicate = safeTitle == diagnosticLastErrorTitle &&
                safeMessage == diagnosticLastErrorMessage &&
                now - diagnosticLastErrorAtMs < 15_000L
            if (!duplicate) {
                diagnosticLastErrorTitle = safeTitle
                diagnosticLastErrorMessage = safeMessage
                diagnosticLastErrorAtMs = now
                val count = licensePrefs.getInt("diagnostic_error_count", 0) + 1
                diagnosticErrorCount = count
                licensePrefs.edit().putInt("diagnostic_error_count", count).apply()
            }
        }
        licensePrefs.edit()
            .putString("diagnostic_app_health", diagnosticAppHealth)
            .putString("diagnostic_extractor_status", diagnosticExtractorStatus)
            .putString("diagnostic_stage", diagnosticStage)
            .putString("diagnostic_message", diagnosticMessage)
            .putString("diagnostic_last_error_title", diagnosticLastErrorTitle)
            .putString("diagnostic_last_error_message", diagnosticLastErrorMessage)
            .putLong("diagnostic_last_error_at_ms", diagnosticLastErrorAtMs)
            .putLong("diagnostic_last_extract_duration_ms", diagnosticLastExtractDurationMs)
            .apply()
        if (licenseVerified) queuePresenceUpdate(true)
    }

    /** Collects a transparent device snapshot for the admin dashboard. No IMEI, phone number, files, or location. */
    private fun collectDevicePresenceInfo(): JSONObject {
        val batteryIntent = try {
            applicationContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        } catch (error: Exception) {
            Log.w("RyuzaPresence", "Unable to read battery status", error)
            null
        }

        val level = batteryIntent?.getIntExtra("level", -1) ?: -1
        val scale = batteryIntent?.getIntExtra("scale", -1) ?: -1
        val batteryPercent = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt().coerceIn(0, 100) else -1
        val batteryStatusCode = batteryIntent?.getIntExtra(android.os.BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = batteryStatusCode == android.os.BatteryManager.BATTERY_STATUS_CHARGING || batteryStatusCode == android.os.BatteryManager.BATTERY_STATUS_FULL
        val batteryStatus = when (batteryStatusCode) {
            android.os.BatteryManager.BATTERY_STATUS_CHARGING -> "Mengisi"
            android.os.BatteryManager.BATTERY_STATUS_FULL -> "Penuh"
            android.os.BatteryManager.BATTERY_STATUS_DISCHARGING -> "Mengosongkan"
            android.os.BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Tidak mengisi"
            else -> "Tidak diketahui"
        }
        val batteryTemperatureRaw = batteryIntent?.getIntExtra(android.os.BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE) ?: Int.MIN_VALUE
        val batteryTemperatureC = if (batteryTemperatureRaw != Int.MIN_VALUE) batteryTemperatureRaw / 10.0 else null

        fun clean(value: String?, limit: Int): String = sanitizeDiagnosticText(value, limit).ifBlank { "Tidak diketahui" }
        val packageInfo = try { packageManager.getPackageInfo(packageName, 0) } catch (error: Exception) {
            Log.w("RyuzaPresence", "Unable to read app version", error); null
        }
        val appVersion = packageInfo?.versionName ?: "Tidak diketahui"
        val appVersionCode = packageInfo?.let { if (Build.VERSION.SDK_INT >= 28) it.longVersionCode else it.versionCode.toLong() } ?: 0L
        val manufacturer = clean(Build.MANUFACTURER, 40)
        val model = clean(Build.MODEL, 80)
        val androidRelease = clean(Build.VERSION.RELEASE, 30)
        val deviceName = clean("$manufacturer $model", 120)
        val memory = android.app.ActivityManager.MemoryInfo()
        try { getSystemService(ActivityManager::class.java)?.getMemoryInfo(memory) } catch (_: Exception) { }
        val ramTotalMb = if (memory.totalMem > 0L) memory.totalMem / (1024L * 1024L) else 0L
        val ramAvailableMb = if (memory.availMem > 0L) memory.availMem / (1024L * 1024L) else 0L
        var storageTotalMb = 0L
        var storageFreeMb = 0L
        try {
            val stat = StatFs(Environment.getDataDirectory().absolutePath)
            storageTotalMb = stat.totalBytes / (1024L * 1024L)
            storageFreeMb = stat.availableBytes / (1024L * 1024L)
        } catch (error: Exception) { Log.w("RyuzaPresence", "Unable to read storage metrics", error) }
        val metrics = resources.displayMetrics
        val refreshRateHz = try { windowManager.defaultDisplay.refreshRate.toInt() } catch (_: Exception) { 0 }
        val shizukuState = try {
            when {
                !Shizuku.pingBinder() -> "inactive"
                Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED -> "permission_denied"
                else -> "active"
            }
        } catch (_: Exception) { "unknown" }
        if (diagnosticErrorCount == 0) diagnosticErrorCount = licensePrefs.getInt("diagnostic_error_count", 0)
        if (diagnosticLastErrorTitle.isBlank()) diagnosticLastErrorTitle = licensePrefs.getString("diagnostic_last_error_title", "").orEmpty()
        if (diagnosticLastErrorMessage.isBlank()) diagnosticLastErrorMessage = licensePrefs.getString("diagnostic_last_error_message", "").orEmpty()
        if (diagnosticLastErrorAtMs == 0L) diagnosticLastErrorAtMs = licensePrefs.getLong("diagnostic_last_error_at_ms", 0L)
        if (diagnosticAppHealth == "unknown") diagnosticAppHealth = licensePrefs.getString("diagnostic_app_health", "unknown").orEmpty()
        if (diagnosticExtractorStatus == "unknown") diagnosticExtractorStatus = licensePrefs.getString("diagnostic_extractor_status", "unknown").orEmpty()
        if (diagnosticStage == "app_start") diagnosticStage = licensePrefs.getString("diagnostic_stage", "app_start").orEmpty()
        if (diagnosticMessage == "Belum ada pemeriksaan diagnostik") diagnosticMessage = licensePrefs.getString("diagnostic_message", diagnosticMessage).orEmpty()
        if (diagnosticLastExtractDurationMs == 0L) diagnosticLastExtractDurationMs = licensePrefs.getLong("diagnostic_last_extract_duration_ms", 0L)

        val info = JSONObject()
            .put("brand", manufacturer).put("model", model).put("androidVersion", androidRelease)
            .put("androidSdk", Build.VERSION.SDK_INT).put("batteryStatus", batteryStatus).put("charging", charging)
            .put("appVersion", clean(appVersion, 32)).put("manufacturer", manufacturer).put("deviceModel", model)
            .put("deviceName", deviceName).put("androidRelease", androidRelease).put("appVersionCode", appVersionCode)
            .put("deviceInfoVersion", 2)
            .put("deviceCodename", clean(Build.DEVICE, 60)).put("product", clean(Build.PRODUCT, 60)).put("hardware", clean(Build.HARDWARE, 60))
            .put("cpuAbi", clean(Build.SUPPORTED_ABIS.firstOrNull(), 40)).put("cpuCores", Runtime.getRuntime().availableProcessors())
            .put("ramTotalMb", ramTotalMb).put("ramAvailableMb", ramAvailableMb)
            .put("storageTotalMb", storageTotalMb).put("storageFreeMb", storageFreeMb)
            .put("screenWidthPx", metrics.widthPixels).put("screenHeightPx", metrics.heightPixels)
            .put("densityDpi", metrics.densityDpi).put("refreshRateHz", refreshRateHz)
            .put("securityPatch", clean(Build.VERSION.SECURITY_PATCH, 20))
            .put("shizukuStatus", shizukuState)
            .put("appHealth", diagnosticAppHealth).put("extractorStatus", diagnosticExtractorStatus)
            .put("diagnosticStage", clean(diagnosticStage, 48)).put("diagnosticMessage", clean(diagnosticMessage, 180))
            .put("lastErrorTitle", sanitizeDiagnosticText(diagnosticLastErrorTitle, 60)).put("lastErrorMessage", sanitizeDiagnosticText(diagnosticLastErrorMessage, 240))
            .put("lastErrorAtMs", diagnosticLastErrorAtMs).put("errorCount", licensePrefs.getInt("diagnostic_error_count", 0))
            .put("lastExtractDurationMs", diagnosticLastExtractDurationMs)
            .put("diagnosticUpdatedAtMs", currentFirebaseServerTimeMs())
        if (Build.VERSION.SDK_INT >= 31) {
            info.put("socManufacturer", clean(Build.SOC_MANUFACTURER, 60))
            info.put("socModel", clean(Build.SOC_MODEL, 60))
        } else {
            info.put("socManufacturer", "Tidak tersedia pada Android ini")
            info.put("socModel", clean(Build.HARDWARE, 60))
        }
        if (batteryPercent >= 0) info.put("batteryPercent", batteryPercent)
        if (batteryTemperatureC != null) info.put("batteryTemperatureC", batteryTemperatureC)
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

    /**
     * Sends a minimal audit event only after the extractor reports a successful install.
     * Firebase path associates the event with the authenticated licence UID; the payload
     * deliberately contains only the ZIP file name and event timestamp (no file contents/path).
     */
    private fun queueScriptInstallEvent(rawFileName: String) {
        val uid = activeLicenseUid
        val idToken = activeLicenseIdToken
        if (!licenseVerified || uid.isNullOrBlank() || idToken.isNullOrBlank()) {
            Log.w("RyuzaInstallEvent", "Install event skipped: no verified Firebase licence session")
            return
        }
        val fileName = File(rawFileName).name
            .replace(Regex("[\\u0000-\\u001F\\u007F]"), "")
            .trim()
            .take(180)
        if (fileName.isBlank()) return
        val eventId = UUID.randomUUID().toString().replace("-", "")
        val ownIds = licensePrefs.getString("own_community_install_ids", "").orEmpty()
            .split('|').filter { it.isNotBlank() }.toMutableList()
        ownIds.add(eventId)
        licensePrefs.edit().putString("own_community_install_ids", ownIds.takeLast(100).joinToString("|")).apply()
        try {
            presenceExecutor.execute {
                try {
                    firebaseWriteScriptInstallEvent(uid, eventId, fileName, idToken)
                    Log.i("RyuzaInstallEvent", "Admin install event sent: $fileName")
                } catch (error: Exception) {
                    Log.w("RyuzaInstallEvent", "Unable to send admin install event: ${error.message}", error)
                }
                try {
                    firebaseWriteCommunityScriptActivity(eventId, fileName, idToken)
                    Log.i("RyuzaInstallEvent", "Community install event sent: $fileName")
                } catch (error: Exception) {
                    Log.w("RyuzaInstallEvent", "Unable to send community install event: ${error.message}", error)
                }
            }
        } catch (error: Exception) {
            Log.w("RyuzaInstallEvent", "Install event queue unavailable", error)
        }
    }

    private fun firebaseWriteScriptInstallEvent(uid: String, eventId: String, fileName: String, idToken: String) {
        val encodedUid = java.net.URLEncoder.encode(uid, "UTF-8")
        val encodedEventId = java.net.URLEncoder.encode(eventId, "UTF-8")
        val encodedToken = java.net.URLEncoder.encode(idToken, "UTF-8")
        val endpoint = "$firebaseDatabaseUrl/scriptInstallEvents/$encodedUid/$encodedEventId.json?auth=$encodedToken"
        val body = JSONObject()
            .put("fileName", fileName)
            .put("createdAtMs", currentFirebaseServerTimeMs())
        writeFirebaseJson(endpoint, body, "Firebase install event")
    }

    /** Public community feed contains no user ID, serial key, path or file contents. */
    private fun firebaseWriteCommunityScriptActivity(eventId: String, fileName: String, idToken: String) {
        val encodedEventId = java.net.URLEncoder.encode(eventId, "UTF-8")
        val encodedToken = java.net.URLEncoder.encode(idToken, "UTF-8")
        val endpoint = "$firebaseDatabaseUrl/communityScriptActivity/$encodedEventId.json?auth=$encodedToken"
        val body = JSONObject()
            .put("fileName", fileName)
            .put("createdAtMs", currentFirebaseServerTimeMs())
        writeFirebaseJson(endpoint, body, "Firebase community activity")
    }

    private fun writeFirebaseJson(endpoint: String, body: JSONObject, operation: String) {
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
                throw IllegalStateException("$operation HTTP $status: ${raw.take(160)}")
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

    private fun firebaseWrite(endpoint: String, body: JSONObject, bearerToken: String, method: String = "PUT"): JSONObject {
        var connection: HttpURLConnection? = null
        try {
            val separator = if (endpoint.contains("?")) "&" else "?"
            val url = "$endpoint${separator}auth=${java.net.URLEncoder.encode(bearerToken, "UTF-8")}"
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = 12000
                readTimeout = 15000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
            }
            connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty().trim()
            if (status !in 200..299) {
                val msg = try { JSONObject(raw).optString("error") } catch (_: Exception) { if (raw.startsWith("<")) "VIP backend unavailable" else "HTTP $status" }
                throw IllegalStateException(if (msg.isBlank()) "HTTP $status" else msg)
            }
            return if (raw.isBlank() || raw == "null") JSONObject() else JSONObject(raw)
        } finally {
            connection?.disconnect()
        }
    }

    private fun vipGenerateOrderId(): String {
        val seed = java.security.SecureRandom()
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString {
            append("VIP-")
            repeat(4) { append(alphabet[seed.nextInt(alphabet.length)]) }
            append('-')
            repeat(6) { append(alphabet[seed.nextInt(alphabet.length)]) }
        }
    }

    private fun vipCreateOrderDirect(data: JSONObject): JSONObject {
        val productId = data.optString("productId").trim()
        val plan = data.optString("plan").trim()
        val name = data.optString("name").trim()
        val contact = data.optString("contact").trim()
        require(productId.isNotBlank()) { "VIP product unavailable" }
        require(plan in listOf("1", "7", "30", "90", "permanent")) { "Invalid VIP duration" }
        require(name.isNotBlank() && contact.isNotBlank()) { "Enter name and contact" }
        val (token, uid) = vipCustomerAuth()
        val product = firebaseGet("$firebaseDatabaseUrl/vipCatalog/$productId.json", token)
        require(product.length() > 0 && product.optBoolean("active", false)) { "VIP product unavailable" }
        val prices = product.optJSONObject("prices") ?: JSONObject()
        val amount = prices.optLong(plan, -1L)
        require(amount > 0L) { "Selected plan unavailable" }
        val paymentSettings = runCatching { firebaseGet("$firebaseDatabaseUrl/vipSettingsPublic.json", token) }.getOrDefault(JSONObject())
        val whatsapp = paymentSettings.optString("whatsapp")
        val nowMs = System.currentTimeMillis()
        val orderId = vipGenerateOrderId()
        val payment = JSONObject().put("method", "qris").put("whatsapp", whatsapp)
        val order = JSONObject()
            .put("id", orderId)
            .put("customerUid", uid)
            .put("productId", productId)
            .put("productName", product.optString("name"))
            .put("plan", plan)
            .put("amount", amount)
            .put("name", name)
            .put("contact", contact)
            .put("status", "unpaid")
            .put("createdAt", nowMs)
            .put("updatedAt", nowMs)
            .put("payment", payment)
        firebaseWrite("$firebaseDatabaseUrl/vipOrders/$orderId.json", order, token, "PUT")
        firebaseWrite("$firebaseDatabaseUrl/vipCustomerOrders/$uid/$orderId.json", order, token, "PUT")
        return order
    }

    private fun vipMarkPaidDirect(data: JSONObject): JSONObject {
        val id = data.optString("id").trim()
        require(id.isNotBlank()) { "Order ID required" }
        val (token, uid) = vipCustomerAuth()
        val current = firebaseGet("$firebaseDatabaseUrl/vipCustomerOrders/$uid/$id.json", token)
        require(current.length() > 0) { "VIP order not found" }
        val state = current.optString("status")
        require(state == "unpaid" || state == "pending") { "VIP order can no longer be updated" }
        val nowMs = System.currentTimeMillis()
        val patch = JSONObject().put("status", "pending").put("updatedAt", nowMs).put("paidAt", nowMs)
        firebaseWrite("$firebaseDatabaseUrl/vipOrders/$id.json", patch, token, "PATCH")
        firebaseWrite("$firebaseDatabaseUrl/vipCustomerOrders/$uid/$id.json", patch, token, "PATCH")
        val updated = firebaseGet("$firebaseDatabaseUrl/vipCustomerOrders/$uid/$id.json", token)
        if (!updated.has("payment")) {
            val settings = runCatching { firebaseGet("$firebaseDatabaseUrl/vipSettingsPublic.json", token) }.getOrDefault(JSONObject())
            val payment = JSONObject().put("method", "qris").put("whatsapp", settings.optString("whatsapp"))
            val paymentPatch = JSONObject().put("payment", payment)
            firebaseWrite("$firebaseDatabaseUrl/vipOrders/$id.json", paymentPatch, token, "PATCH")
            firebaseWrite("$firebaseDatabaseUrl/vipCustomerOrders/$uid/$id.json", paymentPatch, token, "PATCH")
            updated.put("payment", payment)
        }
        updated.put("status", "pending").put("updatedAt", nowMs).put("paidAt", nowMs)
        return updated
    }


    private fun openLicensedApp() {
        createNotificationChannel()
        loadCatalogLocalState()
        if (!licensePrefs.getBoolean(permissionOnboardingPreference, false)) {
            showPermissionOnboarding()
            return
        }
        enterLicensedHome()
    }

    /** The storage gate is intentionally session-only; saved settings cannot bypass validation. */
    private fun storageSetupClientInstalled(): Boolean = try {
        packageManager.getApplicationInfo(storageClientPackage, 0).enabled
    } catch (_: Exception) { false }

    private fun storageSetupServerRunning(): Boolean = try { Shizuku.pingBinder() } catch (_: Exception) { false }

    private fun storageSetupPermissionGranted(): Boolean = try {
        Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    } catch (_: Exception) { false }

    private fun storageSetupIsReady(): Boolean {
        val remote = storageSetupVerifiedRemote ?: return false
        return storageSetupClientInstalled() && storageSetupPermissionGranted() &&
            remote === extractService && remote.asBinder().isBinderAlive
    }

    private fun openStorageShizukuManager() {
        try {
            val launch = packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
            if (launch != null) startActivity(launch)
            else openExternalUrl("https://github.com/RikkaApps/Shizuku/releases/latest")
        } catch (_: Exception) {
            storageSetupMessage = "Buka aplikasi Shizuku secara manual dan jalankan server."
            refreshStorageSetupUi()
        }
    }

    private fun connectStorageSetup(explicit: Boolean) {
        if (!storageSetupActive || !licenseVerified || isFinishing || isDestroyed || storageSetupProbeRunning) return
        if (!storageSetupClientInstalled()) {
            storageSetupVerifiedRemote = null
            storageSetupMessage = "MLBB Global belum terdeteksi atau dinonaktifkan. Pasang dan buka game terlebih dahulu."
            refreshStorageSetupUi()
            return
        }
        if (!storageSetupServerRunning()) {
            storageSetupVerifiedRemote = null
            storageSetupMessage = "Server Shizuku belum aktif. Jalankan server melalui aplikasi Shizuku."
            refreshStorageSetupUi()
            if (explicit) openStorageShizukuManager()
            return
        }
        if (!storageSetupPermissionGranted()) {
            storageSetupVerifiedRemote = null
            storageSetupMessage = "Izin Shizuku diperlukan. Tekan Hubungkan, lalu pilih Izinkan."
            refreshStorageSetupUi()
            if (explicit && !permissionRequestInFlight) {
                try {
                    permissionRequestInFlight = true
                    lastShizukuPermissionRequestAt = SystemClock.elapsedRealtime()
                    requestPermissionWithTimeout()
                    storageSetupMessage = "Menunggu persetujuan izin Shizuku…"
                } catch (error: Exception) {
                    permissionRequestInFlight = false
                    storageSetupMessage = "Izin gagal diminta: ${error.message ?: error.javaClass.simpleName}"
                }
                refreshStorageSetupUi()
            }
            return
        }
        val remote = extractService
        if (isBinding || extractorHealthCheckInProgress || extractorReconnectScheduled) {
            storageSetupMessage = "Menghubungkan layanan extractor…"
            refreshStorageSetupUi()
            return
        }
        if (remote != null && remote.asBinder().isBinderAlive) {
            probeStorageSetup(remote, continueAfter = false)
        } else {
            if (explicit) extractorReconnectAttempts = 0
            bindExtractService()
            refreshStorageSetupUi()
        }
    }

    /** Run a real read/write/delete probe in the same Shizuku service used by installation. */
    private fun probeStorageSetup(remote: IExtractService, continueAfter: Boolean) {
        if (!storageSetupActive || !licenseVerified || storageSetupProbeRunning || isFinishing || isDestroyed) return
        if (!storageSetupClientInstalled() || !storageSetupPermissionGranted() || remote !== extractService || !remote.asBinder().isBinderAlive) {
            storageSetupVerifiedRemote = null
            storageSetupMessage = "Client, izin, atau layanan extractor belum siap. Hubungkan kembali."
            refreshStorageSetupUi()
            return
        }
        storageSetupVerifiedRemote = null
        storageSetupApproved = false
        storageSetupProbeRunning = true
        storageSetupMessage = if (continueAfter) "Memastikan ulang akses sebelum masuk…" else "Menguji baca, tulis, dan hapus file sementara di folder assets…"
        val token = ++storageSetupProbeToken
        refreshStorageSetupUi()
        mainHandler.postDelayed({
            if (storageSetupActive && storageSetupProbeRunning && token == storageSetupProbeToken) {
                storageSetupProbeToken++
                storageSetupProbeRunning = false
                storageSetupVerifiedRemote = null
                recoverExtractorService("Uji akses folder tidak merespons dalam 12 detik.", allowAutoRetry = false)
                storageSetupMessage = "Uji akses melebihi batas waktu. Hubungkan ulang Shizuku dan coba lagi."
                refreshStorageSetupUi()
            }
        }, 12_000L)
        Thread({
            val result = try {
                if (!remote.ping()) throw IllegalStateException("Extractor tidak merespons.")
                remote.probeAssetAccess(destination)
            } catch (error: Exception) {
                "Gagal: ${error.message ?: error.javaClass.simpleName}"
            }
            mainHandler.post {
                if (!storageSetupActive || token != storageSetupProbeToken || isFinishing || isDestroyed || !licenseVerified) return@post
                storageSetupProbeRunning = false
                val ready = result == "OK" && storageSetupClientInstalled() && storageSetupPermissionGranted() &&
                    remote === extractService && remote.asBinder().isBinderAlive
                storageSetupVerifiedRemote = if (ready) remote else null
                storageSetupMessage = if (ready) "Lolos: client terpasang, extractor merespons, akses baca/tulis/hapus berhasil." else
                    if (result == "OK") "Koneksi atau client berubah. Ulangi pemeriksaan." else result.take(350)
                refreshStorageSetupUi()
                if (ready && continueAfter && activityInForeground) {
                    storageSetupApproved = true
                    enterLicensedHome()
                }
            }
        }, "ryuza-storage-setup-probe").start()
    }

    private fun refreshStorageSetupUi() {
        if (!storageSetupActive || isFinishing || isDestroyed) return
        val installed = storageSetupClientInstalled()
        val server = storageSetupServerRunning()
        val granted = storageSetupPermissionGranted()
        val ready = storageSetupIsReady() && !storageSetupProbeRunning
        val accent = gamingAccent
        val green = Color.rgb(143, 197, 157)
        val muted = Color.rgb(153, 183, 169)
        val amber = Color.rgb(231, 182, 124)
        storageSetupClientText?.apply {
            text = if (installed) "Global  •  Installed" else "Global  •  Not installed"
            setTextColor(if (installed) green else amber)
            background = rounded(if (installed) Color.rgb(36, 51, 41) else Color.rgb(56, 43, 35), 14).apply {
                setStroke(dp(1), if (installed) green else amber)
            }
        }
        storageSetupEngineText?.apply {
            text = when {
                ready -> "ACTIVE"
                storageSetupProbeRunning || isBinding || extractorHealthCheckInProgress || extractorReconnectScheduled -> "CHECKING"
                !server -> "OFFLINE"
                !granted -> "PERMISSION"
                else -> "SETUP"
            }
            setTextColor(if (ready) green else accent)
        }
        storageSetupEngineDetail?.text = tr(when {
            ready -> "Extractor terhubung. Akses folder telah diuji."
            !server -> "Aktifkan Shizuku terlebih dahulu."
            !granted -> "Izin Ryuza belum diberikan."
            else -> "Uji akses folder diperlukan sebelum masuk."
        })
        storageSetupResultText?.apply {
            text = tr(storageSetupMessage)
            setTextColor(if (ready) green else muted)
        }
        storageSetupActionButton?.apply {
            text = tr(when {
                storageSetupProbeRunning || isBinding || extractorHealthCheckInProgress || extractorReconnectScheduled -> "Memeriksa…"
                !installed -> "Periksa client ulang"
                !server -> "Buka Shizuku"
                !granted -> "Minta izin Shizuku"
                ready -> "Uji akses ulang"
                else -> "Hubungkan & uji akses"
            })
            isEnabled = !storageSetupProbeRunning && !isBinding && !extractorHealthCheckInProgress && !extractorReconnectScheduled && !permissionRequestInFlight
            alpha = if (isEnabled) 1f else 0.55f
        }
        storageSetupSaveButton?.apply {
            isEnabled = ready && licenseVerified
            alpha = if (isEnabled) 1f else 0.42f
            text = tr(if (storageSetupProbeRunning) "Memeriksa akses…" else "ENTER WORKSPACE  →")
        }
    }

    /** Full-screen, non-bypassable setup with the reference's four engine rows. */
    private fun showStorageClientSetup() {
        if (!licenseVerified || isFinishing || isDestroyed) return
        if (storageSetupActive) { refreshStorageSetupUi(); return }
        permissionOnboardingActive = false
        permissionOnboardingWantsShizuku = false
        permissionWelcomeAnimator?.cancel()
        permissionWelcomeAnimator = null
        dynamicIslandHideRunnable?.let { mainHandler.removeCallbacks(it) }
        dynamicIslandHideRunnable = null
        dynamicIslandContainer?.animate()?.cancel()
        dynamicIslandContainer = null
        removeExternalDynamicBar()
        storageSetupActive = true
        storageSetupApproved = false
        storageSetupVerifiedRemote = null
        storageSetupProbeRunning = false
        storageSetupProbeToken++
        storageSetupMessage = "Periksa client dan hubungkan engine untuk melanjutkan."

        val bg = gamingBg
        val panelColor = Color.rgb(18, 33, 32)
        val surface = Color.rgb(13, 25, 25)
        val border = Color.rgb(48, 76, 63)
        val fg = Color.rgb(235, 249, 239)
        val muted = Color.rgb(153, 183, 169)
        val accent = gamingAccent
        val root = ScrollView(this).apply {
            isFillViewport = true
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
            setBackgroundColor(bg)
        }
        val wrapper = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(12), dp(16), dp(12), dp(16))
        }
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(17))
            background = rounded(panelColor, 24).apply { setStroke(dp(1), border) }
        }
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        header.addView(label("✓", 23f, accent, true).apply {
            gravity = Gravity.CENTER
            background = rounded(Color.rgb(33, 66, 44), 13)
        }, LinearLayout.LayoutParams(dp(46), dp(46)))
        val titles = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(11), 0, dp(6), 0) }
        titles.addView(label("ENGINE CHECKPOINT", 18f, fg, true))
        titles.addView(label("Android ${Build.VERSION.RELEASE}  ·  SDK ${Build.VERSION.SDK_INT}", 11f, muted, false).apply { setPadding(0, dp(3), 0, 0) })
        header.addView(titles, LinearLayout.LayoutParams(0, -2, 1f))
        // Close exits the Activity; it cannot reveal the workspace.
        header.addView(label("×", 25f, muted, false).apply {
            gravity = Gravity.CENTER
            contentDescription = "Keluar aplikasi"
            background = rounded(surface, 11)
            setOnClickListener { finishAffinity() }
        }, LinearLayout.LayoutParams(dp(44), dp(44)))
        panel.addView(header)
        panel.addView(label("ACCESS GATE / 01", 10f, accent, true).apply { letterSpacing = 0.13f }, params(top = 17))
        panel.addView(label("Siapkan arena.", 25f, fg, true), params(top = 3))
        panel.addView(label("Storage & Client Setup wajib lolos sebelum workspace dibuka.", 12f, muted, false), params(top = 6))
        fun heading(value: String) = label(value, 10f, accent, true).apply {
            letterSpacing = 0.08f
            setPadding(0, dp(20), 0, dp(9))
        }
        panel.addView(heading("TARGET MLBB CLIENT"))
        storageSetupClientText = label("Global", 12f, fg, true).apply {
            setPadding(dp(13), dp(11), dp(13), dp(11))
        }
        panel.addView(storageSetupClientText, LinearLayout.LayoutParams(-2, -2))
        panel.addView(heading("GAME FOLDER ENGINE"))
        fun engineRow(number: Int, symbol: String, title: String, status: String, detail: String, click: (() -> Unit)? = null): LinearLayout {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), dp(12), dp(12), dp(12))
                background = rounded(surface, 16).apply { setStroke(dp(1), if (number == 1) accent else border) }
                if (click != null) { isClickable = true; isFocusable = true; setOnClickListener { tapFeedback(this); click() } }
            }
            row.addView(label(symbol, 18f, if (number == 1 || click != null) accent else muted, true).apply {
                gravity = Gravity.CENTER
                background = rounded(if (number == 1) Color.rgb(33, 66, 44) else panelColor, 12)
            }, LinearLayout.LayoutParams(dp(43), dp(43)))
            val copy = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(10), 0, 0, 0) }
            copy.addView(label("$number. $title", 13f, fg, true))
            val state = label(status, 9f, if (number == 1) accent else muted, true).apply {
                letterSpacing = 0.06f; setPadding(0, dp(4), 0, 0)
            }
            copy.addView(state)
            val description = label(detail, 11f, muted, false).apply { setPadding(0, dp(4), 0, 0); setLineSpacing(dp(1).toFloat(), 1f) }
            copy.addView(description)
            if (number == 1) { storageSetupEngineText = state; storageSetupEngineDetail = description }
            row.addView(copy, LinearLayout.LayoutParams(0, -2, 1f))
            if (click != null) row.addView(label("›", 21f, muted, false).apply { setPadding(dp(6), 0, 0, 0) })
            return row
        }
        fun addEngine(row: View) { panel.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(9) }) }
        addEngine(engineRow(1, "ϟ", "Shizuku Direct Engine", "SETUP", "Uji akses folder diperlukan.") { connectStorageSetup(explicit = true) })
        addEngine(engineRow(2, "↯", "Wireless ADB (Android 11+)", "VIA SHIZUKU", "Aktifkan Wireless debugging dari Shizuku. Bukan engine ADB mandiri.") { openStorageShizukuManager() })
        addEngine(engineRow(3, "▣", "Folder Access (Android 12–16+)", "UNAVAILABLE", "Pemilih folder standar dibatasi untuk Android/data. Engine belum tersedia."))
        addEngine(engineRow(4, "▣", "Legacy Folder Access (Android ≤ 11)", "UNAVAILABLE", "Engine folder lama belum terintegrasi dengan pemasangan dan backup."))
        panel.addView(label("Target: Global ($storageClientPackage)", 10.5f, muted, false).apply { setPadding(0, dp(7), 0, dp(4)) })
        storageSetupResultText = label(storageSetupMessage, 11f, muted, false).apply {
            setPadding(dp(11), dp(10), dp(11), dp(10)); background = rounded(surface, 12); setLineSpacing(dp(2).toFloat(), 1f)
        }
        panel.addView(storageSetupResultText, LinearLayout.LayoutParams(-1, -2))
        storageSetupActionButton = makeSecondaryButton("Hubungkan & uji akses") { connectStorageSetup(explicit = true) }.apply { minHeight = dp(48); textSize = 12f }
        panel.addView(storageSetupActionButton, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(10) })
        storageSetupSaveButton = primaryButton("ENTER WORKSPACE  →") {
            val remote = storageSetupVerifiedRemote
            if (storageSetupIsReady() && remote != null) probeStorageSetup(remote, continueAfter = true)
            else { storageSetupMessage = "Pemeriksaan belum lolos. Hubungkan ulang engine."; refreshStorageSetupUi() }
        }.apply {
            minHeight = dp(50); textSize = 13f
            setTextColor(Color.rgb(10, 27, 17))
            background = rounded(accent, 14)
        }
        panel.addView(storageSetupSaveButton, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
        panel.addView(label("Wajib: client terpasang dan satu engine yang benar-benar berfungsi. Setup diperiksa setiap aplikasi dibuka.", 10f, muted, false).apply {
            setPadding(0, dp(10), 0, 0); gravity = Gravity.CENTER
        })
        wrapper.addView(panel, LinearLayout.LayoutParams(-1, -2))
        root.addView(wrapper, FrameLayout.LayoutParams(-1, -1))
        setContentView(root)
        applyImmersiveMode()
        panel.alpha = 0f
        panel.translationY = dp(8).toFloat()
        panel.animate().alpha(1f).translationY(0f).setDuration(220L).setInterpolator(DecelerateInterpolator()).start()
        refreshStorageSetupUi()
        connectStorageSetup(explicit = false)
    }

    /** Opens the main app after the one-time, user-explained permission setup. */
    private fun enterLicensedHome() {
        if (!licenseVerified || isFinishing || isDestroyed) return
        if (!storageSetupApproved || !storageSetupIsReady()) {
            showStorageClientSetup()
            return
        }
        storageSetupActive = false
        storageSetupProbeToken++
        storageSetupProbeRunning = false
        storageSetupClientText = null
        storageSetupEngineText = null
        storageSetupEngineDetail = null
        storageSetupActionButton = null
        storageSetupSaveButton = null
        storageSetupResultText = null
        permissionOnboardingActive = false
        permissionOnboardingWantsShizuku = false
        permissionWelcomeAnimator?.cancel()
        dynamicIslandHideRunnable?.let { mainHandler.removeCallbacks(it) }
        dynamicIslandHideRunnable = null
        dynamicIslandSizeAnimator?.cancel()
        dynamicIslandSizeAnimator = null
        dynamicIslandContainer?.animate()?.cancel()
        permissionWelcomeAnimator = null
        permissionNotificationStatusText = null
        permissionShizukuStatusText = null
        permissionNotificationButton = null
        permissionShizukuButton = null
        createNotificationChannel()
        loadCatalogLocalState()
        buildUi()
        renderHistory()
        renderErrors()
        renderCatalogList()
        // Firebase announcements are loaded after a valid license session is established.
        refreshRemoteAnnouncements(force = true)
        refreshCommunityScriptActivity(force = true)
        mainHandler.removeCallbacks(announcementPoll)
        if (activityInForeground) mainHandler.postDelayed(announcementPoll, 60_000L)
        // Build the diagnostic row first, then send an immediate heartbeat so its result is visible.
        if (activityInForeground && licenseVerified) startPresenceHeartbeat()
        mainHandler.postDelayed({ if (!isFinishing && licenseVerified) checkShizuku() }, 450L)
        mainHandler.postDelayed({ if (!isFinishing && licenseVerified) maybeShowVersionNotice() }, 850L)
    }

    /**
     * Spotify/Infinix-inspired permission introduction. It explains each access before
     * invoking the real Android/Shizuku permission UI; it never requests broad storage
     * or overlay access that the app does not need.
     */
    private fun showPermissionOnboarding() {
        permissionOnboardingActive = true
        permissionOnboardingWantsShizuku = try {
            Shizuku.pingBinder() && Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED
        } catch (_: Exception) { false }

        val root = FrameLayout(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(gamingBg, Color.rgb(16, 32, 30), Color.rgb(21, 37, 35)))
            clipChildren = false
            clipToPadding = false
        }
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            overScrollMode = View.OVER_SCROLL_NEVER
            clipToPadding = false
            clipChildren = false
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(22), dp(56), dp(22), dp(30))
            clipChildren = false
            clipToPadding = false
        }
        scroll.addView(content, FrameLayout.LayoutParams(-1, -2))
        root.addView(scroll, FrameLayout.LayoutParams(-1, -1))

        // The same active Dynamic Island component used by Home is present during setup.
        dynamicIslandContainer = null
        dynamicIslandIcon = null
        dynamicIslandTitle = null
        dynamicIslandDetail = null
        dynamicIslandProgress = null
        dynamicIslandExpandedWidthPx = minOf(dp(232), (resources.displayMetrics.widthPixels - dp(28)).coerceAtLeast(dp(190)))
        val island = createDynamicIsland()
        root.addView(island, FrameLayout.LayoutParams(dp(104), dp(28), Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply {
            topMargin = dp(6)
        })

        val brand = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, dp(19))
        }
        brand.addView(label("RYUZA OFFICIAL", 10f, Color.rgb(220, 239, 226), true).apply { letterSpacing = 0.17f })
        brand.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        brand.addView(pill("SETUP 01 / 03", Color.rgb(26, 42, 40), gamingAccent))
        content.addView(brand, LinearLayout.LayoutParams(-1, -2))

        val heroPanel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(19), dp(22), dp(19), dp(20))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(27, 43, 41), Color.rgb(24, 40, 38), Color.rgb(35, 30, 68))).apply {
                cornerRadius = dp(27).toFloat()
                setStroke(dp(1), gamingAccent)
            }
            elevation = dp(8).toFloat()
        }
        val heroAvatar = mascotBadge(78, animated = false)
        heroPanel.addView(heroAvatar, LinearLayout.LayoutParams(dp(78), dp(78)).apply { bottomMargin = dp(13) })
        heroPanel.addView(pill("WELCOME EXPERIENCE", Color.rgb(30, 46, 44), Color.rgb(220, 239, 226)))
        heroPanel.addView(label("Siapkan akses\nRyuza Official", 25f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(11), 0, dp(7))
            setLineSpacing(dp(1).toFloat(), 1f)
        })
        heroPanel.addView(label(
            "Aktifkan izin yang diperlukan agar notifikasi, koneksi Shizuku, dan pemasangan script berjalan lancar.",
            11f, Color.rgb(220, 239, 226), false
        ).apply {
            gravity = Gravity.CENTER
            setLineSpacing(dp(3).toFloat(), 1.02f)
            setPadding(dp(4), 0, dp(4), 0)
        })
        content.addView(heroPanel, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(17) })

        val permissionHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), dp(3), dp(2), dp(9))
        }
        permissionHeader.addView(label("PENGATURAN IZIN", 9f, gamingAccent, true))
        permissionHeader.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        permissionHeader.addView(label("AMAN & TERKONTROL", 8f, Color.rgb(153, 183, 169), true))
        content.addView(permissionHeader)

        val notificationCard = card().apply {
            setPadding(dp(15), dp(14), dp(15), dp(14))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(21, 37, 35), Color.rgb(18, 34, 32))).apply {
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), gamingAccent)
            }
        }
        val notificationRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val notificationIcon = TextView(this).apply {
            text = "♢"; textSize = 23f; gravity = Gravity.CENTER; setTextColor(Color.rgb(220, 239, 226))
            background = rounded(Color.rgb(31, 47, 45), 14); layoutParams = LinearLayout.LayoutParams(dp(43), dp(43))
        }
        notificationRow.addView(notificationIcon)
        val notificationCopy = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(11), 0, 0, 0) }
        notificationCopy.addView(label("Notifikasi Ryuza", 13f, Color.WHITE, true))
        notificationCopy.addView(label("Pengumuman, update, dan aktivitas script komunitas.", 9.5f, Color.rgb(153, 183, 169), false).apply {
            setPadding(0, dp(3), 0, 0); maxLines = 2
        })
        notificationRow.addView(notificationCopy, LinearLayout.LayoutParams(0, -2, 1f))
        notificationCard.addView(notificationRow)
        permissionNotificationStatusText = label("Memeriksa status izin…", 9f, Color.rgb(220, 239, 226), true).apply {
            setPadding(dp(2), dp(10), 0, dp(3))
        }
        notificationCard.addView(permissionNotificationStatusText)
        permissionNotificationButton = makeSecondaryButton("IZINKAN NOTIFIKASI") {
            if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), notificationRequest)
            } else {
                refreshPermissionOnboardingStatus()
            }
        }.apply { minHeight = dp(43); textSize = 10f }
        notificationCard.addView(permissionNotificationButton, params(top = 8))
        content.addView(notificationCard, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(11) })

        val shizukuCard = card().apply {
            setPadding(dp(15), dp(14), dp(15), dp(14))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(23, 39, 37), Color.rgb(20, 36, 34))).apply {
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), gamingAccent)
            }
        }
        val shizukuRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val shizukuIcon = TextView(this).apply {
            text = "⚡"; textSize = 21f; gravity = Gravity.CENTER; setTextColor(Color.rgb(220, 239, 226))
            background = rounded(Color.rgb(32, 48, 46), 14); layoutParams = LinearLayout.LayoutParams(dp(43), dp(43))
        }
        shizukuRow.addView(shizukuIcon)
        val shizukuCopy = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(11), 0, 0, 0) }
        shizukuCopy.addView(label("Akses Shizuku", 13f, Color.WHITE, true))
        shizukuCopy.addView(label("Diperlukan untuk memeriksa ZIP dan memasang asset ke folder game.", 9.5f, Color.rgb(153, 183, 169), false).apply {
            setPadding(0, dp(3), 0, 0); maxLines = 2
        })
        shizukuRow.addView(shizukuCopy, LinearLayout.LayoutParams(0, -2, 1f))
        shizukuCard.addView(shizukuRow)
        permissionShizukuStatusText = label("Memeriksa status Shizuku…", 9f, Color.rgb(220, 239, 226), true).apply {
            setPadding(dp(2), dp(10), 0, dp(3))
        }
        shizukuCard.addView(permissionShizukuStatusText)
        permissionShizukuButton = primaryButton("HUBUNGKAN SHIZUKU") {
            permissionOnboardingWantsShizuku = true
            requestShizukuPermissionFromOnboarding(openManagerWhenOffline = true)
        }.apply { minHeight = dp(45); textSize = 10f }
        shizukuCard.addView(permissionShizukuButton, params(top = 8))
        content.addView(shizukuCard, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(11) })

        val overlayCard = card().apply {
            setPadding(dp(15), dp(14), dp(15), dp(14))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(22, 38, 36), Color.rgb(18, 34, 32))).apply {
                cornerRadius = dp(20).toFloat()
                setStroke(dp(1), gamingAccent)
            }
        }
        val overlayRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val overlayIcon = TextView(this).apply {
            text = "●"; textSize = 17f; gravity = Gravity.CENTER; setTextColor(gamingAccent)
            background = rounded(Color.rgb(31, 47, 45), 14); layoutParams = LinearLayout.LayoutParams(dp(43), dp(43))
        }
        overlayRow.addView(overlayIcon)
        val overlayCopy = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(11), 0, 0, 0) }
        overlayCopy.addView(label("Dynamic Bar mengambang", 13f, Color.WHITE, true))
        overlayCopy.addView(label("Tampilkan pill status di atas aplikasi lain, seperti Dynamic Bar Infinix. Opsional dan hanya menampilkan aktivitas Ryuza.", 9.5f, Color.rgb(153, 183, 169), false).apply {
            setPadding(0, dp(3), 0, 0); maxLines = 3
        })
        overlayRow.addView(overlayCopy, LinearLayout.LayoutParams(0, -2, 1f))
        overlayCard.addView(overlayRow)
        permissionOverlayStatusText = label("Memeriksa izin tampilan mengambang…", 9f, Color.rgb(220, 239, 226), true).apply {
            setPadding(dp(2), dp(10), 0, dp(3))
        }
        overlayCard.addView(permissionOverlayStatusText)
        permissionOverlayButton = makeSecondaryButton("AKTIFKAN DYNAMIC BAR") {
            requestDynamicBarOverlayPermission()
        }.apply { minHeight = dp(43); textSize = 10f }
        overlayCard.addView(permissionOverlayButton, params(top = 8))
        content.addView(overlayCard, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(11) })

        val fileCard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(15), dp(13), dp(15), dp(13))
            background = GradientDrawable().apply {
                setColor(Color.rgb(18, 33, 32)); cornerRadius = dp(18).toFloat()
                setStroke(dp(1), Color.rgb(29, 45, 43))
            }
        }
        fileCard.addView(TextView(this).apply {
            text = "▣"; textSize = 21f; gravity = Gravity.CENTER; setTextColor(gamingAccent)
            background = rounded(Color.rgb(23, 39, 37), 13)
        }, LinearLayout.LayoutParams(dp(42), dp(42)))
        val fileCopy = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(11), 0, 0, 0) }
        fileCopy.addView(label("Akses file saat diperlukan", 11f, Color.WHITE, true))
        fileCopy.addView(label("Ryuza memakai pemilih file Android dan Shizuku. Akses folder hanya diminta saat pengguna memilih ZIP.",
            9f, Color.rgb(153, 183, 169), false).apply { setPadding(0, dp(3), 0, 0); maxLines = 3 })
        fileCard.addView(fileCopy, LinearLayout.LayoutParams(0, -2, 1f))
        content.addView(fileCard, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(18) })

        val continueButton = primaryButton("LANJUT KE STORAGE SETUP  →") {
            licensePrefs.edit().putBoolean(permissionOnboardingPreference, true).apply()
            permissionOnboardingActive = false
            permissionOnboardingWantsShizuku = false
            permissionWelcomeAnimator?.cancel()
            permissionWelcomeAnimator = null
            enterLicensedHome()
        }.apply { minHeight = dp(52); textSize = 12f }
        content.addView(continueButton, LinearLayout.LayoutParams(-1, dp(52)))
        content.addView(label("Izin Dynamic Bar dan notifikasi bersifat opsional. Akses Shizuku wajib lolos pemeriksaan sebelum masuk beranda.",
            8.5f, Color.rgb(153, 183, 169), false).apply {
            gravity = Gravity.CENTER
            setPadding(dp(9), dp(11), dp(9), 0)
        }, LinearLayout.LayoutParams(-1, -2))

        setContentView(root)
        applyImmersiveMode()
        content.alpha = 0f
        content.translationY = dp(18).toFloat()
        content.animate().alpha(1f).translationY(0f).setDuration(430L)
            .setInterpolator(DecelerateInterpolator()).start()
        showDynamicIsland("RYUZA SETUP", "Menyiapkan akses perangkat", kind = "idle")
        animateDynamicIslandSize(expanded = false)
        permissionWelcomeAnimator?.cancel()
        permissionWelcomeAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1900L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            addUpdateListener { animator ->
                val phase = animator.animatedValue as Float
                heroAvatar.translationY = dp(3).toFloat() * (1f - phase)
                heroAvatar.scaleX = 0.99f + (0.015f * phase)
                heroAvatar.scaleY = 0.99f + (0.015f * phase)
            }
            start()
        }
        refreshPermissionOnboardingStatus()
        if (permissionOnboardingWantsShizuku) {
            mainHandler.postDelayed({ requestShizukuPermissionFromOnboarding() }, 700L)
        }
    }

    private fun canUseDynamicBarOverlay(): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this)

    private fun requestDynamicBarOverlayPermission() {
        if (canUseDynamicBarOverlay()) {
            refreshPermissionOnboardingStatus()
            showDynamicIsland("Dynamic Bar aktif", "Pill Ryuza siap tampil di atas aplikasi", kind = "success", hideAfterMs = 2_400L)
            return
        }
        try {
            val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
            startActivityForResult(intent, dynamicBarOverlayRequest)
        } catch (error: Exception) {
            showDynamicIsland("Pengaturan Dynamic Bar gagal dibuka", error.message.orEmpty().take(60), kind = "error", hideAfterMs = 4_000L)
        }
    }

    private fun refreshPermissionOnboardingStatus() {
        if (!permissionOnboardingActive) return
        val notificationAllowed = Build.VERSION.SDK_INT < 33 ||
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        permissionNotificationStatusText?.apply {
            text = if (notificationAllowed) "●  Notifikasi diizinkan" else "○  Belum diizinkan — aktifkan untuk menerima pengumuman"
            setTextColor(if (notificationAllowed) Color.rgb(107, 226, 178) else Color.rgb(232, 194, 122))
        }
        permissionNotificationButton?.apply {
            text = if (notificationAllowed) "NOTIFIKASI SIAP  ✓" else "IZINKAN NOTIFIKASI"
            isEnabled = !notificationAllowed
            alpha = if (notificationAllowed) 0.72f else 1f
        }
        val overlayAllowed = canUseDynamicBarOverlay()
        permissionOverlayStatusText?.apply {
            text = if (overlayAllowed) "●  Dynamic Bar aktif • dapat tampil di atas aplikasi lain" else "○  Belum diizinkan • aktifkan agar status Ryuza dapat muncul di luar aplikasi"
            setTextColor(if (overlayAllowed) Color.rgb(107, 226, 178) else Color.rgb(232, 194, 122))
        }
        permissionOverlayButton?.apply {
            text = if (overlayAllowed) "DYNAMIC BAR AKTIF  ✓" else "IZINKAN TAMPIL DI ATAS APLIKASI"
            isEnabled = !overlayAllowed
            alpha = if (overlayAllowed) 0.72f else 1f
        }
        val serverActive = try { Shizuku.pingBinder() } catch (_: Exception) { false }
        val shizukuAllowed = serverActive && try {
            Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (_: Exception) { false }
        permissionShizukuStatusText?.apply {
            text = when {
                shizukuAllowed -> "●  Server aktif • izin Ryuza diberikan"
                serverActive -> "◉  Server aktif • menunggu persetujuan izin"
                else -> "○  Server belum aktif • mulai melalui aplikasi Shizuku"
            }
            setTextColor(if (shizukuAllowed) Color.rgb(107, 226, 178) else Color.rgb(232, 194, 122))
        }
        permissionShizukuButton?.apply {
            text = when {
                shizukuAllowed -> "SHIZUKU TERHUBUNG  ✓"
                serverActive -> "MINTA IZIN SHIZUKU"
                else -> "BUKA & AKTIFKAN SHIZUKU"
            }
            isEnabled = !shizukuAllowed
            alpha = if (shizukuAllowed) 0.78f else 1f
        }
    }

    private fun requestShizukuPermissionFromOnboarding(openManagerWhenOffline: Boolean = false) {
        if (!permissionOnboardingActive || isFinishing || isDestroyed) return
        val serverActive = try { Shizuku.pingBinder() } catch (_: Exception) { false }
        if (!serverActive) {
            refreshPermissionOnboardingStatus()
            if (openManagerWhenOffline) {
                try {
                    val launch = packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
                    if (launch != null) startActivity(launch)
                    else startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/RikkaApps/Shizuku/releases/latest")))
                } catch (_: Exception) {
                    try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/RikkaApps/Shizuku/releases/latest"))) } catch (_: Exception) { }
                }
            }
            return
        }
        val alreadyGranted = try { Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED } catch (_: Exception) { false }
        if (alreadyGranted) {
            permissionOnboardingWantsShizuku = false
            refreshPermissionOnboardingStatus()
            bindExtractService()
            return
        }
        val now = SystemClock.elapsedRealtime()
        if (permissionRequestInFlight || now - lastShizukuPermissionRequestAt < 2_000L) return
        try {
            permissionRequestInFlight = true
            lastShizukuPermissionRequestAt = now
            showDynamicIsland("Meminta izin Shizuku", "Konfirmasi izin untuk Ryuza", kind = "shizuku")
            requestPermissionWithTimeout()
        } catch (error: Exception) {
            permissionRequestInFlight = false
            permissionShizukuStatusText?.text = "Gagal meminta izin: ${error.message ?: error.javaClass.simpleName}"
            refreshPermissionOnboardingStatus()
        }
    }

    /** Build a compact iPhone-inspired activity pill anchored to the top of the app. */
    private fun createDynamicIsland(): LinearLayout {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(9), dp(5), dp(9), dp(5))
            background = GradientDrawable().apply {
                setColor(Color.rgb(2, 4, 9))
                cornerRadius = dp(32).toFloat()
                setStroke(dp(1), Color.rgb(29, 45, 43))
            }
            elevation = dp(18).toFloat()
            visibility = View.GONE
            alpha = 0f
            scaleX = 0.88f
            scaleY = 0.88f
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
            contentDescription = "Status aktivitas Ryuza"
            clipChildren = false
            clipToPadding = false
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val icon = label("•", 18f, gamingAccent, true).apply {
            gravity = Gravity.CENTER
            includeFontPadding = false
            setBackground(rounded(Color.rgb(20, 36, 34), 18).apply {
                setStroke(dp(1), Color.rgb(31, 47, 45))
            })
            layoutParams = LinearLayout.LayoutParams(dp(18), dp(18)).apply { rightMargin = dp(6) }
        }
        val textColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = label("RYUZA", 9f, Color.WHITE, true).apply {
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        val detail = label("READY", 7.5f, Color.rgb(153, 183, 169), false).apply {
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        textColumn.addView(title)
        detail.visibility = View.GONE
        textColumn.addView(detail, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(1) })
        row.addView(icon)
        row.addView(textColumn, LinearLayout.LayoutParams(0, -2, 1f))
        panel.addView(row)

        val progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
            isIndeterminate = false
            progressTintList = android.content.res.ColorStateList.valueOf(gamingAccent)
            progressBackgroundTintList = android.content.res.ColorStateList.valueOf(Color.rgb(23, 39, 37))
            visibility = View.GONE
        }
        panel.addView(progress, LinearLayout.LayoutParams(-1, dp(2)).apply {
            topMargin = dp(7)
            leftMargin = dp(1)
            rightMargin = dp(1)
        })
        dynamicIslandContainer = panel
        dynamicIslandIcon = icon
        dynamicIslandTitle = title
        dynamicIslandDetail = detail
        dynamicIslandProgress = progress
        return panel
    }

    /** Smoothly expand/collapse the island while keeping the content text readable. */
    private fun animateDynamicIslandSize(expanded: Boolean) {
        val panel = dynamicIslandContainer ?: return
        val params = panel.layoutParams ?: return
        val targetWidth = if (expanded) dynamicIslandExpandedWidthPx.coerceAtLeast(dp(190)) else dp(104)
        val targetHeight = if (expanded) dp(48) else dp(28)
        if (params.width == targetWidth && params.height == targetHeight) return
        dynamicIslandSizeAnimator?.cancel()
        val startWidth = params.width.takeIf { it > 0 } ?: targetWidth
        val startHeight = params.height.takeIf { it > 0 } ?: targetHeight
        val startLeft = panel.paddingLeft
        val startTop = panel.paddingTop
        val startRight = panel.paddingRight
        val startBottom = panel.paddingBottom
        val endPadding = if (expanded) dp(12) else dp(9)
        val endVerticalPadding = if (expanded) dp(6) else dp(5)
        dynamicIslandSizeAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = if(motionEnabled()) 235L else 0L
            interpolator = DecelerateInterpolator()
            addUpdateListener { animator ->
                val fraction = animator.animatedValue as Float
                val current = panel.layoutParams
                current.width = (startWidth + (targetWidth - startWidth) * fraction).toInt()
                current.height = (startHeight + (targetHeight - startHeight) * fraction).toInt()
                panel.layoutParams = current
                panel.setPadding(
                    (startLeft + (endPadding - startLeft) * fraction).toInt(),
                    (startTop + (endVerticalPadding - startTop) * fraction).toInt(),
                    (startRight + (endPadding - startRight) * fraction).toInt(),
                    (startBottom + (endVerticalPadding - startBottom) * fraction).toInt()
                )
            }
            start()
        }
    }

    /** Update the in-app Dynamic Island. All progress values come from real work callbacks. */
    private fun showDynamicIsland(
        title: String,
        detail: String = "",
        percent: Int? = null,
        kind: String = "working",
        hideAfterMs: Long = 0L
    ) {
        val action = Runnable {
            if (isFinishing || isDestroyed) return@Runnable
            lastDynamicIslandTitle = title
            lastDynamicIslandDetail = detail
            lastDynamicIslandPercent = percent
            lastDynamicIslandKind = kind
            val panel = dynamicIslandContainer ?: return@Runnable
            dynamicIslandHideRunnable?.let { mainHandler.removeCallbacks(it) }
            dynamicIslandHideRunnable = null
            dynamicIslandToken++
            val iconText = when (kind) {
                "download" -> "↓"
                "backup" -> "▣"
                "scan" -> "⌕"
                "shizuku" -> "⚡"
                "recovery" -> "↻"
                "success" -> "✓"
                "error" -> "!"
                "idle" -> "R"
                else -> "◉"
            }
            val iconColor = when (kind) {
                "success" -> Color.rgb(80, 224, 163)
                "error" -> Color.rgb(255, 111, 126)
                "recovery" -> Color.rgb(255, 199, 94)
                "shizuku" -> gamingAccent
                "idle" -> Color.rgb(153, 183, 169)
                else -> gamingAccent
            }
            dynamicIslandIcon?.text = iconText
            dynamicIslandIcon?.setTextColor(iconColor)
            dynamicIslandTitle?.text = if (kind == "idle") "RYUZA" else tr(title)
            dynamicIslandDetail?.text = tr(detail)
            dynamicIslandDetail?.visibility = if (kind == "idle") View.GONE else View.VISIBLE
            dynamicIslandIcon?.layoutParams = LinearLayout.LayoutParams(
                dp(if (kind == "idle") 18 else 22), dp(if (kind == "idle") 18 else 22)
            ).apply { rightMargin = dp(if (kind == "idle") 6 else 9) }
            val progress = dynamicIslandProgress
            if (percent != null) {
                progress?.visibility = View.VISIBLE
                progress?.isIndeterminate = false
                progress?.setProgress(percent.coerceIn(0, 100), true)
            } else if (kind in setOf("working", "download", "backup", "scan", "shizuku", "recovery")) {
                progress?.visibility = View.VISIBLE
                progress?.isIndeterminate = true
            } else {
                progress?.visibility = View.GONE
                progress?.isIndeterminate = false
            }
            if (panel.visibility != View.VISIBLE) {
                panel.visibility = View.VISIBLE
                panel.animate().cancel()
                panel.alpha = 0f
                panel.scaleX = 0.88f
                panel.scaleY = 0.88f
                panel.translationY = -dp(8).toFloat()
                if (kind != "idle") {
                    panel.layoutParams = (panel.layoutParams as? FrameLayout.LayoutParams
                        ?: FrameLayout.LayoutParams(dp(104), dp(28), Gravity.TOP or Gravity.CENTER_HORIZONTAL)).apply {
                        width = dynamicIslandExpandedWidthPx.coerceAtLeast(dp(190))
                        height = dp(48)
                    }
                    panel.setPadding(dp(12), dp(6), dp(12), dp(6))
                }
                panel.animate().alpha(1f).scaleX(1f).scaleY(1f).translationY(0f)
                    .setDuration(260L).setInterpolator(DecelerateInterpolator()).start()
            } else {
                animateDynamicIslandSize(expanded = kind != "idle")
                if (panel.scaleX < 0.90f || panel.scaleY < 0.90f) {
                    panel.animate().cancel()
                    panel.animate().scaleX(1f).scaleY(1f).translationY(0f)
                        .setDuration(240L).setInterpolator(DecelerateInterpolator()).start()
                }
            }
            showExternalDynamicBar(title, detail, percent, kind)
            if (hideAfterMs > 0L) hideDynamicIsland(hideAfterMs)
        }
        if (Looper.myLooper() == Looper.getMainLooper()) action.run() else mainHandler.post(action)
    }

    private fun hideDynamicIsland(delayMs: Long = 0L) {
        val panel = dynamicIslandContainer ?: return
        dynamicIslandHideRunnable?.let { mainHandler.removeCallbacks(it) }
        val token = ++dynamicIslandToken
        val task = Runnable {
            if (token != dynamicIslandToken || dynamicIslandContainer !== panel || panel.visibility != View.VISIBLE) return@Runnable
            lastDynamicIslandTitle = "RYUZA"
            lastDynamicIslandDetail = "READY"
            lastDynamicIslandPercent = null
            lastDynamicIslandKind = "idle"
            dynamicIslandTitle?.text = "RYUZA"
            dynamicIslandDetail?.text = "READY"
            dynamicIslandDetail?.visibility = View.GONE
            dynamicIslandIcon?.layoutParams = LinearLayout.LayoutParams(dp(18), dp(18)).apply { rightMargin = dp(6) }
            dynamicIslandIcon?.text = "•"
            dynamicIslandIcon?.setTextColor(Color.rgb(153, 183, 169))
            dynamicIslandProgress?.apply {
                isIndeterminate = false
                progress = 0
                visibility = View.GONE
            }
            panel.animate().cancel()
            panel.animate().alpha(1f).scaleX(1f).scaleY(1f).translationY(0f)
                .setDuration(160L).setInterpolator(DecelerateInterpolator()).start()
            animateDynamicIslandSize(expanded = false)
            removeExternalDynamicBar()
        }
        dynamicIslandHideRunnable = task
        if (delayMs > 0L) mainHandler.postDelayed(task, delayMs) else task.run()
    }

    /** Optional system-level Dynamic Bar. It is shown only after the user grants Android overlay access. */
    private fun createExternalDynamicBar(): LinearLayout {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(11), dp(6), dp(11), dp(6))
            background = GradientDrawable().apply {
                setColor(Color.rgb(2, 4, 8))
                cornerRadius = dp(40).toFloat()
                setStroke(dp(1), Color.rgb(28, 44, 42))
            }
            elevation = dp(16).toFloat()
            alpha = 0f
            scaleX = 0.92f
            scaleY = 0.92f
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_YES
            contentDescription = "Ryuza Dynamic Bar"
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val icon = TextView(this).apply {
            text = "•"
            textSize = 13f
            gravity = Gravity.CENTER
            includeFontPadding = false
            setTextColor(gamingAccent)
            background = rounded(Color.rgb(19, 35, 33), 18)
            layoutParams = LinearLayout.LayoutParams(dp(20), dp(20)).apply { rightMargin = dp(8) }
        }
        val textColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = label("RYUZA", 9f, Color.WHITE, true).apply {
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        val detail = label("READY", 7.5f, Color.rgb(153, 183, 169), false).apply {
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }
        textColumn.addView(title)
        textColumn.addView(detail, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(1) })
        row.addView(icon)
        row.addView(textColumn, LinearLayout.LayoutParams(0, -2, 1f))
        panel.addView(row)
        val progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
            isIndeterminate = false
            progressTintList = android.content.res.ColorStateList.valueOf(gamingAccent)
            progressBackgroundTintList = android.content.res.ColorStateList.valueOf(Color.rgb(23, 39, 37))
            visibility = View.GONE
        }
        panel.addView(progress, LinearLayout.LayoutParams(-1, dp(2)).apply { topMargin = dp(5) })
        externalDynamicBarView = panel
        externalDynamicBarIcon = icon
        externalDynamicBarTitle = title
        externalDynamicBarDetail = detail
        externalDynamicBarProgress = progress
        return panel
    }

    private fun showExternalDynamicBar(title: String, detail: String, percent: Int?, kind: String) {
        if (activityInForeground || !canUseDynamicBarOverlay() || kind == "idle") {
            removeExternalDynamicBar()
            return
        }
        try {
            val wm = getSystemService(WINDOW_SERVICE) as WindowManager
            val panel = externalDynamicBarView ?: createExternalDynamicBar()
            val color = when (kind) {
                "success" -> Color.rgb(81, 225, 164)
                "error" -> Color.rgb(255, 111, 126)
                "recovery" -> Color.rgb(255, 198, 92)
                "shizuku" -> gamingAccent
                else -> gamingAccent
            }
            externalDynamicBarIcon?.apply {
                text = when (kind) {
                    "download" -> "↓"
                    "backup" -> "▣"
                    "scan" -> "⌕"
                    "shizuku" -> "ϟ"
                    "recovery" -> "↻"
                    "success" -> "✓"
                    "error" -> "!"
                    else -> "•"
                }
                setTextColor(color)
            }
            externalDynamicBarTitle?.text = tr(title)
            externalDynamicBarDetail?.text = tr(detail)
            externalDynamicBarProgress?.apply {
                if (percent != null) {
                    visibility = View.VISIBLE
                    isIndeterminate = false
                    setProgress(percent.coerceIn(0, 100), true)
                } else if (kind in setOf("working", "download", "backup", "scan", "shizuku", "recovery")) {
                    visibility = View.VISIBLE
                    isIndeterminate = true
                } else {
                    visibility = View.GONE
                    isIndeterminate = false
                }
            }
            val screenWidth = resources.displayMetrics.widthPixels
            val width = minOf(dp(232), (screenWidth - dp(28)).coerceAtLeast(dp(184)))
            val height = if (percent != null || kind in setOf("working", "download", "backup", "scan", "shizuku", "recovery")) dp(49) else dp(43)
            val params = externalDynamicBarLayoutParams ?: WindowManager.LayoutParams(
                width,
                height,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                x = 0
                y = dp(6)
            }.also { externalDynamicBarLayoutParams = it }
            params.width = width
            params.height = height
            if (!externalDynamicBarAttached) {
                wm.addView(panel, params)
                externalDynamicBarAttached = true
                panel.animate().alpha(1f).scaleX(1f).scaleY(1f)
                    .setDuration(220L).setInterpolator(DecelerateInterpolator()).start()
            } else {
                wm.updateViewLayout(panel, params)
                panel.animate().cancel()
                panel.animate().alpha(1f).scaleX(1f).scaleY(1f)
                    .setDuration(180L).setInterpolator(DecelerateInterpolator()).start()
            }
        } catch (error: Exception) {
            Log.w("RyuzaDynamicBar", "Unable to display system Dynamic Bar", error)
            removeExternalDynamicBar()
        }
    }

    private fun removeExternalDynamicBar() {
        val panel = externalDynamicBarView ?: return
        try {
            if (externalDynamicBarAttached) {
                (getSystemService(WINDOW_SERVICE) as WindowManager).removeViewImmediate(panel)
            }
        } catch (_: Exception) { }
        externalDynamicBarAttached = false
        externalDynamicBarView = null
        externalDynamicBarIcon = null
        externalDynamicBarTitle = null
        externalDynamicBarDetail = null
        externalDynamicBarProgress = null
        externalDynamicBarLayoutParams = null
    }

    private fun buildUi() {
        // Rebuild the main application UI.
        nativeVipPage?.close()
        stopHomeLogoAnimations()
        pageViews.clear()
        navItems.clear()
        selectedPage = 0
        homeMotionAnimators.forEach { it.cancel() }
        homeMotionAnimators.clear()
        homeMotionTargets.clear()
        homeLogoImage = null
        homeLogoRing = null
        homeGreetingText = null
        window.statusBarColor = gamingBg
        window.navigationBarColor = gamingBg
        applyImmersiveMode()

        val root = FrameLayout(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(gamingBg, Color.rgb(11, 27, 26)))
            clipChildren = false
            clipToPadding = false
        }
        val appColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = ColorDrawable(Color.TRANSPARENT)
        }
        pageHost = FrameLayout(this).apply {
            setBackgroundColor(gamingBg)
            setPadding(0, dp(54), 0, 0)
            clipToPadding = false
        }
        appColumn.addView(pageHost, LinearLayout.LayoutParams(-1, 0, 1f))

        // The ZIP validation workspace stays hidden: all entry points launch direct install.
        val pages = listOf(
            createHomePage(),
            createCatalogPage(),
            createDownloadPage(),
            createHiddenInstallWorkspacePage(),
            createHistoryPage(),
            createCommunityToolsPage(),
            createSettingsPage(),
            createBackupPage(),
            createNativeVipPage()
        )
        pages.forEachIndexed { index, page ->
            page.visibility = if (index == 0) View.VISIBLE else View.GONE
            page.alpha = if (index == 0) 1f else 0f
            pageHost.addView(page, FrameLayout.LayoutParams(-1, -1))
            pageViews.add(page)
        }
        appColumn.addView(createBottomNavigation(), LinearLayout.LayoutParams(-1, -2))
        root.addView(appColumn, FrameLayout.LayoutParams(-1, -1))
        dynamicIslandContainer = null
        dynamicIslandIcon = null
        dynamicIslandTitle = null
        dynamicIslandDetail = null
        dynamicIslandProgress = null
        val islandWidth = minOf(dp(232), (resources.displayMetrics.widthPixels - dp(28)).coerceAtLeast(dp(190)))
        dynamicIslandExpandedWidthPx = islandWidth
        root.addView(createDynamicIsland(), FrameLayout.LayoutParams(dp(104), dp(28), Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply {
            topMargin = dp(6)
        })
        setContentView(root)
        showDynamicIsland("RYUZA OFFICIAL", "READY", kind = "idle")
        updateHomeStats()
        updateNavigationSelection()
        startHomeLogoAnimations()
    }

    private var nativeVipPage: NativeVipPage? = null
    @Synchronized private fun vipCustomerAuth(): Pair<String,String> {
        val refresh = readLicenseSecret("vip_customer_refresh")
        val oldUid = readLicenseSecret("vip_customer_uid")
        if (!refresh.isNullOrBlank() && !oldUid.isNullOrBlank()) {
            val r = firebaseRefreshToken(refresh)
            val token = r.optString("id_token")
            require(token.isNotBlank() && r.optString("user_id",oldUid)==oldUid) { "VIP session unavailable" }
            writeLicenseSecret("vip_customer_refresh", r.optString("refresh_token",refresh))
            return token to oldUid
        }
        require(oldUid.isNullOrBlank()) { "VIP session unavailable; contact admin with order ID" }
        val r = firebasePost("https://identitytoolkit.googleapis.com/v1/accounts:signUp?key=$firebaseApiKey",JSONObject().put("returnSecureToken",true),null)
        val token=r.optString("idToken"); val uid=r.optString("localId"); val newRefresh=r.optString("refreshToken")
        require(token.isNotBlank() && uid.isNotBlank() && newRefresh.isNotBlank()) { "VIP sign-in failed" }
        writeLicenseSecret("vip_customer_refresh",newRefresh);writeLicenseSecret("vip_customer_uid",uid)
        return token to uid
    }
    private fun createNativeVipPage(): View {
        val page=NativeVipPage(this,uiLanguage()=="en",
            api={name,data->
                when(name){
                    "vipCreateOrder" -> runCatching {
                        val (token,_) = vipCustomerAuth()
                        firebasePost("https://us-central1-skinml-8871f.cloudfunctions.net/$name",JSONObject().put("data",data),token).optJSONObject("result") ?: throw IllegalStateException("VIP server returned no result")
                    }.getOrElse { vipCreateOrderDirect(data) }
                    "vipMarkPaid" -> runCatching {
                        val (token,_) = vipCustomerAuth()
                        firebasePost("https://us-central1-skinml-8871f.cloudfunctions.net/$name",JSONObject().put("data",data),token).optJSONObject("result") ?: throw IllegalStateException("VIP server returned no result")
                    }.getOrElse { vipMarkPaidDirect(data) }
                    else -> {
                        val (token,_) = vipCustomerAuth()
                        firebasePost("https://us-central1-skinml-8871f.cloudfunctions.net/$name",JSONObject().put("data",data),token).optJSONObject("result") ?: throw IllegalStateException("VIP server returned no result")
                    }
                }
            },
            read={path->
                val (token,uid)=vipCustomerAuth()
                val node=if(path=="orders") "vipCustomerOrders/$uid" else "vipCatalog"
                firebaseGet("$firebaseDatabaseUrl/$node.json",token)
            },
            image={url,target->loadCatalogImage(url,target)},
            whatsapp={url->openExternalUrl(url)},
            install={file->
                if(operationBusy() || !licenseVerified || !storageSetupApproved) Toast.makeText(this,bilingual("Engine belum siap atau sedang bekerja","Engine unavailable or busy"),Toast.LENGTH_LONG).show()
                else {
                    scannerDownloadZipPath=null;zipUri=Uri.fromFile(file);zipName=file.name;zipNameText.text=zipName
                    selectedFolders.clear();folderContainer.removeAllViews();extractButton.isEnabled=false
                    pendingDownloadInstallAfterScan=true;autoInstallFromDownload=true
                    if(extractService!=null)scanZip() else {pendingScan=true;checkShizuku()}
                }
            },allowed={licenseVerified && storageSetupApproved && !isDestroyed && !isFinishing})
        nativeVipPage=page
        return page.view
    }

    private fun pageScroll(content: LinearLayout): ScrollView = ScrollView(this).apply {
        isFillViewport = true
        clipToPadding = false
        overScrollMode = View.OVER_SCROLL_NEVER
        background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
            intArrayOf(gamingBg, gamingSurface, gamingBg))
        addView(content)
    }

    private fun pageContent(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        clipToPadding = false
        setPadding(dp(19), dp(22), dp(19), dp(34))
    }

    private fun addPageHeader(content: LinearLayout, eyebrow: String, title: String, subtitle: String) {
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(4), 0, 0)
        }
        val eyebrowPill = pill(eyebrow.uppercase(Locale.ROOT), gamingSurface, gamingAccent).apply {
            textSize = 10f
            letterSpacing = 0.15f
            setPadding(dp(11), dp(7), dp(11), dp(7))
        }
        header.addView(eyebrowPill, LinearLayout.LayoutParams(-2, -2).apply { bottomMargin = dp(12) })
        header.addView(label(title, 29f, Color.rgb(246, 250, 255), true).apply {
            typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD)
            letterSpacing = 0.015f
            setPadding(0, 0, 0, dp(6))
        })
        header.addView(label(subtitle, 12f, Color.rgb(153, 183, 169), false).apply {
            setLineSpacing(dp(3).toFloat(), 1.02f)
            maxLines = 3
        })
        content.addView(header)
        val divider = View(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(gamingAccent, gamingAccent, Color.TRANSPARENT))
        }
        content.addView(divider, LinearLayout.LayoutParams(dp(72), dp(2)).apply { topMargin = dp(14) })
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

    private fun greetingCopyForNow(): String {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return when (hour) {
            in 4..10 -> "☀  Selamat pagi  •  Semoga harimu lancar"
            in 11..14 -> "✦  Selamat siang  •  Tetap semangat"
            in 15..18 -> "☁  Selamat sore  •  Saatnya lanjut berkreasi"
            else -> "☾  Selamat malam  •  Selamat beristirahat"
        }
    }

    private fun updateHomeGreeting() {
        val view = homeGreetingText ?: return
        val next = tr(greetingCopyForNow())
        if (view.text?.toString() == next) return
        view.animate().cancel()
        view.animate().alpha(0f).setDuration(110L).withEndAction {
            view.text = next
            view.animate().alpha(1f).setDuration(180L).setInterpolator(DecelerateInterpolator()).start()
        }.start()
    }

    private fun scheduleHomeGreetingUpdate() {
        mainHandler.removeCallbacks(homeGreetingUpdater)
        updateHomeGreeting()
        mainHandler.postDelayed(homeGreetingUpdater, 60_000L)
    }

    private fun brandHeader(): LinearLayout {
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(4), 0, dp(3))
        }
        header.addView(mascotBadge(46), LinearLayout.LayoutParams(dp(46), dp(46)))
        val texts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(11), 0, 0, 0) }
        texts.addView(label("RYUZA OFFICIAL", 14f, Color.rgb(246, 250, 255), true).apply { letterSpacing = 0.025f })
        texts.addView(label("SCRIPT MANAGEMENT", 8f, Color.rgb(153, 183, 169), true).apply {
            letterSpacing = 0.14f
            setPadding(0, dp(3), 0, 0)
        })
        header.addView(texts, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(pill("OFFICIAL", Color.rgb(24, 40, 38), gamingAccent))
        return header
    }

    private fun createHomePage(): View {
        val content = pageContent()
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        header.addView(mascotBadge(48, animated = true), LinearLayout.LayoutParams(dp(48), dp(48)))
        val copy = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), 0, 0, 0) }
        copy.addView(label("R Y U Z A  /  LOBBY", 13f, gamingAccent, true).apply { letterSpacing = 0.09f })
        homeGreetingText = label(greetingCopyForNow(), 12f, gamingMuted, false)
        copy.addView(homeGreetingText)
        header.addView(copy, LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(pill("V${BuildConfig.VERSION_NAME}", gamingSurface, gamingAccent))
        content.addView(header)
        var homeShowcase: View? = null
        val featured = allCatalogSkins().filter { it.image.isNotBlank() }.take(6)
        if (featured.isNotEmpty()) {
            val showcase = card().apply { setPadding(dp(8), dp(8), dp(8), dp(8)) }
            val art = FrameLayout(this).apply { background = rounded(gamingBg, 18); clipToOutline = true }
            val image = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
            art.addView(image, FrameLayout.LayoutParams(-1, -1))
            art.addView(View(this).apply { background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.TRANSPARENT, Color.rgb(8, 15, 13))) }, FrameLayout.LayoutParams(-1, dp(105), Gravity.BOTTOM))
            val caption = label("", 19f, Color.WHITE, true).apply { setPadding(dp(14), 0, dp(14), dp(14)) }
            art.addView(caption, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM))
            showcase.addView(art, LinearLayout.LayoutParams(-1, dp(150)))
            var index = 0
            fun renderSpotlight() {
                val skin = featured[index]
                caption.text = "FEATURED  /  ${skin.title}"
                image.setImageDrawable(null)
                loadCatalogImage(skin.image, image)
            }
            renderSpotlight()
            art.setOnClickListener { showGamingSkinDetail(featured[index]) }
            showcase.addView(makeSecondaryButton("NEXT SHOWCASE  →") { index = (index + 1) % featured.size; renderSpotlight() }, params(top = 6))
            homeShowcase = showcase
        }
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(18), dp(18), dp(17))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(gamingBorder, gamingSurface, gamingBg)).apply { cornerRadius = dp(24).toFloat(); setStroke(dp(1), gamingBorder) }
        }
        hero.addView(sectionTitle("QUICK DEPLOYMENT"))
        val heroTitleRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        heroTitleRow.addView(label("READY TO\nDEPLOY", 25f, gamingText, true).apply { typeface = Typeface.create("sans-serif-condensed", Typeface.BOLD); letterSpacing = 0.025f }, LinearLayout.LayoutParams(0,-2,1f))
        homeHud = motionHud("energy")
        heroTitleRow.addView(homeHud, LinearLayout.LayoutParams(dp(100),dp(100)))
        hero.addView(heroTitleRow, params(top = 4))
        hero.addView(label("Siapkan paket ZIP, lindungi asset lama, dan pasang melalui engine Shizuku.", 12f, gamingMuted, false), params(top = 7))
        hero.addView(primaryButton("＋  PILIH ZIP & PASANG  →") { chooseZip() }, params(top = 16))
        content.addView(hero, params(top = 16))
        homeShowcase?.let { content.addView(it, params(top = 12)) }
        val stats = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val history = homeMetric("↗", "RIWAYAT", "0", "Aktivitas terakhir", gamingAccent).also { historyStatText = it.tag as TextView }
        val errors = homeMetric("!", "KENDALA", "0", "Tercatat", Color.rgb(255, 157, 164)).also { errorStatText = it.tag as TextView }
        stats.addView(history, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(5) })
        stats.addView(errors, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(5) })
        content.addView(stats, params(top = 10))
        content.addView(sectionTitle("YOUR ARSENAL"), params(top = 21))
        fun pair(first: View, second: View) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.TOP }
            row.addView(first, LinearLayout.LayoutParams(0, dp(116), 1f).apply { marginEnd = dp(5) })
            row.addView(second, LinearLayout.LayoutParams(0, dp(116), 1f).apply { marginStart = dp(5) })
            content.addView(row, params(top = 10))
        }
        pair(homeActionTile("◆", "Skin Arsenal", "Galeri & replace", gamingAccent) { selectPage(1) }, homeActionTile("↓", "Script Files", "Folder Download", Color.rgb(103, 205, 219)) { selectPage(2) })
        pair(homeActionTile("▣", "Backup Vault", "Cadangan asset", Color.rgb(226, 194, 109)) { selectPage(7) }, homeActionTile("ϟ", "Shizuku Doctor", "Cek engine", gamingAccent) { showGamingDoctor() })
        val system = card()
        system.addView(sectionTitle("LIVE ENGINE STATUS"))
        statusText = label("Memeriksa koneksi Shizuku…", 12f, gamingText, true)
        system.addView(statusText, params(top = 8))
        presenceStatusText = label("Firebase: menunggu koneksi…", 11f, gamingMuted, false)
        system.addView(presenceStatusText, params(top = 7))
        system.addView(makeSecondaryButton("DIAGNOSTIK ENGINE  →") { showGamingDoctor() }, params(top = 10))
        content.addView(system, params(top = 16))
        val recent = card()
        recent.addView(sectionTitle("RECENT ACTIVITY / CODEX"))
        val historyData = try { JSONArray(prefs.getString("history", "[]")) } catch (_: Exception) { JSONArray() }
        if (historyData.length() == 0) recent.addView(label("[WAIT] Belum ada aktivitas", 11f, gamingMuted, false), params(top = 8))
        for (i in 0 until minOf(historyData.length(), 3)) {
            val entry = historyData.optJSONObject(i) ?: continue
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            val name = entry.optString("file")
            val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            info.addView(label("[HISTORY]", 9f, gamingAccent, true).apply { typeface = Typeface.MONOSPACE })
            info.addView(label(name, 12f, gamingText, true))
            row.addView(info, LinearLayout.LayoutParams(0, -2, 1f))
            addSmartPoster(row, name, 42)
            recent.addView(row, params(top = 9))
        }
        recent.addView(makeSecondaryButton("LIHAT AKTIVITAS  →") { selectPage(4) }, params(top = 10))
        content.addView(recent, params(top = 12))
        val patch = card()
        patch.addView(sectionTitle("UTILITY DROP"))
        patch.addView(label("Fix ikon hero & skill", 15f, gamingText, true), params(top = 7))
        patch.addView(primaryButton("Unduh & pasang fix ikon") { startHeadIconPatchDownload() }, params(top = 10))
        patch.addView(makeSecondaryButton("Log aktivitas & komunitas  →") { showGamingMore() }, params(top = 8))
        content.addView(patch, params(top = 12))
        return pageScroll(content)
    }

    private fun homeMetric(symbol: String, title: String, value: String, caption: String, accent: Int): LinearLayout {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(13), dp(14), dp(13))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(22, 38, 36), Color.rgb(18, 33, 32))).apply {
                cornerRadius = dp(20).toFloat(); setStroke(dp(1), Color.rgb(29, 45, 43))
            }
            elevation = dp(2).toFloat()
        }
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        top.addView(label(symbol, 18f, accent, true))
        top.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        top.addView(label(title, 8f, Color.rgb(153, 183, 169), true))
        container.addView(top)
        val valueView = label(value, 27f, Color.WHITE, true).apply { setPadding(0, dp(6), 0, 0) }
        container.addView(valueView)
        container.tag = valueView
        container.addView(label(caption, 9f, Color.rgb(153, 183, 169), false).apply { setPadding(0, dp(1), 0, 0) })
        return container
    }

    private fun homeActionTile(symbol: String, title: String, subtitle: String, accent: Int, action: () -> Unit): View {
        val tile = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(12), dp(13), dp(12))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(19, 35, 33), Color.rgb(18, 33, 32))).apply {
                cornerRadius = dp(20).toFloat(); setStroke(dp(1), Color.rgb(30, 46, 44))
            }
            elevation = dp(2).toFloat()
            isClickable = true; isFocusable = true
        }
        val iconRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val iconBadge = TextView(this).apply {
            text = symbol; textSize = 19f; gravity = Gravity.CENTER; setTextColor(gamingBg)
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(accent, Color.rgb(Color.red(accent) / 2, Color.green(accent) / 2, Color.blue(accent) / 2))).apply { cornerRadius = dp(13).toFloat() }
            setPadding(dp(9), dp(7), dp(9), dp(7))
        }
        iconRow.addView(iconBadge)
        
        iconRow.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
        iconRow.addView(label("↗", 15f, Color.rgb(153, 183, 169), true))
        tile.addView(iconRow)
        tile.addView(label(title, 14f, Color.WHITE, true).apply { setPadding(0, dp(9), 0, dp(3)); maxLines = 2 })
        tile.addView(label(subtitle, 11f, Color.rgb(153, 183, 169), false).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END })
        tile.setOnTouchListener { view, event ->
            if (!motionEnabled()) return@setOnTouchListener false
            when (event.action) {
                android.view.MotionEvent.ACTION_DOWN -> view.animate().scaleX(0.975f).scaleY(0.975f).setDuration(75L).start()
                android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> view.animate().scaleX(1f).scaleY(1f).setDuration(165L).setInterpolator(DecelerateInterpolator()).start()
            }
            false
        }
        tile.setOnClickListener { tapFeedback(tile); action() }
        
        return tile
    }

    private fun registerHomeIdleMotion(view: View, delayMs: Long = 0L, strength: Float = 1f) {
        if (!homeMotionTargets.contains(view)) homeMotionTargets.add(view)
        view.tag = "ryuza_home_motion:${delayMs}:${strength}"
    }

    private fun startHomeLogoAnimations() {
        homeHud?.invalidate()
        if (!motionEnabled() || !activityInForeground) return
        val avatar = homeLogoImage
        val ring = homeLogoRing
        if (avatar != null && ring != null && logoFloatAnimator?.isRunning != true) {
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

        if (homeMotionAnimators.any { it.isRunning }) return
        homeMotionAnimators.clear()
        homeMotionTargets.forEachIndexed { index, target ->
            val config = target.tag as? String ?: "ryuza_home_motion:0:1"
            val parts = config.split(':')
            val delay = parts.getOrNull(1)?.toLongOrNull() ?: (index * 110L)
            val strength = parts.getOrNull(2)?.toFloatOrNull() ?: 1f
            val baselineY = target.translationY
            val baselineAlpha = target.alpha
            val animator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = (2100L + (index % 3) * 260L)
                startDelay = delay
                repeatCount = ValueAnimator.INFINITE
                interpolator = LinearInterpolator()
                addUpdateListener { value ->
                    if (!target.isAttachedToWindow || selectedPage != 0 || !activityInForeground) return@addUpdateListener
                    val phase = value.animatedFraction * Math.PI * 2.0
                    val wave = kotlin.math.sin(phase).toFloat()
                    target.translationY = baselineY + wave * dp(1).toFloat() * strength
                    target.alpha = (baselineAlpha * (0.965f + 0.035f * ((wave + 1f) / 2f))).coerceIn(0.90f, 1f)
                }
                start()
            }
            homeMotionAnimators.add(animator)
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
        homeMotionAnimators.forEach { it.cancel() }
        homeMotionAnimators.clear()
        homeMotionTargets.forEach { target ->
            target.animate().cancel()
            target.translationY = 0f
            target.alpha = 1f
        }
    }

    private fun createHiddenInstallWorkspacePage(): View {
        val content = pageContent()
        addPageHeader(content, "WORKSPACE INTERNAL", "Pemeriksaan Arsip", "Validasi ZIP otomatis sebelum pemasangan.")

        val stepsCard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(10), dp(10), dp(10))
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.rgb(23, 39, 37), Color.rgb(19, 35, 33))).apply {
                cornerRadius = dp(17).toFloat(); setStroke(dp(1), gamingAccent)
            }
        }
        listOf("01  PILIH ZIP", "02  PERIKSA", "03  PASANG").forEachIndexed { index, step ->
            val item = pill(step,
                if (index == 0) gamingAccent else Color.rgb(22, 38, 36),
                if (index == 0) gamingBg else gamingMuted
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

        validatorText = label("Belum ada file yang diperiksa.", 11f, Color.rgb(153, 183, 169), false)
        val validatorCard = card()
        validatorCard.addView(sectionTitle("VALIDASI ARSIP"))
        validatorCard.addView(validatorText.apply { setPadding(0, dp(9), 0, 0) })
        content.addView(validatorCard, params(top = 12))

        folderCard = card()
        folderCard.addView(sectionTitle("KONTEN YANG TERDETEKSI"))
        folderSummary = label("Pilih ZIP untuk melihat asset yang tersedia.", 11f, Color.rgb(153, 183, 169), false)
        folderCard.addView(folderSummary.apply { setPadding(0, dp(9), 0, dp(6)) })
        folderContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        folderCard.addView(folderContainer)
        extractButton = primaryButton("LANJUTKAN PEMASANGAN  →") { previewAndConfirmExtraction() }
        extractButton.isEnabled = false
        folderCard.addView(extractButton, params(top = 12))
        content.addView(folderCard, params(top = 12))

        progressCard = card()
        progressCard.addView(sectionTitle("PROGRES LANGSUNG"))
        progressText = label("Belum ada proses berjalan.", 11f, Color.rgb(220, 239, 226), false)
        progressCard.addView(progressText.apply { setPadding(0, dp(10), 0, dp(10)) })
        progressBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100; progress = 0
            progressTintList = android.content.res.ColorStateList.valueOf(gamingAccent)
            progressBackgroundTintList = android.content.res.ColorStateList.valueOf(Color.rgb(28, 44, 42))
        }
        progressCard.addView(progressBar, params())
        content.addView(progressCard, params(top = 12))

        storageStatusText = label("Ruang penyimpanan akan diperiksa sebelum pemasangan.", 11f, Color.rgb(153, 183, 169), false)
        val storageCard = card()
        storageCard.addView(sectionTitle("RUANG PENYIMPANAN"))
        storageCard.addView(storageStatusText.apply { setPadding(0, dp(8), 0, 0) })
        content.addView(storageCard, params(top = 12))

        content.addView(label("FOLDER TUJUAN", 9f, gamingAccent, true).apply { setPadding(0, dp(17), 0, dp(5)) })
        content.addView(label(destination, 10f, Color.rgb(220, 239, 226), false))
        return pageScroll(content)
    }

    private fun createCatalogPage(): View {
        val content = pageContent().apply { setPadding(dp(18), dp(19), dp(18), dp(34)) }
        addPageHeader(content, "02 / COLLECTION", "Skin Arsenal", "Pilih skin untuk membuka preview dan opsi replace.")

        val featured = allCatalogSkins().filter { it.image.isNotBlank() && catalogCategoryOf(it) in setOf("Legend", "Collector") }.take(6)
        if (featured.isNotEmpty()) {
            val showcase = card().apply { setPadding(dp(8),dp(8),dp(8),dp(8)) }
            val art = FrameLayout(this).apply { clipToOutline=true; background=rounded(gamingSurface,16) }
            val image = ImageView(this).apply { scaleType=ImageView.ScaleType.CENTER_CROP }
            art.addView(image, FrameLayout.LayoutParams(-1,-1))
            art.addView(View(this).apply { background=GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,intArrayOf(Color.TRANSPARENT,Color.argb(230,0,0,0))) }, FrameLayout.LayoutParams(-1,dp(90),Gravity.BOTTOM))
            val title = label("",18f,Color.WHITE,true).apply { setPadding(dp(12),0,dp(12),dp(12)) }
            art.addView(title,FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM))
            showcase.addView(art,LinearLayout.LayoutParams(-1,dp(190)))
            var position=0
            fun updateSpotlight() { val skin=featured[position];title.text="FEATURED  /  ${skin.title}";image.setImageDrawable(null);loadCatalogImage(skin.image,image) }
            updateSpotlight()
            art.setOnClickListener { showGamingSkinDetail(featured[position]) }
            showcase.addView(makeSecondaryButton("NEXT SHOWCASE   →") { position=(position+1)%featured.size;updateSpotlight() },params(top=6))
            content.addView(showcase,params(top=14))
        }
        val searchCard = card().apply { setPadding(dp(13), dp(13), dp(13), dp(13)) }
        val searchInput = EditText(this).apply {
            hint = "Cari nama hero atau skin…"
            setSingleLine(true)
            textSize = 13f
            setTextColor(Color.rgb(220, 239, 226))
            setHintTextColor(Color.rgb(153, 183, 169))
            background = GradientDrawable().apply {
                setColor(Color.rgb(14, 30, 28))
                cornerRadius = dp(15).toFloat()
                setStroke(dp(1), Color.rgb(34, 50, 48))
            }
            setPadding(dp(14), dp(12), dp(14), dp(12))
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) { }
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                    catalogSearchText = s?.toString().orEmpty()
                    catalogVisibleLimit = 24
                    catalogSearchTask?.let { mainHandler.removeCallbacks(it) }
                    val task = Runnable { if (!isDestroyed && !isFinishing) renderCatalogList() }
                    catalogSearchTask = task
                    mainHandler.postDelayed(task, 160L)
                }
                override fun afterTextChanged(s: Editable?) { }
            })
        }
        searchCard.addView(searchInput, params())
        searchInput.setCompoundDrawablesWithIntrinsicBounds(android.R.drawable.ic_menu_search, 0, 0, 0)
        searchInput.compoundDrawablePadding = dp(10)

        val categoryScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            isFillViewport = false
        }
        catalogCategoryChipContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        categoryScroll.addView(catalogCategoryChipContainer, FrameLayout.LayoutParams(-2, -2))
        searchCard.addView(categoryScroll, params(top = 13))
        renderCatalogCategoryChips()

        val filterRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        filterRow.addView(label("TAMPILKAN", 8f, Color.rgb(153, 183, 169), true), LinearLayout.LayoutParams(-2, -2).apply { marginEnd = dp(10) })
        val viewModes = listOf("Semua skin", "★ Favorit", "◷ Riwayat dilihat")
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
        filterRow.addView(viewSpinner, LinearLayout.LayoutParams(0, -2, 1f))
        searchCard.addView(filterRow, params(top = 11))
        catalogCountText = label("Memuat katalog…", 9f, Color.rgb(153, 183, 169), true).apply {
            setPadding(dp(2), dp(11), 0, dp(1))
        }
        searchCard.addView(catalogCountText)
        content.addView(searchCard, params(top = 13))

        val listView = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        catalogListContainer = listView
        content.addView(listView, params(top = 12))
        catalogLoadMoreButton = primaryButton("MUAT LEBIH BANYAK") { catalogVisibleLimit += 24; renderCatalogList() }
        content.addView(catalogLoadMoreButton, params(top = 12))
        content.addView(label("Pilih kartu skin untuk membuka daftar replace yang tersedia.", 9f, Color.rgb(153, 183, 169), false).apply {
            setPadding(dp(2), dp(12), 0, 0)
        }, params(top = 5))
        return pageScroll(content).apply {
            setOnScrollChangeListener { _, _, _, _, _ ->
                if (motionQuality() != "Ultra" || !motionEnabled()) return@setOnScrollChangeListener
                val viewport=IntArray(2); getLocationInWindow(viewport)
                val visible=android.graphics.Rect()
                for (i in 0 until listView.childCount) {
                    val row=listView.getChildAt(i) as? LinearLayout ?: continue
                    if(!row.getLocalVisibleRect(visible)) continue
                    for(j in 0 until row.childCount) {
                        val tile=row.getChildAt(j) as? LinearLayout ?: continue
                        val frame=tile.getChildAt(0) as? FrameLayout ?: continue
                        val poster=frame.getChildAt(0) as? ImageView ?: continue
                        val xy=IntArray(2); frame.getLocationInWindow(xy)
                        val ratio=((xy[1]+frame.height/2f-viewport[1])/height.coerceAtLeast(1)-.5f).coerceIn(-.5f,.5f)
                        poster.scaleX=1.08f;poster.scaleY=1.08f;poster.translationY=-ratio*dp(9)
                    }
                }
            }
        }
    }

    private fun renderCatalogCategoryChips() {
        val host = catalogCategoryChipContainer ?: return
        host.removeAllViews()
        catalogCategories.forEachIndexed { index, category ->
            val selected = category == catalogCategory
            val chip = TextView(this).apply {
                text = category
                textSize = 11f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                gravity = Gravity.CENTER
                setPadding(dp(13), dp(9), dp(13), dp(9))
                setTextColor(if (selected) gamingBg else Color.rgb(220, 239, 226))
                background = if (selected) GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(gamingAccent, gamingAccent)).apply {
                    cornerRadius = dp(20).toFloat()
                    setStroke(dp(1), gamingAccent)
                } else rounded(Color.rgb(23, 39, 37), 20).apply { setStroke(dp(1), Color.rgb(34, 50, 48)) }
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    tapFeedback(this)
                    if (catalogCategory != category) {
                        catalogCategory = category
                        catalogVisibleLimit = 24
                        renderCatalogCategoryChips()
                        renderCatalogList()
                    }
                }
            }
            host.addView(chip, LinearLayout.LayoutParams(-2, dp(36)).apply {
                if (index > 0) marginStart = dp(7)
            })
        }
    }

    private var smartZipItems = emptyList<DownloadZipItem>()
    private var smartZipQuery = ""
    private var smartZipSort = 0
    private var smartZipFavoritesOnly = false
    private fun favoriteZipPaths(): MutableSet<String> = prefs.getStringSet("favorite_zip_paths", emptySet()).orEmpty().toMutableSet()
    private fun createDownloadPage(): View {
        val content = pageContent()
        addPageHeader(content, "03 / SMART ARSENAL", "Script Library", "Kenali skin, periksa ZIP, dan pasang asset.")
        val zone = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL; setPadding(dp(17), dp(23), dp(17), dp(18)); background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(Color.rgb(27, 58, 43), gamingSurface)).apply { cornerRadius = dp(21).toFloat(); setStroke(dp(1), gamingAccent, dp(8).toFloat(), dp(5).toFloat()) } }
        zone.addView(label("ZIP", 21f, gamingAccent, true).apply { gravity = Gravity.CENTER; typeface = Typeface.MONOSPACE; background = rounded(gamingBg, 14) }, LinearLayout.LayoutParams(dp(62), dp(62)))
        zone.addView(label("Load your package", 21f, gamingText, true).apply { gravity = Gravity.CENTER }, params(top = 12))
        zone.addView(label("Arsip akan diperiksa sebelum proses pemasangan.", 12f, gamingMuted, false).apply { gravity = Gravity.CENTER }, params(top = 5))
        zone.addView(primaryButton("＋  PILIH FILE ZIP") { chooseZip() }, params(top = 15))
        content.addView(zone, params(top = 17))
        val library = card()
        library.addView(sectionTitle("LOCAL FILES / DOWNLOAD"))
        downloadScanStatusText = label("Memeriksa folder Download…", 12f, gamingMuted, false)
        library.addView(downloadScanStatusText, params(top = 8))
        downloadAccessButton = makeSecondaryButton("SEGARKAN DAFTAR") { scanDownloadZipFiles() }
        library.addView(downloadAccessButton, params(top = 10))
        val zipSearch = EditText(this).apply {
            hint="Cari ZIP atau hero…";setSingleLine(true);textSize=12f;setTextColor(gamingText);setHintTextColor(gamingMuted);background=rounded(gamingBg,12);setPadding(dp(12),dp(10),dp(12),dp(10))
            addTextChangedListener(object:TextWatcher { override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){};override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){ smartZipQuery=s?.toString().orEmpty();if(!downloadScanInProgress)renderSmartZipList() };override fun afterTextChanged(s:Editable?){} })
        }
        library.addView(zipSearch,params(top=10))
        val sort = Spinner(this).apply { adapter=spinnerAdapter(listOf("Terbaru","Nama A–Z","Ukuran terbesar"));onItemSelectedListener=object:android.widget.AdapterView.OnItemSelectedListener { override fun onNothingSelected(parent:android.widget.AdapterView<*>?){};override fun onItemSelected(parent:android.widget.AdapterView<*>?,view:View?,position:Int,id:Long){smartZipSort=position;if(!downloadScanInProgress)renderSmartZipList()} } }
        library.addView(sort,params(top=6))
        library.addView(CheckBox(this).apply {text="Hanya ZIP favorit";setTextColor(gamingText);setOnCheckedChangeListener { _,checked -> smartZipFavoritesOnly=checked;renderSmartZipList() }},params(top=3))
        downloadZipListContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        library.addView(downloadZipListContainer, params(top = 10))
        content.addView(library, params(top = 14))
        val info = card()
        info.addView(sectionTitle("DEPLOYMENT PROTOCOL"))
        listOf("01  Periksa struktur ZIP", "02  Backup file lama jika ditimpa", "03  Pasang melalui Shizuku", "04  Tampilkan hasil extractor").forEach { step -> info.addView(label(step, 12f, gamingText, false), params(top = 9)) }
        info.addView(label("Target: Mobile Legends Global / assets", 10f, gamingMuted, false), params(top = 12))
        content.addView(info, params(top = 14))
        return pageScroll(content)
    }

    private fun createCommunityToolsPage(): View {
        val content = pageContent()
        addPageHeader(content, "RUANG KOMUNITAS", "Komunitas", "Kabar terbaru, bantuan, dan tools pendukung Ryuza.")

        val community = card()
        community.addView(sectionTitle("TERHUBUNG DENGAN RYUZA"))
        community.addView(label("Update, tutorial, dan bantuan Ryuza Official.", 11f, Color.rgb(153, 183, 169), false).apply { setPadding(0, dp(8), 0, dp(10)) })
        community.addView(makeSecondaryButton("▶   YouTube") { openExternalUrl("https://youtube.com/@ryuzaofficialreal77?si=q3cWCpm3o_OmvV8M") }, params(top = 5))
        community.addView(makeSecondaryButton("◉   WhatsApp Channel") { openExternalUrl("https://whatsapp.com/channel/0029VbAR6qO8kyyWG2te832B") }, params(top = 8))
        community.addView(makeSecondaryButton("♡   Dukung Ryuza") { openExternalUrl("https://saweria.co/Ryuzareal") }, params(top = 8))
        community.addView(primaryButton("✦   Lihat Paket VIP") { showVipOrderDialog("") }, params(top = 12))
        content.addView(community, params(top = 16))

        val vip = card()
        vip.addView(sectionTitle("KEUNTUNGAN VIP"))
        vip.addView(label("Pengiriman file oleh admin • Efek dan voice sesuai paket • Full UI • Tanpa watermark.", 11f, Color.rgb(220, 239, 226), false).apply { setPadding(0, dp(9), 0, dp(8)) })
        vip.addView(label("Kompatibilitas mengikuti versi game dan perangkat. File pihak ketiga dapat memiliki risiko; gunakan sesuai ketentuan game.", 9f, Color.rgb(153, 183, 169), false))
        content.addView(vip, params(top = 12))

        val tools = card()
        tools.addView(sectionTitle("TOOLS PENDUKUNG"))
        tools.addView(label("Unduh alat bantu untuk mengelola file dan koneksi Shizuku.", 11f, Color.rgb(153, 183, 169), false).apply { setPadding(0, dp(8), 0, dp(10)) })
        tools.addView(makeSecondaryButton("📁   MT Manager") { openExternalUrl("https://sfile.co/AAFgBrePYcR") }, params(top = 5))
        tools.addView(makeSecondaryButton("🛠   Shizuku") { openExternalUrl("https://sfile.co/gz0amJSWtHz") }, params(top = 8))
        tools.addView(makeSecondaryButton("🗂   ZArchiver") { openExternalUrl("https://play.google.com/store/apps/details?id=ru.zdevs.zarchiver&pcampaignid=web_share") }, params(top = 8))
        content.addView(tools, params(top = 12))
        content.addView(label("Unduh aplikasi hanya dari sumber resmi atau tepercaya.", 9f, Color.rgb(153, 183, 169), false).apply { setPadding(0, dp(14), 0, 0) }, params(top = 5))
        return pageScroll(content)
    }

    private fun spinnerAdapter(items: List<String>): ArrayAdapter<String> = object : ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, items) {
        override fun getView(position: Int, convertView: View?, parent: android.view.ViewGroup): View {
            val view = (convertView as? TextView) ?: TextView(this@MainActivity)
            view.text = getItem(position).orEmpty()
            view.textSize = 10f
            view.typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            view.setTextColor(Color.rgb(220, 239, 226))
            view.gravity = Gravity.CENTER_VERTICAL
            view.setPadding(dp(12), dp(10), dp(24), dp(10))
            view.background = GradientDrawable().apply {
                setColor(Color.rgb(22, 38, 36)); cornerRadius = dp(13).toFloat()
                setStroke(dp(1), gamingAccent)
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
            view.setBackgroundColor(Color.rgb(19, 35, 33))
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
    private val smartCatalogIndex by lazy { catalogSkins.map { SkinNameMatcher.Entry(it.id, it.title) } }
    private fun matchedCatalogSkin(name: String): Pair<CatalogSkin, Boolean>? {
        val match = SkinNameMatcher.match(name, smartCatalogIndex) ?: return null
        return catalogSkins.firstOrNull { it.id == match.id && it.image.isNotBlank() }?.let { it to match.exactSkin }
    }
    private fun addSmartPoster(row: LinearLayout, name: String, width: Int = 64) {
        val match = matchedCatalogSkin(name) ?: return
        if (!match.second) return
        val image = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = rounded(gamingSurface, 12)
            clipToOutline = true
            visibility = View.GONE
            contentDescription = if (match.second) match.first.title else "Referensi hero: ${match.first.title}"
        }
        row.addView(image, 0, LinearLayout.LayoutParams(dp(width), dp(width + 16)).apply { marginEnd = dp(10) })
        loadCatalogImage(match.first.image, image, revealWhenLoaded = true)
    }

    /**
     * Scan public Download directly through the Shizuku UserService (shell identity).
     * This avoids ACTION_OPEN_DOCUMENT_TREE, which Android 11+ blocks for /Download.
     */
    private fun scanDownloadZipFiles() {
        val list = downloadZipListContainer ?: return
        val service = extractService
        if (service == null) {
            pendingDownloadScan = true
            downloadScanStatusText?.text = tr("Menghubungkan layanan Shizuku untuk memindai /storage/emulated/0/Download…")
            downloadAccessButton?.visibility = View.VISIBLE
            downloadAccessButton?.text = tr("HUBUNGKAN SHIZUKU")
            list.removeAllViews()
            list.addView(label("Hubungkan Shizuku untuk memindai folder Download.", 10f, Color.rgb(153, 183, 169), false).apply { setPadding(0, dp(5), 0, dp(4)) })
            checkShizuku()
            return
        }

        if (downloadScanInProgress) return
        downloadScanInProgress = true
        pendingDownloadScan = false
        showDynamicIsland("Memuat folder Download", "Mencari file ZIP dan subfolder", kind = "scan")
        downloadScanStatusText?.text = tr("Mencari ZIP di /storage/emulated/0/Download dan subfolder…")
        downloadAccessButton?.visibility = View.VISIBLE
        downloadAccessButton?.text = tr("SEGARKAN DAFTAR DOWNLOAD")
        list.removeAllViews()
        list.addView(label("Memuat daftar arsip ZIP…", 10f, Color.rgb(220, 239, 226), false))

        Thread {
            var scanError: String? = null
            var scanTransportFailure = false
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
                scanError = error.message ?: error.javaClass.simpleName.ifBlank { "Gagal memindai folder Download" }
                scanTransportFailure = isExtractorTransportFailure(error)
            }

            runOnUiThread {
                downloadScanInProgress = false
                if (isFinishing || isDestroyed) return@runOnUiThread
                list.removeAllViews()
                if (scanError != null) {
                    if (scanTransportFailure || scanError!!.lowercase(Locale.ROOT).let { it.contains("binder") || it.contains("dead object") || it.contains("transaction failed") || it.contains("not responding") }) {
                        recoverExtractorService("Layanan extractor berhenti merespons saat memindai Download.", true)
                    }
                    downloadScanStatusText?.text = tr("Daftar Download gagal dimuat. Periksa status Shizuku.")
                    showDynamicIsland("Daftar Download gagal", scanError.orEmpty().take(76), kind = "error", hideAfterMs = 5_000L)
                    list.addView(label(scanError!!, 10f, Color.rgb(255, 153, 153), false).apply { setPadding(0, dp(5), 0, dp(5)) })
                    list.addView(catalogMiniButton("HUBUNGKAN ULANG SHIZUKU", false) { checkShizuku() }, params(top = 6))
                    runPendingShizukuActions()
                    return@runOnUiThread
                }
                downloadScanStatusText?.text = "${found.size} file ZIP ditemukan • $downloadDirectoryPath • hingga 5 tingkat subfolder"
                showDynamicIsland("Daftar Download diperbarui", "${found.size} file ZIP ditemukan", 100, "success", hideAfterMs = 2_800L)
                smartZipItems = found.toList()
                if (found.isEmpty()) {
                    list.addView(label("Belum ada file ZIP. Simpan file di Download lalu pindai ulang.", 10f, Color.rgb(153, 183, 169), false).apply { setPadding(0, dp(6), 0, dp(4)) })
                    runPendingShizukuActions()
                    return@runOnUiThread
                }
                smartZipItems = found.toList()
                renderSmartZipList()
                runPendingShizukuActions()
            }
        }.start()
    }

    private fun renderSmartZipList() {
        val host=downloadZipListContainer ?: return
        host.removeAllViews()
        val favorites=favoriteZipPaths()
        val duplicates=smartZipItems.groupingBy { it.name.lowercase(Locale.ROOT) to it.size }.eachCount()
        val filtered=smartZipItems.filter { it.name.contains(smartZipQuery,true) && (!smartZipFavoritesOnly || it.path in favorites) }
        val items=when(smartZipSort){1->filtered.sortedBy{it.name.lowercase(Locale.ROOT)};2->filtered.sortedByDescending{it.size};else->filtered.sortedByDescending{it.modified}}
        downloadScanStatusText?.text="${items.size} / ${smartZipItems.size} ZIP · Download"
        if(items.isEmpty())host.addView(label("Tidak ada ZIP yang cocok.",11f,gamingMuted,false))
        items.forEach { item ->
            val row=card().apply { setPadding(dp(10),dp(10),dp(10),dp(10)) }
            val head=LinearLayout(this).apply {orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL}
            val copy=LinearLayout(this).apply {orientation=LinearLayout.VERTICAL}
            val match=matchedCatalogSkin(item.name)
            if(match!=null)copy.addView(label(if(match.second) "SKIN TERDETEKSI" else "REFERENSI HERO · BUKAN SKIN PASTI",8f,gamingAccent,true))
            copy.addView(label(item.name,12f,gamingText,true))
            copy.addView(label("${formatBytes(item.size)} · ${item.parent}",10f,gamingMuted,false),params(top=4))
            if((duplicates[item.name.lowercase(Locale.ROOT) to item.size] ?: 0)>1)copy.addView(label("Kemungkinan duplikat (nama + ukuran)",9f,Color.rgb(245,199,112),true),params(top=4))
            head.addView(copy,LinearLayout.LayoutParams(0,-2,1f));addSmartPoster(head,item.name)
            val star=label(if(item.path in favorites) "★" else "☆",20f,gamingAccent,true).apply {gravity=Gravity.CENTER;contentDescription="Favorit ${item.name}";setOnClickListener { val updated=favoriteZipPaths();if(!updated.add(item.path))updated.remove(item.path);prefs.edit().putStringSet("favorite_zip_paths",updated).apply();if(smartZipFavoritesOnly)renderSmartZipList() else text=if(item.path in updated)"★" else "☆" }}
            head.addView(star,LinearLayout.LayoutParams(dp(40),dp(44)));row.addView(head)
            val actions=LinearLayout(this).apply {orientation=LinearLayout.HORIZONTAL}
            actions.addView(makeSecondaryButton("INSPECT") { inspectDownloadZip(item) },LinearLayout.LayoutParams(0,dp(44),1f).apply {marginEnd=dp(5)})
            actions.addView(primaryButton("PASANG  →") { installDownloadZip(item) },LinearLayout.LayoutParams(0,dp(44),1f))
            row.addView(actions,params(top=9));host.addView(row,params(top=8))
        }
    }
    private fun inspectDownloadZip(item: DownloadZipItem) {
        if(isExtracting || backupOperationInProgress || previewInProgress || downloadScanInProgress || pendingDownloadInstallAfterScan)return
        val service=extractService ?: run {checkShizuku();return}
        val dialog=Dialog(this);val body=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        body.addView(sectionTitle("CODEX / ZIP INSPECTOR"));body.addView(label(item.name,15f,gamingText,true),params(top=8))
        val output=label("Memeriksa struktur ZIP melalui Shizuku…",11f,gamingMuted,false).apply{typeface=Typeface.MONOSPACE;setTextIsSelectable(true)};body.addView(output,params(top=12))
        val footer=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};footer.addView(makeSecondaryButton("TUTUP") {dialog.dismiss()})
        motionPopup(dialog,body,footer,550)
        Thread {
            val result=runCatching { service.openDownloadZip(item.path).use { fd -> JSONObject(service.preview(fd,destination,JSONArray(listOf("Art","Audio","UI","PACK")).toString())) } }
            mainHandler.post { if(dialog.isShowing && !isDestroyed && !isFinishing)output.text=result.fold({ r -> buildString {append("FILE: ${r.optInt("files")}\nUKURAN: ${formatBytes(r.optLong("requiredBytes"))}\nPATH SUDAH ADA: ${r.optInt("conflicts")}\n\nCONTOH PATH ASSET (maks. 60)\n");val paths=r.optJSONArray("previewPaths")?:JSONArray();for(i in 0 until paths.length())append("↳ ${paths.optString(i)}\n");if(r.optInt("files")>paths.length())append("… ${r.optInt("files")-paths.length()} file lain\n");append("\nPreview struktur, bukan verifikasi CRC seluruh asset terpasang.") } },{ "[ERROR] ${it.message}" }) }
        }.start()
    }
    private var autoInstallFromDownload = false

    private fun installDownloadZip(item: DownloadZipItem) {
        if (isExtracting || backupOperationInProgress || previewInProgress || pendingDownloadInstallAfterScan) {
            Toast.makeText(this, "Proses pemasangan lain masih berjalan.", Toast.LENGTH_SHORT).show()
            return
        }
        prepareDownloadZipForInstall(item, autoInstall = true)
    }

    private fun prepareDownloadZipForInstall(item: DownloadZipItem, autoInstall: Boolean = false) {
        scannerDownloadZipPath = item.path
        zipUri = Uri.fromFile(File(item.path))
        zipName = item.name
        zipNameText.text = zipName
        selectedFolders.clear()
        folderContainer.removeAllViews()
        folderSummary.text = tr("ZIP Download dipilih • pemeriksaan otomatis dimulai…")
        validatorText.text = tr("Menunggu hasil validasi…")
        extractButton.isEnabled = false
        pendingDownloadInstallAfterScan = autoInstall
        autoInstallFromDownload = autoInstall
        showDynamicIsland("Menyiapkan pemasangan", File(item.name).name.take(48), kind = "scan")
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
        val allSkins = allCatalogSkins().distinctBy { it.id }
        val matching = allSkins.filter { skin ->
            (query.isBlank() || skin.title.lowercase(Locale.ROOT).contains(query)) &&
                (catalogCategory == "Semua kategori" || catalogCategoryOf(skin) == catalogCategory) &&
                when (catalogViewMode) {
                    "★ Favorit" -> catalogFavorites.contains(skin.id)
                    "◷ Riwayat dilihat" -> catalogHistory.contains(skin.id)
                    else -> true
                }
        }
        val filtered = if (catalogViewMode == "◷ Riwayat dilihat") matching.sortedBy { catalogHistory.indexOf(it.id) } else matching
        catalogCountText?.text = "${filtered.take(catalogVisibleLimit).size} ditampilkan dari ${filtered.size} skin hasil filter • ${catalogFavorites.size} favorit"
        val shown = filtered.take(catalogVisibleLimit)
        if (shown.isEmpty()) {
            container.addView(card().apply {
                addView(label(if (query.isBlank()) "Belum ada skin pada filter ini." else "Skin tidak ditemukan.", 12f, Color.rgb(153, 183, 169), false))
            })
        } else {
            val columns = if (resources.configuration.screenWidthDp < 320) 1 else 2
            shown.chunked(columns).forEachIndexed { rowIndex, skins ->
                val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.TOP }
                skins.forEachIndexed { index, skin ->
                    row.addView(createCatalogSkinCard(skin), LinearLayout.LayoutParams(0, -2, 1f).apply {
                        if (index > 0) marginStart = dp(10)
                    })
                }
                if (skins.size < columns) row.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f).apply { marginStart = dp(10) })
                container.addView(row, params(top = 10))
                if (selectedPage == 1) revealMotion(row, rowIndex)
            }
        }
        val button = catalogLoadMoreButton
        button?.visibility = if (filtered.size > shown.size) View.VISIBLE else View.GONE
        button?.text = "MUAT LEBIH BANYAK (${filtered.size - shown.size} TERSISA)"
    }

    private fun createCatalogSkinCard(skin: CatalogSkin): View {
        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = rounded(gamingSurface, 15).apply { setStroke(dp(1), gamingBorder) }
            clipToOutline = true; isClickable = true; isFocusable = true
            setOnClickListener { tapFeedback(this); showGamingSkinDetail(skin) }
        }
        val rarity = catalogCategoryOf(skin).lowercase(Locale.ROOT)
        val rarityColor = when { "legend" in rarity || "collector" in rarity -> Color.rgb(230,195,116); "epic" in rarity -> Color.rgb(196,151,243); "special" in rarity -> Color.rgb(113,205,233); else -> gamingAccent }
        val art = FrameLayout(this).apply { background = rounded(Color.rgb(25, 46, 41), 12).apply { setStroke(dp(1), rarityColor) }; clipToOutline = true }
        val poster = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP; setImageResource(R.drawable.ryuza_avatar); contentDescription = skin.title }
        art.addView(poster, FrameLayout.LayoutParams(-1, -1))
        loadCatalogImage(skin.image, poster)
        val shade = View(this).apply { background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(Color.TRANSPARENT, Color.argb(210, 8, 16, 16))) }
        art.addView(shade, FrameLayout.LayoutParams(-1, dp(53), Gravity.BOTTOM))
        art.addView(pill(catalogCategoryOf(skin).uppercase(Locale.ROOT), Color.rgb(17, 35, 31), rarityColor), FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM or Gravity.START).apply { setMargins(dp(7), 0, dp(7), dp(7)) })
        val favorite = label(if (catalogFavorites.contains(skin.id)) "★" else "☆", 20f, gamingAccent, true).apply {
            gravity = Gravity.CENTER; background = rounded(Color.rgb(16, 31, 30), 20); contentDescription = "Favorit ${skin.title}"
            setOnClickListener { tapFeedback(this); if (!catalogFavorites.add(skin.id)) catalogFavorites.remove(skin.id); saveCatalogLocalState(); text = if (catalogFavorites.contains(skin.id)) "★" else "☆"; if (motionEnabled()) { animate().cancel(); scaleX=1.2f; scaleY=1.2f; animate().scaleX(1f).scaleY(1f).setDuration(230L).setInterpolator(android.view.animation.OvershootInterpolator()).start() }; if (catalogViewMode == "★ Favorit") renderCatalogList() else catalogCountText?.let { count -> count.text = count.text.toString().substringBefore(" • ") + " • ${catalogFavorites.size} favorit" } }
        }
        art.addView(favorite, FrameLayout.LayoutParams(dp(44), dp(44), Gravity.TOP or Gravity.END).apply { topMargin = dp(6); marginEnd = dp(6) })
        outer.addView(art, LinearLayout.LayoutParams(-1, dp(166)).apply { setMargins(dp(6), dp(6), dp(6), 0) })
        val info = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(10), dp(9), dp(10), dp(11)) }
        info.addView(label(skin.title, 13f, gamingText, true).apply { maxLines = 2; minLines = 2; ellipsize = android.text.TextUtils.TruncateAt.END })
        val count = skin.options.count { it.url.isNotBlank() }
        info.addView(label("$count/${skin.options.size} link tersedia", 10f, gamingMuted, false), params(top = 4))
        info.addView(label("LIHAT DETAIL  →", 10f, gamingAccent, true), params(top = 9))
        outer.addView(info)
        return outer
    }

    private fun showGamingSkinDetail(skin: CatalogSkin) {
        rememberCatalogSkin(skin.id)
        val dialog = Dialog(this)
        val panel = card().apply { setPadding(dp(16), dp(16), dp(16), dp(16)) }
        val header = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        header.addView(sectionTitle("SKIN ARSENAL / INSPECT"), LinearLayout.LayoutParams(0, -2, 1f))
        header.addView(label("×", 25f, gamingText, true).apply { gravity = Gravity.CENTER; contentDescription = "Tutup detail"; setOnClickListener { dialog.dismiss() } }, LinearLayout.LayoutParams(dp(44), dp(44)))
        panel.addView(header)
        val image = ImageView(this).apply { scaleType = ImageView.ScaleType.FIT_CENTER; setImageResource(R.drawable.ryuza_avatar); background = rounded(gamingBg, 13); clipToOutline = true; contentDescription = skin.title }
        panel.addView(image, LinearLayout.LayoutParams(-1, dp(234)))
        loadCatalogImage(skin.image, image)
        panel.addView(sectionTitle(catalogCategoryOf(skin).uppercase(Locale.ROOT)), params(top = 14))
        panel.addView(label(skin.title, 23f, gamingText, true), params(top = 4))
        var chosen = skin.options.indexOf(selectedCatalogOption(skin)).coerceAtLeast(0)
        fun option() = skin.options.getOrNull(chosen) ?: CatalogOption("Default", "")
        val state = label("", 11f, gamingMuted, false)
        val replace = makeSecondaryButton("") { }
        val download = primaryButton("UNDUH REPLACE  ↓") {
            if (option().url.isNotBlank()) { dialog.dismiss(); openCatalogDownloadDialog(skin, option()) }
        }
        fun refresh() {
            replace.text = "Replace: ${option().name}  ⌄"
            val ready = option().url.isNotBlank()
            state.text = if (ready) "Link tersedia · ${skin.options.size} pilihan" else "Link belum tersedia · pilih varian lain"
            state.setTextColor(if (ready) gamingAccent else Color.rgb(235, 183, 111))
            download.isEnabled = ready; download.alpha = if (ready) 1f else 0.48f
        }
        replace.setOnClickListener { tapFeedback(replace); showCatalogReplacePicker(skin, chosen) { index -> chosen = index; prefs.edit().putInt("catalog_replace_${skin.id}", index).apply(); refresh() } }
        replace.isEnabled = skin.options.isNotEmpty()
        panel.addView(replace, params(top = 12)); panel.addView(state, params(top = 6)); panel.addView(download, params(top = 12))
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val favorite = makeSecondaryButton("") { }
        fun refreshFavorite() { favorite.text = if (catalogFavorites.contains(skin.id)) "★ Favorit" else "☆ Favorit" }
        favorite.setOnClickListener { if (!catalogFavorites.add(skin.id)) catalogFavorites.remove(skin.id); saveCatalogLocalState(); refreshFavorite() }
        refreshFavorite()
        actions.addView(favorite, LinearLayout.LayoutParams(0, dp(46), 1f).apply { marginEnd = dp(5) })
        actions.addView(makeSecondaryButton("Bagikan") { val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, "${skin.title} — ${option().name}\n${option().url}") }; startActivity(Intent.createChooser(send, "Bagikan skin")) }, LinearLayout.LayoutParams(0, dp(46), 1f).apply { marginStart = dp(5) })
        panel.addView(actions, params(top = 8))
        panel.addView(makeSecondaryButton("Laporkan link bermasalah") { val message = "Halo Admin Ryuza, link bermasalah. Skin: ${skin.title}, Replace: ${option().name}, Link: ${option().url}"; openExternalUrl("https://wa.me/6283194327298?text=${Uri.encode(message)}") }, params(top = 8))
        refresh()
        val scroll = ScrollView(this).apply { isFillViewport = false; addView(panel, ViewGroup.LayoutParams(-1, -2)) }
        dialog.setContentView(scroll)
        dialog.setOnDismissListener { if (!isFinishing && !isDestroyed) renderCatalogList() }
        presentPremiumDialog(dialog, widthDp = 440, heightPx = minOf(dp(720), (resources.displayMetrics.heightPixels - dp(40)).coerceAtLeast(dp(250))), dimAmount = 0.76f)
        if(motionEnabled()) { image.scaleX=.94f;image.scaleY=.94f;image.animate().scaleX(1f).scaleY(1f).setDuration(290L).setInterpolator(DecelerateInterpolator()).start() }
    }

    private fun showCatalogReplacePicker(skin: CatalogSkin, currentIndex: Int, onSelected: (Int) -> Unit) {
        if (skin.options.isEmpty()) return

        val dialog = Dialog(this)
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(15))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(20, 36, 34), Color.rgb(18, 33, 32))).apply {
                cornerRadius = dp(25).toFloat()
                setStroke(dp(1), gamingAccent)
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
        headerText.addView(label("PILIH REPLACE", 9f, gamingAccent, true))
        headerText.addView(label(skin.title, 17f, Color.WHITE, true).apply { setPadding(0, dp(4), 0, 0); maxLines = 2 })
        header.addView(headerText, LinearLayout.LayoutParams(0, -2, 1f))
        val closeButton = TextView(this).apply {
            text = "×"; textSize = 25f; gravity = Gravity.CENTER; setTextColor(Color.rgb(220, 239, 226))
            background = rounded(Color.rgb(26, 42, 40), 24)
        }
        header.addView(closeButton, LinearLayout.LayoutParams(dp(38), dp(38)))
        closeButton.setOnClickListener { tapFeedback(closeButton); closePicker() }
        panel.addView(header)
        panel.addView(label("Pilih opsi yang ingin digunakan. Pilihan tersimpan otomatis.", 10f,
            Color.rgb(153, 183, 169), false).apply { setPadding(0, dp(8), 0, dp(13)) })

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
                    intArrayOf(Color.rgb(37, 68, 46), gamingSurface)).apply {
                    cornerRadius = dp(15).toFloat(); setStroke(dp(1), gamingAccent)
                } else rounded(Color.rgb(22, 38, 36), 15).apply { setStroke(dp(1), Color.rgb(31, 47, 45)) }
                isClickable = true
                isFocusable = true
            }
            val number = TextView(this).apply {
                text = (index + 1).toString().padStart(2, '0')
                textSize = 10f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
                setTextColor(if (isSelected) gamingBg else gamingMuted)
                background = rounded(if (isSelected) gamingAccent else Color.rgb(28, 44, 42), 10)
                setPadding(dp(9), dp(8), dp(9), dp(8))
            }
            optionRow.addView(number)
            val optionTexts = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(11), 0, dp(7), 0) }
            optionTexts.addView(label(option.name, 12f, if (isSelected) Color.WHITE else Color.rgb(220, 239, 226), true).apply { maxLines = 2 })
            optionTexts.addView(label(if (option.url.isBlank()) "Link belum tersedia" else "Siap dipilih • Link tersedia", 9f,
                if (option.url.isBlank()) Color.rgb(255, 185, 145) else Color.rgb(132, 215, 190), false).apply { setPadding(0, dp(3), 0, 0) })
            optionRow.addView(optionTexts, LinearLayout.LayoutParams(0, -2, 1f))
            val mark = TextView(this).apply {
                text = if (isSelected) "✓" else "›"
                textSize = if (isSelected) 17f else 22f
                typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
                setTextColor(if (isSelected) Color.rgb(157, 233, 202) else Color.rgb(153, 183, 169))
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
        panel.addView(label("Tip: opsi dengan link tersedia siap dibuka.", 9f, Color.rgb(153, 183, 169), false)
            .apply { setPadding(0, dp(9), 0, 0) })

        dialog.setContentView(panel)
        dialog.setCancelable(true)
        dialog.setOnCancelListener { panel.animate().cancel() }
        presentPremiumDialog(dialog, panel, widthDp = 440, dimAmount = 0.68f, gravity = Gravity.BOTTOM, animate = false)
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
        setTextColor(if (selected) Color.rgb(255, 217, 125) else Color.rgb(220, 239, 226))
        background = rounded(if (selected) Color.rgb(66, 56, 34) else Color.rgb(23, 39, 37), 10)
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

    private fun decodeBoundedCatalogImage(file: File): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 1280) sample *= 2
        return BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
    }

    private fun loadCatalogImage(imageUrl: String, target: ImageView, revealWhenLoaded: Boolean = false) {
        if (imageUrl.isBlank()) return
        target.tag = imageUrl

        // Fast path: in-memory cache for images already shown in this app session.
        catalogImageCache.get(imageUrl)?.let {
            target.setImageBitmap(it)
            if (revealWhenLoaded) target.visibility = View.VISIBLE
            return
        }

        catalogImageExecutor.execute {
            var connection: HttpURLConnection? = null
            var bitmap: Bitmap? = null
            try {
                val diskFile = catalogImageCacheFile(imageUrl)

                // Persistent cache first: reopening the catalog does not download again.
                if (diskFile.isFile && diskFile.length() > 0L) {
                    bitmap = decodeBoundedCatalogImage(diskFile)
                    if (bitmap == null) diskFile.delete() // Corrupt/incomplete cache: redownload once.
                }

                if (bitmap == null) {
                    connection = (URL(imageUrl).openConnection() as HttpURLConnection).apply {
                        connectTimeout = 10000
                        readTimeout = 20000
                        instanceFollowRedirects = true
                        setRequestProperty("User-Agent", "Mozilla/5.0 RyuzaOfficialScript")
                    }
                    val tempFile = File.createTempFile("catalog-", ".part", catalogDiskCacheDir)
                    try {
                        connection.inputStream.use { input ->
                            FileOutputStream(tempFile).use { output ->
                                val buffer = ByteArray(32 * 1024)
                                var total = 0L
                                while (true) {
                                    val n = input.read(buffer)
                                    if (n < 0) break
                                    total += n
                                    if (total > 16L * 1024 * 1024) throw java.io.IOException("Catalog image exceeds 16 MB")
                                    output.write(buffer, 0, n)
                                }
                            }
                        }
                        // Only promote a complete, decodable image into the persistent cache.
                        bitmap = decodeBoundedCatalogImage(tempFile)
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
                            if (revealWhenLoaded) target.visibility = View.VISIBLE
                            if (motionEnabled() && target.isShown) { target.alpha=.55f; target.animate().alpha(1f).setDuration(210L).start() }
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

    /** Download the official icon-repair ZIP to app-private Downloads, then use the existing
     * Shizuku scanner/preview/extractor flow. No archive contents are trusted before validation. */
    private fun startHeadIconPatchDownload() {
        if (patchDownloadInProgress || isExtracting || backupOperationInProgress || previewInProgress) {
            Toast.makeText(this, "Tunggu proses yang sedang berjalan selesai.", Toast.LENGTH_SHORT).show()
            return
        }
        if (!licenseVerified) {
            showLicenseGate()
            return
        }
        patchDownloadInProgress = true
        showDynamicIsland("Mengunduh patch", "Fix Ikon Hero & Skill", 0, "download")
        showPatchDownloadProgressPopup()
        patchDownloadExecutor.execute {
            var connection: HttpURLConnection? = null
            val downloadDir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: filesDir
            if (!downloadDir.exists() && !downloadDir.mkdirs()) {
                runOnUiThread { failPatchDownload("Folder unduhan aplikasi tidak dapat dibuat.") }
                return@execute
            }
            val temporaryFile = File(downloadDir, "$patchDownloadFileName.part")
            val finalFile = File(downloadDir, patchDownloadFileName)
            try {
                temporaryFile.delete()
                val urlConnection = (java.net.URL(patchDownloadUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = true
                    connectTimeout = 25_000
                    readTimeout = 90_000
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", "RyuzaOfficialScript-Android/2.5.9")
                    setRequestProperty("Accept", "application/octet-stream")
                    setRequestProperty("Accept-Encoding", "identity")
                }
                connection = urlConnection
                activePatchConnection = urlConnection
                val responseCode = urlConnection.responseCode
                if (responseCode !in 200..299) {
                    throw IllegalStateException("Server mengembalikan HTTP $responseCode saat mengunduh patch.")
                }
                val expectedBytes = urlConnection.contentLengthLong
                val maximumBytes = 1024L * 1024L * 1024L
                if (expectedBytes > maximumBytes) throw IllegalStateException("Ukuran patch melebihi batas unduhan 1 GB.")
                var downloadedBytes = 0L
                var lastProgressAt = 0L
                urlConnection.inputStream.buffered().use { input ->
                    FileOutputStream(temporaryFile).buffered().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            if (count == 0) continue
                            downloadedBytes += count
                            if (downloadedBytes > maximumBytes) throw IllegalStateException("Patch melebihi batas unduhan 1 GB.")
                            output.write(buffer, 0, count)
                            val now = SystemClock.elapsedRealtime()
                            if (now - lastProgressAt >= 120L) {
                                lastProgressAt = now
                                updatePatchDownloadProgress(downloadedBytes, expectedBytes)
                            }
                        }
                    }
                }
                if (downloadedBytes < 22L || !temporaryFile.isFile) {
                    throw IllegalStateException("File patch kosong atau terlalu kecil untuk menjadi ZIP.")
                }
                if (expectedBytes > 0L && downloadedBytes != expectedBytes) {
                    throw IllegalStateException("Unduhan belum lengkap: ${formatBytes(downloadedBytes)} dari ${formatBytes(expectedBytes)}.")
                }
                val signature = FileInputStream(temporaryFile).use { input ->
                    val bytes = ByteArray(4)
                    val read = input.read(bytes)
                    if (read < 4) throw IllegalStateException("Header ZIP tidak lengkap.")
                    bytes
                }
                if (signature[0] != 0x50.toByte() || signature[1] != 0x4B.toByte()) {
                    throw IllegalStateException("Server tidak mengirim arsip ZIP. Periksa apakah link GitHub Release masih tersedia.")
                }
                if (finalFile.exists() && !finalFile.delete()) throw IllegalStateException("File patch lama tidak dapat diganti.")
                if (!temporaryFile.renameTo(finalFile)) throw IllegalStateException("File patch selesai diunduh, tetapi gagal disimpan.")
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    completePatchDownload(finalFile)
                }
            } catch (error: Exception) {
                temporaryFile.delete()
                val message = error.message ?: error.javaClass.simpleName.ifBlank { "Unduhan patch gagal." }
                Log.e("RyuzaPatch", "Gagal mengunduh patch ikon", error)
                runOnUiThread { if (!isFinishing && !isDestroyed) failPatchDownload(message) }
            } finally {
                connection?.disconnect()
                if (activePatchConnection === connection) activePatchConnection = null
            }
        }
    }

    private fun showPatchDownloadProgressPopup() {
        patchProgressDialog?.dismiss()
        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setCancelable(false)
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(20), dp(18), dp(20), dp(18))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(20, 36, 34), Color.rgb(16, 32, 30), Color.rgb(18, 34, 32))).apply {
                cornerRadius = dp(28).toFloat()
                setStroke(dp(1), gamingAccent)
            }
            elevation = dp(18).toFloat()
        }
        val topLine = View(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(gamingAccent, gamingAccent, Color.TRANSPARENT))
        }
        panel.addView(topLine, LinearLayout.LayoutParams(dp(84), dp(3)).apply { bottomMargin = dp(12) })
        panel.addView(pill("RYUZA PATCH CENTER", Color.rgb(26, 42, 40), gamingAccent))
        val icon = ImageView(this).apply {
            setImageResource(R.drawable.anim_loading_blue)
            scaleType = ImageView.ScaleType.FIT_CENTER
            background = ColorDrawable(Color.TRANSPARENT)
            contentDescription = "Mengunduh patch ikon hero dan skill"
        }
        panel.addView(icon, LinearLayout.LayoutParams(-1, dp(112)).apply { topMargin = dp(5); bottomMargin = dp(3) })
        panel.addView(label("Mengunduh Fix Ikon", 20f, Color.rgb(247, 251, 255), true).apply { gravity = Gravity.CENTER })
        val status = label("Menghubungkan ke GitHub Release…", 10.5f, Color.rgb(153, 183, 169), false).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(5), 0, dp(14))
        }
        panel.addView(status)
        val track = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(13), dp(14), dp(13))
            background = rounded(Color.rgb(20, 36, 34), 17).apply { setStroke(dp(1), Color.rgb(33, 49, 47)) }
        }
        val percentRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val percent = label("0%", 29f, Color.rgb(245, 251, 255), true)
        percentRow.addView(percent, LinearLayout.LayoutParams(0, -2, 1f))
        percentRow.addView(label("DOWNLOAD", 8f, Color.rgb(153, 183, 169), true).apply { letterSpacing = 0.12f })
        track.addView(percentRow)
        val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            isIndeterminate = true
            progress = 0
            val backgroundTrack = GradientDrawable().apply { setColor(Color.rgb(27, 43, 41)); cornerRadius = dp(12).toFloat() }
            val fill = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(gamingAccent, gamingAccent)).apply { cornerRadius = dp(12).toFloat() }
            progressDrawable = LayerDrawable(arrayOf(backgroundTrack, ClipDrawable(fill, Gravity.START, ClipDrawable.HORIZONTAL))).apply {
                setId(0, android.R.id.background)
                setId(1, android.R.id.progress)
            }
        }
        track.addView(bar, LinearLayout.LayoutParams(-1, dp(8)).apply { topMargin = dp(11); bottomMargin = dp(9) })
        val detail = label("Menunggu data unduhan…", 9.5f, Color.rgb(153, 183, 169), false)
        track.addView(detail)
        panel.addView(track)
        panel.addView(label("File akan divalidasi sebelum proses pemasangan dibuka.", 9f, Color.rgb(153, 183, 169), false).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(13), 0, 0)
        })
        dialog.setContentView(panel)
        presentPremiumDialog(dialog, panel, widthDp = 380, dimAmount = 0.80f, animate = false)
        patchProgressDialog = dialog
        patchProgressBar = bar
        patchProgressPercent = percent
        patchProgressStatus = status
        patchProgressDetail = detail
        panel.alpha = 0f
        panel.scaleX = 0.96f
        panel.scaleY = 0.96f
        panel.translationY = dp(12).toFloat()
        panel.animate().alpha(1f).scaleX(1f).scaleY(1f).translationY(0f)
            .setDuration(275L).setInterpolator(DecelerateInterpolator()).start()
    }

    private fun updatePatchDownloadProgress(downloaded: Long, total: Long) {
        runOnUiThread {
            val dialog = patchProgressDialog ?: return@runOnUiThread
            if (!dialog.isShowing) return@runOnUiThread
            val bar = patchProgressBar ?: return@runOnUiThread
            val percent = if (total > 0L) ((downloaded * 100.0) / total).toInt().coerceIn(0, 99) else 0
            bar.isIndeterminate = total <= 0L
            if (total > 0L) bar.setProgress(percent, true)
            patchProgressPercent?.text = if (total > 0L) "$percent%" else "…"
            patchProgressStatus?.text = if (total > 0L) "Sedang mengunduh file patch…" else "Mengunduh data dari server…"
            patchProgressDetail?.text = if (total > 0L) "${formatBytes(downloaded)} / ${formatBytes(total)}" else "${formatBytes(downloaded)} diterima"
            showDynamicIsland(
                "Mengunduh patch",
                if (total > 0L) "${formatBytes(downloaded)} / ${formatBytes(total)}" else "${formatBytes(downloaded)} diterima",
                if (total > 0L) percent else null,
                "download"
            )
        }
    }

    private fun completePatchDownload(file: File) {
        patchDownloadInProgress = false
        patchProgressBar?.let { it.isIndeterminate = false; it.setProgress(100, true) }
        patchProgressPercent?.text = "100%"
        patchProgressStatus?.text = "Unduhan selesai • memeriksa file ZIP…"
        patchProgressDetail?.text = "${file.name} • ${formatBytes(file.length())}"
        showDynamicIsland("Unduhan selesai", "Memvalidasi file ZIP", 100, "success")
        mainHandler.postDelayed({
            patchProgressDialog?.dismiss()
            clearPatchProgressReferences()
            if (!isFinishing && !isDestroyed) beginHeadIconPatchInstallation(file)
        }, 420L)
    }

    private fun failPatchDownload(message: String) {
        patchDownloadInProgress = false
        patchProgressBar?.isIndeterminate = false
        patchProgressPercent?.text = "!"
        patchProgressStatus?.text = "Unduhan tidak berhasil"
        patchProgressDetail?.text = message.take(180)
        showDynamicIsland("Unduhan gagal", message.take(76), kind = "error", hideAfterMs = 6_000L)
        mainHandler.postDelayed({
            patchProgressDialog?.dismiss()
            clearPatchProgressReferences()
            if (!isFinishing && !isDestroyed) {
                showAnimatedResultPopup(false, "PATCH GAGAL DIUNDUH", "File perbaikan ikon hero dan skill belum dapat diunduh.", message)
            }
        }, 700L)
    }

    private fun clearPatchProgressReferences() {
        patchProgressDialog = null
        patchProgressBar = null
        patchProgressPercent = null
        patchProgressStatus = null
        patchProgressDetail = null
    }

    private fun beginHeadIconPatchInstallation(file: File) {
        if (!file.exists() || file.length() <= 0L) {
            showAnimatedResultPopup(false, "FILE PATCH TIDAK ADA", "File hasil unduhan tidak ditemukan.", file.absolutePath)
            return
        }
        scannerDownloadZipPath = null
        showDynamicIsland("Menyiapkan pemasangan", "Memeriksa patch ikon otomatis", 100, "success")
        zipUri = Uri.fromFile(file)
        zipName = file.name
        zipNameText.text = zipName
        selectedFolders.clear()
        folderContainer.removeAllViews()
        folderSummary.text = tr("Patch ikon diunduh • memvalidasi folder asset secara otomatis…")
        validatorText.text = tr("Menunggu pemeriksaan ZIP patch…")
        extractButton.isEnabled = false
        pendingDownloadInstallAfterScan = true
        autoInstallFromDownload = true
        if (extractService != null) {
            scanZip()
        } else {
            pendingScan = true
            setStatus("Menghubungkan Shizuku sebelum memasang patch ikon…", true)
            checkShizuku()
        }
    }

    private fun openCatalogDownloadDialog(skin: CatalogSkin, option: CatalogOption) {
        if (option.url.isBlank()) {
            val unavailable = AlertDialog.Builder(this).setTitle("Link belum tersedia")
                .setMessage("Link ${option.name} untuk ${skin.title} belum tersedia. Coba pilihan replace lainnya.")
                .setPositiveButton("TUTUP", null).create()
            presentPremiumDialog(unavailable, widthDp = 370, dimAmount = 0.72f)
            return
        }
        var chooserDialog: AlertDialog? = null
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(20), dp(20), dp(18))
            background = rounded(Color.rgb(18, 34, 32), 22)
        }
        panel.addView(label("RYUZA OFFICIAL  /  DOWNLOAD", 9f, Color.rgb(220, 239, 226), true))
        panel.addView(label("Pilih akses file", 20f, Color.WHITE, true).apply { setPadding(0, dp(7), 0, dp(5)) })
        panel.addView(label("${skin.title} • ${option.name}", 12f, Color.rgb(220, 239, 226), true).apply { setPadding(0, 0, 0, dp(12)) })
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
        chooserDialog?.let { presentPremiumDialog(it, panel, widthDp = 430, dimAmount = 0.72f) }
    }

    private fun showCatalogPaymentDialog(skin: CatalogSkin, option: CatalogOption) {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(18), dp(18), dp(18), dp(18)); background = rounded(Color.rgb(18, 33, 32), 22)
        }
        panel.addView(pill("✓ PEMBAYARAN QRIS", Color.rgb(23, 39, 37), Color.rgb(126, 232, 194)))
        panel.addView(label("Akses tanpa link perantara", 18f, Color.WHITE, true).apply { gravity = Gravity.CENTER; setPadding(0, dp(9), 0, dp(4)) })
        panel.addView(label("${skin.title} • ${option.name} • Rp2.000", 11f, Color.rgb(220, 239, 226), false).apply { gravity = Gravity.CENTER; setPadding(0, 0, 0, dp(12)) })
        val qr = ImageView(this).apply {
            setImageResource(R.drawable.ryuza_qris)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setBackgroundColor(Color.WHITE)
            contentDescription = "QRIS pembayaran Ryuza Official"
        }
        // Keep the entire user-provided QRIS card visible without cropping.
        panel.addView(qr, LinearLayout.LayoutParams(dp(228), dp(321)).apply { bottomMargin = dp(12) })
        panel.addView(label("Setelah pembayaran, tekan tombol WhatsApp dan kirim bukti pembayaran kepada admin.", 10f, Color.rgb(220, 239, 226), false).apply { gravity = Gravity.CENTER; setPadding(0, 0, 0, dp(11)) })
        panel.addView(primaryButton("SUDAH BAYAR  •  CHAT WHATSAPP") {
            val message = "Halo Admin Ryuza, saya sudah melakukan pembayaran QRIS Rp2.000.\n\nNama Skin: ${skin.title}\nReplace: ${option.name}\nLink replace: ${option.url}\n\nBerikut saya kirimkan bukti pembayarannya. Mohon bantu proses akses file tanpa link."
            openExternalUrl("https://wa.me/6283194327298?text=${Uri.encode(message)}")
        }, params())
        panel.addView(makeSecondaryButton("TUTUP") { }, params(top = 8))
        val dialog = AlertDialog.Builder(this).setView(panel).create()
        panel.getChildAt(panel.childCount - 1).setOnClickListener { dialog.dismiss() }
        presentPremiumDialog(dialog, panel, widthDp = 390, dimAmount = 0.76f)
    }

    private fun showVipOrderDialog(prefillSkin: String) {
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(19), dp(19), dp(19), dp(17))
            background = rounded(Color.rgb(18, 34, 32), 22)
        }
        panel.addView(label("RYUZA OFFICIAL  •  VIP ACCESS", 9f, Color.rgb(174, 177, 235), true))
        panel.addView(label("Paket Script VIP", 21f, Color.WHITE, true).apply { setPadding(0, dp(6), 0, dp(4)) })
        panel.addView(label("Benefit member", 12f, Color.rgb(220, 239, 226), true).apply { setPadding(0, dp(9), 0, dp(5)) })
        panel.addView(label("✓ File dikirim oleh admin\n✓ Efek dan voice sesuai paket\n✓ Full UI\n✓ Tanpa watermark", 11f, Color.rgb(220, 239, 226), false))
        panel.addView(label("Kompatibilitas bergantung pada versi game dan perangkat. File pihak ketiga dapat memiliki risiko; gunakan sesuai ketentuan game.", 9f, Color.rgb(153, 183, 169), false).apply { setPadding(0, dp(6), 0, 0) })
        panel.addView(label("Daftar harga", 12f, Color.rgb(220, 239, 226), true).apply { setPadding(0, dp(12), 0, dp(5)) })
        val prices = listOf("Starlight Tahunan" to "Rp5.000", "Starlight Bulanan" to "Rp5.000", "Luckybox" to "Rp10.000", "Epic" to "Rp10.000", "Collector" to "Rp10.000", "Legend" to "Rp10.000", "Neobeast" to "Rp10.000", "Kishin Densetsu" to "Rp10.000", "All Star" to "Rp10.000", "Dawning Stars" to "Rp10.000", "Abyss" to "Rp10.000", "Aspirant" to "Rp10.000", "Star Wars • Diskon" to "Rp10.000", "Colleb Skin" to "Rp15.000")
        prices.forEach { (name, price) ->
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL; setPadding(0, dp(3), 0, dp(3)) }
            row.addView(label(name, 10f, Color.rgb(220, 239, 226), false), LinearLayout.LayoutParams(0, -2, 1f))
            row.addView(label(price, 10f, Color.rgb(220, 239, 226), true))
            panel.addView(row)
        }
        panel.addView(label("Favorit pembeli: YSS Collector • Ling Collector • Lancelot Dawning • Granger Collector • Julian JJK/HXH", 10f, Color.rgb(220, 239, 226), false).apply { setPadding(0, dp(11), 0, dp(10)) })
        val skinInput = EditText(this).apply {
            hint = "Nama skin atau hero (opsional)"; setSingleLine(true); textSize = 12f
            setTextColor(Color.WHITE); setHintTextColor(Color.rgb(153, 183, 169))
            background = rounded(Color.rgb(14, 30, 28), 12).apply { setStroke(dp(1), gamingAccent) }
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
        presentPremiumDialog(
            dialog, scroll, widthDp = 430,
            heightPx = minOf(resources.displayMetrics.heightPixels - dp(50), dp(680)),
            dimAmount = 0.76f
        )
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
        addPageHeader(content, "05 / MISSION HISTORY", "Activity Log", "Riwayat hasil pemasangan dan kendala engine.")
        fun logHeader(title: String, clear: () -> Unit): LinearLayout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            addView(sectionTitle(title), LinearLayout.LayoutParams(0, -2, 1f))
            addView(makeSecondaryButton("Bersihkan") { clear() }, LinearLayout.LayoutParams(dp(98), dp(46)))
        }
        content.addView(logHeader("01 / PEMASANGAN") { prefs.edit().remove("history").apply(); renderHistory() }, params(top = 15))
        historyContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), dp(12), dp(12), dp(12)); background = rounded(gamingSurface, 14).apply { setStroke(dp(1), gamingBorder) } }
        content.addView(historyContainer, params(top = 7))
        content.addView(logHeader("02 / LAPORAN MASALAH") { prefs.edit().remove("errors").apply(); renderErrors() }, params(top = 18))
        errorContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(12), dp(12), dp(12), dp(12)); background = rounded(gamingSurface, 14).apply { setStroke(dp(1), gamingBorder) } }
        content.addView(errorContainer, params(top = 7))
        content.addView(primaryButton("BUKA SHIZUKU DOCTOR") { showGamingDoctor() }, params(top = 18))
        return pageScroll(content)
    }

    private fun createBackupPage(): View {
        val content = pageContent().apply { setPadding(dp(18), dp(18), dp(18), dp(34)) }
        addPageHeader(content, "04 / ASSET PROTECTION", "Backup Vault", "Backup otomatis berdasarkan skin yang dipasang.")

        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(17), dp(17), dp(17), dp(16))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(31, 47, 45), Color.rgb(27, 43, 41), Color.rgb(22, 38, 36))).apply {
                cornerRadius = dp(23).toFloat()
                setStroke(dp(1), gamingAccent)
            }
            elevation = dp(0).toFloat()
        }
        val heroTop = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val heroCopy = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        heroCopy.addView(label("AUTO BACKUP / ACTIVE", 8.5f, Color.rgb(220, 239, 226), true).apply { letterSpacing = 0.14f })
        heroCopy.addView(label("Backup per skin,\notomatis", 19f, Color.WHITE, true).apply { setPadding(0, dp(5), 0, dp(4)) })
        heroCopy.addView(label("Hanya file asset yang akan ditimpa oleh script.", 9.5f, Color.rgb(220, 239, 226), false))
        heroTop.addView(heroCopy, LinearLayout.LayoutParams(0, -2, 1f))
        heroTop.addView(motionHud("shield"), LinearLayout.LayoutParams(dp(76),dp(76)))
        hero.addView(heroTop)
        backupSummaryText = label("Menghitung cadangan…", 10f, Color.rgb(220, 239, 226), false).apply {
            setPadding(0, dp(13), 0, dp(4))
        }
        hero.addView(backupSummaryText)
        hero.addView(label("01  Cocokkan path ZIP   →   02  Backup asset   →   03  Pasang", 9.5f, Color.rgb(220, 239, 226), true).apply { setPadding(0, dp(10), 0, 0) })
        content.addView(hero, params(top = 15))

        val listHeader = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        listHeader.addView(sectionTitle("BACKUP SKIN OTOMATIS"), LinearLayout.LayoutParams(0, -2, 1f))
        listHeader.addView(makeSecondaryButton("Segarkan") { renderBackupList() }, LinearLayout.LayoutParams(dp(96), dp(46)))
        content.addView(listHeader, params(top = 17))
        backupListContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        content.addView(backupListContainer, params(top = 5))

        val infoCard = card()
        infoCard.addView(sectionTitle("CATATAN PENYIMPANAN"))
        infoCard.addView(label(
            "Backup dibuat sebelum pemasangan; tidak perlu backup manual. Salinan pertama untuk tiap path dipertahankan saat skin dipasang ulang. Pulihkan asset dengan tombol di bawah nama skin. Arsip lama tetap tersedia; ekspor backup penting sebelum menghapus data aplikasi.",
            9.5f, Color.rgb(153, 183, 169), false
        ).apply { setPadding(0, dp(8), 0, 0); setLineSpacing(dp(2).toFloat(), 1f) })
        infoCard.addView(makeSecondaryButton("Buka panduan backup") { showBackupPreparationGuide(force = true) }, params(top=9))
        content.addView(infoCard, params(top = 12))
        renderBackupList()
        return pageScroll(content)
    }

    private fun backupDirectory(): File = File(filesDir, "RyuzaBackups")

    /** Show the user's requested MLBB resource-repair guide the first time Backup is opened. */
    private fun showBackupPreparationGuide(force: Boolean = false) {
        if ((!force && prefs.getBoolean("backup_guide_dont_show", false)) || backupGuideDialog?.isShowing == true || isFinishing || isDestroyed || backupOperationInProgress || isExtracting) return
        val dialog = Dialog(this); dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val body = LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        backupPopupHeader(body,"BACKUP VAULT / BRIEFING","Lindungi asset asli","Perbaiki resource MLBB sebelum pemasangan pertama.")
        val warning = card().apply {
            background = rounded(Color.rgb(49,43,28),14).apply { setStroke(dp(1),Color.rgb(143,117,61)) }
            addView(label("PENTING • ASSET BERSIH",10f,Color.rgb(236,203,127),true))
            addView(label("Backup menyimpan kondisi file saat itu. Script yang sudah terpasang tidak otomatis berubah menjadi asset original.",12f,gamingText,false),params(top=6))
        }
        body.addView(warning,params(top=12))
        val steps = listOf("Buka Mobile Legends" to "Masuk ke Pengaturan game.","Manajemen Konten" to "Buka menu pengelolaan resource.","Perbaikan Resource" to "Pilih Perbaikan, lalu tekan Mulai.","Tunggu hingga selesai" to "Pastikan proses perbaikan resource tuntas.","Pasang skin di Ryuza" to "Backup file lama yang cocok dibuat otomatis sebelum ditimpa.")
        body.addView(sectionTitle("MISSION CHECKLIST"),params(top=15))
        steps.forEachIndexed { i, step ->
            val row = LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; gravity=Gravity.CENTER_VERTICAL; setPadding(dp(10),dp(9),dp(10),dp(9)); background=rounded(gamingBg,12).apply { setStroke(dp(1),gamingBorder) } }
            row.addView(pill("%02d".format(i+1),gamingSurface,gamingAccent))
            val copy=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(dp(10),0,0,0) }
            copy.addView(label(step.first,12f,gamingText,true));copy.addView(label(step.second,11f,gamingMuted,false),params(top=3));row.addView(copy,LinearLayout.LayoutParams(0,-2,1f));body.addView(row,params(top=6))
        }
        body.addView(label("Contoh: YSS Collector → Backup_YSS_Collector.zip. Tidak perlu backup manual.",11f,gamingAccent,false),params(top=12))
        val footer=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        val dontShowAgain=CheckBox(this).apply { text = tr("Jangan tampilkan panduan lagi"); textSize=11f; setTextColor(gamingMuted); buttonTintList=android.content.res.ColorStateList.valueOf(gamingAccent) }
        footer.addView(dontShowAgain)
        val actions=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL }
        actions.addView(makeSecondaryButton("NANTI") { dialog.dismiss() },LinearLayout.LayoutParams(0,dp(48),1f).apply { marginEnd=dp(5) })
        actions.addView(primaryButton("SAYA MENGERTI  →") { if(dontShowAgain.isChecked) prefs.edit().putBoolean("backup_guide_dont_show",true).apply();dialog.dismiss() },LinearLayout.LayoutParams(0,dp(48),1.5f).apply { marginStart=dp(5) })
        footer.addView(actions)
        backupGuideDialog=dialog;dialog.setOnDismissListener { if(backupGuideDialog===dialog) backupGuideDialog=null }
        motionPopup(dialog,body,footer)
    }

    private fun renderBackupList() {
        val host = backupListContainer ?: return
        val generation = ++backupListGeneration
        host.removeAllViews()
        host.addView(label("Memeriksa arsip dan verifikasi isi backup…", 10.5f, Color.rgb(153, 183, 169), false).apply {
            setPadding(0, dp(10), 0, dp(8))
        })
        backupExecutor.execute {
            val directory = backupDirectory()
            if (!directory.exists()) directory.mkdirs()
            // Migrate legacy *_before_install_* and before_restore_* names in-place.
            // This keeps all archives in the single RyuzaBackups directory and makes every
            // visible archive start with Backup_.
            directory.listFiles { file -> file.isFile && file.extension.equals("zip", true) }
                .orEmpty().filter { !it.name.startsWith("Backup_", ignoreCase = true) }
                .forEach { legacy ->
                    try { ensureBackupPrefix(legacy) } catch (error: Exception) {
                        Log.w("RyuzaBackup", "Unable to normalize backup name ${legacy.name}", error)
                    }
                }
            val files = directory.listFiles { file -> file.isFile && file.extension.equals("zip", true) }
                .orEmpty().sortedByDescending { it.lastModified() }
            val results = files.map { file -> Triple(file, readBackupZipManifest(file, true)?.takeIf { isRestorableBackup(it) }, file.length()) }
                .sortedBy { (file, _, _) -> isLegacyFullBackup(file) }
            mainHandler.post {
                if (generation != backupListGeneration || backupListContainer !== host || isFinishing || isDestroyed) return@post
                host.removeAllViews()
                val valid = results.count { it.second != null }
                val totalBytes = results.sumOf { it.third }
                val skinCount = results.count { !isLegacyFullBackup(it.first) }
                backupSummaryText?.text = "$skinCount backup skin • $valid arsip valid • ${formatBytes(totalBytes)} digunakan"
                if (results.isEmpty()) {
                    val empty = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = Gravity.CENTER
                        setPadding(dp(12), dp(22), dp(12), dp(20))
                    }
                    empty.addView(TextView(this).apply { text = "▣"; textSize = 31f; gravity = Gravity.CENTER; setTextColor(gamingAccent) })
                    empty.addView(label("Belum ada backup", 14f, Color.WHITE, true).apply { gravity = Gravity.CENTER; setPadding(0, dp(8), 0, dp(3)) })
                    empty.addView(label("Pasang skin terlebih dahulu. Jika ada asset lama yang cocok, backup akan muncul otomatis di sini.", 9.5f, Color.rgb(153, 183, 169), false).apply { gravity = Gravity.CENTER; textAlignment = View.TEXT_ALIGNMENT_CENTER })
                    host.addView(empty)
                    return@post
                }
                if (skinCount == 0) {
                    host.addView(label("Belum ada backup skin otomatis. Pasang skin untuk membuat backup dari asset yang cocok.", 10.5f, Color.rgb(153, 183, 169), false), params(top = 8))
                }
                var legacyHeaderAdded = false
                results.forEach { (file, manifest, archiveSize) ->
                    val legacy = isLegacyFullBackup(file)
                    if (legacy && !legacyHeaderAdded) {
                        host.addView(sectionTitle("ARSIP LAMA / MANUAL"), params(top = 18))
                        legacyHeaderAdded = true
                    }
                    val rowCard = LinearLayout(this).apply {
                        orientation = LinearLayout.VERTICAL
                        setPadding(dp(12), dp(12), dp(12), dp(12))
                        background = rounded(Color.rgb(16, 32, 30), 16).apply { setStroke(dp(1), if (manifest != null) gamingAccent else Color.rgb(126, 65, 77)) }
                    }
                    val titleRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                    val titleColumn = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
                    val displayName = if (legacy) file.nameWithoutExtension.replace('_', ' ') else
                        prefs.getString("backup_skin_name_${file.name}", null)
                            ?: file.nameWithoutExtension.removePrefix("Backup_").replace('_', ' ')
                    if (!legacy) matchedCatalogSkin(displayName)?.let { match -> titleColumn.addView(label(if(match.second) "SKIN TERDETEKSI" else "REFERENSI HERO",8f,gamingAccent,true)) }
                    titleColumn.addView(label(displayName, 13f, Color.WHITE, true).apply { maxLines = 2 })
                    titleColumn.addView(label(if (legacy) "ARSIP VERSI LAMA" else "BACKUP SKIN • ${file.name}", 8f, Color.rgb(153, 183, 169), false).apply { maxLines = 2; setPadding(0, dp(3), 0, 0) })
                    val timestamp = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(file.lastModified()))
                    titleColumn.addView(label(timestamp, 8.5f, Color.rgb(153, 183, 169), false).apply { setPadding(0, dp(3), 0, 0) })
                    titleRow.addView(titleColumn, LinearLayout.LayoutParams(0, -2, 1f))
                    if(!legacy) addSmartPoster(titleRow,displayName,46)
                    titleRow.addView(pill(if (manifest != null) "TERVERIFIKASI" else "RUSAK / TIDAK VALID",
                        if (manifest != null) Color.rgb(25, 41, 39) else Color.rgb(77, 41, 52),
                        if (manifest != null) Color.rgb(137, 235, 194) else Color.rgb(255, 161, 170)))
                    rowCard.addView(titleRow)
                    val meta = if (manifest != null) "${manifest.entryCount} file • ${formatBytes(manifest.totalUncompressedBytes)} isi • ${formatBytes(archiveSize)} ZIP" else "${formatBytes(archiveSize)} • Arsip rusak atau format lama tidak didukung"
                    rowCard.addView(label(meta, 9f, Color.rgb(220, 239, 226), false).apply { setPadding(0, dp(9), 0, dp(8)) })
                    val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                    val restore = makeSecondaryButton("PULIHKAN") { if (manifest != null) confirmRestoreBackup(file) }
                    restore.isEnabled = manifest != null && !backupOperationInProgress && !isExtracting
                    actions.addView(restore, LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginEnd = dp(6) })
                    val delete = makeSecondaryButton("HAPUS") { confirmDeleteBackup(file) }.apply { isEnabled = !backupOperationInProgress && !isExtracting }
                    actions.addView(delete, LinearLayout.LayoutParams(0, dp(42), 1f).apply { marginStart = dp(6) })
                    rowCard.addView(actions)
                    rowCard.addView(makeSecondaryButton("Ekspor salinan ZIP  ↗") { requestBackupExport(file) }.apply { isEnabled = manifest != null && !backupOperationInProgress }, params(top = 8))
                    host.addView(rowCard, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(8) })
                    if (selectedPage == 7) revealMotion(rowCard, host.childCount - 1)
                }
            }
        }
    }

    private fun isLegacyFullBackup(file: File): Boolean = file.name.equals("Backup_FullAssets.zip", true) ||
        file.name.equals("Backup_Restore_Safety.zip", true)

    private fun isRestorableBackup(manifest: BackupZipManifest): Boolean =
        manifest.entryCount in 1..100_000 && manifest.totalUncompressedBytes in 0L..(2L * 1024L * 1024L * 1024L) &&
            manifest.entries.keys.all { SkinBackupArchive.livePath(it) != null } &&
            manifest.entries.keys.mapNotNull { SkinBackupArchive.livePath(it) }.map { it.lowercase(Locale.ROOT) }.toSet().size == manifest.entryCount

    private fun confirmRestoreBackup(file: File) {
        if (isExtracting || backupOperationInProgress) return
        val service = extractService
        if (service == null) {
            pendingRestoreBackupName = file.name
            showDynamicIsland("Menghubungkan Shizuku", "Layanan dibutuhkan untuk memulihkan asset", kind = "shizuku")
            checkShizuku()
            return
        }
        val manifest = readBackupZipManifest(file, false)
        if (manifest == null || !isRestorableBackup(manifest)) {
            showDynamicIsland("Backup tidak valid", "Arsip tidak dapat dibaca", kind = "error")
            return
        }
        val dialog=Dialog(this); dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val body=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        backupPopupHeader(body,"RECOVERY / CONFIRM","Pulihkan asset?",prefs.getString("backup_skin_name_${file.name}",null) ?: file.nameWithoutExtension.removePrefix("Backup_").replace('_',' '))
        val summary=card();summary.addView(sectionTitle("ARSIP TERPILIH"));summary.addView(label(file.name,13f,gamingText,true),params(top=5));summary.addView(label("${manifest.entryCount} file  •  ${formatBytes(manifest.totalUncompressedBytes)}",12f,gamingAccent,true),params(top=7));body.addView(summary,params(top=12))
        body.addView(label("File dengan path yang sama akan ditimpa. File lain yang tidak ada di backup tidak dihapus.",12f,gamingText,false),params(top=13))
        body.addView(label("Ryuza memeriksa integritas arsip sebelum memulihkan asset. Tidak membuat ZIP backup tambahan.",11f,gamingMuted,false),params(top=8))
        val footer=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        footer.addView(primaryButton("PULIHKAN ASSET  →") { dialog.dismiss(); startRestoreBackup(file) })
        footer.addView(makeSecondaryButton("BATAL") { dialog.dismiss() },params(top=7))
        motionPopup(dialog,body,footer,heightDp=440)
    }

    private data class RestoreMotion(val dialog: Dialog, val hud: MotionHudView, val title: TextView, val detail: TextView, val close: Button)
    private fun openRestoreMotion(file: File): RestoreMotion {
        restoreProgressDialog?.dismiss()
        val dialog=Dialog(this);dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);dialog.setCancelable(false);dialog.setCanceledOnTouchOutside(false)
        val body=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; gravity=Gravity.CENTER_HORIZONTAL }
        body.addView(sectionTitle("BACKUP VAULT / LIVE RECOVERY"))
        val hud=motionHud("progress","running");body.addView(hud,LinearLayout.LayoutParams(-1,dp(170)))
        val title=label("Memeriksa backup…",19f,gamingText,true).apply { gravity=Gravity.CENTER }
        val detail=label(file.name,12f,gamingMuted,false).apply { gravity=Gravity.CENTER; setLineSpacing(dp(3).toFloat(),1f) }
        body.addView(title,params(top=5));body.addView(detail,params(top=8));body.addView(label("Jangan tutup paksa aplikasi saat proses berjalan.",11f,gamingMuted,false),params(top=15))
        val footer=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        val close=primaryButton("SEDANG MEMPROSES…") { dialog.dismiss() }.apply { isEnabled=false; alpha=.55f };footer.addView(close)
        restoreProgressDialog=dialog;dialog.setOnDismissListener { if(restoreProgressDialog===dialog) restoreProgressDialog=null }
        motionPopup(dialog,body,footer,heightDp=435);return RestoreMotion(dialog,hud,title,detail,close)
    }
    private fun finishRestoreMotion(ui: RestoreMotion, success: Boolean, message: String) {
        if (!ui.dialog.isShowing || isFinishing || isDestroyed) return
        ui.hud.configure("progress",if(success) "success" else "error",if(success)100 else null)
        ui.title.text=if(success) "Asset berhasil dipulihkan" else "Pemulihan gagal"
        ui.detail.text=message;ui.close.text=tr("TUTUP");ui.close.isEnabled=true;ui.close.alpha=1f;ui.dialog.setCancelable(true)
    }

    private fun startRestoreBackup(file: File) {
        if (isExtracting || backupOperationInProgress) return
        val service = extractService ?: run {
            pendingRestoreBackupName = file.name
            checkShizuku()
            return
        }
        backupOperationInProgress = true
        val restoreUi = openRestoreMotion(file)
        backupExecutor.execute {
            try {
                val manifest = readBackupZipManifest(file, true)
                    ?: throw java.io.IOException("Backup gagal diverifikasi. Pemulihan dibatalkan.")
                if (!isRestorableBackup(manifest)) {
                    throw java.io.IOException("Backup berisi path tidak aman atau format lama yang tidak didukung.")
                }
                // restoreBackup already stages and verifies the archive, then keeps rollback
                // files until every replacement succeeds. Do not create another visible ZIP.
                mainHandler.post { if (restoreUi.dialog.isShowing) { restoreUi.title.text="Menyiapkan asset…";restoreUi.detail.text="Arsip lolos verifikasi. Menyiapkan pemulihan melalui Shizuku." } }
                val restoreFd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                val callback = object : IExtractCallback.Stub() {
                    override fun onFileEvent(phase: String, relativePath: String) = Unit
                    override fun onProgress(currentFile: Int, totalFiles: Int, bytesProcessed: Long, totalBytes: Long) {
                        val percent = if (totalBytes > 0L && bytesProcessed >= 0L) ((bytesProcessed * 100L) / totalBytes).toInt().coerceIn(0, 100) else null
                        val detail = if (totalFiles > 0) "$currentFile/$totalFiles file" else formatBytes(bytesProcessed)
                        mainHandler.post {
                            if (restoreUi.dialog.isShowing && !isDestroyed && !isFinishing) {
                                restoreUi.title.text=if(totalFiles>0) "Memulihkan & memverifikasi…" else "Menyiapkan file sementara…"
                                restoreUi.detail.text="$detail  •  ${formatBytes(bytesProcessed.coerceAtLeast(0L))}"
                                restoreUi.hud.configure("progress","running",percent?.coerceAtMost(99))
                                if(!activityInForeground) showDynamicIsland("Memulihkan asset", detail, percent?.coerceAtMost(99), "recovery")
                            }
                        }
                    }
                }
                val result = try {
                    JSONObject(service.restoreBackup(restoreFd, destination, callback))
                } finally {
                    try { restoreFd.close() } catch (_: Exception) { }
                }
                val restoredFiles = result.optInt("restoredFiles", -1)
                val restoredBytes = result.optLong("restoredBytes", -1L)
                val restoredPathsArray = result.optJSONArray("paths")
                val restoredPathSet = restoredPathsArray?.let { paths ->
                    (0 until paths.length()).map { paths.getString(it) }.toSet()
                }.orEmpty()
                if (!result.optBoolean("restored", false) || !result.optBoolean("verified", false) ||
                    restoredFiles != manifest.entryCount || restoredBytes != manifest.totalUncompressedBytes ||
                    restoredPathSet != manifest.entries.keys) {
                    throw java.io.IOException("Layanan tidak mengonfirmasi pemulihan lengkap. File: $restoredFiles/${manifest.entryCount}, ukuran: ${formatBytes(restoredBytes.coerceAtLeast(0L))}, path cocok: ${restoredPathSet.size}/${manifest.entryCount}.")
                }
                mainHandler.post {
                    backupOperationInProgress = false
                    finishRestoreMotion(restoreUi,true,"$restoredFiles file • ${formatBytes(restoredBytes)} dipulihkan dan diverifikasi. Tidak ada arsip tambahan.")
                    showDynamicIsland("Pemulihan berhasil", "$restoredFiles file • ${formatBytes(restoredBytes)} dipulihkan dan diverifikasi", 100, "success", hideAfterMs = 3_500L)
                    markScriptBackupRestored(file.name)
                    addHistory(file.name, "Backup skin dipulihkan dan diverifikasi. Tidak membuat arsip tambahan.")
                    renderBackupList()
                }
            } catch (error: Throwable) {
                mainHandler.post {
                    backupOperationInProgress = false
                    val message = error.message ?: error.javaClass.simpleName
                    finishRestoreMotion(restoreUi,false,message)
                    showDynamicIsland("Pemulihan gagal", message.take(90), kind = "error", hideAfterMs = 5_000L)
                    addError("Restore backup", message)
                    renderBackupList()
                }
            }
        }
    }

    private fun requestBackupExport(file: File) {
        if (isExtracting || backupOperationInProgress) { showDynamicIsland("Proses masih berjalan", "Selesaikan proses sebelum ekspor", kind = "error"); return }
        exportBackupName = file.name
        try {
            startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE); type = "application/zip"
                putExtra(Intent.EXTRA_TITLE, file.name)
            }, exportBackupRequest)
        } catch (error: Exception) {
            exportBackupName = null
            showDynamicIsland("Tidak dapat membuka penyimpanan", error.message.orEmpty(), kind = "error")
        }
    }

    private fun writeBackupExport(name: String, target: Uri) {
        if (isExtracting || backupOperationInProgress) { showDynamicIsland("Ekspor dibatalkan", "Proses lain masih berjalan", kind = "error"); return }
        backupOperationInProgress = true
        showDynamicIsland("Mengekspor backup", name.take(60), kind = "backup")
        backupExecutor.execute {
            val result = runCatching {
                val file = File(backupDirectory(), name).canonicalFile
                if (file.parentFile != backupDirectory().canonicalFile || !file.isFile || readBackupZipManifest(file, true) == null) throw java.io.IOException("Arsip tidak valid atau tidak ditemukan.")
                val expected = file.length()
                val copied = FileInputStream(file).buffered().use { input ->
                    val output = contentResolver.openOutputStream(target, "w") ?: throw java.io.IOException("Tujuan ekspor tidak dapat dibuka.")
                    output.use { input.copyTo(it) }
                }
                if (copied != expected) throw java.io.IOException("Ekspor tidak lengkap.")
                copied
            }
            mainHandler.post {
                backupOperationInProgress = false
                if (!isDestroyed && !isFinishing) {
                    showDynamicIsland(if (result.isSuccess) "Backup diekspor" else "Ekspor gagal", if (result.isSuccess) name.take(60) else (result.exceptionOrNull()?.message.orEmpty() + " Hapus file tujuan jika tidak lengkap.").take(140), kind = if (result.isSuccess) "success" else "error", hideAfterMs = 5_000L)
                    renderBackupList()
                }
            }
        }
    }

    private fun confirmDeleteBackup(file: File) {
        if (isExtracting || backupOperationInProgress) return
        val dialog=Dialog(this);dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val body=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        val hud=backupPopupHeader(body,"BACKUP VAULT / DELETE","Hapus backup?",file.name)
        hud.configure("shield","error")
        body.addView(label("Arsip akan dihapus permanen. Jika skin masih terpasang, salinan asset asli mungkin tidak dapat dibuat kembali.",12f,gamingText,false),params(top=14))
        val footer=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL }
        footer.addView(primaryButton("HAPUS PERMANEN") {
            dialog.dismiss()
            if (!isExtracting && !backupOperationInProgress) {
                backupOperationInProgress=true
                backupExecutor.execute {
                    val deleted=try { file.canonicalFile.parentFile==backupDirectory().canonicalFile && file.delete() } catch (_:Exception) { false }
                    mainHandler.post {
                        backupOperationInProgress=false
                        if(deleted) prefs.edit().remove("backup_skin_name_${file.name}").apply()
                        if(!isFinishing && !isDestroyed) {
                            showDynamicIsland(if(deleted) "Backup dihapus" else "Backup gagal dihapus",file.name.take(65),kind=if(deleted) "success" else "error",hideAfterMs=2800L)
                            renderBackupList()
                        }
                    }
                }
            }
        }.apply { background=rounded(Color.rgb(105,43,48),12);setTextColor(Color.rgb(255,223,224)) })
        footer.addView(makeSecondaryButton("BATAL") { dialog.dismiss() },params(top=7))
        motionPopup(dialog,body,footer,heightDp=350)
    }

    private fun uiLanguage(): String = prefs.getString("ui_language", "en") ?: "en"
    private fun tr(value: String): String = LocalLanguage.text(value, uiLanguage())
    private fun bilingual(id: String, en: String): String = if (uiLanguage() == "en") en else id
    private fun operationBusy(): Boolean = isExtracting || backupOperationInProgress || previewInProgress || downloadScanInProgress || pendingDownloadInstallAfterScan || patchDownloadInProgress || licenseCheckInProgress || storageSetupProbeRunning

    private fun languageControl(onGate: Boolean): View {
        val panel = card()
        panel.addView(sectionTitle(bilingual("BAHASA / LANGUAGE", "LANGUAGE / BAHASA")))
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("en" to "English", "id" to "Bahasa Indonesia").forEach { (code, name) ->
            val button = makeSecondaryButton((if (uiLanguage() == code) "✓ " else "") + name) {
                if (code == uiLanguage()) return@makeSecondaryButton
                if (operationBusy()) { Toast.makeText(this, bilingual("Tunggu proses selesai.", "Wait for the current operation to finish."), Toast.LENGTH_SHORT).show(); return@makeSecondaryButton }
                val prefill = if (onGate) licenseInput?.text?.toString().orEmpty() else ""
                prefs.edit().putString("ui_language", code).apply()
                if (onGate) showLicenseGate(prefill) else recreate()
            }
            row.addView(button, LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(4) })
        }
        panel.addView(row, params(top = 6))
        if (!onGate) panel.addView(label(bilingual("Mengganti bahasa akan membuka ulang aplikasi dan memeriksa lisensi.", "Changing language restarts the app and rechecks your license."), 10f, gamingMuted, false), params(top = 7))
        return panel
    }

    private fun createSettingsPage(): View {
        val content = pageContent()
        addPageHeader(content, "06 / CONTROL PANEL", "Pengaturan", "Atur lisensi, koneksi, dan kenyamanan aplikasi.")

        content.addView(languageControl(false), params(top = 12))
        val accountCard = card().apply {
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(26, 42, 40), Color.rgb(26, 42, 40))).apply {
                cornerRadius = dp(14).toFloat()
                setStroke(dp(1), gamingAccent)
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
        accountCard.addView(label("Serial key disimpan secara terenkripsi di perangkat ini.", 10f, Color.rgb(220, 239, 226), false))
        accountCard.addView(makeSecondaryButton("VERIFIKASI ULANG LISENSI") {
            val serial = readLicenseSecret("serial").orEmpty()
            if (serial.isNotBlank()) verifySerialKey(serial, automatic = true) else showLicenseGate()
        }, params(top = 12))
        // Account is displayed after engine controls.

        val appearanceCard = card()
        appearanceCard.addView(sectionTitle("TAMPILAN"))
        appearanceCard.addView(label("Gaming Command • Neon Forest • animasi ringan.", 11f, Color.rgb(220, 239, 226), false).apply { setPadding(0, dp(10), 0, dp(12)) })
        val hapticRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val hapticLabel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        hapticLabel.addView(label("Getaran tombol", 13f, Color.WHITE, true))
        hapticLabel.addView(label("Respons ringan saat tombol disentuh", 10f, Color.rgb(153, 183, 169), false))
        hapticRow.addView(hapticLabel, LinearLayout.LayoutParams(0, -2, 1f))
        val hapticSwitch = Switch(this).apply {
            isChecked = prefs.getBoolean("haptic_enabled", true)
            thumbTintList = android.content.res.ColorStateList.valueOf(Color.rgb(220, 239, 226))
            trackTintList = android.content.res.ColorStateList.valueOf(gamingAccent)
            setOnCheckedChangeListener { button, checked ->
                prefs.edit().putBoolean("haptic_enabled", checked).apply()
                if (checked) tapFeedback(button)
            }
        }
        hapticRow.addView(hapticSwitch)
        appearanceCard.addView(hapticRow)
        appearanceCard.addView(sectionTitle("CYBER THEME STUDIO"),params(top=16))
        val themeChoices=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        val themeInfo=label("Tema aktif: ${cyberTheme().name}",11f,gamingMuted,false)
        cyberThemes.forEach { theme ->
            val button=makeSecondaryButton(theme.name) {
                if(isExtracting || backupOperationInProgress || previewInProgress || downloadScanInProgress || pendingDownloadInstallAfterScan){Toast.makeText(this,"Tunggu proses selesai.",Toast.LENGTH_SHORT).show();return@makeSecondaryButton}
                prefs.edit().putString("cyber_theme",theme.name).apply();themeInfo.text="Tema dipilih: ${theme.name}. Buka ulang aplikasi untuk menerapkan seluruh tampilan."
            }.apply{setTextColor(theme.accent);background=rounded(theme.surface,12).apply{setStroke(dp(1),theme.border)}}
            themeChoices.addView(button,params(top=5))
        }
        appearanceCard.addView(themeChoices);appearanceCard.addView(themeInfo,params(top=7))
        appearanceCard.addView(sectionTitle("MOTION ENGINE"),params(top=15))
        val qualityDescription=label("",11f,gamingMuted,false)
        val modes=LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL }
        val buttons=mutableListOf<Button>()
        fun refreshMotionMode() {
            val current=motionQuality()
            qualityDescription.text=when(current) { "Lite" -> "Efek HUD statis dan transisi baru minimal."; "Ultra" -> "HUD hingga 60 fps dan partikel sukses."; else -> "HUD 30 fps dan transisi halus." }
            buttons.forEach { b -> val active=b.text.toString()==current;b.background=rounded(if(active)gamingAccent else gamingBg,11).apply { setStroke(dp(1),gamingBorder) };b.setTextColor(if(active)gamingBg else gamingText) }
        }
        listOf("Lite","Smooth","Ultra").forEach { mode -> val b=makeSecondaryButton(mode) { prefs.edit().putString("motion_quality",mode).apply();refreshMotionMode();homeHud?.invalidate();if(!motionEnabled())stopHomeLogoAnimations() };buttons.add(b);modes.addView(b,LinearLayout.LayoutParams(0,dp(44),1f).apply { marginEnd=dp(3) }) }
        appearanceCard.addView(modes,params(top=7));appearanceCard.addView(qualityDescription,params(top=7));refreshMotionMode()
        // Appearance follows account.

        val accessCard = card()
        accessCard.addView(sectionTitle("KONEKSI SHIZUKU"))
        accessCard.addView(label("Hubungkan Shizuku untuk memasang asset ke folder game.", 11f, Color.rgb(220, 239, 226), false).apply { setPadding(0, dp(9), 0, dp(10)) })
        accessCard.addView(makeSecondaryButton("BUKA SHIZUKU DOCTOR") { showGamingDoctor() })
        content.addView(accessCard, params(top = 16))
        content.addView(accountCard, params(top = 12))
        content.addView(appearanceCard, params(top = 12))

        val dynamicBarSettingsCard = card()
        dynamicBarSettingsCard.addView(sectionTitle("DYNAMIC BAR / HUD"))
        settingsDynamicBarStatusText = label(
            if (canUseDynamicBarOverlay()) "Dynamic Bar mengambang aktif. Status proses dapat tampil di atas aplikasi lain." else "Aktifkan izin tampil di atas aplikasi lain agar pill Ryuza dapat terlihat saat kamu berpindah aplikasi.",
            11f, Color.rgb(220, 239, 226), false
        ).apply { setPadding(0, dp(9), 0, dp(10)) }
        dynamicBarSettingsCard.addView(settingsDynamicBarStatusText)
        dynamicBarSettingsCard.addView(makeSecondaryButton("ATUR IZIN DYNAMIC BAR") {
            try {
                startActivityForResult(
                    Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")),
                    dynamicBarOverlayRequest
                )
            } catch (error: Exception) {
                showDynamicIsland("Pengaturan Dynamic Bar gagal dibuka", error.message.orEmpty().take(60), kind = "error", hideAfterMs = 4_000L)
            }
        })
        content.addView(dynamicBarSettingsCard, params(top = 12))

        val storageCard = card()
        storageCard.addView(sectionTitle("LOKASI ASSET"))
        storageCard.addView(label(destination, 10f, Color.WHITE, false).apply { setPadding(0, dp(9), 0, dp(7)) })
        storageCard.addView(label("Ruang tersedia diperiksa sebelum pemasangan.", 10f, Color.rgb(153, 183, 169), false))
        content.addView(storageCard, params(top = 12))

        val supportCard = card()
        supportCard.addView(sectionTitle("TENTANG & DUKUNGAN"))
        supportCard.addView(label("Terima kasih sudah menggunakan Ryuza Official.", 11f, Color.rgb(220, 239, 226), false).apply { setPadding(0, dp(9), 0, dp(10)) })
        supportCard.addView(makeSecondaryButton("♡   Dukung Ryuza Official") { showSupportDialog() })
        supportCard.addView(label("RYUZA OFFICIAL  •  GAMING COMMAND  •  ${BuildConfig.VERSION_NAME}", 9f, Color.rgb(153, 183, 169), true).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(15), 0, 0)
        })
        content.addView(supportCard, params(top = 12))
        return pageScroll(content)
    }

    private fun trackedScripts(): JSONArray = runCatching { JSONArray(prefs.getString("smart_install_records", "[]")) }.getOrDefault(JSONArray())
    private fun recordSuccessfulScript(name:String, backup:String?, paths: Set<String>) {
        val old=trackedScripts()
        val combined = paths.toMutableSet()
        for (i in 0 until old.length()) {
            val item = old.optJSONObject(i) ?: continue
            if (item.optString("name") == name && !item.optBoolean("restored")) {
                val previous = item.optJSONArray("paths") ?: JSONArray()
                for (j in 0 until previous.length()) combined.add(previous.optString(j))
            }
        }
        val updated=JSONArray().put(JSONObject().put("name",name).put("backup",backup.orEmpty()).put("time",System.currentTimeMillis()).put("restored",false).put("paths",JSONArray().apply { combined.forEach { put(it) } }))
        for(i in 0 until old.length()){val item=old.optJSONObject(i)?:continue;if(item.optString("name")!=name && updated.length()<200)updated.put(item)}
        prefs.edit().putString("smart_install_records",updated.toString()).apply()
    }
    private fun markScriptBackupRestored(name:String) { val data=trackedScripts();for(i in 0 until data.length()){val item=data.optJSONObject(i)?:continue;if(item.optString("backup")==name)item.put("restored",true)};prefs.edit().putString("smart_install_records",data.toString()).apply() }
    private fun showInstalledSkinManager() {
        val dialog=Dialog(this);val body=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
        body.addView(sectionTitle("ARSENAL / SESSION HISTORY"));body.addView(label("Installed Skin Manager",22f,gamingText,true),params(top=5));body.addView(label("Catatan pemasangan sejak v2.5.27. Status aktual game belum diperiksa. Restore hanya mengembalikan file dalam backup.",11f,gamingMuted,false),params(top=8))
        val records=trackedScripts()
        if(records.length()==0)body.addView(label("Belum ada catatan baru. Backup versi lama tetap ada di Backup Vault.",12f,gamingMuted,false),params(top=15))
        for(i in 0 until records.length()) {val item=records.optJSONObject(i)?:continue;val name=item.optString("name");val backup=item.optString("backup");val restored=item.optBoolean("restored");val panel=card();val head=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL};val copy=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};copy.addView(label(name,12f,gamingText,true));copy.addView(label(if(restored)"Backup telah dipulihkan" else "Pemasangan terakhir tercatat",10f,gamingMuted,false),params(top=3));head.addView(copy,LinearLayout.LayoutParams(0,-2,1f));addSmartPoster(head,name,48);panel.addView(head);val file=File(backupDirectory(),backup);if(!restored && backup.isNotBlank() && file.isFile)panel.addView(makeSecondaryButton("PULIHKAN BACKUP") {dialog.dismiss();confirmRestoreBackup(file)},params(top=8));body.addView(panel,params(top=9)) }
        val footer=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL};footer.addView(makeSecondaryButton("TUTUP") {dialog.dismiss()});motionPopup(dialog,body,footer,580)
    }
    private fun showGamingMore() {
        val dialog = Dialog(this)
        val panel = card()
        panel.addView(sectionTitle("COMMAND / CONTROL PANEL"))
        panel.addView(label("Utility Hub", 24f, gamingText, true), params(top = 8))
        listOf("Activity Log" to 4, "Komunitas & Tools" to 5, "Pengaturan" to 6).forEach { (title, page) ->
            panel.addView(makeSecondaryButton("$title  →") { dialog.dismiss(); selectPage(page) }, params(top = 8))
        }
        panel.addView(makeSecondaryButton("Installed Skin Manager  →") { dialog.dismiss(); showInstalledSkinManager() },params(top=8))
        panel.addView(primaryButton("ϟ  Shizuku Doctor") { dialog.dismiss(); showGamingDoctor() }, params(top = 12))
        panel.addView(makeSecondaryButton("Tutup") { dialog.dismiss() }, params(top = 8))
        dialog.setContentView(panel)
        presentPremiumDialog(dialog, panel, widthDp = 390, gravity = Gravity.BOTTOM)
    }

    private fun showGamingDoctor() {
        val dialog = Dialog(this)
        val panel = card()
        panel.addView(sectionTitle("ENGINE / LIVE DIAGNOSTICS"))
        panel.addView(label("Shizuku Doctor", 24f, gamingText, true), params(top = 5))
        panel.addView(label("Periksa kondisi aktual client, izin, binder, dan folder assets.", 12f, gamingMuted, false), params(top = 6))
        val radar = motionHud("radar", "idle")
        panel.addView(radar,LinearLayout.LayoutParams(-1,dp(112)))
        val results = label("", 13f, gamingText, false).apply { typeface = Typeface.MONOSPACE; setLineSpacing(dp(4).toFloat(), 1f); setPadding(dp(12), dp(12), dp(12), dp(12)); background = rounded(gamingBg, 12) }
        panel.addView(results, params(top = 12))
        val lastError = diagnosticLastErrorMessage.take(200)
        if (lastError.isNotBlank()) panel.addView(label("Error terakhir: $lastError", 11f, gamingMuted, false), params(top = 8))
        var token = 0
        val test = primaryButton("JALANKAN DIAGNOSTIK") { }
        fun runTest() {
            val request = ++token
            val installed = storageSetupClientInstalled()
            val server = storageSetupServerRunning()
            val permission = storageSetupPermissionGranted()
            val remote = extractService
            val binder = remote?.asBinder()?.isBinderAlive == true
            val prefix = "CLIENT    ${if (installed) "OK" else "FAIL"}\nSERVER    ${if (server) "ONLINE" else "OFFLINE"}\nIZIN      ${if (permission) "GRANTED" else "DENIED"}\nBINDER    ${if (binder) "CONNECTED" else "OFFLINE"}"
            results.text = prefix
            if (!installed || !server || !permission || !binder || remote == null) { results.append("\nASSET     BELUM DIUJI"); radar.configure("radar","error"); return }
            if (isExtracting || backupOperationInProgress) { results.append("\nASSET     TUNGGU PROSES SELESAI"); radar.configure("radar","idle"); return }
            test.isEnabled = false
            radar.configure("radar","running")
            results.append("\nENGINE    TESTING…")
            mainHandler.postDelayed({ if (dialog.isShowing && request == token) { token++; test.isEnabled = true; radar.configure("radar","error"); results.text = "$prefix\nENGINE    TIMEOUT\nASSET     BELUM TERVERIFIKASI" } }, 12_000L)
            Thread({
                val output = try { if (remote.ping()) remote.probeAssetAccess(destination) else "Extractor tidak merespons" } catch (error: Exception) { error.message ?: error.javaClass.simpleName }
                mainHandler.post {
                    if (!dialog.isShowing || request != token || isDestroyed || isFinishing) return@post
                    token++
                    test.isEnabled = true
                    val verified = output == "OK" && remote === extractService && storageSetupPermissionGranted() && storageSetupClientInstalled() && remote.asBinder().isBinderAlive
                    radar.configure("radar",if(verified) "success" else "error")
                    results.text = "$prefix\nASSET     ${if (verified) "READ/WRITE OK" else "GAGAL / BERUBAH"}\n${if (verified) "File uji dibaca dan dihapus." else output.take(220)}"
                }
            }, "ryuza-gaming-doctor").start()
        }
        test.setOnClickListener { runTest() }
        panel.addView(test, params(top = 12))
        panel.addView(makeSecondaryButton("Hubungkan ulang Shizuku") { if (!isExtracting && !backupOperationInProgress) { dialog.dismiss(); reconnectExtractor() } else results.text = tr("Selesaikan proses pemasangan/backup terlebih dahulu.") }, params(top = 8))
        panel.addView(makeSecondaryButton("Buka Shizuku") { openStorageShizukuManager() }, params(top = 8))
        panel.addView(makeSecondaryButton("Salin diagnostik") { val clipboard = getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager; clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Ryuza diagnostics", results.text)); Toast.makeText(this, "Diagnostik disalin", Toast.LENGTH_SHORT).show() }, params(top = 8))
        panel.addView(makeSecondaryButton("Tutup") { dialog.dismiss() }, params(top = 8))
        val scroll = ScrollView(this).apply { addView(panel, ViewGroup.LayoutParams(-1, -2)) }
        dialog.setContentView(scroll)
        presentPremiumDialog(dialog, widthDp = 410, heightPx = minOf(dp(670), (resources.displayMetrics.heightPixels - dp(40)).coerceAtLeast(dp(250))))
        runTest()
    }

    private fun createBottomNavigation(): View {
        val host = FrameLayout(this).apply {
            setBackgroundColor(gamingBg)
            setPadding(dp(12), dp(5), dp(12), dp(9))
        }
        val dock = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(5), dp(6), dp(5), dp(6))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(gamingSurface, gamingBg)).apply {
                cornerRadius = dp(25).toFloat()
                setStroke(dp(1), gamingBorder)
            }
            elevation = dp(10).toFloat()
        }
        navigationScroll = null
        val items = listOf(
            R.drawable.ic_nav_home to "HOME",
            R.drawable.ic_nav_catalog to "SKIN",
            R.drawable.ic_nav_vip to "VIP",
            R.drawable.ic_nav_download to "PASANG",
            R.drawable.ic_nav_backup to "BACKUP",
            R.drawable.ic_nav_settings to "MORE"
        )
        items.forEachIndexed { index, pair ->
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(1), dp(5), dp(1), dp(5))
                isClickable = true
                isFocusable = true
                background = rounded(Color.TRANSPARENT, 15)
                setOnClickListener { tapFeedback(this); if (navigationPageIndices[index] == -1) showGamingMore() else selectPage(navigationPageIndices[index]) }
            }
            val icon = ImageView(this).apply {
                setImageResource(pair.first)
                imageTintList = android.content.res.ColorStateList.valueOf(Color.rgb(153, 183, 169))
                scaleType = ImageView.ScaleType.FIT_CENTER
                contentDescription = pair.second
            }
            item.addView(icon, LinearLayout.LayoutParams(dp(23), dp(23)))
            item.addView(label(pair.second, 10f, Color.rgb(153, 183, 169), true).apply {
                gravity = Gravity.CENTER
                setPadding(0, dp(4), 0, 0)
                letterSpacing = 0.025f
                maxLines = 1
            })
            dock.addView(item, LinearLayout.LayoutParams(0, dp(60), 1f).apply {
                marginStart = dp(1)
                marginEnd = dp(1)
            })
            navItems.add(item)
        }
        host.addView(dock, FrameLayout.LayoutParams(-1, dp(72), Gravity.CENTER))
        navMotionIndicator=View(this).apply { background=rounded(gamingAccent,3); importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO; alpha=0f }
        host.addView(navMotionIndicator,FrameLayout.LayoutParams(dp(26),dp(3),Gravity.BOTTOM or Gravity.LEFT).apply { bottomMargin=dp(1) })
        return host
    }

    private fun selectPage(index: Int) {
        if (index !in pageViews.indices || index == 3) return
        if (index == selectedPage && pageViews.getOrNull(index)?.visibility == View.VISIBLE) {
            if (index == 2) scanDownloadZipFiles()
            if (index == 8) nativeVipPage?.refresh()
            return
        }
        selectedPage = index
        pageViews.forEachIndexed { i, page ->
            page.animate().cancel()
            page.visibility = if (i == index) View.VISIBLE else View.GONE
            page.alpha = 1f; page.translationY = 0f
        }
        val newPage = pageViews[index]
        revealMotion(newPage)
        if (index == 0) homeHud?.invalidate()
        updateNavigationSelection()
        if (index == 0) {
            startHomeLogoAnimations()
            scheduleHomeGreetingUpdate()
        } else {
            stopHomeLogoAnimations()
            mainHandler.removeCallbacks(homeGreetingUpdater)
        }
        if(index == 1 && motionQuality() != "Ultra") renderCatalogList()
        if (index == 2) scanDownloadZipFiles()
        if (index == 8) nativeVipPage?.refresh()
        if (index == 7) {
            renderBackupList()
            mainHandler.postDelayed({
                if (selectedPage == 7 && !isFinishing && !isDestroyed) showBackupPreparationGuide()
            }, 220L)
        }
    }

    private fun updateNavigationSelection() {
        navItems.forEachIndexed { index, item ->
            val selected = navigationPageIndices.getOrNull(index) == selectedPage || (navigationPageIndices.getOrNull(index) == -1 && selectedPage in listOf(4, 5, 6))
            item.background = if (selected) GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(gamingAccent, gamingAccent)).apply {
                cornerRadius = dp(15).toFloat()
                setStroke(dp(1), gamingAccent)
            } else rounded(Color.TRANSPARENT, 15)
            item.animate().cancel()
            item.animate().scaleX(if (selected && motionEnabled()) 1.025f else 1f).scaleY(if (selected && motionEnabled()) 1.025f else 1f)
                .alpha(if (selected) 1f else 0.78f)
                .setDuration(if(motionEnabled()) 180L else 0L).setInterpolator(DecelerateInterpolator()).start()
            val icon = item.getChildAt(0) as? ImageView
            val caption = item.getChildAt(1) as? TextView
            icon?.imageTintList = android.content.res.ColorStateList.valueOf(
                if (selected) gamingBg else Color.rgb(153, 183, 169)
            )
            caption?.setTextColor(if (selected) gamingBg else Color.rgb(153, 183, 169))
            if (selected) navMotionIndicator?.let { indicator ->
                indicator.post {
                    if(navMotionIndicator !== indicator || !indicator.isAttachedToWindow || !(navigationPageIndices.getOrNull(index)==selectedPage || (navigationPageIndices.getOrNull(index)==-1 && selectedPage in listOf(4,5,6)))) return@post
                    val dock=item.parent as? View ?: return@post
                    val target=dock.left+item.left+(item.width-indicator.width)/2f-indicator.left
                    indicator.animate().cancel()
                    if(indicator.alpha==0f || !motionEnabled()) { indicator.translationX=target; indicator.alpha=1f }
                    else indicator.animate().translationX(target).setDuration(330L).setInterpolator(android.view.animation.OvershootInterpolator(0.75f)).start()
                }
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
            setStatus("Pilih file ZIP melalui tombol PILIH FILE ZIP atau daftar Download.", false)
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
        showDynamicIsland("Memeriksa file ZIP", File(zipName).name.take(58), kind = "scan")
        setStatus("Memeriksa folder dan memvalidasi ZIP…", true)
        validatorText.text = tr("Sedang memeriksa struktur arsip, folder, dan file ZIP…")
        Thread {
            var pfd: ParcelFileDescriptor? = null
            try {
                pfd = openZipFileDescriptor(source) ?: throw IllegalStateException("File ZIP tidak dapat dibuka")
                val result = JSONObject(service.scan(pfd))
                    runOnUiThread {
                    renderScan(result)
                    scanButton.isEnabled = true
                    setStatus("ZIP tervalidasi • ${result.optInt("totalFiles")} file asset ditemukan", true)
                    if (!pendingDownloadInstallAfterScan) {
                        showDynamicIsland("ZIP berhasil diperiksa", "${result.optInt("totalFiles")} file asset ditemukan", kind = "success", hideAfterMs = 2_600L)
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
                            folderSummary.text = tr("ZIP Download tervalidasi • menyiapkan pemasangan otomatis…")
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
                    validatorText.text = bilingual("ZIP tidak valid / gagal dibaca: $message", "Invalid or unreadable ZIP: $message")
                    folderSummary.text = tr("Tidak ada folder yang bisa dipilih.")
                    folderContainer.removeAllViews(); extractButton.isEnabled = false
                    addError("Validasi ZIP", message)
                    showDynamicIsland("Validasi ZIP gagal", message.take(76), kind = "error", hideAfterMs = 5_000L)
                    if (isLikelyZipReadError(message)) showZipRepairInstructions(message)
                    else showAnimatedResultPopup(false, "VALIDASI ZIP GAGAL", "Ryuza tidak dapat menyelesaikan pemeriksaan arsip.", message)
                    scanButton.isEnabled = true
                    setStatus("Validasi ZIP gagal", false)
                    if (isExtractorTransportFailure(e)) recoverExtractorService("Layanan extractor berhenti merespons saat memindai ZIP.", true)
                    runPendingShizukuActions()
                }
            } finally { try { pfd?.close() } catch (_: Exception) { } }
        }.start()
    }

    private fun renderScan(result: JSONObject) {
        val total = result.optInt("totalFiles")
        val folders = result.optJSONArray("folders") ?: JSONArray()
        val unknown = result.optInt("unknownSizes")
        validatorText.text = if (total > 0) "✓ ZIP terbaca • ${result.optInt("entries")} item diperiksa • $total file asset ditemukan" else tr("ZIP terbaca, tetapi folder asset yang didukung tidak ditemukan.")
        folderSummary.text = if (total > 0) bilingual("$total file ditemukan • pilih folder yang ingin diekstrak:", "$total files found • choose folders to extract:") else tr("Folder Art, Audio, UI, atau pack gabungan tidak ditemukan.")
        folderContainer.removeAllViews(); selectedFolders.clear()
        for (i in 0 until folders.length()) {
            val item = folders.getJSONObject(i)
            val name = item.getString("name")
            val count = item.optInt("count")
            val bytes = item.optLong("bytes")
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(11), dp(8), dp(11), dp(8)); background = rounded(Color.rgb(21, 37, 35), 13)
            }
            val check = CheckBox(this).apply {
                text = "$name  •  $count file${if (bytes > 0) "  •  ${formatBytes(bytes)}" else ""}"
                textSize = 12f; setTextColor(Color.WHITE); buttonTintList = android.content.res.ColorStateList.valueOf(gamingAccent)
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
        if (unknown > 0) folderSummary.text = folderSummary.text.toString() + "\n" + tr("Sebagian ukuran file tidak tersedia dari metadata ZIP.")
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
        showDynamicIsland("Menyiapkan pemasangan", "Memeriksa konflik file dan ruang penyimpanan", kind = "working")
        storageStatusText.text = "Storage Checker sedang menghitung kebutuhan ruang…"
        val selectedJson = JSONArray().apply { selectedFolders.forEach { put(it) } }.toString()
        Thread {
            var pfd: ParcelFileDescriptor? = null
            try {
                pfd = openZipFileDescriptor(source)
                    ?: throw IllegalStateException("File ZIP tidak dapat dibuka untuk preview")
                val result = JSONObject(service.preview(pfd, destination, selectedJson))
                val sample=result.optJSONArray("allPaths") ?: throw IllegalStateException("Extractor did not return complete asset paths. Reconnect Shizuku.")
                if (sample.length() != result.optInt("files")) throw IllegalStateException("Incomplete asset path list.")
                val paths=(0 until sample.length()).map { sample.optString(it).lowercase(Locale.ROOT) }.toSet()
                val overlap=JSONArray()
                val tracked=trackedScripts()
                for(i in 0 until tracked.length()) {
                    val record=tracked.optJSONObject(i)?:continue
                    if(record.optBoolean("restored") || record.optString("name")==zipName)continue
                    val archive=record.optString("backup")
                    val recorded = record.optJSONArray("paths") ?: JSONArray()
                    val priorPaths = (0 until recorded.length()).map { recorded.optString(it).lowercase(Locale.ROOT) }.toMutableSet()
                    if (archive.isNotBlank()) {
                        val manifest=readBackupZipManifest(File(backupDirectory(),archive),false)
                        if (manifest != null) priorPaths.addAll(manifest.entries.keys.mapNotNull { SkinBackupArchive.livePath(it) }.map { it.lowercase(Locale.ROOT) })
                    }
                    val count=priorPaths.count { it in paths }
                    if(count>0)overlap.put(JSONObject().put("name",record.optString("name")).put("count",count))
                }
                result.put("trackedOverlap",overlap)
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    previewInProgress = false
                    scanButton.isEnabled = true
                    setFolderChecksEnabled(true)
                    extractButton.isEnabled = selectedFolders.isNotEmpty() && !isExtracting
                    val required = result.optLong("requiredBytes")
                    val available = result.optLong("availableBytes")
                    storageStatusText.text = "Kebutuhan: ${formatBytes(required)}  •  Tersedia: ${if (available > 0) formatBytes(available) else "tidak terdeteksi"}"
                    val conflicts = result.optInt("conflicts")
                    if (autoInstallFromDownload && conflicts == 0 && (result.optJSONArray("trackedOverlap")?.length() ?: 0) == 0) {
                        autoInstallFromDownload = false
                        showDynamicIsland("Pemeriksaan selesai", "Menyiapkan proses pemasangan", 100, "success")
                        checkSpaceAndExtract(result, overwriteExisting = true)
                    } else {
                        autoInstallFromDownload = false
                        showDynamicIsland("Preview siap", "${result.optInt("files")} file siap diperiksa sebelum dipasang", 100, "success", hideAfterMs = 2_400L)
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
                    showDynamicIsland("Persiapan gagal", message.take(76), kind = "error", hideAfterMs = 5_000L)
                    setStatus("Preview ekstraksi gagal", false)
                    if (isExtractorTransportFailure(e)) recoverExtractorService("Layanan extractor berhenti merespons saat menyiapkan preview.", true)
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
                setStroke(dp(1), gamingAccent)
            }
            elevation = dp(16).toFloat()
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titleBlock = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        titleBlock.addView(label("TINJAUAN PEMASANGAN", 9f, gamingAccent, true).apply { letterSpacing = 0.13f })
        titleBlock.addView(label("Konfirmasi pemasangan", 21f, Color.WHITE, true).apply { setPadding(0, dp(3), 0, 0) })
        header.addView(titleBlock, LinearLayout.LayoutParams(0, -2, 1f))
        val close = TextView(this).apply {
            text = "×"; textSize = 26f; gravity = Gravity.CENTER
            setTextColor(Color.rgb(211, 216, 238)); background = rounded(Color.rgb(22, 38, 36), 22)
            isClickable = true; isFocusable = true
            setOnClickListener { tapFeedback(this); dialog.dismiss() }
        }
        header.addView(close, LinearLayout.LayoutParams(dp(38), dp(38)))
        panel.addView(header)

        val selectedLabel = selectedFolders.joinToString("  •  ")
        val selectedChip = TextView(this).apply {
            text = "FOLDER TERPILIH   $selectedLabel"
            textSize = 10f; typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.rgb(220, 239, 226)); setPadding(dp(11), dp(10), dp(11), dp(10))
            background = rounded(Color.rgb(24, 40, 38), 13)
        }
        panel.addView(selectedChip, params(top = 13))

        val metrics = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun metric(title: String, value: String, accent: Int): LinearLayout {
            return LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(11), dp(12), dp(8), dp(11))
                background = rounded(Color.rgb(21, 37, 35), 15)
                addView(label(title, 9f, Color.rgb(153, 183, 169), true))
                addView(label(value, 17f, accent, true).apply { setPadding(0, dp(5), 0, 0) })
            }
        }
        metrics.addView(metric("TOTAL FILE", files.toString(), Color.WHITE), LinearLayout.LayoutParams(0, -2, 1f).apply { marginEnd = dp(5) })
        metrics.addView(metric("UKURAN", formatBytes(required), Color.rgb(220, 239, 226)), LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = dp(3); marginEnd = dp(3) })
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
                setColor(Color.rgb(20, 36, 34)); cornerRadius = dp(17).toFloat()
                setStroke(dp(1), Color.rgb(44, 105, 91))
            }
        }
        val storageHead = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val storageIcon = TextView(this).apply {
            text = "◈"; textSize = 20f; gravity = Gravity.CENTER
            setTextColor(Color.rgb(101, 231, 185)); background = rounded(Color.rgb(27, 43, 41), 12)
        }
        storageHead.addView(storageIcon, LinearLayout.LayoutParams(dp(38), dp(38)))
        val storageTitles = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(10), 0, 0, 0) }
        storageTitles.addView(label("PEMERIKSAAN PENYIMPANAN", 9f, Color.rgb(123, 225, 190), true))
        storageTitles.addView(label("Pemeriksaan ruang tujuan", 12f, Color.WHITE, true).apply { setPadding(0, dp(2), 0, 0) })
        storageHead.addView(storageTitles)
        storageCard.addView(storageHead)
        val overwriteFits = available <= 0L || required <= available
        val storageDesc = if (available > 0L) {
            "Butuh ${formatBytes(required)}  •  Tersedia ${formatBytes(available)}"
        } else "Ruang tersedia belum dapat dibaca. Pastikan ruang penyimpanan mencukupi."
        storageCard.addView(label(storageDesc, 11f, Color.rgb(220, 239, 226), false).apply { setPadding(0, dp(10), 0, dp(7)) })
        val storageState = when {
            available <= 0L -> "CEK MANUAL"
            overwriteFits -> "RUANG MENCUKUPI"
            else -> "RUANG TIDAK CUKUP"
        }
        val storageOkay = available > 0L && overwriteFits
        storageCard.addView(pill(storageState,
            if (storageOkay) Color.rgb(31, 86, 70) else Color.rgb(94, 55, 49),
            if (storageOkay) Color.rgb(145, 255, 211) else Color.rgb(255, 193, 161)))
        body.addView(storageCard)

        body.addView(label("FILE YANG AKAN DIPASANG", 9f, gamingAccent, true).apply {
            letterSpacing = 0.1f; setPadding(0, dp(15), 0, dp(7))
        })
        val pathCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(5), dp(12), dp(5))
            background = rounded(Color.rgb(22, 38, 36), 15)
        }
        if (paths.length() == 0) {
            pathCard.addView(label("Tidak ada contoh path tersedia.", 11f, Color.rgb(153, 183, 169), false).apply { setPadding(0, dp(7), 0, dp(7)) })
        } else {
            for (i in 0 until minOf(paths.length(), 10)) {
                val pathRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
                pathRow.addView(label("↳", 13f, gamingAccent, true).apply { setPadding(0, 0, dp(8), 0) })
                pathRow.addView(label(paths.optString(i), 10f, Color.rgb(220, 239, 226), false), LinearLayout.LayoutParams(0, -2, 1f))
                pathCard.addView(pathRow, params(top = 5))
            }
            if (paths.length() > 10) pathCard.addView(label("+ ${paths.length() - 10} file lainnya", 10f, Color.rgb(153, 183, 169), true).apply { setPadding(0, dp(8), 0, dp(6)) })
        }
        body.addView(pathCard)
        val trackedOverlap=result.optJSONArray("trackedOverlap")?:JSONArray()
        if(trackedOverlap.length()>0){
            val warning=card();warning.addView(label("POTENSI KONFLIK SCRIPT",11f,Color.rgb(245,199,112),true))
            for(i in 0 until trackedOverlap.length()){val item=trackedOverlap.optJSONObject(i)?:continue;warning.addView(label("${item.optString("name")} · ${item.optInt("count")} path backup beririsan",11f,gamingText,false),params(top=5))}
            warning.addView(label("Konflik terdeteksi pada daftar path lengkap dan backup tercatat. Pulihkan script sebelumnya sebelum memasang.",10f,gamingMuted,false),params(top=7));body.addView(warning,params(top=12))
        }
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
        body.addView(label("LOKASI PEMASANGAN", 9f, gamingAccent, true).apply { setPadding(0, dp(14), 0, dp(6)) })
        body.addView(label(destination, 10f, Color.rgb(153, 183, 169), false))
        scroll.addView(body)
        panel.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val footer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(12), 0, 0)
        }
        footer.addView(dialogActionButton("BACKUP & PASANG  →", true) {
            tapFeedback(it); dialog.dismiss(); checkSpaceAndExtract(result, overwriteExisting = true)
        }, LinearLayout.LayoutParams(-1, dp(48)))
        footer.addView(label("BATAL", 10f, Color.rgb(153, 183, 169), true).apply {
            gravity = Gravity.CENTER; setPadding(0, dp(12), 0, dp(2)); isClickable = true
            setOnClickListener { tapFeedback(this); dialog.dismiss() }
        })
        panel.addView(footer)

        dialog.setContentView(panel)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.window?.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        dialog.window?.setDimAmount(0.68f)
        val height = minOf((resources.displayMetrics.heightPixels * 0.84f).toInt(), dp(680))
        presentPremiumDialog(dialog, panel, widthDp = 430, heightPx = height, dimAmount = 0.74f, animate = false)
        panel.alpha = 0.94f
        panel.scaleX = 0.97f
        panel.scaleY = 0.97f
        panel.animate().alpha(1f).scaleX(1f).scaleY(1f)
            .setDuration(220).setInterpolator(DecelerateInterpolator()).start()
        setStatus("Preview siap • $files file • ${if (conflicts > 0) "$conflicts konflik ditemukan" else "tidak ada konflik"}", true)
    }

    private fun dialogActionButton(value: String, primary: Boolean, action: (View) -> Unit): Button {
        return Button(this).apply {
            text = tr(value); textSize = 10f; isAllCaps = false; typeface = Typeface.DEFAULT_BOLD
            setTextColor(if (primary) gamingBg else gamingText)
            background = if (primary) GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(gamingAccent, gamingAccent)).apply { cornerRadius = dp(14).toFloat() }
            else GradientDrawable().apply {
                setColor(Color.rgb(27, 43, 41)); cornerRadius = dp(14).toFloat()
                setStroke(dp(1), gamingAccent)
            }
            setPadding(dp(7), dp(5), dp(7), dp(5))
            setOnClickListener { action(this) }
        }
    }


    /**
     * Reads ZIP central-directory metadata. When verifyContents is true, each entry is also
     * streamed and its actual size/CRC is checked. Directory entries are ignored because
     * backups preserve files and their relative paths only.
     */
    private fun readBackupZipManifest(file: File, verifyContents: Boolean): BackupZipManifest? {
        if (!file.isFile || file.length() < 22L) return null
        return try {
            java.util.zip.ZipFile(file).use { archive ->
                val metadata = linkedMapOf<String, BackupZipEntrySignature>()
                var totalBytes = 0L
                val entries = archive.entries()
                val buffer = ByteArray(64 * 1024)
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    if (entry.isDirectory) continue
                    val path = entry.name
                    if (path.isBlank() || path.startsWith("/") || path.contains('\\') ||
                        path.split('/').any { it == ".." || it.isBlank() }) return null
                    if (entry.size < 0L || entry.crc < 0L) return null
                    if (metadata.containsKey(path)) return null
                    if (Long.MAX_VALUE - totalBytes < entry.size) return null

                    if (verifyContents) {
                        val crc = java.util.zip.CRC32()
                        var actualSize = 0L
                        archive.getInputStream(entry).use { input ->
                            while (true) {
                                val read = input.read(buffer)
                                if (read < 0) break
                                if (read == 0) continue
                                crc.update(buffer, 0, read)
                                actualSize += read.toLong()
                            }
                        }
                        if (actualSize != entry.size || crc.value != entry.crc) return null
                    }
                    metadata[path] = BackupZipEntrySignature(entry.size, entry.crc)
                    totalBytes += entry.size
                }
                if (metadata.isEmpty()) null else BackupZipManifest(
                    entryCount = metadata.size,
                    totalUncompressedBytes = totalBytes,
                    entries = metadata
                )
            }
        } catch (_: Exception) {
            null
        }
    }

    /** Ensure every visible archive name starts with Backup_, including archives migrated
     * from earlier builds that used *_before_install_* or before_restore_* names. */
    private fun ensureBackupPrefix(file: File, preferredName: String? = null): File {
        if (file.name.startsWith("Backup_", ignoreCase = true)) return file
        val oldBase = file.name.removeSuffix(".zip")
            .replace(Regex("(?i)^before_restore_"), "")
            .removePrefix("Backup_")
            .replace(Regex("(?i)_before_install_\\d{8}_\\d{6}(?:_\\d+)?$"), "")
            .ifBlank { "Legacy" }
        val preferred = preferredName?.takeIf { it.startsWith("Backup_", true) }
        val preferredTarget = preferred?.let { File(file.parentFile, it) }
        if (preferredTarget != null && preferredTarget.canonicalFile == file.canonicalFile) return file
        if (preferredTarget != null && preferredTarget.exists()) {
            val sourceManifest = readBackupZipManifest(file, verifyContents = true)
            val targetManifest = readBackupZipManifest(preferredTarget, verifyContents = true)
            if (sourceManifest != null && sourceManifest == targetManifest) {
                file.delete()
                return preferredTarget
            }
        }
        val targetFile = if (preferredTarget != null && !preferredTarget.exists()) {
            preferredTarget
        } else {
            val base = "Backup_${oldBase}.zip"
            var candidate = File(file.parentFile, base)
            var suffix = 2
            while (candidate.exists()) candidate = File(file.parentFile, "Backup_${oldBase}_$suffix.zip").also { suffix++ }
            candidate
        }
        return if (file.renameTo(targetFile)) targetFile else file
    }

    /** Same-filesystem atomic rename keeps the old verified archive until commit. */
    private fun commitBackupArchive(temporaryFile: File, finalFile: File): File {
        android.system.Os.rename(temporaryFile.absolutePath, finalFile.absolutePath)
        return finalFile
    }

    /**
     * Requests the Shizuku service to archive only existing files matching entries in the
     * selected script ZIP. The resulting ZIP is streamed into app-private files/RyuzaBackups,
     * then reopened and fully read to verify entry count and CRCs before installation continues.
     */
    private fun createVerifiedScriptBackup(
        service: IExtractService,
        source: Uri,
        selectedJson: String,
        sourceName: String,
        progressListener: (Int, Int, Long, Long) -> Unit
    ): JSONObject {
        val backupDirectory = File(filesDir, "RyuzaBackups")
        if (!backupDirectory.exists() && !backupDirectory.mkdirs()) {
            throw java.io.IOException("Folder backup aplikasi tidak dapat dibuat.")
        }
        if (!backupDirectory.isDirectory || !backupDirectory.canWrite()) {
            throw java.io.IOException("Folder backup aplikasi tidak dapat ditulis.")
        }

        val rawSourceBase = File(sourceName).name.substringBeforeLast('.', File(sourceName).name).ifBlank { "Script" }
        val cleanedSourceBase = rawSourceBase.replace(Regex("[^A-Za-z0-9._-]"), "_")
            .trim('_', '.').take(48).ifBlank { "Script" }
        val preferredName = "Backup_${cleanedSourceBase}.zip"
        var backupFile = File(backupDirectory, preferredName)
        val previousOwner = prefs.getString("backup_skin_name_${backupFile.name}", null)
        if (isLegacyFullBackup(backupFile) || (previousOwner != null && previousOwner != rawSourceBase)) {
            val suffix = MessageDigest.getInstance("SHA-256").digest(rawSourceBase.toByteArray(Charsets.UTF_8))
                .take(8).joinToString("") { "%02x".format(it.toInt() and 0xff) }
            backupFile = File(backupDirectory, "Backup_${cleanedSourceBase}_$suffix.zip")
        }
        // Recover a previous release's interrupted archive replacement, if present.
        val previous = File(backupDirectory, ".${backupFile.name}.previous")
        if (!backupFile.exists() && previous.exists() && !previous.renameTo(backupFile)) {
            throw java.io.IOException("Backup lama tidak dapat dipulihkan; pemasangan dibatalkan.")
        }
        val temporaryFile = File(backupDirectory, ".${backupFile.name}.part")
        if (temporaryFile.exists() && !temporaryFile.delete()) {
            throw java.io.IOException("File backup sementara lama tidak dapat dibersihkan.")
        }

        val sourceFd = openZipFileDescriptor(source)
            ?: throw java.io.IOException("File ZIP tidak dapat dibuka untuk membuat backup.")
        val pipe = try {
            ParcelFileDescriptor.createPipe()
        } catch (error: Exception) {
            try { sourceFd.close() } catch (_: Exception) { }
            throw java.io.IOException("Saluran penyimpanan backup tidak dapat dibuat: ${error.message}", error)
        }
        val pipeReader = pipe[0]
        val pipeWriter = pipe[1]
        val readerError = AtomicReference<Throwable?>(null)
        val readerThread = Thread({
            try {
                ParcelFileDescriptor.AutoCloseInputStream(pipeReader).use { input ->
                    FileOutputStream(temporaryFile).buffered().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            if (read > 0) output.write(buffer, 0, read)
                        }
                        output.flush()
                    }
                }
            } catch (error: Throwable) {
                readerError.set(error)
                try { pipeReader.close() } catch (_: Exception) { }
            }
        }, "ryuza-backup-pipe-reader")

        val callback = object : IExtractCallback.Stub() {
            override fun onFileEvent(phase: String, relativePath: String) {
                appendInstallLog(phase, "Disalin ke backup sementara:", relativePath)
            }
            override fun onProgress(currentFile: Int, totalFiles: Int, bytesProcessed: Long, totalBytes: Long) {
                progressListener.invoke(currentFile, totalFiles, bytesProcessed, totalBytes)
            }
        }

        var serviceResult: JSONObject? = null
        var serviceFailure: Throwable? = null
        try {
            readerThread.start()
            try {
                serviceResult = JSONObject(service.backupExisting(sourceFd, destination, selectedJson, pipeWriter, callback))
            } catch (error: Throwable) {
                serviceFailure = error
            }
        } finally {
            try { sourceFd.close() } catch (_: Exception) { }
            try { pipeWriter.close() } catch (_: Exception) { }
        }

        try {
            readerThread.join(10L * 60L * 1000L)
        } catch (interrupted: InterruptedException) {
            Thread.currentThread().interrupt()
            try { pipeReader.close() } catch (_: Exception) { }
            try { temporaryFile.delete() } catch (_: Exception) { }
            throw java.io.IOException("Proses backup terhenti sebelum selesai.", interrupted)
        }
        if (readerThread.isAlive) {
            try { pipeReader.close() } catch (_: Exception) { }
            try { temporaryFile.delete() } catch (_: Exception) { }
            throw java.io.IOException("Proses penyimpanan backup terlalu lama dan dihentikan demi keamanan.")
        }
        readerError.get()?.let { error ->
            try { temporaryFile.delete() } catch (_: Exception) { }
            throw java.io.IOException("Gagal menyimpan arsip backup: ${error.message ?: error.javaClass.simpleName}", error)
        }
        serviceFailure?.let { error ->
            try { temporaryFile.delete() } catch (_: Exception) { }
            throw java.io.IOException("Layanan Shizuku gagal membuat backup: ${error.message ?: error.javaClass.simpleName}", error)
        }

        val result = serviceResult ?: run {
            try { temporaryFile.delete() } catch (_: Exception) { }
            throw java.io.IOException("Layanan backup tidak mengembalikan hasil.")
        }
        val expectedFiles = result.optInt("files", 0)
        val expectedBytes = result.optLong("bytes", 0L)
        if (!result.optBoolean("verified", false) || !result.has("files") || expectedFiles < 0 || expectedBytes < 0L) {
            temporaryFile.delete()
            throw java.io.IOException("Layanan tidak mengonfirmasi hasil backup. Pemasangan dibatalkan.")
        }
        if (expectedFiles == 0) {
            try { temporaryFile.delete() } catch (_: Exception) { }
            if (expectedBytes != 0L || result.optBoolean("created", false)) {
                throw java.io.IOException("Hasil backup kosong tidak konsisten.")
            }
            return result.put("stored", false).put("backupName", "")
        }
        if (!result.optBoolean("created", false) || !temporaryFile.isFile || temporaryFile.length() <= 0L) {
            try { temporaryFile.delete() } catch (_: Exception) { }
            throw java.io.IOException("Arsip backup kosong atau tidak berhasil dibuat.")
        }

        var mergedFile: File? = null
        try {
            // Re-open every entry to force decompression and CRC validation before touching assets.
            var verifiedEntries = 0
            var verifiedBytes = 0L
            val verifiedPaths = linkedSetOf<String>()
            val verifiedManifestEntries = linkedMapOf<String, BackupZipEntrySignature>()
            val expectedPathsJson = result.optJSONArray("entryPaths") ?: JSONArray()
            val expectedPaths = (0 until expectedPathsJson.length()).map { expectedPathsJson.optString(it) }.toSet()
            java.util.zip.ZipFile(temporaryFile).use { backupZip ->
                val entries = backupZip.entries()
                val buffer = ByteArray(64 * 1024)
                while (entries.hasMoreElements()) {
                    val entry = entries.nextElement()
                    if (entry.isDirectory) continue
                    if (entry.name.startsWith("/") || entry.name.contains('\\') ||
                        entry.name.split('/').any { it == ".." || it.isBlank() }) {
                        throw java.io.IOException("Arsip backup memiliki path yang tidak aman.")
                    }
                    if (!verifiedPaths.add(entry.name)) throw java.io.IOException("Arsip backup memiliki path duplikat: ${entry.name}")
                    val crc = java.util.zip.CRC32()
                    var entryBytes = 0L
                    backupZip.getInputStream(entry).use { input ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            if (read > 0) {
                                crc.update(buffer, 0, read)
                                entryBytes += read.toLong()
                                verifiedBytes += read.toLong()
                            }
                        }
                    }
                    if (entry.size != entryBytes || entry.crc != crc.value) {
                        throw java.io.IOException("Verifikasi ukuran/CRC backup gagal untuk ${entry.name}.")
                    }
                    verifiedManifestEntries[entry.name] = BackupZipEntrySignature(entryBytes, crc.value)
                    appendInstallLog("VERIFY", "CRC backup cocok:", entry.name)
                    verifiedEntries++
                }
            }
            if (verifiedEntries != expectedFiles || verifiedBytes != expectedBytes ||
                expectedPaths.size != expectedFiles || verifiedPaths != expectedPaths) {
                throw java.io.IOException("Verifikasi backup tidak cocok: $verifiedEntries/$expectedFiles file dan struktur path.")
            }
            val newManifest = BackupZipManifest(
                entryCount = verifiedEntries,
                totalUncompressedBytes = verifiedBytes,
                entries = verifiedManifestEntries
            )

            if (!isRestorableBackup(newManifest)) throw java.io.IOException("Path backup tidak dapat dipulihkan dengan aman.")
            // One archive per skin. Never overwrite the first saved version of a path
            // with bytes from a later install. New paths extend that same archive.
            var archiveToCommit = temporaryFile
            var finalManifest = newManifest
            var reused = false
            if (backupFile.exists()) {
                val original = readBackupZipManifest(backupFile, true)
                    ?: throw java.io.IOException("Backup skin lama rusak. Ekspor atau perbaiki arsip sebelum pemasangan ulang.")
                if (!isRestorableBackup(original)) throw java.io.IOException("Format backup lama tidak dapat dipulihkan dengan aman.")
                val firstPaths = original.entries.keys.associateBy { SkinBackupArchive.livePath(it)!!.lowercase(Locale.ROOT) }
                newManifest.entries.keys.forEach { path ->
                    val live = SkinBackupArchive.livePath(path)!!
                    val oldPath = firstPaths[live.lowercase(Locale.ROOT)]
                    if (oldPath != null && SkinBackupArchive.livePath(oldPath) != live) {
                        throw java.io.IOException("Path backup berbeda huruf besar/kecil: $live")
                    }
                }
                val additions = newManifest.entries.filterKeys { SkinBackupArchive.livePath(it)!!.lowercase(Locale.ROOT) !in firstPaths }
                if (additions.isEmpty()) {
                    reused = true
                    finalManifest = original
                } else {
                    val merged = File(backupDirectory, ".${backupFile.name}.merge.part")
                    mergedFile = merged
                    SkinBackupArchive.mergeFirst(backupFile, temporaryFile, merged)
                    val expected = original.entries + additions
                    finalManifest = readBackupZipManifest(merged, true)
                        ?: throw java.io.IOException("Gabungan backup gagal verifikasi CRC.")
                    if (finalManifest.entries != expected || !isRestorableBackup(finalManifest)) {
                        throw java.io.IOException("Gabungan backup tidak cocok dengan daftar file asli.")
                    }
                    archiveToCommit = merged
                }
            }
            val committedBackupFile = if (reused) backupFile else commitBackupArchive(archiveToCommit, backupFile)
            prefs.edit().putString("backup_skin_name_${committedBackupFile.name}", rawSourceBase).apply()
            licensePrefs.edit()
                .putString("last_script_backup_path", committedBackupFile.absolutePath)
                .putString("last_script_backup_name", committedBackupFile.name)
                .putLong("last_script_backup_at", System.currentTimeMillis())
                .apply()
            return result
                .put("stored", true)
                .put("backupName", committedBackupFile.name)
                .put("backupPath", committedBackupFile.absolutePath)
                .put("reusedExisting", reused)
                .put("files", finalManifest.entryCount)
                .put("bytes", finalManifest.totalUncompressedBytes)
                .put("verifiedEntries", finalManifest.entryCount)
                .put("verifiedBytes", finalManifest.totalUncompressedBytes)
        } finally {
            try { temporaryFile.delete() } catch (_: Exception) { }
            try { mergedFile?.delete() } catch (_: Exception) { }
        }
    }

    private fun checkSpaceAndExtract(preview: JSONObject, overwriteExisting: Boolean) {
        if (overwriteExisting && (preview.optJSONArray("trackedOverlap")?.length() ?: 0) > 0) {
            showAnimatedResultPopup(false, bilingual("KONFLIK SCRIPT", "SCRIPT CONFLICT"), bilingual("Pulihkan script sebelumnya sebelum menimpa asset.", "Restore the previous script before overwriting assets."), "Backup Vault")
            return
        }
        val available = preview.optLong("availableBytes")
        val needed = if (overwriteExisting) preview.optLong("requiredBytes")
            else preview.optLong("requiredBytesIfSkipping", preview.optLong("requiredBytes"))
        if (available > 0 && needed > available) {
            setStatus("Ruang penyimpanan tidak mencukupi", false)
            showDynamicIsland(
                "Penyimpanan tidak cukup",
                "Butuh ${formatBytes(needed)} • tersedia ${formatBytes(available)}",
                null,
                "error",
                hideAfterMs = 7_000L
            )
            return
        }
        if (available <= 0) {
            storageStatusText.text = "Peringatan: ruang kosong tidak dapat dibaca oleh sistem. Lanjutkan dengan memastikan penyimpanan mencukupi."
        }
        startExtraction(overwriteExisting)
    }

    /** Build the clean installation sheet based on the reference screenshot, without any hero image. */
    private fun showInstallProgressDialog(fileName: String) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { showInstallProgressDialog(fileName) }
            return
        }
        if (isFinishing || isDestroyed) return
        installProgressDialog?.dismiss()
        mainHandler.removeCallbacks(installLogRender)
        synchronized(installLogLock) {
            installProgressLogLines.clear()
            installLogOmitted = 0L
            installLogRenderQueued = false
            installProgressStartedAt = SystemClock.elapsedRealtime()
            installLogActive = true
        }
        installVisualAnimator?.cancel()
        installVisualAnimator = null
        installVisualPercent = 0
        installVisualTarget = -1
        installCurrentStageIndex = 0
        installProgressFloor = 0

        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setCancelable(false)
        dialog.setCanceledOnTouchOutside(false)

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(18), dp(18), dp(18), dp(16))
            background = GradientDrawable().apply {
                setColor(gamingSurface)
                cornerRadius = dp(22).toFloat()
                setStroke(dp(1), gamingBorder)
            }
            elevation = dp(22).toFloat()
        }

        fun text(value: String, size: Float, color: Int, bold: Boolean = false): TextView = TextView(this).apply {
            this.text = tr(value)
            textSize = size
            setTextColor(color)
            typeface = Typeface.create(if (bold) "sans-serif-medium" else "sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
            includeFontPadding = true
        }
        fun capsule(value: String, backgroundColor: Int, foregroundColor: Int): TextView = TextView(this).apply {
            this.text = tr(value)
            textSize = 9f
            setTextColor(foregroundColor)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            gravity = Gravity.CENTER
            includeFontPadding = false
            letterSpacing = 0.035f
            setPadding(dp(11), dp(7), dp(11), dp(7))
            background = GradientDrawable().apply {
                setColor(backgroundColor)
                cornerRadius = dp(14).toFloat()
                setStroke(dp(1), Color.argb(35, Color.red(foregroundColor), Color.green(foregroundColor), Color.blue(foregroundColor)))
            }
        }

        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val statusBadge = capsule("●  PREPARING", Color.rgb(30, 62, 43), gamingAccent)
        val timerBadge = capsule("◷  0.0s", gamingBg, gamingText)
        installProgressStatusBadge = statusBadge
        installProgressTimerText = timerBadge
        topRow.addView(statusBadge, LinearLayout.LayoutParams(0, -2, 1f).apply { rightMargin = dp(8) })
        topRow.addView(timerBadge)
        panel.addView(topRow, LinearLayout.LayoutParams(-1, -2))

        val fileTitle = text(fileName, 19f, gamingText, true).apply {
            maxLines = 3
            ellipsize = android.text.TextUtils.TruncateAt.END
            setPadding(dp(2), dp(13), dp(2), 0)
        }
        installProgressFileTitle = fileTitle
        panel.addView(fileTitle, LinearLayout.LayoutParams(-1, -2))
        panel.addView(text("LIVE INSTALL CONSOLE  /  SHIZUKU", 9f, Color.rgb(153, 183, 169), true).apply {
            letterSpacing = 0.095f
            setPadding(dp(2), dp(3), dp(2), dp(14))
        }, LinearLayout.LayoutParams(-1, -2))

        installHud = motionHud("progress","running")
        panel.addView(installHud,LinearLayout.LayoutParams(-1,dp(126)))
        val progressHeading = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val headingColumn = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val headlineView = text("Menyiapkan pemasangan…", 15f, gamingText, true)
        val detailView = text("Memeriksa paket ZIP", 11f, Color.rgb(153, 183, 169), false)
        installProgressHeadline = headlineView
        installProgressDetail = detailView
        headingColumn.addView(headlineView)
        headingColumn.addView(detailView, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(3) })
        val percentView = text("0%", 30f, gamingAccent, true).apply { gravity = Gravity.END or Gravity.CENTER_VERTICAL }
        installProgressPercent = percentView
        progressHeading.addView(headingColumn, LinearLayout.LayoutParams(0, -2, 1f))
        progressHeading.addView(percentView, LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(8) })
        panel.addView(progressHeading, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(2) })

        val installBar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
            isIndeterminate = false
            progressTintList = android.content.res.ColorStateList.valueOf(gamingAccent)
            indeterminateTintList = android.content.res.ColorStateList.valueOf(gamingAccent)
            progressBackgroundTintList = android.content.res.ColorStateList.valueOf(gamingBorder)
        }
        installProgressBar = installBar
        panel.addView(installBar, LinearLayout.LayoutParams(-1, dp(8)).apply { topMargin = dp(12) })

        val logCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = GradientDrawable().apply {
                setColor(gamingBg)
                cornerRadius = dp(18).toFloat()
                setStroke(dp(1), gamingBorder)
            }
        }
        val logHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val lights = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        listOf(Color.rgb(235, 84, 84), Color.rgb(240, 174, 44), Color.rgb(49, 184, 111)).forEach { color ->
            val light = View(this).apply {
                background = GradientDrawable().apply { setColor(color); cornerRadius = dp(8).toFloat() }
                layoutParams = LinearLayout.LayoutParams(dp(9), dp(9)).apply { rightMargin = dp(5) }
            }
            lights.addView(light)
        }
        logHeader.addView(lights)
        logHeader.addView(text("ENGINE LOG", 9f, gamingText, true).apply {
            typeface = Typeface.create("monospace", Typeface.BOLD)
            letterSpacing = 0.08f
            setPadding(dp(7), 0, 0, 0)
        }, LinearLayout.LayoutParams(0, -2, 1f))
        logHeader.addView(capsule("COPY",gamingSurface,gamingAccent).apply {setOnClickListener { val manager=getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager;manager.setPrimaryClip(android.content.ClipData.newPlainText("Ryuza Engine Log",installProgressLogText?.text?.toString().orEmpty()));Toast.makeText(this@MainActivity,"Log disalin",Toast.LENGTH_SHORT).show() }})
        logHeader.addView(capsule("●  SHIZUKU", Color.rgb(30, 62, 43), gamingAccent))
        logCard.addView(logHeader)

        val logTextView = text("", 10.5f, gamingText, false).apply {
            typeface = Typeface.create("monospace", Typeface.NORMAL)
            setLineSpacing(dp(3).toFloat(), 1.02f)
            setPadding(0, dp(12), 0, dp(4))
            gravity = Gravity.TOP or Gravity.START
        }
        installProgressLogText = logTextView
        val logScroll = ScrollView(this).apply {
            isFillViewport = true
            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
            addView(logTextView, ViewGroup.LayoutParams(-1, -2))
        }
        installProgressLogScroll = logScroll
        logCard.addView(logScroll, LinearLayout.LayoutParams(-1, minOf(dp(238), (resources.displayMetrics.heightPixels * .31f).toInt()).coerceAtLeast(dp(120))))
        panel.addView(logCard, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14) })

        val closeButton = Button(this).apply {
            text = tr("TUTUP")
            isAllCaps = false
            textSize = 12f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setTextColor(Color.WHITE)
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.rgb(22, 126, 72), Color.rgb(36, 153, 91))).apply { cornerRadius = dp(18).toFloat() }
            minHeight = dp(46)
            visibility = View.GONE
            setOnClickListener { installProgressDialog?.dismiss() }
        }
        installProgressCloseButton = closeButton
        panel.addView(closeButton, LinearLayout.LayoutParams(-1, dp(46)).apply { topMargin = dp(12) })

        val scroll = ScrollView(this).apply { addView(panel, ViewGroup.LayoutParams(-1, -2)) }
        dialog.setContentView(scroll)
        dialog.setOnDismissListener {
            installProgressTimerRunnable?.let { mainHandler.removeCallbacks(it) }
            installProgressTimerRunnable = null
            if (installProgressDialog === dialog) {
                installVisualAnimator?.cancel()
                installVisualAnimator = null
                synchronized(installLogLock) { installLogActive = false; installLogRenderQueued = false }
                mainHandler.removeCallbacks(installLogRender)
                installProgressDialog = null; installHud = null
            }
        }
        dialog.show()
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            setDimAmount(0.48f)
            attributes = attributes.apply {
                gravity = Gravity.CENTER
                dimAmount = 0.48f
                windowAnimations = android.R.style.Animation_Dialog
            }
            val maxWidth = (resources.displayMetrics.widthPixels - dp(34)).coerceAtLeast(dp(280))
            setLayout(minOf(dp(430), maxWidth), minOf(dp(650), (resources.displayMetrics.heightPixels - dp(38)).coerceAtLeast(dp(250))))
            applyImmersiveToWindow(this)
        }
        revealMotion(panel)

        installProgressDialog = dialog
        appendInstallLog("SCAN", "Membuka arsip:", fileName)
        updateInstallProgress(0, "INITIALIZING", "Menyiapkan pemasangan…", "Memeriksa paket ZIP", 5)
        val timer = object : Runnable {
            override fun run() {
                if (installProgressDialog !== dialog || !dialog.isShowing) return
                val elapsed = ((SystemClock.elapsedRealtime() - installProgressStartedAt) / 1000f).coerceAtLeast(0f)
                installProgressTimerText?.text = "◷  ${String.format(Locale.US, "%.1f", elapsed)}s"
                mainHandler.postDelayed(this, 250L)
            }
        }
        installProgressTimerRunnable = timer
        mainHandler.post(timer)
    }

    // The service sends exact paths, independent of throttled numeric callbacks.
    // Batch terminal redraws, retaining the most recent 300 lines on very large ZIPs.
    private fun appendInstallLog(tag: String, message: String, path: String? = null) {
        synchronized(installLogLock) {
            if (!installLogActive) return
            val elapsed = ((SystemClock.elapsedRealtime() - installProgressStartedAt) / 1000f).coerceAtLeast(0f)
            // Escape control characters so a ZIP filename cannot spoof terminal rows.
            fun safe(value: String) = value.map { if (it.isISOControl()) ' ' else it }.joinToString("")
            val line = InstallLogLine(elapsed, tag.uppercase(Locale.ROOT), safe(tr(message)), path?.let { safe(it) })
            installProgressLogLines.addLast(line)
            while (installProgressLogLines.size > 300) {
                installProgressLogLines.removeFirst()
                installLogOmitted++
            }
            if (!installLogRenderQueued) {
                installLogRenderQueued = true
                mainHandler.postDelayed(installLogRender, 140L)
            }
        }
    }

    private fun renderInstallLog() {
        val snapshot = synchronized(installLogLock) {
            installLogRenderQueued = false
            installProgressLogLines.toList() to installLogOmitted
        }
        if (installProgressDialog?.isShowing != true) return
        val log = SpannableStringBuilder()
        fun colored(value: String, color: Int, bold: Boolean = false) {
            if (value.isEmpty()) return
            val start = log.length
            log.append(value)
            log.setSpan(ForegroundColorSpan(color), start, log.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            if (bold) log.setSpan(StyleSpan(Typeface.BOLD), start, log.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        if (snapshot.second > 0L) colored("… ${snapshot.second} log sebelumnya · 300 terbaru\n", gamingMuted)
        snapshot.first.forEach { line ->
            val accent = when (line.tag) {
                "SCAN" -> Color.rgb(124, 205, 255)
                "BACKUP" -> Color.rgb(198, 167, 255)
                "VERIFY" -> Color.rgb(111, 225, 224)
                "INSTALL", "DONE" -> Color.rgb(142, 235, 112)
                "SKIP" -> Color.rgb(245, 199, 112)
                "ERROR" -> Color.rgb(255, 145, 153)
                else -> gamingText
            }
            colored(String.format(Locale.US, "%05.1fs  ", line.elapsed), gamingMuted)
            colored("[${line.tag}]  ", accent, true)
            colored(line.message, if (line.tag == "ERROR") accent else gamingText)
            line.path?.let { colored("\n  $it", Color.rgb(181, 218, 255)) }
            log.append("\n")
        }
        val scroll = installProgressLogScroll
        val follow = scroll?.canScrollVertically(1) != true
        installProgressLogText?.text = log
        if (follow) scroll?.post { if (installProgressLogScroll === scroll) scroll.fullScroll(View.FOCUS_DOWN) }
    }

    private fun updateInstallProgress(
        stageIndex: Int,
        status: String,
        headline: String,
        detail: String,
        percent: Int,
        logTag: String? = null,
        logMessage: String? = null,
        failed: Boolean = false
    ) {
        val action = Runnable {
            if (installProgressDialog?.isShowing != true) return@Runnable
            val safePercent = maxOf(installProgressFloor, percent.coerceIn(0, 100))
            installProgressFloor = safePercent
            installCurrentStageIndex = stageIndex.coerceIn(0, 3)
            installProgressStatusBadge?.text = when (status) {
                "COMPLETED" -> "●  COMPLETE"
                "FAILED" -> "●  ERROR"
                "BACKUP" -> "●  BACKUP"
                "INITIALIZING" -> "●  SCAN"
                else -> "●  INSTALLING"
            }
            val badgeBg = if (failed) Color.rgb(67, 35, 37) else if (status == "COMPLETED") Color.rgb(30, 62, 43) else Color.rgb(27, 54, 40)
            val badgeFg = if (failed) Color.rgb(255, 150, 155) else gamingAccent
            installProgressStatusBadge?.setTextColor(badgeFg)
            installProgressStatusBadge?.background = GradientDrawable().apply {
                setColor(badgeBg); cornerRadius = dp(14).toFloat(); setStroke(dp(1), Color.argb(35, Color.red(badgeFg), Color.green(badgeFg), Color.blue(badgeFg)))
            }
            installProgressHeadline?.text = tr(headline)
            installProgressDetail?.text = tr(detail)
            val waitingForCounts = !failed && (status == "INITIALIZING" || headline == "Memeriksa asset lama…" || headline == "Menyiapkan ekstraksi…")
            installProgressPercent?.setTextColor(if (failed) Color.rgb(255, 150, 155) else gamingAccent)
            installProgressBar?.isIndeterminate = waitingForCounts
            fun showValue(value: Int) {
                installVisualPercent = value
                installProgressPercent?.text = "$value%"
                installProgressBar?.progress = value
                installHud?.configure("progress", when {
                    failed -> "error"
                    status == "COMPLETED" && value == 100 -> "success"
                    else -> "running"
                }, value)
            }
            if (waitingForCounts) {
                installVisualAnimator?.cancel()
                installVisualTarget = -1
                installProgressPercent?.text = "…"
                installHud?.configure("progress", "running", null)
            } else if (failed || !motionEnabled()) {
                installVisualAnimator?.cancel()
                installVisualTarget = safePercent
                showValue(safePercent)
            } else if (installVisualTarget != safePercent) {
                installVisualAnimator?.cancel()
                installVisualTarget = safePercent
                if (installVisualPercent == safePercent) showValue(safePercent)
                else installVisualAnimator = ValueAnimator.ofInt(installVisualPercent, safePercent).apply {
                    duration = if (status == "COMPLETED") 1050L else 720L
                    interpolator = DecelerateInterpolator()
                    addUpdateListener { animation -> showValue(animation.animatedValue as Int) }
                    start()
                }
            }
            installProgressCloseButton?.visibility = if (failed) View.VISIBLE else View.GONE
            if (logTag != null && logMessage != null) appendInstallLog(logTag, logMessage)
        }
        if (Looper.myLooper() == Looper.getMainLooper()) action.run() else mainHandler.post(action)
    }

    private fun finishInstallProgress(success: Boolean, message: String) {
        installProgressTimerRunnable?.let { mainHandler.removeCallbacks(it) }
        installProgressTimerRunnable = null
        if (success) {
            updateInstallProgress(3, "COMPLETED", "Pemasangan selesai", message, 100, "DONE", message, false)
            val current = installProgressDialog
            if (current != null) mainHandler.postDelayed({
                if (installProgressDialog === current && current.isShowing) current.dismiss()
            }, 3_300L)
        } else {
            updateInstallProgress(installCurrentStageIndex, "FAILED", "Pemasangan gagal", message, installProgressBar?.progress ?: 0, "ERROR", message, true)
        }
    }

    private fun startExtraction(overwriteExisting: Boolean) {
        if (isExtracting || backupOperationInProgress) { setStatus("Proses lain masih berjalan. Ulangi pemasangan setelah selesai.", false); return }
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
        extractionStartedAtMs = System.currentTimeMillis()
        reportDeviceDiagnostic(
            appHealth = "working",
            extractorStatus = "extracting",
            stage = "extract_start",
            message = "Sedang memasang ${File(zipName).name.take(120)}"
        )
        extractButton.isEnabled = false
        scanButton.isEnabled = false
        setFolderChecksEnabled(false)
        progressBar.progress = 0
        progressText.text = tr("Menyiapkan ekstraksi…")
        hideDynamicIsland()
        showInstallProgressDialog(File(zipName).name)
        setStatus(if (overwriteExisting) "Backup file lama akan dibuat terlebih dahulu, lalu script dipasang…" else "Script dipasang tanpa menimpa file lama…", true)
        tapFeedback(extractButton)
        val selectedJson = JSONArray().apply { selectedFolders.forEach { put(it) } }.toString()
        Thread {
            var countPfd: ParcelFileDescriptor? = null
            var extractPfd: ParcelFileDescriptor? = null
            var backupStageActive = false
            try {
                countPfd = openZipFileDescriptor(source)
                    ?: throw IllegalStateException("File ZIP tidak dapat dibuka untuk validasi")
                extractPfd = openZipFileDescriptor(source)
                    ?: throw IllegalStateException("File ZIP tidak dapat dibuka untuk ekstraksi")

                var backupSummary: JSONObject? = null
                if (overwriteExisting) {
                    backupStageActive = true
                    runOnUiThread {
                        progressText.text = tr("Memeriksa file lama yang akan ditimpa…")
                        updateInstallProgress(1, "BACKUP", "Memeriksa asset lama…", "Mencocokkan path ZIP dengan folder assets", 5, "SCAN", "Mencocokkan path ZIP dengan asset lama", false)
                    }
                    var lastBackupUiAt = 0L
                    val backupSummaryResult = createVerifiedScriptBackup(
                        service = service,
                        source = source,
                        selectedJson = selectedJson,
                        sourceName = zipName
                    ) { currentFile, totalFiles, bytesProcessed, totalBytes ->
                        val now = SystemClock.elapsedRealtime()
                        if (now - lastBackupUiAt < 150L) return@createVerifiedScriptBackup
                        lastBackupUiAt = now
                        val percent = when {
                            totalBytes > 0L -> ((bytesProcessed * 100.0) / totalBytes).toInt().coerceIn(0, 99)
                            totalFiles > 0 -> ((currentFile * 100f) / totalFiles).toInt().coerceIn(0, 99)
                            else -> 0
                        }
                        runOnUiThread {
                            if (isFinishing || isDestroyed) return@runOnUiThread
                            val detail = if (totalBytes > 0L) "${formatBytes(bytesProcessed)} / ${formatBytes(totalBytes)}" else "$currentFile / $totalFiles file"
                            progressBar.progress = percent
                            progressText.text = bilingual("Backup asset lama • $detail", "Backing up original assets • $detail")
                            val overall = (5 + (percent * 0.20f)).toInt().coerceIn(5, 25)
                            updateInstallProgress(1, "BACKUP", "Mencadangkan asset lama…", "$currentFile / $totalFiles file  ·  $detail", overall)
                        }
                    }
                    backupSummary = backupSummaryResult
                    backupStageActive = false
                    if (backupSummaryResult.optInt("files", 0) > 0 && backupSummaryResult.optBoolean("stored", false)) {
                        val backedFiles = backupSummaryResult.optInt("files")
                        val backupSize = formatBytes(backupSummaryResult.optLong("bytes"))
                        val backupName = backupSummaryResult.optString("backupName")
                        runOnUiThread {
                            if (!isFinishing && !isDestroyed) {
                                val backupDetail = if (backupSummaryResult.optBoolean("reusedExisting", false)) {
                                    "$backedFiles file  ·  Backup pertama dipertahankan"
                                } else {
                                    "$backedFiles file  ·  $backupSize tersimpan dan terverifikasi"
                                }
                                updateInstallProgress(1, "BACKUP", "Arsip backup terverifikasi", backupDetail, 25, "DONE", "$backupDetail · $backupName", false)
                            }
                        }
                        Log.i("RyuzaBackup", "Verified backup saved: $backupName ($backedFiles files, $backupSize)")
                    } else {
                        runOnUiThread {
                            if (!isFinishing && !isDestroyed) {
                                updateInstallProgress(1, "BACKUP", "Tidak ada asset lama yang ditimpa", "Backup tidak diperlukan; pemasangan aman dilanjutkan", 25, "BACKUP", "No matching old assets found; backup skipped", false)
                            }
                        }
                    }
                }

                val installedPaths = java.util.Collections.synchronizedSet(linkedSetOf<String>())
                var lastUiUpdate = 0L
                val callback = object : IExtractCallback.Stub() {
                    override fun onFileEvent(phase: String, relativePath: String) {
                        if (phase == "INSTALL") installedPaths.add(relativePath)
                        val action = when (phase) {
                            "SCAN" -> "Asset diperiksa:"
                            "INSTALL" -> "Asset dipasang:"
                            "SKIP" -> "Asset dilewati:"
                            else -> "Asset diproses:"
                        }
                        appendInstallLog(phase, action, relativePath)
                    }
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
                            progressText.text = bilingual("$percent%  •  $currentFile / $totalFiles file  •  $byteDetail diproses", "$percent%  •  $currentFile / $totalFiles files  •  $byteDetail processed")
                            val overallPercent = (25 + (percent * 0.70f)).toInt().coerceIn(25, 95)
                            val step = 2
                            val stageTitle = "Memproses file asset…"
                            updateInstallProgress(
                                step,
                                "INJECTING",
                                stageTitle,
                                "$currentFile / $totalFiles file  ·  $byteDetail",
                                overallPercent,
                                null,
                                null,
                                false
                            )
                        }
                    }
                }
                if (!overwriteExisting) updateInstallProgress(1, "BACKUP", "Backup dilewati", "Mode tidak menimpa file lama", 25, "BACKUP", "Backup tidak diperlukan untuk mode ini", false)
                updateInstallProgress(2, "INJECTING", "Menyiapkan ekstraksi…", "Engine memeriksa isi ZIP sebelum menulis file", 25, "INSTALL", "Extractor mulai memproses ZIP", false)
                // The service return is the authoritative completion signal. Avoid walking the entire
                // existing assets tree here: large installations can make that second scan look frozen at 100%.
                val finalResult = service.extract(countPfd!!, extractPfd!!, destination, selectedJson, overwriteExisting, callback)
                val backupNameForHistory = backupSummary?.takeIf { it.optBoolean("stored", false) }
                    ?.optString("backupName")?.takeIf { it.isNotBlank() }
                val historyResult = if (backupNameForHistory != null) "$finalResult Backup: $backupNameForHistory (terverifikasi di files/RyuzaBackups)." else finalResult
                // Fire-and-forget audit event: monitoring must never delay or fail the installation.
                queueScriptInstallEvent(zipName)
                diagnosticLastExtractDurationMs = (System.currentTimeMillis() - extractionStartedAtMs).coerceAtLeast(0L)
                reportDeviceDiagnostic(
                    appHealth = "ok",
                    extractorStatus = "ready",
                    stage = "extract_success",
                    message = "Pemasangan ${File(zipName).name.take(120)} berhasil."
                )
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    progressBar.progress = 100
                    progressText.text = "100% • $historyResult"
                    finishInstallProgress(true, if (backupNameForHistory != null) "${File(zipName).name} berhasil dipasang. Backup: $backupNameForHistory" else "${File(zipName).name} berhasil dipasang oleh extractor.")
                    setStatus("Ekstraksi selesai", true)
                    recordSuccessfulScript(zipName, backupNameForHistory, synchronized(installedPaths) { installedPaths.toSet() })
                    addHistory(zipName, historyResult)
                    if (selectedPage == 7) renderBackupList()
                    showFinishedNotification("Ekstraksi selesai", if (backupNameForHistory != null) "$zipName berhasil dipasang. Backup tersimpan: $backupNameForHistory" else "$zipName berhasil diproses.")
                    isExtracting = false
                    scanButton.isEnabled = true
                    setFolderChecksEnabled(true)
                    extractButton.isEnabled = selectedFolders.isNotEmpty()
                    runPendingShizukuActions()
                }
            } catch (e: Exception) {
                val message = e.message ?: e.javaClass.simpleName.ifBlank { "Kesalahan tidak diketahui" }
                diagnosticLastExtractDurationMs = (System.currentTimeMillis() - extractionStartedAtMs).coerceAtLeast(0L)
                reportDeviceDiagnostic(
                    appHealth = "error",
                    extractorStatus = if (isExtractorTransportFailure(e)) "offline" else "error",
                    stage = if (backupStageActive) "backup_failed" else "extract_failed",
                    message = message,
                    errorTitle = if (backupStageActive) "Backup sebelum pemasangan" else "Ekstraksi ZIP",
                    isError = true
                )
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    progressText.text = bilingual("Ekstraksi gagal: $message", "Extraction failed: $message")
                    if (selectedPage == 7) renderBackupList()
                    finishInstallProgress(false, if (backupStageActive) "Backup gagal. Script baru tidak dipasang. $message" else message)
                    setStatus(if (backupStageActive) "Backup gagal • script tidak dipasang" else "Ekstraksi gagal", false)
                    if (backupStageActive) addError("Backup sebelum pemasangan", message)
                    if (isExtractorTransportFailure(e)) recoverExtractorService(
                        if (backupStageActive) "Layanan extractor terputus saat membuat backup. Tidak ada script baru yang dipasang." else "Layanan extractor terputus saat ekstraksi. Periksa folder assets sebelum mencoba ulang.",
                        true
                    )
                    if (!backupStageActive) addError("Ekstraksi", message)
                    if (!isLikelyZipReadError(message)) showFinishedNotification(
                        if (backupStageActive) "Backup gagal • script belum dipasang" else "Ekstraksi gagal",
                        message
                    )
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
        if (isExtracting || backupOperationInProgress || previewInProgress) { showDynamicIsland("Proses masih berjalan", "Selesaikan proses sebelum memilih ZIP lain", kind = "error"); return }
        startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE); type = "*/*"
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("application/zip", "application/octet-stream", "application/x-zip-compressed"))
        }, pickZip)
    }

    @Deprecated("Legacy result callback for broad Android compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == exportBackupRequest) {
            val name = exportBackupName
            exportBackupName = null
            val target = data?.data
            if (resultCode == RESULT_OK && name != null && target != null) writeBackupExport(name, target)
            return
        }
        if (requestCode == dynamicBarOverlayRequest) {
            refreshPermissionOnboardingStatus()
            if (canUseDynamicBarOverlay()) {
                showDynamicIsland("Dynamic Bar diaktifkan", "Status Ryuza dapat tampil di atas aplikasi", kind = "success", hideAfterMs = 2_800L)
            } else {
                showDynamicIsland("Izin Dynamic Bar belum aktif", "Kamu masih bisa memakai pill di dalam Ryuza", kind = "error", hideAfterMs = 3_500L)
            }
            return
        }
        if (requestCode == pickZip && resultCode == RESULT_OK && data?.data != null) {
            scannerDownloadZipPath = null
            zipUri = data.data
            try { contentResolver.takePersistableUriPermission(data.data!!, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) { }
            zipName = queryDisplayName(data.data!!) ?: data.data!!.lastPathSegment ?: "File ZIP"
            zipNameText.text = zipName
            selectedFolders.clear(); folderContainer.removeAllViews()
            folderSummary.text = tr("ZIP dipilih • pemeriksaan otomatis dimulai…")
            validatorText.text = tr("Menunggu hasil validasi…")
            pendingDownloadInstallAfterScan = true
            autoInstallFromDownload = true
            showDynamicIsland("File dipilih", "Memeriksa ${File(zipName).name.take(48)}", kind = "scan")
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

    private fun isExtractorTransportFailure(error: Throwable): Boolean {
        val type = error.javaClass.name.lowercase(Locale.ROOT)
        val message = (error.message ?: "").lowercase(Locale.ROOT)
        return type.contains("deadobject") || type.contains("remoteexception") ||
            message.contains("binder has died") || message.contains("dead object") ||
            message.contains("transaction failed") || message.contains("service not responding") ||
            message.contains("extractor tidak merespons") || message.contains("binder transaction")
    }

    private fun runPendingShizukuActions() {
        when {
            pendingRestoreBackupName != null -> {
                val backupName = pendingRestoreBackupName
                pendingRestoreBackupName = null
                val backupFile = backupDirectory().listFiles()?.firstOrNull { it.isFile && it.name == backupName }
                if (backupFile != null) confirmRestoreBackup(backupFile)
                else showDynamicIsland("Backup tidak ditemukan", "Muat ulang daftar backup dan coba lagi", kind = "error")
            }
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

    private fun verifyExtractorHealth(remote: IExtractService) {
        if (extractorHealthCheckInProgress) return
        extractorHealthCheckInProgress = true
        val token = ++extractorHealthCheckToken
        extractorHealthTimeout?.let { mainHandler.removeCallbacks(it) }
        val timeout = Runnable {
            if (token == extractorHealthCheckToken && extractorHealthCheckInProgress) {
                extractorHealthCheckInProgress = false
                recoverExtractorService("Layanan extractor tidak merespons pemeriksaan kesehatan selama 8 detik.", allowAutoRetry = true)
            }
        }
        extractorHealthTimeout = timeout
        mainHandler.postDelayed(timeout, 8_000L)

        try {
            extractorHealthExecutor.execute {
                val healthy = try {
                    remote.asBinder().isBinderAlive && remote.ping() && remote.asBinder().isBinderAlive
                } catch (error: Exception) {
                    Log.w("RyuzaShizuku", "Extractor health check failed", error)
                    false
                }
                mainHandler.post {
                    if (token != extractorHealthCheckToken || isFinishing || isDestroyed) return@post
                    extractorHealthTimeout?.let { mainHandler.removeCallbacks(it) }
                    extractorHealthTimeout = null
                    extractorHealthCheckInProgress = false
                    if (healthy && extractService === remote && remote.asBinder().isBinderAlive) {
                        extractorReconnectAttempts = 0
                        extractorReconnectScheduled = false
                        reportDeviceDiagnostic(
                            appHealth = "ok",
                            extractorStatus = "ready",
                            stage = "extractor_health_ok",
                            message = "Shizuku dan layanan extractor merespons."
                        )
                        setStatus("Shizuku aktif • layanan extractor siap", true)
                        showDynamicIsland("Extractor siap", "Shizuku terhubung dan merespons", kind = "success", hideAfterMs = 2_500L)
                        restoreScannerControls()
                        if (storageSetupActive) {
                            probeStorageSetup(remote, continueAfter = false)
                        } else if (storageSetupApproved && licenseVerified && !permissionOnboardingActive) {
                            runPendingShizukuActions()
                        }
                    } else {
                        recoverExtractorService("Layanan extractor terhubung tetapi tidak merespons. Ryuza akan mencoba menghubungkan ulang.", allowAutoRetry = true)
                    }
                }
            }
        } catch (error: Exception) {
            extractorHealthCheckInProgress = false
            recoverExtractorService("Pemeriksaan layanan extractor gagal: ${error.message ?: error.javaClass.simpleName}", allowAutoRetry = true)
        }
    }

    private fun recoverExtractorService(reason: String, allowAutoRetry: Boolean) {
        if (extractorReconnectScheduled) return
        reportDeviceDiagnostic(
            appHealth = "error",
            extractorStatus = "recovering",
            stage = "extractor_recovery",
            message = reason,
            errorTitle = "Layanan Extractor",
            isError = true
        )
        extractorHealthCheckToken++
        extractorHealthCheckInProgress = false
        extractorHealthTimeout?.let { mainHandler.removeCallbacks(it) }
        extractorHealthTimeout = null
        mainHandler.removeCallbacks(bindTimeout)
        extractService = null
        isBinding = false
        permissionRequestInFlight = false
        setStatus("$reason Mengatur ulang layanan…", false)
        showDynamicIsland("Memulihkan extractor", reason.take(70), kind = "recovery")
        restoreScannerControls()

        val shizukuReadyForRetry = try {
            Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (_: Exception) { false }
        val canRetry = allowAutoRetry && !isFinishing && !isDestroyed &&
            extractorReconnectAttempts < 3 && shizukuReadyForRetry
        val attempt = if (canRetry) {
            extractorReconnectAttempts++
            extractorReconnectScheduled = true
            extractorReconnectAttempts
        } else 0

        // Mark the recovery before unbinding so the expected disconnect callback
        // cannot start a second, competing reconnect sequence.
        try { Shizuku.unbindUserService(serviceArgs, serviceConnection, true) } catch (error: Exception) {
            Log.w("RyuzaShizuku", "Unable to remove stale extractor", error)
        }

        if (canRetry) {
            setStatus("Layanan extractor bermasalah • mencoba ulang ($attempt/3)…", true)
            showDynamicIsland("Mencoba ulang extractor", "Percobaan $attempt dari 3", kind = "recovery")
            mainHandler.postDelayed({
                extractorReconnectScheduled = false
                if (!isFinishing && !isDestroyed && Shizuku.pingBinder()) bindExtractService()
                else setStatus("Server Shizuku terputus. Aktifkan kembali Shizuku lalu tekan HUBUNGKAN ULANG.", false)
            }, 1_800L)
        } else {
            extractorReconnectScheduled = false
            setStatus("$reason Tekan HUBUNGKAN ULANG atau periksa izin Ryuza di Shizuku.", false)
        }
    }

    private fun reconnectExtractor() {
        if (isExtracting || backupOperationInProgress) { setStatus("Tunggu pemasangan atau backup selesai sebelum reconnect.", false); return }
        extractorReconnectAttempts = 0
        extractorReconnectScheduled = false
        if (!Shizuku.pingBinder()) {
            extractService = null
            isBinding = false
            setStatus("Server Shizuku belum aktif. Jalankan Shizuku, lalu tekan HUBUNGKAN ULANG.", false)
            checkShizuku()
            return
        }
        extractorHealthCheckToken++
        extractorHealthCheckInProgress = false
        extractorHealthTimeout?.let { mainHandler.removeCallbacks(it) }
        extractorHealthTimeout = null
        extractService = null
        isBinding = false
        mainHandler.removeCallbacks(bindTimeout)
        val hasPermission = try {
            Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        } catch (_: Exception) { false }
        extractorReconnectScheduled = hasPermission
        try { Shizuku.unbindUserService(serviceArgs, serviceConnection, true) } catch (_: Exception) { }
        setStatus("Membersihkan layanan extractor lama dan membuat koneksi baru…", true)
        if (hasPermission) {
            mainHandler.postDelayed({
                extractorReconnectScheduled = false
                if (!isFinishing && !isDestroyed) bindExtractService()
            }, 1_500L)
        } else {
            extractorReconnectScheduled = false
            checkShizuku()
        }
    }

    private fun showShizukuSetupDialog() {
        if (shizukuSetupPromptShownThisLaunch || shizukuSetupDialog?.isShowing == true || isFinishing || isDestroyed) return
        shizukuSetupPromptShownThisLaunch = true
        val dialog = AlertDialog.Builder(this)
            .setTitle("Shizuku belum aktif")
            .setMessage(
                "Ryuza membutuhkan Shizuku untuk membaca ZIP dan memasang asset ke folder Mobile Legends.\n\n" +
                    "1. Buka aplikasi Shizuku.\n" +
                    "2. Mulai server Shizuku melalui Wireless debugging atau ADB.\n" +
                    "3. Kembali ke Ryuza. Izin aplikasi akan diminta otomatis."
            )
            .setPositiveButton("BUKA SHIZUKU", null)
            .setNeutralButton("PANDUAN", null)
            .setNegativeButton("NANTI", null)
            .create()
        shizukuSetupDialog = dialog
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.setOnClickListener {
                try {
                    val launch = packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
                    if (launch != null) startActivity(launch)
                    else openExternalUrl("https://github.com/RikkaApps/Shizuku/releases/latest")
                } catch (_: Exception) {
                    openExternalUrl("https://github.com/RikkaApps/Shizuku/releases/latest")
                }
                dialog.dismiss()
            }
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL)?.setOnClickListener {
                val guideDialog = AlertDialog.Builder(this)
                    .setTitle("Cara mengaktifkan Shizuku")
                    .setMessage(
                        "• Instal dan buka Shizuku.\n" +
                            "• Pilih Mulai melalui Wireless debugging atau ADB.\n" +
                            "• Pastikan notifikasi Shizuku menunjukkan server berjalan.\n" +
                            "• Kembali ke Ryuza; dialog izin akan muncul otomatis.\n\n" +
                            "Ryuza tidak dapat menyalakan server Shizuku sendiri. Server harus dijalankan oleh pengguna melalui Shizuku."
                    )
                    .setPositiveButton("MENGERTI", null)
                    .setNegativeButton("BUKA SHIZUKU") { _, _ ->
                        try {
                            val launch = packageManager.getLaunchIntentForPackage("moe.shizuku.privileged.api")
                            if (launch != null) startActivity(launch) else openExternalUrl("https://github.com/RikkaApps/Shizuku/releases/latest")
                        } catch (_: Exception) { openExternalUrl("https://github.com/RikkaApps/Shizuku/releases/latest") }
                    }
                    .create()
                presentPremiumDialog(guideDialog, widthDp = 360, dimAmount = 0.78f)
            }
        }
        dialog.setOnDismissListener { if (shizukuSetupDialog === dialog) shizukuSetupDialog = null }
        presentPremiumDialog(dialog, widthDp = 380, dimAmount = 0.78f)
    }

    private fun requestPermissionWithTimeout() {
        val generation = ++permissionRequestGeneration
        Shizuku.requestPermission(permissionRequest)
        mainHandler.postDelayed({
            if (generation == permissionRequestGeneration && permissionRequestInFlight && !isDestroyed && !isFinishing) {
                permissionRequestInFlight = false
                setStatus("Izin Shizuku belum dijawab. Buka Shizuku dan izinkan Ryuza.", false)
                restoreScannerControls()
                if (permissionOnboardingActive) refreshPermissionOnboardingStatus()
            }
        }, 30_000L)
    }

    private fun checkShizuku() {
        try {
            if (!Shizuku.pingBinder()) {
                reportDeviceDiagnostic(
                    appHealth = "error", extractorStatus = "offline", stage = "shizuku_offline",
                    message = "Server Shizuku belum tersambung.", errorTitle = "Server Shizuku", isError = true
                )
                extractService = null
                isBinding = false
                permissionRequestInFlight = false
                extractorHealthCheckToken++
                extractorHealthCheckInProgress = false
                extractorHealthTimeout?.let { mainHandler.removeCallbacks(it) }
                extractorHealthTimeout = null
                mainHandler.removeCallbacks(bindTimeout)
                setStatus("Shizuku belum aktif. Buka Shizuku dan mulai server untuk memberi izin ke Ryuza.", false)
                showDynamicIsland("Shizuku belum aktif", "Buka Shizuku dan mulai server", kind = "error", hideAfterMs = 5_000L)
                restoreScannerControls()
                if (activityInForeground) showShizukuSetupDialog()
                return
            }
            val existing = extractService
            if (existing != null && existing.asBinder().isBinderAlive) {
                setStatus("Shizuku aktif • memeriksa layanan extractor…", true)
                verifyExtractorHealth(existing)
                return
            }
            extractService = null
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                bindExtractService()
            } else if (!permissionRequestInFlight) {
                reportDeviceDiagnostic(
                    appHealth = "error", extractorStatus = "error", stage = "shizuku_permission",
                    message = "Izin Shizuku untuk Ryuza belum diberikan.", errorTitle = "Izin Shizuku", isError = true
                )
                val now = SystemClock.elapsedRealtime()
                if (permissionRequestInFlight || now - lastShizukuPermissionRequestAt < 8_000L) return
                permissionRequestInFlight = true
                lastShizukuPermissionRequestAt = now
                setStatus("Shizuku aktif • meminta izin untuk Ryuza Official Script…", true)
                showDynamicIsland("Meminta izin Shizuku", "Pilih Izinkan untuk Ryuza Official Script", kind = "shizuku")
                requestPermissionWithTimeout()
            }
        } catch (e: Exception) {
            permissionRequestInFlight = false
            setStatus("Shizuku belum siap: ${e.message ?: e.javaClass.simpleName}", false)
            restoreScannerControls()
        }
    }

    private fun bindExtractService() {
        val existing = extractService
        if (existing != null && existing.asBinder().isBinderAlive) {
            verifyExtractorHealth(existing)
            return
        }
        if (isBinding || extractorReconnectScheduled) return
        try {
            isBinding = true
            reportDeviceDiagnostic(
                appHealth = "working",
                extractorStatus = "checking",
                stage = "extractor_bind_request",
                message = "Memulai layanan extractor Shizuku."
            )
            setStatus("Shizuku aktif • memulai layanan extractor baru…", true)
            showDynamicIsland("Menghubungkan extractor", "Membuat layanan Shizuku", kind = "shizuku")
            mainHandler.removeCallbacks(bindTimeout)
            Shizuku.bindUserService(serviceArgs, serviceConnection)
            Log.d("RyuzaShizuku", "Requested extractor UserService v39; bind timeout is 30 seconds.")
            mainHandler.postDelayed(bindTimeout, 30_000L)
        } catch (e: Exception) {
            isBinding = false
            mainHandler.removeCallbacks(bindTimeout)
            recoverExtractorService("Gagal memulai layanan extractor Shizuku: ${e.message ?: e.javaClass.simpleName}", allowAutoRetry = true)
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
        if (array.length() == 0) historyContainer.addView(label("Belum ada riwayat pemasangan.", 12f, Color.rgb(153, 183, 169), false).apply { setPadding(0, dp(10), 0, 0) })
        for (i in 0 until array.length()) {
            val item = array.getJSONObject(i)
            val time = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(item.optLong("time")))
            val row=LinearLayout(this).apply {orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL;setPadding(0,dp(8),0,dp(8))}
            val name=item.optString("file");val copy=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
            matchedCatalogSkin(name)?.let{copy.addView(label(if(it.second) "SKIN TERDETEKSI" else "REFERENSI HERO",8f,gamingAccent,true))}
            copy.addView(label(name,12f,gamingText,true));copy.addView(label(time,10f,gamingMuted,false));row.addView(copy,LinearLayout.LayoutParams(0,-2,1f));addSmartPoster(row,name,42);historyContainer.addView(row)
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

    /** Crossfades between two bundled result illustrations without creating a new dialog. */
    @Suppress("DEPRECATION")
    private fun crossfadeIllustration(
        image: ImageView,
        fromRes: Int,
        toRes: Int,
        durationMs: Long
    ) {
        if (isFinishing || isDestroyed) return
        try {
            val fromDrawable = resources.getDrawable(fromRes).mutate()
            val toDrawable = resources.getDrawable(toRes).mutate()
            val transition = TransitionDrawable(arrayOf(fromDrawable, toDrawable)).apply {
                isCrossFadeEnabled = true
            }
            image.setImageDrawable(transition)
            transition.startTransition(durationMs.coerceIn(150L, 1_500L).toInt())
        } catch (error: Exception) {
            Log.w("RyuzaIllustration", "Gagal melakukan crossfade ilustrasi", error)
            image.setImageResource(toRes)
        }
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
        showDynamicIsland(
            if (success) "Proses selesai" else "Perlu perhatian",
            title.take(72),
            if (success) 100 else null,
            if (success) "success" else "error",
            hideAfterMs = if (success) 3_200L else 5_000L
        )
        resultPopupDialog?.dismiss()

        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setCancelable(true)
        dialog.setCanceledOnTouchOutside(true)
        val accent = if (success) Color.rgb(111, 235, 190) else Color.rgb(255, 153, 161)
        val panelColors = if (success) intArrayOf(Color.rgb(20, 36, 34), Color.rgb(16, 32, 30))
            else intArrayOf(Color.rgb(56, 37, 52), Color.rgb(16, 32, 30))
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(19), dp(18), dp(19), dp(18))
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR, panelColors).apply {
                cornerRadius = dp(28).toFloat()
                setStroke(dp(1), if (success) Color.rgb(58, 143, 127) else Color.rgb(143, 78, 98))
            }
            elevation = dp(18).toFloat()
            alpha = 0f
            scaleX = 0.93f
            scaleY = 0.93f
            translationY = dp(13).toFloat()
        }
        val topLine = View(this).apply {
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(accent, gamingAccent, Color.TRANSPARENT))
        }
        panel.addView(topLine, LinearLayout.LayoutParams(dp(82), dp(3)).apply { bottomMargin = dp(12) })
        panel.addView(pill(if (success) "INSTALL COMPLETE" else "SYSTEM NOTICE",
            if (success) Color.rgb(24, 40, 38) else Color.rgb(75, 42, 54), accent))

        val illustrationFrames = resultIllustrationFrames(success, title)
        val illustration = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            setImageResource(illustrationFrames.first())
            background = ColorDrawable(Color.TRANSPARENT)
            clipToOutline = false
            contentDescription = if (success) "Ilustrasi proses berhasil" else "Ilustrasi proses gagal atau error"
            alpha = 0f
            scaleX = 0.95f
            scaleY = 0.95f
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
        }
        panel.addView(illustration, LinearLayout.LayoutParams(-1, dp(148)).apply { topMargin = dp(2); bottomMargin = dp(2) })
        panel.addView(label(title, 20f, Color.rgb(247, 250, 255), true).apply {
            gravity = Gravity.CENTER
            textAlignment = View.TEXT_ALIGNMENT_CENTER
            setPadding(0, dp(6), 0, dp(7))
        })
        val messageScroll = ScrollView(this).apply {
            isFillViewport = false
            overScrollMode = View.OVER_SCROLL_NEVER
            addView(label(message, 11f, Color.rgb(220, 239, 226), false).apply {
                gravity = Gravity.CENTER
                textAlignment = View.TEXT_ALIGNMENT_CENTER
                setLineSpacing(dp(3).toFloat(), 1.04f)
                setPadding(dp(3), dp(2), dp(3), dp(5))
            })
        }
        panel.addView(messageScroll, LinearLayout.LayoutParams(-1, dp(if (message.length > 210) 140 else 96)))
        if (detail.isNotBlank()) {
            val detailBox = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), dp(10), dp(12), dp(10))
                background = rounded(Color.rgb(16, 32, 30), 15).apply { setStroke(dp(1), Color.rgb(32, 48, 46)) }
            }
            detailBox.addView(label(detail, 9.5f, Color.rgb(153, 183, 169), false).apply { setLineSpacing(dp(2).toFloat(), 1.02f) })
            panel.addView(detailBox, params(top = 8))
        }
        val closeButton = Button(this).apply {
            text = if (success) "SELESAI" else "MENGERTI"
            isAllCaps = false
            textSize = 11f
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            setTextColor(Color.rgb(13, 29, 27))
            background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                if (success) intArrayOf(Color.rgb(101, 234, 192), gamingAccent)
                else intArrayOf(Color.rgb(255, 166, 158), Color.rgb(235, 126, 153))).apply { cornerRadius = dp(15).toFloat() }
            setOnClickListener { dialog.dismiss() }
        }
        panel.addView(closeButton, LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(13) })

        var frameIndex = 0
        lateinit var illustrationCycle: Runnable
        illustrationCycle = object : Runnable {
            override fun run() {
                if (!dialog.isShowing || illustrationFrames.size <= 1) return
                val nextFrame = (frameIndex + 1) % illustrationFrames.size
                crossfadeIllustration(illustration, illustrationFrames[frameIndex], illustrationFrames[nextFrame], 760L)
                frameIndex = nextFrame
                mainHandler.postDelayed(this, 2400L)
            }
        }
        dialog.setContentView(panel)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dialog.window?.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        dialog.window?.setDimAmount(0.80f)
        dialog.setOnDismissListener {
            mainHandler.removeCallbacks(illustrationCycle)
            illustration.animate().cancel()
            if (resultPopupDialog === dialog) resultPopupDialog = null
            applyImmersiveMode()
        }
        presentPremiumDialog(dialog, panel, widthDp = 390, dimAmount = 0.80f, animate = false)
        resultPopupDialog = dialog
        panel.animate().alpha(1f).scaleX(1f).scaleY(1f).translationY(0f)
            .setDuration(280L).setInterpolator(DecelerateInterpolator()).start()
        illustration.animate().alpha(1f).scaleX(1f).scaleY(1f)
            .setDuration(620L).setInterpolator(DecelerateInterpolator()).start()
        if (illustrationFrames.size > 1) mainHandler.postDelayed(illustrationCycle, 2400L)
        if (!success) {
            panel.postDelayed({
                if (dialog.isShowing) {
                    panel.animate().translationX(dp(-3).toFloat()).setDuration(55L).withEndAction {
                        panel.animate().translationX(dp(3).toFloat()).setDuration(65L).withEndAction {
                            panel.animate().translationX(0f).setDuration(60L).start()
                        }.start()
                    }.start()
                }
            }, 280L)
        }
    }

    private fun addError(title: String, message: String) {
        reportDeviceDiagnostic(
            appHealth = "error",
            extractorStatus = if (title.contains("Ekstraksi", true) || title.contains("extractor", true)) "error" else null,
            stage = title.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "_").take(40),
            message = message,
            errorTitle = title,
            isError = true
        )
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
            errorContainer.addView(label("Tidak ada error yang tercatat.", 12f, Color.rgb(153, 183, 169), false).apply { setPadding(0, dp(9), 0, 0) })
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
                setColor(Color.rgb(18, 34, 32))
                cornerRadius = dp(23).toFloat()
                setStroke(dp(1), Color.rgb(73, 66, 125))
            }
        }

        panel.addView(label("RYUZA OFFICIAL SCRIPT", 17f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
        })
        panel.addView(label("DUKUNGAN RYUZA", 10f, gamingAccent, true).apply {
            gravity = Gravity.CENTER
            letterSpacing = 0.12f
            setPadding(0, dp(5), 0, dp(11))
        })
        panel.addView(label(
            "Terima kasih sudah menggunakan Ryuza Official Script!\n\n" +
                "Aplikasi ini dibuat untuk membantu proses pengelolaan dan ekstraksi asset dengan lebih mudah. " +
                "Dukungan kamu sangat berarti untuk pengembangan, perbaikan, dan pembaruan aplikasi berikutnya.\n\n" +
                "Bagi yang ingin mendukung, kamu bisa scan QRIS di bawah ini. Dukungan bersifat sukarela dan tidak wajib. Terima kasih!",
            12f, Color.rgb(220, 239, 226), false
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
            text = tr("TUTUP")
            textSize = 12f
            isAllCaps = false
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(gamingAccent, gamingAccent)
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
        presentPremiumDialog(dialog, scroll, widthDp = 360, dimAmount = 0.76f)

    }

    private fun refreshRemoteAnnouncements(force: Boolean = false) {
        val token = activeLicenseIdToken ?: return
        if (!licenseVerified || !activityInForeground || notificationsFetchInProgress) return
        val now = SystemClock.elapsedRealtime()
        if (!force && now - lastNotificationFetchElapsed < 30_000L) return
        notificationsFetchInProgress = true
        lastNotificationFetchElapsed = now
        Thread {
            try {
                val raw = firebaseGet("$firebaseDatabaseUrl/appNotifications.json", token)
                val items = mutableListOf<RemoteAnnouncement>()
                val keys = raw.keys()
                while (keys.hasNext()) {
                    val id = keys.next()
                    val item = raw.optJSONObject(id) ?: continue
                    if (!item.optBoolean("active", false)) continue
                    items.add(
                        RemoteAnnouncement(
                            id = id,
                            title = item.optString("title", "Informasi Ryuza Official").take(80),
                            body = item.optString("body", "").take(1000),
                            createdAtMs = item.optLong("createdAtMs", 0L)
                        )
                    )
                }
                items.sortByDescending { it.createdAtMs }
                runOnUiThread {
                    notificationsFetchInProgress = false
                    val announced = licensePrefs.getString("announced_admin_notice_ids", "").orEmpty()
                        .split('|').filter { it.isNotBlank() }.toMutableSet()
                    val fresh = items.firstOrNull { !announced.contains(it.id) }
                    if (fresh != null && activityInForeground && !isFinishing && !isDestroyed) {
                        announced.add(fresh.id)
                        licensePrefs.edit().putString(
                            "announced_admin_notice_ids",
                            announced.toList().takeLast(250).joinToString("|")
                        ).apply()
                        showFinishedNotification(fresh.title, fresh.body)
                    }
                }
            } catch (error: Exception) {
                Log.w("RyuzaNotices", "Unable to load Firebase announcements", error)
                runOnUiThread { notificationsFetchInProgress = false }
            }
        }.start()
    }

    /** Poll a minimal, anonymous feed so users can see that another member installed a script. */
    private fun refreshCommunityScriptActivity(force: Boolean = false) {
        val token = activeLicenseIdToken ?: return
        if (!licenseVerified || !activityInForeground || communityActivityFetchInProgress) return
        val now = SystemClock.elapsedRealtime()
        if (!force && now - lastCommunityActivityFetchElapsed < 30_000L) return
        communityActivityFetchInProgress = true
        lastCommunityActivityFetchElapsed = now
        Thread {
            try {
                val endpoint = "$firebaseDatabaseUrl/communityScriptActivity.json?orderBy=%22createdAtMs%22&limitToLast=30"
                val raw = firebaseGet(endpoint, token)
                val activities = mutableListOf<CommunityScriptActivity>()
                val keys = raw.keys()
                while (keys.hasNext()) {
                    val id = keys.next()
                    val item = raw.optJSONObject(id) ?: continue
                    val fileName = item.optString("fileName", "").take(180)
                    val createdAtMs = item.optLong("createdAtMs", 0L)
                    if (fileName.isNotBlank() && createdAtMs > 0L) {
                        activities.add(CommunityScriptActivity(id, fileName, createdAtMs))
                    }
                }
                activities.sortBy { it.createdAtMs }
                runOnUiThread {
                    communityActivityFetchInProgress = false
                    if (isFinishing || isDestroyed || !activityInForeground) return@runOnUiThread
                    val currentIds = activities.map { it.id }
                    val savedSeen = licensePrefs.getString("community_activity_seen_ids", null)
                    val ownIds = licensePrefs.getString("own_community_install_ids", "").orEmpty()
                        .split('|').filter { it.isNotBlank() }.toSet()
                    if (savedSeen == null) {
                        licensePrefs.edit().putString(
                            "community_activity_seen_ids",
                            (currentIds + ownIds).distinct().takeLast(250).joinToString("|")
                        ).apply()
                        return@runOnUiThread
                    }
                    val seen = savedSeen.split('|').filter { it.isNotBlank() }.toMutableSet()
                    val fresh = activities.filter { it.id !in seen && it.id !in ownIds }
                    seen.addAll(currentIds)
                    seen.addAll(ownIds)
                    licensePrefs.edit().putString(
                        "community_activity_seen_ids",
                        seen.toList().takeLast(250).joinToString("|")
                    ).apply()
                    if (fresh.isNotEmpty()) {
                        val latest = fresh.maxByOrNull { it.createdAtMs } ?: return@runOnUiThread
                        val title = if (fresh.size == 1) "Script baru dipasang" else "${fresh.size} script baru dipasang"
                        val message = if (fresh.size == 1) {
                            "Anggota Ryuza berhasil memasang ${latest.fileName}."
                        } else {
                            "Beberapa anggota memasang script. Terbaru: ${latest.fileName}."
                        }
                        val notificationId = 7200 + (latest.id.hashCode() and 0x0fffffff)
                        showFinishedNotification(title, message, notificationId)
                    }
                }
            } catch (error: Exception) {
                Log.w("RyuzaCommunity", "Unable to load community install activity: ${error.message}", error)
                runOnUiThread { communityActivityFetchInProgress = false }
            }
        }.start()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel("ryuza_announcements", "Informasi Ryuza Official", NotificationManager.IMPORTANCE_DEFAULT)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun showFinishedNotification(title: String, message: String, notificationId: Int = 71) {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            pendingNotification = Pair(title, message)
            pendingNotificationId = notificationId
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), notificationRequest)
            return
        }
        postNotification(title, message, notificationId)
    }

    private fun postNotification(title: String, message: String, notificationId: Int = 71) {
        try {
            val builder = if (Build.VERSION.SDK_INT >= 26) android.app.Notification.Builder(this, "ryuza_announcements")
                else android.app.Notification.Builder(this)
            val notification = builder.setSmallIcon(android.R.drawable.stat_sys_download_done).setContentTitle(title)
                .setContentText(message).setAutoCancel(true).build()
            getSystemService(NotificationManager::class.java).notify(notificationId, notification)
        } catch (_: Exception) { }
    }

    @Deprecated("Permission callback for Android notification permission")
    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == notificationRequest) {
            val pending = pendingNotification
            pendingNotification = null
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED && pending != null) {
                postNotification(pending.first, pending.second, pendingNotificationId)
            }
            if (permissionOnboardingActive) refreshPermissionOnboardingStatus()
        }
    }

    private fun setStatus(message: String, success: Boolean) {
        if (storageSetupActive) {
            runOnUiThread {
                if (storageSetupActive && !isFinishing && !isDestroyed) {
                    if (storageSetupVerifiedRemote !== extractService || !storageSetupPermissionGranted()) {
                        storageSetupVerifiedRemote = null
                        storageSetupApproved = false
                    }
                    if (!storageSetupProbeRunning) storageSetupMessage = message
                    refreshStorageSetupUi()
                }
            }
        }
        if (!::statusText.isInitialized) return
        statusText.text = tr(message)
        statusText.setTextColor(if (success) Color.rgb(180, 231, 211) else Color.rgb(255, 171, 158))
    }


    private fun card() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(17), dp(16), dp(17), dp(16))
        background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
            intArrayOf(gamingSurface, gamingBg)).apply {
            cornerRadius = dp(19).toFloat()
            setStroke(dp(1), gamingBorder)
        }
        elevation = dp(1).toFloat()
        clipToOutline = true
    }

    private fun label(textValue: String, size: Float, color: Int, bold: Boolean) = TextView(this).apply {
        text = tr(textValue)
        textSize = size
        setTextColor(color)
        typeface = Typeface.create(if (bold) "sans-serif-medium" else "sans-serif", if (bold) Typeface.BOLD else Typeface.NORMAL)
        includeFontPadding = true
        if (size >= 18f) letterSpacing = -0.018f
    }

    private fun sectionTitle(value: String) = label(value, 10f, gamingAccent, true).apply {
        letterSpacing = 0.15f
        setPadding(0, dp(1), 0, dp(2))
    }

    private fun pill(value: String, bg: Int, fg: Int) = TextView(this).apply {
        text = tr(value)
        textSize = 8f
        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        setTextColor(fg)
        gravity = Gravity.CENTER
        includeFontPadding = false
        letterSpacing = 0.045f
        setPadding(dp(11), dp(7), dp(11), dp(7))
        background = GradientDrawable().apply {
            setColor(bg)
            cornerRadius = dp(30).toFloat()
            setStroke(dp(1), Color.argb(55, Color.red(fg), Color.green(fg), Color.blue(fg)))
        }
    }

    private fun rounded(color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radius).toFloat()
    }

    private fun primaryButton(value: String, action: () -> Unit) = Button(this).apply {
        text = tr(value)
        textSize = 13f
        isAllCaps = false
        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
        setTextColor(gamingBg)
        minHeight = dp(48)
        background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(gamingAccent, gamingAccent)).apply {
            cornerRadius = dp(12).toFloat()
            setStroke(dp(1), Color.argb(140, 170, 245, 151))
        }
        elevation = dp(0).toFloat()
        setPadding(dp(15), dp(10), dp(15), dp(10))
        stateListAnimator = null
        setOnTouchListener { view, event ->
            if (!motionEnabled()) return@setOnTouchListener false
            when (event.action) {
                android.view.MotionEvent.ACTION_DOWN -> view.animate().scaleX(0.985f).scaleY(0.985f).setDuration(75L).start()
                android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> view.animate().scaleX(1f).scaleY(1f).setDuration(145L).setInterpolator(DecelerateInterpolator()).start()
            }
            false
        }
        setOnClickListener { tapFeedback(this); action() }
    }

    private fun makeSecondaryButton(value: String, action: () -> Unit) = Button(this).apply {
        text = tr(value)
        textSize = 12f
        isAllCaps = false
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        setTextColor(Color.rgb(220, 239, 226))
        minHeight = dp(46)
        background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(Color.rgb(23, 39, 37), Color.rgb(19, 35, 33))).apply {
            cornerRadius = dp(12).toFloat()
            setStroke(dp(1), Color.rgb(33, 49, 47))
        }
        stateListAnimator = null
        setOnTouchListener { view, event ->
            if (!motionEnabled()) return@setOnTouchListener false
            when (event.action) {
                android.view.MotionEvent.ACTION_DOWN -> view.animate().scaleX(0.99f).scaleY(0.99f).setDuration(75L).start()
                android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> view.animate().scaleX(1f).scaleY(1f)
                    .setDuration(145L).setInterpolator(DecelerateInterpolator()).start()
            }
            false
        }
        setOnClickListener { tapFeedback(this); action() }
    }

    private fun smallAction(value: String, action: () -> Unit) = TextView(this).apply {
        text = tr(value); textSize = 9f; typeface = Typeface.DEFAULT_BOLD; setTextColor(Color.rgb(220, 239, 226)); setPadding(dp(8), dp(5), dp(2), dp(5)); setOnClickListener { tapFeedback(this); action() }
    }
    private fun params(top: Int = 0) = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(top) }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()
}
