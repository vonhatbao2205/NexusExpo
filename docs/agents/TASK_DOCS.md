# Task: README.md (Vietnamese) + architecture docs

You own: `README.md`, `docs/ARCHITECTURE.md`, `docs/AI_USAGE.md`. Read-only: everything else.

The project is a midterm submission for the course "Phát triển phần mềm cho thiết bị di động" (assignment PDF
requirements are summarised below). Write in **Vietnamese** (technical terms may stay English), clear and
well-structured, with tables and mermaid diagrams where useful. Every claim must match the actual code —
open the files and cite paths (e.g. `core/map-engine/src/main/kotlin/com/nexus/expo/mapengine/HitTester.kt`).

## README.md must contain (required by the assignment)
1. Mô tả đề tài — đề tài số 4 "Sơ đồ phòng hội nghị/triển lãm": NEXUS EXPO 2026, các khu lấy cảm hứng từ triển lãm
   thật (see `tools/venuegen/generate.py` ZONE_META), 2 tầng, số đối tượng mỗi tầng (L1 211, L2 64, tổng 275 —
   verify from the JSON), trạng thái hiển thị, tính năng chính (bản đồ 2D/2.5D, 3D on-demand, lọc/tìm kiếm, bottom
   sheet 3 tab, lịch trình + tối ưu tuyến (Rust), đăng ký phiên/đặt phòng họp, tài khoản Supabase, nhắc lịch,
   thẻ QR, đa ngôn ngữ, chế độ tối/đêm).
2. Hướng dẫn chạy: Android Studio (JDK 21, compileSdk 37 / AGP 9.5) **and** the Nix flake (`nix develop`,
   `./gradlew :app:installDebug`), emulator notes, optional Supabase config via `local.properties`
   (`supabase.url`, `supabase.key`), how to regenerate data (`python3 -I tools/venuegen/generate.py`) and rebuild
   the Rust core (`scripts/build-rust.sh`). Mention that prebuilt `.so` + bindings are committed.
3. Kiến trúc mã nguồn: module graph (mermaid), packages, layers (data / state / rendering), DI (Hilt).
4. Cách tổ chức dữ liệu: venue JSON schema (`core/model/.../venue/Venue.kt`), mock data generator, Room tables,
   Supabase schema (`supabase/migrations`), RLS, triggers (capacity/waitlist, exclusion constraint for rooms).
5. Công thức chuyển đổi tọa độ: world → scene (`Projection.kt`: rotation φ + tilt θ, z elevation), scene → screen
   (`Camera.kt`: `screen = scene·scale + offset`, inverse), focal zoom formula, pan clamp invariant (the centre of the
   visible area is always over the map), inverse floor projection.
6. Phương pháp hit-testing: `HitTester.kt` + `SpatialGrid.kt` — inverse camera, grid candidates, even-odd
   point-in-polygon on silhouettes (top + visible sides + dome caps), front-most by depth, touch-slop fallback by
   distance to edges, eligibility when filtered; tests (4,125 centroid taps) in `core/map-engine/src/test`.
7. Quản lý trạng thái: `MapViewModel` as single source of truth (`MapUiState`, `MapSavedState` in SavedStateHandle
   — selection/filter/level/view mode/camera survive rotation), selection vs. plan (multi-selection) semantics,
   two-way sync canvas ⇄ bottom sheet, filter consistency policy (selected object kept and marked), Reset View
   only moves the camera, offline-first repositories (Room + outbox + SyncWorker), Realtime seats.
8. Tối ưu hiệu năng: one Canvas; geometry projected once per projection/height change (`ProjectedScene`), `PathPool`
   reuses `Path` objects, `MapRenderModel` precomputes colours, labels measured once (`MapLabels`), pan/zoom only
   changes the transform, label collision with a preallocated array, spatial grid, Rust routing off the main thread,
   3D Filament engine created only on demand, Gradle/memory settings.
9. Đường dẫn video: leave a clearly marked placeholder `[[VIDEO_LINK]]`.
10. Nhật ký sử dụng AI Agent: short summary + link to `docs/AI_USAGE.md`.

## docs/AI_USAGE.md
An honest log: which AI agents were used (Claude Code as the lead agent; OpenAI Codex CLI agents for delegated
non-visual tasks — see `docs/agents/*.md` for each brief), what each produced (Rust routing core + bindings;
content catalogue + `:core:data`; engine tests + data-set tests + seed + CI; localisation + VM tests; docs),
known errors/limitations found and how they were checked/fixed (e.g. the camera clamp "half visible" claim was wrong
and was corrected to the real invariant, compileSdk 37.1 requirement → Compose BOM pinned, memory budget, duplicate
Hilt bindings during integration). Leave a section "Kiểm tra và chỉnh sửa của sinh viên" with bullet placeholders
for the student to fill in personally. Do not invent facts you cannot verify from the repository or git history.

## docs/ARCHITECTURE.md
Deeper technical doc: rendering pipeline diagram, data flow diagram, sequence diagram for "long-press → plan → route",
level-of-detail table, legend of visual states.
