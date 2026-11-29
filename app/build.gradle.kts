import java.util.Properties

plugins {
    alias(libs.plugins.roborazzi)
    alias(libs.plugins.baselineprofile)
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

// Supabase URL + publishable key. The publishable key is designed to ship inside
// client apps (all data access is governed by RLS). Override in local.properties.
val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}
fun prop(key: String, default: String) = (localProps.getProperty(key) ?: default)

android {
    namespace = "com.nexus.expo"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.nexus.expo"
        minSdk = 26
        targetSdk = 36
        versionCode = 10
        versionName = "2.1.4"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("String", "SUPABASE_URL", "\"${prop("supabase.url", "https://uncssojxbyaxejlxcdyw.supabase.co")}\"")
        buildConfigField("String", "SUPABASE_KEY", "\"${prop("supabase.key", "sb_publishable_97jh2cx9Fqjcm9SYhbT0cA_ElgClmyh")}\"")
        ndk { abiFilters += listOf("arm64-v8a", "x86_64") }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName("debug")
        }
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    androidResources { generateLocaleConfig = true }
    testOptions.unitTests.isIncludeAndroidResources = true
    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1,INDEX.LIST,DEPENDENCIES}" }
}

composeCompiler {
    stabilityConfigurationFiles.add(layout.projectDirectory.file("compose-stability.conf"))
    if (providers.gradleProperty("composeReports").map(String::toBoolean).getOrElse(false)) {
        reportsDestination.set(layout.buildDirectory.dir("compose/reports"))
        metricsDestination.set(layout.buildDirectory.dir("compose/metrics"))
    }
}

kotlin { jvmToolchain(21) }

roborazzi {
    outputDir.set(layout.projectDirectory.dir("src/test/screenshots"))
}

// `-PmapPreview` turns on MapPreviewTest, which renders the venue map to build/map-previews for visual work.
// Those images are previews, never baselines.
val mapPreview = providers.gradleProperty("mapPreview").isPresent
tasks.withType<Test>().configureEach { systemProperty("nexus.mapPreview", mapPreview) }

dependencies {
    baselineProfile(project(":baselineprofile"))
    implementation(libs.profileinstaller)
    implementation(libs.jankstats)
    implementation(project(":core:model"))
    implementation(project(":core:map-engine"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:data"))
    implementation(project(":core:routing"))
    implementation(project(":feature:venue3d"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.zxing.core)
    implementation(libs.material3.adaptive)

    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)
    testImplementation(libs.junit)
    testImplementation(libs.truth)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.roborazzi.core)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.robolectric)
    testImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.junit)
}
