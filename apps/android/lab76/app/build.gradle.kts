import java.security.MessageDigest
import groovy.json.JsonSlurper

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val uploadKeystore = providers.environmentVariable("VM_UPLOAD_KEYSTORE").orNull
val uploadStorePassword = providers.environmentVariable("VM_UPLOAD_STORE_PASSWORD").orNull
val uploadKeyAlias = providers.environmentVariable("VM_UPLOAD_KEY_ALIAS").orNull
val uploadKeyPassword = providers.environmentVariable("VM_UPLOAD_KEY_PASSWORD").orNull
val uploadSigningConfigured = listOf(
    uploadKeystore, uploadStorePassword, uploadKeyAlias, uploadKeyPassword
).all { !it.isNullOrBlank() }

android {
    namespace = "org.visionmachine.agriclinic"
    compileSdk = 36

    defaultConfig {
        applicationId = "org.visionmachine.agriclinic.lab076"
        minSdk = 26
        targetSdk = 36
        versionCode = 17
        versionName = "0.7.8-lab76-guide"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "BUILD_CHANNEL", "\"lab-0.7.8-r40-private\"")
        buildConfigField("boolean", "IS_PUBLIC_RELEASE", "false")
    }

    signingConfigs {
        if (uploadSigningConfigured) {
            create("upload") {
                storeFile = file(uploadKeystore!!)
                storePassword = uploadStorePassword
                keyAlias = uploadKeyAlias
                keyPassword = uploadKeyPassword
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (uploadSigningConfigured) {
                signingConfig = signingConfigs.getByName("upload")
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation("com.github.mik3y:usb-serial-for-android:3.9.0")
    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.8.7")
    implementation("androidx.exifinterface:exifinterface:1.4.1")
    implementation("com.microsoft.onnxruntime:onnxruntime-android:1.31.1")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation(platform("androidx.compose:compose-bom:2024.10.01"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    // The older transitive Espresso uses a removed InputManager API on recent Android images.
    androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")
}

val verifyPackagedRgbManifest by tasks.registering {
    doLast {
        val manifestFile = file("src/main/assets/vision_rgb_model.json")
        check(manifestFile.exists()) { "Missing vision_rgb_model.json manifest" }
        @Suppress("UNCHECKED_CAST")
        val card = JsonSlurper().parse(manifestFile) as Map<String, Any>
        check(card["default_mode"] == "default_school_balanced") {
            "Default mode must remain default_school_balanced; found ${card["default_mode"]}"
        }

        fun checkModelEntry(label: String, entry: Map<String, Any>) {
            val modelName = entry["model_file"] as String
            val expectedSha = entry["model_sha256"] as String
            val expectedBytes = (entry["model_bytes"] as Number).toLong()
            val modelFile = file("src/main/assets/$modelName")
            check(modelFile.exists()) { "Missing packaged RGB model asset ($label): $modelName" }
            check(modelFile.length() == expectedBytes) {
                "Packaged model size mismatch ($label): actual=${modelFile.length()} expected=$expectedBytes"
            }
            val actualSha = MessageDigest.getInstance("SHA-256")
                .digest(modelFile.readBytes())
                .joinToString("") { "%02x".format(it) }
            check(actualSha == expectedSha) {
                "Packaged model SHA mismatch ($label): actual=$actualSha expected=$expectedSha"
            }
        }

        checkModelEntry("top_level_default", card)
        @Suppress("UNCHECKED_CAST")
        val modes = card["modes"] as Map<String, Map<String, Any>>
        check(
            modes.containsKey("default_school_balanced") &&
                modes.containsKey("tomato_leaf_seed2026") &&
                modes.containsKey("lightweight_qat_int8")
        ) {
            "Manifest must define default_school_balanced, tomato_leaf_seed2026, and lightweight_qat_int8 modes"
        }
        check(modes["default_school_balanced"]!!["is_default"] == true) { "default_school_balanced must be marked is_default=true" }
        check(modes["tomato_leaf_seed2026"]!!["is_default"] == false) { "tomato_leaf_seed2026 must NOT be default" }
        check(modes["tomato_leaf_seed2026"]!!["required_crop"] == "tomato") { "tomato_leaf_seed2026 must require crop=tomato" }
        check(modes["tomato_leaf_seed2026"]!!["required_organ"] == "leaf") { "tomato_leaf_seed2026 must require organ=leaf" }
        check(modes["lightweight_qat_int8"]!!["is_default"] == false) { "lightweight_qat_int8 must NOT be default" }
        modes.forEach { (modeKey, modeCard) -> checkModelEntry(modeKey, modeCard) }

        val abis = listOf("arm64-v8a", "armeabi-v7a", "x86_64", "x86")
        abis.forEach { abi ->
            val so = file("src/main/jniLibs/$abi/libvmrgb.so")
            check(so.exists() && so.length() > 0) { "Missing canonical JPEG JNI library for ABI: $abi" }
        }
    }
}

tasks.matching { it.name == "preBuild" || it.name == "preReleaseBuild" }.configureEach {
    dependsOn(verifyPackagedRgbManifest)
}
