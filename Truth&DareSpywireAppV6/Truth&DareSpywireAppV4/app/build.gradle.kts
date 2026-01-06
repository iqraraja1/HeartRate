plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.jetbrains.kotlin.android)
    id("androidx.navigation.safeargs.kotlin") // SAFE ARGS
    id("com.google.devtools.ksp")
    id("com.google.gms.google-services")
    id("com.google.firebase.crashlytics")

}

android {
    namespace = "com.truthdare.spinthebottle"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.truthdare.spinthebottle"
        minSdk = 23
        targetSdk = 35
        versionCode = 6
        versionName = "1.5"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildFeatures {
        viewBinding = true
    }

    buildTypes {
        release {
            resValue("string", "admob_app_id", "ca-app-pub-1296121560012603~3932785422")
            resValue("string", "admob_inter_ids", "ca-app-pub-1296121560012603/2432001499")


            isMinifyEnabled = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }

        debug {
            resValue("string", "admob_app_id", "ca-app-pub-3940256099942544~3347511713")
            resValue("string", "admob_inter_ids", "ca-app-pub-3940256099942544/1033173712")

            isMinifyEnabled = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_1_8
        targetCompatibility = JavaVersion.VERSION_1_8
    }
    kotlinOptions {
        jvmTarget = "1.8"
    }

}

dependencies {

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.appcompat)
    implementation(libs.material)
    implementation(libs.androidx.activity)
    implementation(libs.androidx.constraintlayout)
    implementation(libs.androidx.lifecycle.viewmodel.android)
//    implementation(libs.firebase.crashlytics.buildtools)
//    implementation(libs.androidx.core.animation)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)

    // Room dependencies
    implementation(libs.roomRuntime)
    implementation(libs.roomKtx)

    implementation(libs.kotlin.stdlib)

    implementation(libs.lifecycle.viewmodel.ktx)

    // ViewModel + LiveData
    implementation(libs.lifecycle.viewmodel)
    implementation(libs.lifecycle.livedata)
    ksp(libs.room.compiler)
    ksp(libs.lifecycle.compiler)


    // Coroutines
    implementation(libs.coroutines.android)
    // for notification
    implementation(libs.work.runtime.ktx)

//    gson
    implementation(libs.gson)

//    navigation
    implementation(libs.navigation.fragment.ktx)
    implementation(libs.navigation.ui.ktx)

    implementation(libs.sdp.android)
    implementation(libs.ssp.android)

    implementation(libs.lottie)

    // firebase dependencies
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.analytics)
    implementation(libs.firebase.crashlytics)
    implementation(libs.firebase.messaging)
    implementation(libs.firebase.config)

//    Admob ads sdk
    implementation(libs.play.services.ads)
    implementation(libs.user.messaging.platform)



}