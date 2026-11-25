plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "com.nexus.expo.routing"
    compileSdk = 37
    defaultConfig {
        minSdk = 26
        consumerProguardFiles("consumer-rules.pro")
    }
}

kotlin { jvmToolchain(21) }

dependencies {
    api(project(":core:model"))
    implementation("${libs.jna.get()}@aar")
    // Android UniFFI bindings annotate the API 34 system cleaner with @RequiresApi.
    compileOnly(libs.androidx.core.ktx)
    testImplementation(libs.junit)
    testImplementation(libs.truth)
}
