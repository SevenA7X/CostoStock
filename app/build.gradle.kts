import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    jacoco
}

// ---------------------------------------------------------------------------
// Firma del APK (IE 3.3.1). Los datos de la llave NO se suben a GitHub:
// se leen de keystore.properties (ver keystore.properties.example y README).
// ---------------------------------------------------------------------------
val keystorePropsFile = rootProject.file("keystore.properties")
val keystoreProps = Properties().apply {
    if (keystorePropsFile.exists()) keystorePropsFile.inputStream().use { load(it) }
}

android {
    namespace = "cl.duoc.costostock"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "cl.duoc.costostock"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        create("release") {
            if (keystorePropsFile.exists()) {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            enableUnitTestCoverage = true
        }
        release {
            optimization {
                enable = false
            }
            if (keystorePropsFile.exists()) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    }

    testCoverage {
        jacocoVersion = "0.8.13"
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    buildFeatures {
        compose = true
    }
    testOptions {
        unitTests.isReturnDefaultValues = true   // android.util.Log, Bitmap, etc. no fallan en la JVM
        unitTests.all {
            it.useJUnitPlatform()
        }
    }
}

// ---------------------------------------------------------------------------
// Cobertura de pruebas unitarias (IE 3.2.1): ViewModel + Repository + network
//   ./gradlew coberturaPruebas            -> reporte HTML en app/build/reports/cobertura/html/index.html
//   ./gradlew verificarCobertura          -> falla si la cobertura de líneas baja del 80 %
// ---------------------------------------------------------------------------
jacoco {
    toolVersion = "0.8.13"
}

val paquetesCubiertos = listOf("viewmodel", "repository", "network", "data/network")
val clasesExcluidas = listOf(
    "**/R.class", "**/R$*.class", "**/BuildConfig.*", "**/Manifest*.*",
    "**/*_Impl*.*", "**/*Hilt*.*", "**/ComposableSingletons*.*"
)
val directoriosClases = paquetesCubiertos.flatMap { pkg ->
    listOf(
        "intermediates/built_in_kotlinc/debug/**/cl/duoc/costostock/$pkg/**",   // AGP 9 (Kotlin integrado)
        "tmp/kotlin-classes/debug/cl/duoc/costostock/$pkg/**"                    // AGP 8 + plugin kotlin-android
    )
}
val arbolClases = fileTree(layout.buildDirectory) {
    include(directoriosClases)
    exclude(clasesExcluidas)
}
val datosEjecucion = fileTree(layout.buildDirectory) {
    include(
        "outputs/unit_test_code_coverage/debugUnitTest/*.exec",
        "jacoco/testDebugUnitTest.exec"
    )
}

val coberturaPruebas by tasks.registering(JacocoReport::class) {
    group = "verification"
    description = "Reporte de cobertura de las pruebas unitarias (ViewModel, Repository y network)"
    dependsOn("testDebugUnitTest")
    classDirectories.setFrom(arbolClases)
    sourceDirectories.setFrom(files("src/main/java", "src/main/kotlin"))
    executionData.setFrom(datosEjecucion)
    reports {
        html.required.set(true)
        xml.required.set(true)
        html.outputLocation.set(layout.buildDirectory.dir("reports/cobertura/html"))
        xml.outputLocation.set(layout.buildDirectory.file("reports/cobertura/cobertura.xml"))
    }
}

tasks.register<JacocoCoverageVerification>("verificarCobertura") {
    group = "verification"
    description = "Falla si la cobertura de líneas de ViewModel/Repository/network es menor a 80 %"
    dependsOn(coberturaPruebas)
    classDirectories.setFrom(arbolClases)
    sourceDirectories.setFrom(files("src/main/java", "src/main/kotlin"))
    executionData.setFrom(datosEjecucion)
    violationRules {
        rule {
            limit {
                counter = "LINE"
                value = "COVEREDRATIO"
                minimum = "0.80".toBigDecimal()
            }
        }
    }
}

dependencies {
    implementation(libs.androidx.compose.material.icons.extended)

    // ViewModel y Navegación para Jetpack Compose MVVM
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)

    implementation(libs.play.services.location)

    //dependencia para agregar imagenes mediante URL
    implementation("io.coil-kt:coil-compose:2.5.0")

    // Pruebas Unitarias (Kotest + MockK + JUnit Jupiter + Coroutines Test)
    testImplementation(libs.kotest.runner.junit5)
    testImplementation(libs.kotest.assertions.core)
    testImplementation(libs.mockk)
    testImplementation(libs.junit.jupiter)
    testImplementation(libs.kotlinx.coroutines.test)
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    testImplementation("app.cash.turbine:turbine:1.0.0")

    // Room / SQLite para Persistencia Local
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    // Retrofit + Gson
    implementation(libs.retrofit)
    implementation(libs.retrofit.converter.gson)

    // MAPA REAL
    implementation("org.osmdroid:osmdroid-android:6.1.18")

    // Jetpack Compose BOM + UI
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)

    testImplementation(libs.junit)

    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(libs.androidx.junit)

    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)

    // --- NUEVAS LIBRERÍAS PARA EL MÓDULO 3 ---

    // CameraX (Para controlar la cámara del proveedor)
    val camerax_version = "1.3.1"
    implementation("androidx.camera:camera-camera2:$camerax_version")
    implementation("androidx.camera:camera-lifecycle:$camerax_version")
    implementation("androidx.camera:camera-view:$camerax_version")

    // ML Kit Barcode Scanning (Para reconocer el QR al instante)
    implementation("com.google.mlkit:barcode-scanning:17.2.0")

    // ZXing (Para dibujar el QR real en la pantalla del comprador)
    implementation("com.google.zxing:core:3.5.2")
}