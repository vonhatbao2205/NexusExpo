# Rules for helper agents (Codex) working in this repository

* Project root: `/home/bao/Projects/Mobile/NexusExpo` (NixOS). **Every** shell command that needs
  Java/Gradle/Android SDK/NDK/Rust must run through the dev shell:
  `nix develop /home/bao/Projects/Mobile/NexusExpo --command <cmd>` (e.g. `nix develop --command ./gradlew :core:data:testDebugUnitTest`).
* Gradle: AGP 9.5.2 (built-in Kotlin, **do not** apply `org.jetbrains.kotlin.android`), Kotlin 2.4.21,
  Gradle 9.9.2, JDK 21, compileSdk 37 (if the platform is not installed yet use 36), minSdk 26.
  Dependencies come from `gradle/libs.versions.toml`; you may **add** entries there but never change existing versions.
* Only edit the files/directories your task owns (listed in your task). Never edit `app/`, `core/map-engine/`,
  `core/designsystem/`, `feature/`, `core/model/` (read-only contracts) unless your task says so.
  If a contract in `core/model` is genuinely insufficient, write the proposal into your final report instead of changing it.
* Other agents and a human-led session build the same Gradle project concurrently. If Gradle waits on a lock, just wait.
  Do not run `./gradlew clean` and do not delete other modules' build dirs.
* Do **not** run `git commit`, `git reset`, `git checkout` or `git stash`. The lead will commit.
* No secrets: the Supabase **publishable** key is fine to use; never use or ask for a service-role key.
* Code style: idiomatic Kotlin, small focused classes, KDoc on public APIs, no dead code, no TODO placeholders.
* Finish with a concise report: files created, how to build/test, test results (paste the summary line), known limitations.
