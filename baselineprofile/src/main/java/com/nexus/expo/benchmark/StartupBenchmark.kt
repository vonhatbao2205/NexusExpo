package com.nexus.expo.benchmark

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class StartupBenchmark {
    @get:Rule val benchmark = MacrobenchmarkRule()

    @Test fun coldNone() = startup(StartupMode.COLD, CompilationMode.None())
    @Test fun warmNone() = startup(StartupMode.WARM, CompilationMode.None())
    @Test fun coldProfile() = startup(StartupMode.COLD, CompilationMode.Partial(BaselineProfileMode.Require))
    @Test fun warmProfile() = startup(StartupMode.WARM, CompilationMode.Partial(BaselineProfileMode.Require))

    private fun startup(mode: StartupMode, compilation: CompilationMode) = benchmark.measureRepeated(
        packageName = APP,
        metrics = listOf(StartupTimingMetric()),
        compilationMode = compilation,
        startupMode = mode,
        iterations = 10,
        setupBlock = {
            if (iteration == null || iteration == 0) ExpoJourney.launch(this)
            pressHome()
        },
    ) { startActivityAndWait() }
}
