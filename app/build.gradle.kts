import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

/** Assinatura: variáveis SFOTO_* de C:\dev\.env (fora do repositório) ou do ambiente. Nada sensível no código. */
val env: Properties = Properties().apply {
    val f = rootDir.resolve(System.getenv("SFOTO_ENV_FILE") ?: "../.env")
    if (f.isFile) f.reader(Charsets.UTF_8).use { load(it) }
}

fun secret(name: String): String? =
    System.getenv(name)?.takeIf { it.isNotBlank() } ?: env.getProperty(name)?.trim()?.removeSurrounding("\"")?.takeIf { it.isNotBlank() }

// chaves PÚBLICAS dos manifestos de atualização (uma por linha; "#" comenta): o app aceita qualquer uma
val manifestKey = rootDir.resolve("config/manifest_public_key.txt").readLines().map { it.trim() }
    .filter { it.isNotEmpty() && !it.startsWith("#") }.joinToString(",")
    .also { require(it.isNotEmpty()) { "config/manifest_public_key.txt sem chave" } }

android {
    namespace = "br.saile.sfoto"
    compileSdk = 35

    defaultConfig {
        applicationId = "br.saile.sfoto"
        minSdk = 26
        targetSdk = 35
        // major*10000 + minor*100 + patch
        versionCode = 10001
        versionName = "1.0.1"
        // atualização: manifesto assinado da última Release deste repositório (como no sHub)
        buildConfigField("String", "REPO", "\"Bruno1991/s_Foto_App\"")
        buildConfigField("String", "MANIFEST_PUBLIC_KEY", "\"$manifestKey\"")
    }

    signingConfigs {
        val store = secret("SFOTO_KEYSTORE_FILE")
        if (store != null && file(store).isFile) {
            create("release") {
                storeFile = file(store)
                storePassword = secret("SFOTO_KEYSTORE_PASSWORD")
                keyAlias = secret("SFOTO_KEY_ALIAS")
                keyPassword = secret("SFOTO_KEY_PASSWORD")
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release")
            ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    testOptions.unitTests.isReturnDefaultValues = true
    lint {
        abortOnError = true
        disable += setOf("GradleDependency", "AndroidGradlePluginVersion", "OldTargetApi", "NewerVersionAvailable")
    }
    packaging { resources.excludes += setOf("/META-INF/{AL2.0,LGPL2.1}", "/META-INF/*.version") }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.icons)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.androidx.camera.video)
    implementation(libs.androidx.camera.effects)
    implementation(libs.androidx.exifinterface)
    implementation(libs.androidsvg)
    implementation(libs.androidx.work.runtime)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.org.json)
}
