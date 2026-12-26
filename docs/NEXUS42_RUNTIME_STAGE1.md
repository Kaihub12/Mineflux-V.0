# Nexus 42 – incremental checkpoint 1/2 (not production)
Exact intended parent: PR83 head 0f2f593e5c99920244ee2a6b547196b684d25924 (MineFlux 0.55).
Changes reconstructed in isolated persistent workspace after executor reset. Original core contract unchanged, restored from independently SHA-verified durable ZIP. Only copy this overlay after checking exact base hashes and resolving later branch overlap.
- Profile.claimNexusDiscovery: server thread, disk profile CAS, same compressed NBT coins+stamp and strict atomic rename, read-back, cache invalidation on uncertainty; normal saves preserve stamp and unknown fields. No new rewards connected.
- HiddenNexusData.readVerifiedLegacy: missing/corrupt/unsupported raw data=HOLD; matchesLiveLegacy catches dirty claims still in memory.
- Nexus42Backup explicit *offline* operation with Minecraft session.lock; copy outside world, verified entire inventory/sha and original read-back, don't overwrite existing/partial backup; receipt binds world+nonce.
- Source-only CLI with Java 21: java src/main/java/br/com/mineflux/core/world/Nexus42Backup.java create <closed-world-folder>; verify same path. This is internal/QA tool, not a request for user to run it.
- Backup/restoration must be opt-in, actual preconversion copy preserved; never downgrade upgraded claimed profile into old split-claim writer. Roll back to untouched preconversion backup.
- A legacy world with missing/unverifiable discovery ledger refuses staging, never invents empty ledger.
- JVM/OS backup smoke on synthetic files passed 16 checks. Syntax parse only. Full Gradle blocked by network; no NeoForge runtime result and no official release.
