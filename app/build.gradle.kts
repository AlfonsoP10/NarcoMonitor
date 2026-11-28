import java.net.URI

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

val productionApiUrl = providers.gradleProperty("narcoApiUrl").orElse("").get()
require(productionApiUrl.isEmpty() || runCatching {
    val uri = URI(productionApiUrl)
    uri.scheme == "https" && uri.host != null && uri.userInfo == null &&
        uri.rawQuery == null && uri.rawFragment == null &&
        uri.path == "/" && productionApiUrl.matches(Regex("https://[A-Za-z0-9.-]+(:[0-9]+)?/"))
}.getOrDefault(false)) { "narcoApiUrl debe ser una URL HTTPS de origen terminada en /" }

android {
    namespace = "mx.edu.uptex.narcomonitor"

    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "mx.edu.uptex.narcomonitor"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"
        buildConfigField("String", "API_BASE_URL", "\"$productionApiUrl\"")

        testInstrumentationRunner =
            "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {

        debug {
            buildConfigField("String", "API_BASE_URL", "\"http://127.0.0.1:3000/\"")
        }

        release {
            optimization {
                enable = true
                packageScope = setOf(
                    "androidx.**",
                    "kotlin.**",
                    "kotlinx.**"
                )
            }
        }

        create("securityTest") {

            initWith(getByName("debug"))

            applicationIdSuffix = ".securitytest"
            versionNameSuffix = "-securitytest"

            matchingFallbacks += listOf("debug")

            isDebuggable = true
        }
    }

    testBuildType = "securityTest"

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }


}

androidComponents {
    beforeVariants(selector().withBuildType("debug")) {
        it.hostTests[
            com.android.build.api.variant.HostTestBuilder.UNIT_TEST_TYPE
        ]?.enable = true
    }
}

dependencies {

    // Jetpack Compose
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)

    // Android y Lifecycle
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)

    // ViewModel
    implementation(
        "androidx.lifecycle:lifecycle-viewmodel-compose:2.9.4"
    )

    // CameraX
    val cameraxVersion = "1.4.2"

    implementation("androidx.camera:camera-core:$cameraxVersion")
    implementation("androidx.camera:camera-camera2:$cameraxVersion")
    implementation("androidx.camera:camera-lifecycle:$cameraxVersion")
    implementation("androidx.camera:camera-view:$cameraxVersion")

    // MediaPipe
    implementation("com.google.mediapipe:tasks-vision:0.10.21")

    // Room - NarcoMonitor v0.9
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // Seguridad - Cifrado de base de datos local
    implementation("net.zetetic:sqlcipher-android:4.20.0@aar")
    implementation("androidx.sqlite:sqlite:2.7.0")

    // NarcoMonitor - Comunicación con API REST
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")

    // NarcoMonitor - Sincronización en segundo plano
    implementation("androidx.work:work-runtime-ktx:2.10.1")

    // Pruebas
    testImplementation(libs.junit)

    androidTestImplementation(
        platform(libs.androidx.compose.bom)
    )

    androidTestImplementation(
        libs.androidx.compose.ui.test.junit4
    )

    androidTestImplementation(
        libs.androidx.espresso.core
    )

    androidTestImplementation(libs.androidx.junit)

    debugImplementation(
        libs.androidx.compose.ui.test.manifest
    )

    debugImplementation(libs.androidx.compose.ui.tooling)

    // Dependencias de la variante aislada
    add(
        "securityTestImplementation",
        libs.androidx.compose.ui.test.manifest
    )

    add(
        "securityTestImplementation",
        libs.androidx.compose.ui.tooling
    )
}
