# Task: harden the backend and the `:core:data` layer

Read `docs/agents/AGENT_RULES.md` (in the main checkout `/home/bao/Projects/Mobile/NexusExpo`) first; every rule there applies.

You work in your own git worktree: `/home/bao/Projects/Mobile/NexusExpo-wt/codex-backend` (branch `codex/backend-hardening`).
Run the dev shell from there: `cd /home/bao/Projects/Mobile/NexusExpo-wt/codex-backend && nix develop /home/bao/Projects/Mobile/NexusExpo --command <cmd>`.
Leave your changes uncommitted in that worktree; the lead merges them.

While you work, the lead and another agent are redesigning the whole UI (`app/`, `core/designsystem/`, `feature/`)
and re-laying out the venue (`tools/venuegen/`, the venue JSON asset). None of that is yours.

## You own
- `core/data/**` (implementation, tests, Room schema JSON)
- `supabase/**` (new migration files only, never edit the two applied migrations)
- `tools/supabase/**`

Read-only contracts: `core/model/**`. The public repository interfaces and domain types must stay source compatible,
because the UI depends on them. If a contract is genuinely wrong, describe the change in your report instead.

## Goals
1. **Correctness audit of `:core:data`.** Read every file. Look for and fix real bugs:
   - `SyncWorker` / outbox (`Pending`): retries, revision handling, idempotency, what happens on sign-out mid-sync,
     account switches, partial failures. Make sure a failed push never loses a local change.
   - `LiveVenue` realtime: channel lifecycle (foreground/background, network loss, re-subscribe), leaks of
     coroutines or channels, duplicate subscriptions, refetch storms after reconnect (debounce/coalesce).
   - `Reservations`: error mapping (offline vs. full vs. slot taken vs. auth expired), server-authoritative state,
     race between optimistic UI and realtime updates.
   - `AccountRepository` / `AccountCache`: session refresh, sign-out cleanup of every per-account table, guest mode.
   - `SessionReminderScheduler`: rescheduling after reboot/time change, cancelling on unregister, duplicates.
   - `NetworkMonitor`: callback unregistering, initial state.
2. **Performance of the data layer.**
   - `AssetVenueRepository` decodes a large JSON asset on first use. Measure decode time in a JVM test against the real
     asset (`app/src/main/assets/venue/nexus_expo_2026.json`), make sure it runs on `Dispatchers.IO`/`Default`
     exactly once, is shared by all callers, and that lookups (`objectById`, `sessionsByObject`, etc. if present)
     are precomputed instead of recomputed per call. Report before/after numbers.
   - Room: indices for every query's WHERE/ORDER columns, `Flow` queries that emit only on relevant changes
     (`distinctUntilChanged`), no main-thread DB access. If you change entities, bump the Room version with a proper
     migration and commit the new schema JSON.
   - Flows exposed as `StateFlow` should not restart expensive upstream work for each collector (`shareIn`/`stateIn`
     in a long-lived scope where appropriate).
3. **Supabase.** Current advisor findings on the live project:
   - `public.rls_auto_enable()` is `SECURITY DEFINER` and executable by `anon` and `authenticated` via RPC.
     Write a migration that revokes EXECUTE from `public`, `anon` and `authenticated` (keep it working for its
     event-trigger purpose).
   - Unused indexes: `sessions_venue_object_idx`, `registrations_session_idx`, `room_busy_room_idx`. Decide from the
     queries in `core/data` and the triggers in the migrations whether each one is actually needed (an index used by a
     trigger or a realtime filter on a small demo dataset can look unused). Keep or drop with a written reason.
   - Review all RLS policies for the `(select auth.uid())` initplan pattern, missing `to authenticated` role scoping,
     and functions without `set search_path = ''`. Fix in a new migration named
     `supabase/migrations/20261126120000_hardening.sql`.
   - Do **not** apply anything to the live project. The lead reviews the SQL and applies it.
4. **Tests.** Add focused JVM/Robolectric tests for every bug you fix (the existing ones are in `core/data/src/test`).
   Run: `./gradlew :core:data:testDebugUnitTest` and `./gradlew :core:model:test`. All must pass.

## Constraints
- RAM is tight (15 GB shared with an emulator and three other agents). Run one Gradle command at a time, only the
  modules you need, never `clean`, never start an emulator, never `adb`.
- No new dependencies unless clearly justified in the report.
- Keep KDoc on public APIs; no dead code, no TODOs.

## Report (final message)
Files changed, each bug found (symptom, cause, fix, test), the SQL migration summary with keep/drop decisions,
perf numbers, test summary lines, and anything the lead must do (e.g. dashboard settings such as leaked-password
protection, which is not SQL).
