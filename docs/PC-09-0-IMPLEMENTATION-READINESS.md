# PC-09.0 — Implementation readiness
2026-12-05. Owner authorized proceeding. Read-only preflight and implementation preparation; no deployment.
## Verified baseline
PC07 SHA 56391fbb018c624efc57286d58fb52c730f0193d3eb279fb9349ffc89c26ff66, CI 47569977327 success; 800 historical executions. Current strings.xml app_name remains Printium 3D Consign. Release workflow explicitly preflight-only; no evidence of signed definitive release, branding integration or physical acceptance. Plan PC09 requires accepted PC08 immutable re-homologated baseline. Keep PC07 evidence and do not bypass.
## Infrastructure
Read-only inventory found PHP 8.5 configuration and Nginx binary. PostgreSQL client and conventional config directory not located; container or remote DB not ruled out. Available resources suggest feasibility, not load-tested capacity. Exact service versions, PDO/Argon2/sodium, DB, domain ownership, isolated runtime, backup and TLS remain to be verified. Private host facts retained in SentinelX only. No changes to host, services, DNS, DB, privileges or packages. No new paid service.
## Next prerequisite
PC08.2 integrate approved green/gold branding and app label, preserve ID and 14 tables, re-run 800 plus branding tests. PC08.1 owner generates and backs up key locally on Windows; only public cert fingerprint may be shared. Build exact accepted release; validate synthetic first install and upgrade, independent review and physical acceptance before real distribution. Reconcile PC09 exact path list against accepted baseline before code. No new dependency without approval.
## Planned tests: 60 distinct scenarios
Not executed. Each negative case must assert fail closed, no business data mutation, bounded cleanup and no secret leak. U JVM, I Android API26/36, S backend. Legacy 800 retained separately.
| ID | Expected result |
|---|---|
| U01 | Exact signed payload verifies |
| U02 | Payload bit tamper rejected |
| U03 | Malformed signature rejected |
| U04 | Unknown key rejected |
| U05 | Valid delegated key accepted |
| U06 | Revoked/expired delegated key rejected |
| U07 | Expired metadata rejected |
| U08 | Future-issued metadata rejected |
| U09 | Clock rollback/untrusted time blocks install |
| U10 | Lower metadata sequence replay rejected |
| U11 | Same sequence different digest rejected |
| U12 | Same/lower versionCode rejected |
| U13 | Wrong package rejected |
| U14 | Unsupported SDK rejected |
| U15 | Wrong channel/unknown required schema rejected |
| U16 | Invalid digest/oversized artifact rejected |
| U17 | Foreign origin/HTTP/redirect denied |
| U18 | Range resume requires immutable matching ETag |
| U19 | Final hash mismatch/truncation cleans staging |
| U20 | Space/cancel/retry bounded; local mode retained |
| I01 | Fresh synthetic signed connected install |
| I02 | Only launcher exported; named permission allowlist |
| I03 | Offline catalog without account |
| I04 | Disabled updater makes no request |
| I05 | Metered download requires consent |
| I06 | Unknown-source denial leaves app usable |
| I07 | Installer cancellation preserves data |
| I08 | Same-key higher-version upgrade |
| I09 | Database/photo digests preserved |
| I10 | Wrong signer refused |
| I11 | Wrong package refused |
| I12 | Process death resumes or cleans staging |
| I13 | Network loss preserves local data |
| I14 | Install callback rejects forgery |
| I15 | Revocation recheck before install |
| I16 | 200% font and accessible controls |
| S01 | Minimal health no host details |
| S02 | Manifest exact signed bytes |
| S03 | Unknown channel rejected |
| S04 | Invalid bootstrap credential denied |
| S05 | Admin MFA and role required |
| S06 | Stage requires CI provenance and fingerprint |
| S07 | Duplicate package/version different artifact denied |
| S08 | Verified artifact immutable |
| S09 | Promotion requires recorded approval |
| S10 | Promotion and sequence transactional |
| S11 | Concurrent promotions monotonic |
| S12 | Revocation blocks new tickets |
| S13 | Ticket scoped to artifact and owner |
| S14 | Expired/revoked ticket denied |
| S15 | Ticket consumption atomic |
| S16 | Storage path traversal denied |
| S17 | Foreign artifact denied |
| S18 | Valid bounded Range correct |
| S19 | Invalid/multiple Range denied |
| S20 | ETag mismatch refuses resume |
| S21 | Size/rate limits enforced |
| S22 | Operation replay idempotent or conflict |
| S23 | Audit no secrets |
| S24 | Same-key higher-version forward fix; no downgrade |
## Contracts
Use bounded versioned signed envelope over exact payload bytes, verify trust before parsing, choose reviewed interoperable format compatible with API26 and server, reject duplicate keys and unknown mandatory fields. Signature binds channel, sequence, package, cert, digest, size and artifact. Separate offline APK key and metadata delegation. Synthetic keys only in test fixtures. Android consent mandatory, no silent installation. No real upload or promotion until approved. See PC09 scope document.
## Result
Documentation and inventory only; implementation blocked on PC08 accepted baseline. No deployment, code change, paid service, merge or publication.
