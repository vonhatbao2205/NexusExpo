# NEXUS EXPO Android benchmark run

Run started on 26 November 2026 in the main checkout at `64d2fcf` with the working-tree changes present. The assigned device was `emulator-5554`, AVD `nexus36`, Android 16 / API 36, x86_64, 1080 × 2400 at 60 Hz.

## Journey

Updated `baselineprofile/src/main/java/com/nexus/expo/benchmark/ExpoJourney.kt` to find the floating navigation controls by their English or Vietnamese child labels, and to distinguish Agenda and Exhibitors screen titles from identically named tabs. The Explore check accepts the localized search hint or the editable field exposed above it. The You check waits for the entry badge. List flings start above the floating tabs. During collection, down and up flings reached different sessions and different directory entries on the emulator.

## Run status

Profile generation is in progress. Device timings, release smoke evidence and a final summary will follow.
