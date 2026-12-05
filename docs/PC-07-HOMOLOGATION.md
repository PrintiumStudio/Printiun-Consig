# PC07 — Evidence ledger
Owner expressly approved implementation within 65 maximum paths and 80 new scenarios; base 02c21e87ca671be38c5e1b89fb0143802de7ec95e4b7d7b7a4a6b69b19696033, frozen PC06 9d954960074ff26c62207a20ba1e89379003e490af8e24216e0cdeec02309c8c, CI47556457389 SUCCESS 672 executions. Earlier stage records retained. PC07 commits: backup identity, comparison and metadata 468fad75b47f0c48ab1e167af3f1a88caa1f77c3159ad833cf787fb4f9154028; planning/UX 9e780b60d5b3210635276c8986d9a804ab0988286ffb1175071fc18d119d2542; unit tests 9e44e8a6aa415fa0b4bd7a1cf36276f419a182bdc0637d994b69db19d5b751bc; performance and regression c05ba7cae766e4f266a13538cf8a8349dbe64f4fec67db071b4d67dd6d7af6b3; recovery/upgrade/UI 545ccede99399f5f36ee9ba19b246111fc36ab0472a481f2006512b28870e72d; refinements c8a8158b37f4b28e0bb30dd166bfbd4bbdf697afca492532dfb9a04f3bd007bc. Expected 228 JVM +286 API26 +286 API36 =800 executions /514 distinct. CI results not yet known. Old tests/workflows/schema/manifest/locks frozen. Unused authorized paths not touched gratuitously.
| Gate | Status | Evidence required |
|---|---|---|
| G01 Build | PENDING | strict debug/release lint/build/test, actual unsigned candidate hash, signed candidate later |
| G02 Catalog | PENDING | SKU/history/media regression and device |
| G03 Inventory | PENDING | ledger reconciliation, full fixture and physical sample |
| G04 Consignment | PENDING | 50-SKU count fixture + owner 50-piece timing |
| G05 Finance | PENDING | exact cents / tax / commission and owner review |
| G06 Settlement | PENDING | receipt, payments, reversal, recovery and owner review |
| G07 Integrity | PENDING | migrations, restore and real disposable emulator upgrade |
| G08 Offline | PENDING | API26/36 and physical |
| G09 Security | PENDING | OSV/manifest/crypto/100MiB/provider/independent review and device |
| G10 UX & install | PENDING | accessible Compose, TalkBack, signed APK and owner acceptance |
Current known gaps: assisted destructive repair remains blocked awaiting separate preservation/authorization workflow; recovery screen permits read-only copy verification. No real SAF picker tests or independent reviewer yet. Progress is stage-based, not per-byte. PDF still labeled row format, not full columnar tables. Actual complete performance results, release lock coverage, merged manifest and device/physical acceptance not verified. Do not claim 10/10 or full scope closure. No definitive signing, publication, merge, paid service or physical installation. Use authorized exact diff to resolve actual CI failures; never weaken test thresholds, KDF, scope or old tests.

## PC-07.1 — Dependency lock and build recovery
Owner approved isolated correction after run 47560246389 failed at :app:mergeReleaseNativeLibs (releaseRuntimeClasspath did not resolve org.jetbrains.kotlin:kotlin-stdlib-common:2.4.21). Remove only that stale configuration membership from the exact frozen lock entry; retain releaseUnitTestRuntimeClasspath pending evidence, all versions, other memberships and verification metadata. Source guard enforces the exact byte-level delta relative to the approved base; this is one explicit extra path, not a general expansion. No new dependencies, lock disabling, bypass, merge, signing or publication. Rerun unchanged strict quality gate; full build/test and candidate evidence pending. Room v3 was verified unchanged on failed run. Prior PC06 remains frozen.
