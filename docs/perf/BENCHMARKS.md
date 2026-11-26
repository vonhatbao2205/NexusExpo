# Running the Android benchmarks

Use one connected API 33+ device or emulator and the project dev shell. The profile producer and benchmarks compile without a connected device. The generator uses the non-minified release target. The timing tests use its minified, profileable benchmark counterpart.

## Generate the guest profile first

```sh
nix develop /home/bao/Projects/Mobile/NexusExpo --command ./gradlew --max-workers=1 :app:generateReleaseBaselineProfile
```

The generator cold-starts the app, skips onboarding if present, continues as a guest when prompted, pans and double-taps to zoom the map, opens all four tabs and flings the Agenda and Exhibitors lists. English and Vietnamese selectors are centralized in `baselineprofile/src/main/java/com/nexus/expo/benchmark/ExpoJourney.kt`. It grants the target notification permission during setup on API 33+. Start with a signed-out or guest profile.

Review `app/src/release/generated/baselineProfiles/baseline-prof.txt` before building the release. The consumer plugin packages the generated file into subsequent builds. Ordinary assembly does not collect a new device profile.

## Measure startup and scrolling

```sh
nix develop /home/bao/Projects/Mobile/NexusExpo --command ./gradlew --max-workers=1 \
  :baselineprofile:connectedBenchmarkReleaseAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.class=com.nexus.expo.benchmark.StartupBenchmark,com.nexus.expo.benchmark.ScrollBenchmark
```

`StartupBenchmark` sets up the guest outside the measurement and records ten launches for each combination of cold/warm and no compilation/partial compilation with a required baseline profile. Compare time to initial display for the same startup mode. `ScrollBenchmark` enters Agenda outside the measured block and records frame timing for five down/up flings. Compare the frame-duration and frame-overrun percentiles. Keep the venue, device, display refresh rate, locale and power state the same across runs.

For an emulator timing run, append `-Pandroid.testInstrumentationRunnerArguments.androidx.benchmark.suppressErrors=EMULATOR` if the runner reports that configuration error. Use emulator results for comparisons on that image. Absolute frame and startup costs depend on the hardware. The Gradle run prints the paths to the benchmark JSON and Perfetto traces under the producer module's connected test outputs.

## Host checks

```sh
nix develop /home/bao/Projects/Mobile/NexusExpo --command ./gradlew --max-workers=1 :baselineprofile:assemble :app:assembleRelease
nix develop /home/bao/Projects/Mobile/NexusExpo --command ./gradlew --max-workers=1 :core:designsystem:verifyRoborazziDebug
nix develop /home/bao/Projects/Mobile/NexusExpo --command ./gradlew --max-workers=1 :core:routing:testDebugUnitTest --rerun --tests '*VenueRoutingTest' :core:map-engine:test --rerun --tests '*VenueMapProfileTest'
```

Host timings are in the JUnit XML under each module's `build/test-results`. Screenshot verification uses native graphics on simulated API 35 and a fixed frame clock. To intentionally update the six light/dark PNGs in `core/designsystem/src/test/screenshots`, run `:core:designsystem:recordRoborazziDebug` and review the image changes.
