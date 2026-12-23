plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val releaseKeystorePath = System.getenv("RYUZA_RELEASE_STORE_FILE")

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
        versionCode = 43
        versionName = "2.4.3"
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
