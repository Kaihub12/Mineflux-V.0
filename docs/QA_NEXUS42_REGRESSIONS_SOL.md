# Nexus 42 — independent migration acceptance gates (Sol)

**Status:** implementation of disposable test harnesses; Java 21 parsing and shell/Python syntax validated, plus historical overlay entrypoint dry run. No NeoForge compile/start/gameplay has been executed here. Do not cite as a passing CI/real migration or published-JAR proof.

## 1. Historical source gate, before opt-in

Use a clean candidate checkout with both staging dimensions and the new `NexusRaizes42` source, historical masks unchanged, Gradle 8.12/Java 21 and the actual verified official 0.55.0 git tag in local history. Copy `tools/` from this bundle into candidate; do not copy any generated build data. The root coordinator alone pins the official stable commit and invokes/adds a CI job. No changes to shared `build.yml` supplied.

```bash
export MINEFLUX_NEXUS42_BASE_SHA="$(git rev-parse 'refs/tags/v0.55.0^{commit}')"
bash tools/test_nexus42_legacy_upgrade.sh "$PWD"
```

A separate `gitdir` can be supplied through `MINEFLUX_NEXUS42_GIT`; optional `MINEFLUX_QA_INIT` points to a verified offline Gradle init script. Test requires exact official tag and old `mod_version=0.55.0`, not a moving branch. All server worlds are disposable, created under unique `build/nexus42-legacy-{40,41}-*`. No user world is read or modified. No `gradlew` upgrade, no push.

For each layout, three independent dedicated server JVMs: (1) actual historical source, v40 from historical `HubLayout` and v41 from historical `HubManager`; (2) candidate with same generated world/data plus crash after real `saveEverything`; (3) candidate reopen. QA-only overlay compiles the fixture into isolated copies of each source tree; this is **not** a proof of bytes of a distributed JAR. Real FakePlayers/native NBT/server paths are used; no human multiplayer or graphics inference.

Assertions intentionally combine source and physical evidence:
- layout and generation unchanged; old mask bytes identical; hash of >100k actual stable block IDs in historical authored positions; custom emerald/lapis/gold witness blocks; chest inventory + opaque NBT in old hub/private mine/outside.
- real historical claimed discovery bit/2,500 FC, no new or duplicate grant; source ledger retained.
- old personal inventory, vanilla XP/level, unknown persistent NBT; selected tool/gear/profile/return dimension and all profile fields before login, after recovery and after reopen. Real pending receipt and in-flight mining generated via existing MineManager and GameMode event, not fabricated payout. Recovery settles same resources once, old receipt sells once, packet replay cannot credit again; other actor untouched. Only transitory bound loan may be removed.
- stable generation-1 guide UUID, opaque managed anchor entity NBT, foreign display UUID; independent raw `.mca` entity region audit for duplicates and anchor-tag cardinality/nonce before and after candidate. No forced reconciliation in candidate; actual tick hooks exercised.
- no new staging region/entities/POI contents, no new migration journal on legacy open.
- valid 40/41 retain old services until explicit migration opt-in; if compatibility cannot safely persist, explicit `MINEFLUX_NEXUS42_DIAGNOSTIC_FALLBACK=1` allows **diagnostic only** for safe archive/external return with blocked legacy mutation. This is a compatibility degradation, not full parity or release acceptance. Default requires ACTIVE on both layouts.

The seed uses actual old layout files and real MineFlux data, not the user's personal save. It doesn't cover every historic pre-40 save or unsupported mod combinations. Historical actual profile attachments are reconstructed into FakePlayers from full saved NBT; the fixture is not a vanilla PlayerList handshake or two-client network test.

## 2. Adapter-level real runtime regression (not opt-in)

After gate 1 passes, use one *disposable* successful historical `build/nexus42-legacy-*/nexus-42-legacy-world` path. The second script clones it into a fresh test world, checks all three phase markers and source nonce, and only edits the clone. No production migration is requested; no production journal or staging writer may run. This is a direct adapter exercise, not an authorization bypass or evidence the runtime grants a permit correctly in the game.

```bash
bash tools/test_nexus42_adapters.sh "$PWD" "$PWD/build/nexus42-legacy-41-XXXXXX/nexus-42-legacy-world"
```

Three candidate server JVMs: write/abrupt stop, resume/abrupt stop, reopen. Calls actual `HiddenNexusData.readVerifiedLegacy` and `Profile.claimNexusDiscovery`: old claim imports only, unrelated new claim adds exact reward once, CAS stamp and balance verified in same actual `.dat`, ordinary Profile.save preserves stamp and unknown NBT, changed/unknown source HOLD; replay across two process restarts no duplicate and peer unchanged. The actual old claim NBT file hash remains equal.

Geometry `Nexus42GeometryAdapter.prepare()` checks real registry/shape code; fixture uses the explicit **test-only** scoped permit in isolated staging after exact preflight. It rejects old dimension and denied permit, verifies one bounded partial sector (the manifest's sorted chunk (-7,-2)) on disk; restarts from cursor0, verifies previously matched cells are not overwritten, exact final scan; foreign chest/opaque NBT and distinct entity in two other stages must cause preflight FOREIGN and survive restart. Each `scan` <=128 ops, each `apply` <=128 ops/32 writes. No global tick scheduler performance evidence, no full 110-sector runtime validation. Iris owns full-shape/footprint witness; Rio owns mine geometry. This gate uses actual filesystem/profile/BlockState on dedicated NeoForge but has not yet run.

## 3. Production opt-in gate (blocked until Nina's runtime/backup API is integrated)

Required independent E2E, don't infer from #1/#2:
1. Seed historical 40/41, two actors, claims/pending receipt/round/unknown stored fields. Ensure active jobs block opt-in and leave previous service unchanged. Settle through supported old service; server operator prepares unique request nonce. Nonoperator, wrong world/nonce, non-idle, missing/malformed/unverified backup, refusal all fail closed, no staging writes/pointer. Test genuine offline CLI, acquire world session.lock, inventory all backup files and digest; bind request identity and verify actually copied bytes, not a synthetic `backupVerified=true` boolean.
2. Opt in using actual authoritative runtime API. Check new `mineflux:nexus_v2` isolated, never old `mineflux:hub` geometry/entities. Observe real partial sectors/journal, interrupt JVM only after durable persisted world step (ideally before commit marker if explicit QA hook is available), restore in a second JVM. Validate re-authenticated journal/pinned backup/ownership/source, replay no old writes, no duplication. Foreign staging content/BE/player/entity or corrupted journal should go HOLD; no bridge route into it. Repeat without foreign input in separate disposable world until all sectors exact + manifest + committed active pointer.
3. Before pointer READY old services still available when compatible; after switch archive protected, no economic/interaction/teleport credit from ARCHIVE, new service available only in current new dimension. Check new NPC UUIDs and sign/geometry actual registry, legacy entities/NBT remain unchanged, real returns/noncolliding floor, profiles/inventory/XP/receipt and ledger; old claim replays award zero, another valid claim exactly once over save/restart using production triggers. Journal READY reopens read-only; wrong/absent authority or active pointer unresolved keeps stage inaccessible. Old mines remain active in this increment (new mines only when separately implemented/validated).
4. Real `verifyLive` from Iris and real mine pilots from Rio; test routes/trigger visibility/collision and safe outputs, migration with user-created legacy markers, no player placed block deletion. Use exact JAR validation/CI and separate upgrade source harness before saying release validated. A real two-client/gameplay graphical gate remains separate.

### Known limitations
- Java parser syntax only. Forge dependency API compatibility and actual runtime await CI. Early player-position/ticket or API mismatch must be resolved against exact NeoForge 21.1.244; no pass assumed.
- Candidate contracts may still change; adjust only QA to exact final names/semantics; do not weaken expected behavior to manufacture a pass.
- A process crash after flushed save is not arbitrary disk/power-loss simulation; no hardware power failure claims.
- Artifact contents are solely QA source/scripts/documentation, no real personal save/credentials.
