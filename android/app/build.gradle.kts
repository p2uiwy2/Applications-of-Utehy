import java.io.FileInputStream
import java.util.Properties

plugins {
    id("com.android.application")
    // The Flutter Gradle Plugin must be applied after the Android and Kotlin Gradle plugins.
    id("dev.flutter.flutter-gradle-plugin")
}

android {
    namespace = "vn.edu.utehy.utehy_app"
    compileSdk = flutter.compileSdkVersion
    ndkVersion = flutter.ndkVersion

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    defaultConfig {
        // TODO: Specify your own unique Application ID (https://developer.android.com/studio/build/application-id.html).
        applicationId = "vn.edu.utehy.utehy_app"
        // You can update the following values to match your application needs.
        // For more information, see: https://flutter.dev/to/review-gradle-config.
        minSdk = 24
        targetSdk = flutter.targetSdkVersion
        // Uses the version code from pubspec.yaml. When using split APKs, 1000 * ABI_VERSION
        // is added automatically by Flutter. (https://developer.android.com/studio/build/configure-apk-splits#configure-APK-versions)
        // You can force using the value of versionCode by specifying the `-P force-version-code-ignoring-abi=true`
        // flag during build.
        versionCode = flutter.versionCode
        versionName = flutter.versionName
    }

    signingConfigs {
        create("release") {
            val keystorePropertiesFile = rootProject.file("key.properties")
            val envKeystorePath = System.getenv("KEYSTORE_PATH")
            var configured = false

            if (keystorePropertiesFile.exists()) {
                val props = Properties()
                FileInputStream(keystorePropertiesFile).use { stream ->
                    props.load(stream)
                }
                val rawPath = props.getProperty("storeFile")?.trim().orEmpty()
                val ksFile = if (rawPath.isNotEmpty()) {
                    val appRelative = file(rawPath)
                    if (appRelative.exists()) appRelative else rootProject.file(rawPath)
                } else {
                    null
                }
                val sPass = props.getProperty("storePassword")?.trim().orEmpty()
                val kAlias = props.getProperty("keyAlias")?.trim().orEmpty()
                val kPass = props.getProperty("keyPassword")?.trim().orEmpty()
                if (ksFile != null && ksFile.exists() && sPass.isNotEmpty() && kAlias.isNotEmpty() && kPass.isNotEmpty()) {
                    storeFile = ksFile
                    storePassword = sPass
                    keyAlias = kAlias
                    keyPassword = kPass
                    configured = true
                }
            } else if (!envKeystorePath.isNullOrBlank()) {
                val appRelative = file(envKeystorePath.trim())
                val ksFile = if (appRelative.exists()) appRelative else rootProject.file(envKeystorePath.trim())
                val sPass = System.getenv("KEYSTORE_PASSWORD")?.trim().orEmpty()
                val kAlias = System.getenv("KEY_ALIAS")?.trim().orEmpty()
                val kPass = System.getenv("KEY_PASSWORD")?.trim().orEmpty()
                if (ksFile.exists() && sPass.isNotEmpty() && kAlias.isNotEmpty() && kPass.isNotEmpty()) {
                    storeFile = ksFile
                    storePassword = sPass
                    keyAlias = kAlias
                    keyPassword = kPass
                    configured = true
                }
            }

            if (!configured) {
                val debugConfig = signingConfigs.getByName("debug")
                storeFile = debugConfig.storeFile
                storePassword = debugConfig.storePassword
                keyAlias = debugConfig.keyAlias
                keyPassword = debugConfig.keyPassword
            }
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("release")
        }
    }

    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
}

kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17
    }
}

flutter {
    source = "../.."
}
