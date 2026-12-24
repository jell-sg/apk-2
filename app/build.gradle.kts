import java.io.FileInputStream
import java.security.KeyStore
import java.security.MessageDigest

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val releaseKeystorePath = System.getenv("RYUZA_RELEASE_STORE_FILE")

// Derive the trusted signing certificate fingerprint from the same persistent
// keystore used to sign the release APK. This prevents APK Editor repackages
// (which must be re-signed with a different key) from spoofing version metadata.
val officialSigningCertSha256 = run {
    if (releaseKeystorePath.isNullOrBlank()) {
        ""
    } else {
        val storeFile = file(releaseKeystorePath)
        val storePassword = System.getenv("RYUZA_KEYSTORE_PASSWORD").orEmpty()
        val keyAlias = System.getenv("RYUZA_KEY_ALIAS").orEmpty()
        if (!storeFile.isFile || storePassword.isBlank() || keyAlias.isBlank()) {
            ""
        } else {
            try {
                val keyStore = KeyStore.getInstance("JKS")
                FileInputStream(storeFile).use { keyStore.load(it, storePassword.toCharArray()) }
                val certificate = keyStore.getCertificate(keyAlias)
                    ?: throw GradleException("No certificate found for RYUZA_KEY_ALIAS in release keystore.")
                MessageDigest.getInstance("SHA-256")
                    .digest(certificate.encoded)
                    .joinToString("") { byte -> "%02X".format(byte.toInt() and 0xff) }
            } catch (error: Exception) {
                throw GradleException("Unable to read the official Ryuza signing certificate from the release keystore.", error)
            }
        }
    }
}

// Never allow an official release variant to silently fall back to the runner's
// temporary debug certificate. GitHub Actions supplies these values from the
// persistent repository secrets; local release builds must do the same.
val verifyReleaseSigning = tasks.register("verifyReleaseSigning") {
    group = "verification"
    description = "Requires the persistent Ryuza release keystore for release builds."
    doLast {
        val requiredEnv = listOf(
            "RYUZA_RELEASE_STORE_FILE",
            "RYUZA_KEYSTORE_PASSWORD",
            "RYUZA_KEY_ALIAS",
            "RYUZA_KEY_PASSWORD"
        )
        val missing = requiredEnv.filter { System.getenv(it).isNullOrBlank() }
        if (missing.isNotEmpty()) {
            throw GradleException(
                "Release APK signing is blocked. Missing environment values: ${missing.joinToString()}. " +
                    "Use the same persistent RYUZA keystore for every official build."
            )
        }
        val store = file(requireNotNull(releaseKeystorePath))
        if (!store.isFile || store.length() == 0L) {
            throw GradleException("Release keystore file is missing or empty: ${store.absolutePath}")
        }
    }
}

tasks.configureEach {
    if (name == "preReleaseBuild") {
        dependsOn(verifyReleaseSigning)
    }
}

// GitHub repositories updated by uploading files over an existing checkout can
// retain deleted JPG assets. Run this cleanup from Gradle itself so it also
// works when a repository uses a different GitHub Actions workflow file.
val cleanDuplicateDrawableImageResources = tasks.register("cleanDuplicateDrawableImageResources") {
    group = "build setup"
    description = "Removes duplicate Android drawable images that share a basename."

    doLast {
        val resDir = file("src/main/res")
        val drawableDirs = resDir.listFiles()
            ?.filter { it.isDirectory && it.name.startsWith("drawable") }
            .orEmpty()

        var removedCount = 0
        val supportedImageExtensions = setOf("png", "jpg", "jpeg", "webp", "gif")

        drawableDirs.forEach { drawableDir ->
            val imageFiles = drawableDir.listFiles()
                ?.filter {
                    it.isFile && it.extension.lowercase() in supportedImageExtensions
                }
                .orEmpty()

            val duplicateGroups = imageFiles.groupBy { it.nameWithoutExtension.lowercase() }
            duplicateGroups.forEach { (resourceName, files) ->
                if (files.size > 1) {
                    // Transparent PNG assets are preferred; otherwise keep WEBP,
                    // then JPG/JPEG, then the first remaining supported format.
                    val keep = files.firstOrNull { it.extension.equals("png", ignoreCase = true) }
                        ?: files.firstOrNull { it.extension.equals("webp", ignoreCase = true) }
                        ?: files.firstOrNull { it.extension.equals("jpg", ignoreCase = true) }
                        ?: files.firstOrNull { it.extension.equals("jpeg", ignoreCase = true) }
                        ?: files.first()

                    files.filter { it != keep }.forEach { duplicate ->
                        if (!duplicate.delete()) {
                            throw GradleException(
                                "Unable to delete duplicate drawable '$resourceName': ${duplicate.absolutePath}"
                            )
                        }
                        logger.lifecycle(
                            "Removed duplicate drawable ${duplicate.name}; keeping ${keep.name}"
                        )
                        removedCount++
                    }
                }
            }
        }

        logger.lifecycle(
            "Drawable duplicate guard complete: removed $removedCount duplicate image file(s)."
        )
    }
}

// This dependency is attached directly to Android's resource-merge tasks.
// It is not dependent on a particular .github/workflows/*.yml being used.
tasks.configureEach {
    if (name.startsWith("merge") && name.endsWith("Resources")) {
        dependsOn(cleanDuplicateDrawableImageResources)
    }
}

// GitHub's web upload does not remove files that were deleted from a newer ZIP.
// Remove legacy package sources left behind by the old applicationId before AIDL/Kotlin compile.
val cleanLegacyPackageSources = tasks.register("cleanLegacyPackageSources") {
    group = "build setup"
    description = "Removes stale source and AIDL files from the old com.zipbuddy.extractor package."

    doLast {
        val legacyDirs = listOf(
            file("src/main/java/com/zipbuddy/extractor"),
            file("src/main/kotlin/com/zipbuddy/extractor"),
            file("src/main/aidl/com/zipbuddy/extractor")
        )
        legacyDirs.forEach { legacyDir ->
            if (legacyDir.exists()) {
                if (!legacyDir.deleteRecursively()) {
                    throw GradleException("Unable to remove stale legacy package directory: ${legacyDir.absolutePath}")
                }
                logger.lifecycle("Removed stale legacy package directory: ${legacyDir.relativeTo(projectDir)}")
            }
        }
    }
}

// Fail early if an old MainActivity or duplicate formatBytes helper is reintroduced.
val verifyRyuzaSourceLayout = tasks.register("verifyRyuzaSourceLayout") {
    group = "verification"
    description = "Verifies there is one MainActivity and one formatBytes helper."
    dependsOn(cleanLegacyPackageSources)

    doLast {
        val mainActivities = fileTree("src/main") {
            include("**/MainActivity.kt")
        }.files
        if (mainActivities.size != 1) {
            throw GradleException("Expected exactly one MainActivity.kt under app/src/main, found ${mainActivities.size}: ${mainActivities.joinToString()}")
        }

        val mainActivityText = mainActivities.single().readText()
        val formatBytesCount = Regex("""private\s+fun\s+formatBytes\s*\(\s*value\s*:\s*Long\s*\)""")
            .findAll(mainActivityText).count()
        if (formatBytesCount != 1) {
            throw GradleException("Expected exactly one formatBytes(value: Long) helper in MainActivity.kt, found $formatBytesCount")
        }

        logger.lifecycle("Ryuza source layout verified: one MainActivity and one formatBytes helper.")
    }
}

// Attach cleanup to compilation tasks so stale files from an older repository upload cannot compile.
tasks.configureEach {
    val isSourceCompileTask = name.startsWith("compile") && (
        name.endsWith("Kotlin") || name.endsWith("JavaWithJavac") || name.endsWith("Aidl")
    )
    if (isSourceCompileTask) {
        dependsOn(verifyRyuzaSourceLayout)
    }
}
android {
    signingConfigs {
        if (!releaseKeystorePath.isNullOrBlank()) {
            create("release") {
                storeFile = file(releaseKeystorePath)
                storePassword = System.getenv("RYUZA_KEYSTORE_PASSWORD")
                keyAlias = System.getenv("RYUZA_KEY_ALIAS")
                keyPassword = System.getenv("RYUZA_KEY_PASSWORD")
            }
        }
    }
    buildTypes {
        getByName("release") {
            buildConfigField("String", "OFFICIAL_SIGNING_CERT_SHA256", "\"$officialSigningCertSha256\"")
            isMinifyEnabled = false
            signingConfig = if (releaseKeystorePath.isNullOrBlank()) {
                signingConfigs.getByName("debug")
            } else {
                signingConfigs.getByName("release")
            }
        }
    }
    buildFeatures {
        aidl = true
        buildConfig = true
    }
    namespace = "com.ryuzaofficialscriptml"
    compileSdk = 36
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    defaultConfig {
        applicationId = "com.ryuzaofficialscriptml"
        minSdk = 26
        targetSdk = 36
        buildConfigField("String", "OFFICIAL_SIGNING_CERT_SHA256", "\"\"")
        versionCode = 63
        versionName = "2.5.13"
    }
}

kotlin {
    jvmToolchain(17)
}

dependencies {
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")
    implementation("androidx.core:core-ktx:1.15.0")
}
