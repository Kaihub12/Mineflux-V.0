# Nexus 42 — real console/backup/staging acceptance addendum

Nina clarified that this increment deliberately provides **inactive geometry staging only**, registered under JVM `-Dmineflux.nexus42.staging.qa=true`. It never switches gameplay generation, grants claims, or serves new routes. This harness tests that actual job, not the future activation API. The previous Sol gate #1 proves legacy compatibility and #2 independently exercises the actual adapters. Iris owns complete shape witnesses; Rio owns mine pilots. No edits to shared CI or production source.

## When runnable

Candidate must genuinely include `Nexus42StagingRuntime.register` behind the QA property in `MineFlux.java`, `Nexus42Backup.java`, stage dimension resource and final geometry adapter. The overlay will refuse an absent registration rather than fake it. Requires actual successful legacy gate #1 source-world fixture, Java 21, NeoForge dependency resolution. Do not point at a real player save.

```bash
bash tools/test_nexus42_stage.sh "$PWD" "$PWD/build/nexus42-legacy-41-XXXXXX/nexus-42-legacy-world"
```

Each run clones a disposable previously seeded/reopened world. All mutations confined to unique `build/nexus42-stage-*` folders. `legacy_hashes.py` compares exact raw files for the old Nexus+mines, claims, and MineFlux account files after each stage (no profile/legacy region requested during stage; any differing bytes require diagnosis, not a fabricated passing count). All jobs use actual registered console command `mf_nexus42 stage`; no direct method/permit fake authorization. Fixture permits **no real clients**, validates Brigadier console/permission 4 and denies equivalent player OP, and exercises actual online PlayerList busy condition with a synthetic player for one same-thread console invocation. That is not a live human network session.

Test phases:
1. **denied**: actual console command without backup; real runtime logs HOLD; verifies no journal/reservation or generated staging region.
2. Real offline CLI source launcher (`java .../Nexus42Backup.java create <closed world root>`) acquires session.lock, actual complete backup and reread-verify same exact output hash. Negative separate clone corrupts only backup copy's `level.dat` and requires both CLI verify and actual console stage to reject, with no journal/region generation. Original backup untouched.
3. **partial**: legitimate command after valid backup and no real players; first sector actually committed by runtime; observe nonempty *incomplete* second native sector `(-7,-2)` with cursor still 1, collect exact real count. Force actual save and abruptly halt before sector committed. If timing misses partial, fail; no simulated crash proof.
4. **foreign**: separate clone of the actual partial checkpoint and backup; actual foreign chest with 19 diamonds and opaque NBT in current sector, outside authored cells. Real runtime must HOLD with committed cursor still 1, not overwrite/destroy chest. Original checkpoint/backup remains unchanged.
5. **resume**: original checkpoint, new JVM, same genuine backup/world/nonce/plan and claim ledger verified by production staging runtime, actual partial count before command. Complete all 110 sectors and actual runtime's disk/geometry proofs into READY. All old raw files untouched, stage remains inactive.
6. **reopen**: separate JVM from READY, same console request, journal enters VERIFYING/REOPEN and completes actual read-only checking; no resetting old world or activating stage. Committed and verified equal plan size; old service still current, stage not current.

Potential additional gates: all-stage coverage outside authored sectors before **future** activation, server-thread low-PC timing and real per-client portal/teleport/access protection, missing historical claim source ambiguous (must HOLD not default to fresh), source profile changes while staging, actual activation pointer transaction and claim reward through active new triggers after switch. These are not asserted by this staging gate. The fixture verifies process crash *after flushed checkpoint*, not hardware power loss. Runtime currently excludes real players; no claim of graphical/human multiplayer. Logs preserve failure details, no release publication automation.

**Local execution status:** Java 21 syntax parser PASS, bash and Python syntax PASS. NeoForge compile/server not executed in cloud. Candidate staging QA registration/actual CI still required. A failed/blocked/untested gate is not acceptance.
