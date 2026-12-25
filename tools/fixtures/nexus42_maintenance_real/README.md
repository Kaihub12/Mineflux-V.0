# MineFlux — real maintenance native QA only

**Never copy this fixture into release source, never run in a player's world.**
Candidate built on main `498b652968e0a642957c24d6cda18254f39c7494`. Native execution pins the build-only candidate **ccd0fb41e06ff0792bd85830650bc752c28bb481** (run 51831498840 passed Java21 build/regressions and JAR validations) and independently checks all 46 before/after source blobs, byte hashes and paths. Earlier CI 51828201422 used a test-only fence; this runner tests the actual production-candidate guard and required Mixin. It does not authorize maintenance on real saves, migration, activation, release, or serving. No auto-rearm or restart serving capability is added.

## Execute from an isolated QA branch
Stage these six files under `tools/fixtures/nexus42_maintenance_real/`. A separate Actions job (Ubuntu, checkout fetch-depth 0, Temurin 21, Python 3.12, Gradle cache, **contents: read**, timeout 300m) provisions fresh detached worktrees:
```bash
set -euo pipefail
git worktree add --detach "$RUNNER_TEMP/real-main" ccd0fb41e06ff0792bd85830650bc752c28bb481
git worktree add --detach "$RUNNER_TEMP/real-history" bade9a55c2094cd6e631218a58c297f440b3e143
git worktree add --detach "$RUNNER_TEMP/real-prior" 4a2cc9996eb75a4a3b1dab3f80bb4e564887a148
mkdir "$RUNNER_TEMP/real-maint-results"
PYTHONOPTIMIZE=0 PYTHONDONTWRITEBYTECODE=1 python3 tools/fixtures/nexus42_maintenance_real/run.py \
 "$RUNNER_TEMP/real-main" "$RUNNER_TEMP/real-history" "$RUNNER_TEMP/real-prior" "$RUNNER_TEMP/real-maint-results"
```
The runner validates the published normal v0.55.0 tag/JAR digest/size and generates isolated old-layout 40/41 worlds by the **exact historical seed, verify and reopen script**. No private saves are used. Each original raw byte inventory (except session.lock) is anchored once under POSIX advisory locks and rechecked before and after every mode; irreversible drift aborts all further cases.
The probe Java is only overlaid into the copied scratch project, never the real candidate checkout. Registration plus Gradle run are the only two overlay modifications. No production or Git writes and no pointer/consent creation. Each historical copy inherits loopback server and ephemeral port from the prior script.

Upload evidence on success **or failure**, with no save files:
- results/history.log, release-identity.json, matrix.json, origin-*.json
- results/nexus42-maint-*/*.log, results/nexus42-maint-*/*.json
- results/nexus42-maint-*/nexus42-maint-world/REAL-MAINT-PASS-*
- results/nexus42-maint-*/nexus42-maint-world/REAL-MAINT-CLOCK-*
- results/nexus42-maint-*/nexus42-maint-world/REAL-MAINT-WITNESS
- results/nexus42-maint-*/nexus42-maint-world/REAL-MAINT-GOAL-*

No old MAINT-PASS substitution. The matrix requires all **40** JVMs (two layouts, five modes, probe + independent no-gameplay peer and separate reopen JVMs), exact markers and scoped independent typed disk preservation. If the probe compiles but the game/server fails, marker/readback absence is FAIL; Gradle success alone is insufficient. When possible collect independent cases after a failure, but no aggregate PASS. Historical source mutation aborts immediately.

## Five modes
- admission-before: real PlayerList.canPlayerLogin called normally without creating user; accepted attempt irreversibly prevents arm even with zero players.
- busy: actual pending Santuário generation job (not durable ownership/consent), before first gameplay tick. Arm refuses, does not cancel the existing job. This is not an assertion that every /mf/Trial/Guardian/round outstanding state has been reproduced.
- plan: precommit layout Consumer arms, then final writer refuses before changing exact historical emerald block. Exact exception and lease correlated. Held low-level HubData/claims/profile writer denial and actual native admission check.
- control: same authored device is scheduled by real ServiceBlock; stale guide cleanup and active=false after scheduler consumption; default native outcome. 
- hold: same device/guide setup, explicit arm at exact tick, actual admission refused; no fake-player profile materialized, no claim or HubData changes; callback consumed without ACTIVE write, guide UUID retained stale. Exact tracked priming effects only in copy. No timer is rescheduled or cleared by hand.
All modes test wrong thread and owner/nonce where relevant; actual integrated graphical client and real network handshake are **still outstanding**, not asserted. All pinned chunk windows require FULL+entity ticking; actual foreign entity and two historical chests (item/opaque nonce) witnessed. Candidate dimensions checked virgin, zero resident candidate chunks/entities/players and no opt-in markers before probe and after checkpoint; no candidate generation request.

## Independent readback
Each replica records native start/end world ticks, arm boundary, phase/nonce/history, exact authored device/guide coordinate and UUID. Its separate no-gameplay peer reproduces **the observed** clock and arm boundary without probe actions (not always unarmed). Zero-tick busy/admission startup must retain RAID bytes exactly. Readback in new JVM explicitly verifies default disarmed, then arms *before pinning* for a read-only witness; it never claims pre-arm startup was protected. This is a separately closed copied world and cannot resume automatically. The native probe reloads target state and exact guide existence/generation and reports no duplicated service callback. The closed Python oracle independently checks actual Anvil typed target block/state/scheduler and stable UUID/role/type/generation/opaque tag; normalization is solely ACTIVE at one exact cell and HubGeneration of the unique known guide (control deletion explicitly validated). Untouched cell/property/entity payload comparison remains strict.
- Profiles and MineFlux metadata are byte exact in **all** five modes. Unknown/add/remove paths fail. Closed candidate roots/metadata must match exact before and peer; only already proven empty RAID schema with exact integer Tick advance, matched peer SHA and typed digest can differ at authorized known paths. Typed RAID raw bytes ≤4096 are retained with hashes and parse errors.
- Non-target scoped NBT/Anvil/POI contents are compared to the original *and* independent peer; unexplained semantic differences are HOLD, not relabeled vanilla. If control removal changes chunk membership, HOLD. Unknown tag/typed difference/addition/removed file is not waived. Full raw inventory retained even in HOLD. Only scoped old mineflux dimensions, profiles and world/data/candidate roots are gated, not arbitrary overworld saves/mods or offline external user data.
- No whole-save immutability, migration/backup safety, FPS, launcher, graphical client or human multiplayer claimed. Subsequent operational safety would require explicit separate consent and more validation. Default no caller of production tryArm continues unchanged.

## Validation performed here
44 production AST/NeoForge build already completed in separate exact candidate QA. This package: 1 native Java AST parse, Python parse, local synthetic reader 5 complete paired exercise/reopen modes + 15 adversarial rejects; Sol independently 2 expected normalizations/10 deviations. No native JVM executed **yet** for this new runner. The synthetic tests use handcrafted NBT and Anvil sectors and the same pinned oracle. Runner calls them before native execution.
