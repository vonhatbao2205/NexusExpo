package com.nexus.expo.benchmark

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {
    @get:Rule val profile = BaselineProfileRule()

    @Test fun guestVisit() = profile.collect(packageName = APP) {
        pressHome()
        ExpoJourney.launch(this)
        ExpoJourney.mapAndTabs(device)
    }
}
