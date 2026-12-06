# PC-08.2 — Consignium branding
Owner authorized green/gold approved logo, launcher, splash, visible name, dashboard/theme. Base PC07 56391fbb018c624efc57286d58fb52c730f0193d3eb279fb9349ffc89c26ff66 (run 47569977327 successful 800/800). Source logo supplied as JPEG in chat; 160x160 WebP derivative (SHA256 dc8e60536e70314584b1dda6d4d880b89ef1fe68480f4fdca71da2bc2a6a4cce), scaled for launcher and header; original proportions/colors preserved approximately by resampling and compression. Adaptive mask/Android 12+ system splash and legacy splash; no artificial startup delay. Dashboard header/Material3 light/dark and existing navigation; not a pixel-exact mockup, no new business features. Legacy isolated CoreScreen heading stays unchanged for historical test; not in active navigation. Existing business recipient Printium, finance labels and USD retained. Scope 18 paths only; all old tests, workflows, Room schemas, dependency metadata and applicationId unchanged. New CI copies the PC07 800-test gate, replaces only source scope validator and adds compiled label/icon check. APK security verifier remains unchanged. No definitive signing, merge, publication, device installation or deployment. Physical appearance/accessibility review and independent crypto review still pending. CI outcome pending.

## Exact paths
- .github/workflows/pc-082-branding-quality-gate.yml
- app/src/main/AndroidManifest.xml
- app/src/main/java/com/printium/consign/MainActivity.kt
- app/src/main/java/com/printium/consign/ui/ConsigniumBrand.kt
- app/src/main/java/com/printium/consign/ui/DashboardScreen.kt
- app/src/main/java/com/printium/consign/ui/PrintiumNavigation.kt
- app/src/main/java/com/printium/consign/ui/PrintiumTheme.kt
- app/src/main/res/drawable-nodpi/consignium_logo.webp
- app/src/main/res/drawable/consignium_icon_foreground.xml
- app/src/main/res/drawable/consignium_splash.xml
- app/src/main/res/mipmap-anydpi-v26/consignium_launcher.xml
- app/src/main/res/mipmap-anydpi/consignium_launcher.xml
- app/src/main/res/values-v31/consignium_splash.xml
- app/src/main/res/values/consignium_colors.xml
- app/src/main/res/values/strings.xml
- app/src/main/res/values/themes.xml
- docs/PC-08-2-BRANDING-HOMOLOGATION.md
- scripts/verify-pc082.py
