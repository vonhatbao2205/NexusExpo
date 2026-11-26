plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin { jvmToolchain(21) }

dependencies {
    api(project(":core:model"))
    testImplementation(libs.junit)
    testImplementation(libs.truth)
}

// Host-only measurement of the bundled venue. Production sources stay independent of the harness.
kotlin.sourceSets.test { kotlin.srcDir(rootProject.file("docs/perf/map")) }
