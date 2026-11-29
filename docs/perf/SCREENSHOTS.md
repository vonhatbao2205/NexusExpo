# Screenshot tests

Run from the project root. The tests use Robolectric API 35 with native graphics and run on the host.

## Verify a change

```sh
nix develop --command ./gradlew :core:designsystem:verifyRoborazziDebug :app:verifyRoborazziDebug :app:testDebugUnitTest
```

A changed image fails the corresponding unit test. Each module writes its JUnit report under `build/reports/tests/testDebugUnitTest/` and its screenshot report to `build/reports/roborazzi/debug/index.html`.

## Update a baseline

Record the suite whose appearance changed, inspect the resulting PNGs, then run verification above.

```sh
nix develop --command ./gradlew :core:designsystem:recordRoborazziDebug
nix develop --command ./gradlew :app:recordRoborazziDebug --tests 'com.nexus.expo.testing.ScreenScreenshotTest'
```

- `core/designsystem/src/test/screenshots/` contains light and dark component groups. The search group shows empty, populated and focused fields. The celebration group captures the check and confetti at 864 ms on a glass surface with a null backdrop.
- `app/src/test/screenshots/` contains the Agenda, Exhibitors, Profile and Session detail screens in both themes at 411 × 891 dp, mdpi. Agenda also has Vietnamese baselines. The entry badge is recorded upright, and the four screens and the badge are also recorded in landscape at 891 × 411 dp (`-land`), where Agenda and Exhibitors use their one-row headers and the badge lies on its side.
- The app tests use the shipped venue fixture, in-memory visitor data and a simulated expo clock set to day one at 09:45. A venue copy change can affect a baseline. The directory warms the bundled logos for the visible rows before rendering.
