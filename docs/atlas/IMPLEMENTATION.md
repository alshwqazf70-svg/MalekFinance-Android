# ATLAS — مساحة مالية خاصة

## Implemented

- Arabic/RTL home with available cash, currency isolation, recent records, category spending map and honest empty states. Android reads actual Room records, never seeded demo amounts.
- Separate command-center tab: next due occurrence per active bill/recurring rule (next seven local calendar dates plus overdue), savings goals, budget limits and both debt directions. Scheduled amounts are informational, never posted to the ledger.
- Elapsed-month expense comparison: beginning of current month through now vs corresponding local date/time last month, clamped for shorter months. Aggregates use BigInteger (Android) / BigInt (browser); no cross-currency addition.
- Three persisted non-purple atmospheres: champagne, ocean and jade. Appearance preferences are separate from financial records.
- Financial journal introduction and Arabic weekday/date/time. Existing device-local timezone policy retained.
- Browser preview is a separate, explicitly labeled demo, not the Android app. Voice explanation corrected to describe the installed system recognition service without claiming offline success.

## Integration and preservation

Integrated onto `1577af513aef8e770d1699a4b057c38ef1234271` on the same existing branch, not by overwriting newer remote work. FinanceApp/FinanceTheme merged against saved pre-design versions; PremiumDashboard deliberately replaced. Newer SDK 36, reports, parser, device-local timezone and voice behavior retained. Complete earlier local working tree retained in Git stash titled `Preserve complete pre-integration work before ATLAS transplant` (not reapplied wholesale).

`voice-before-redesign-sha256.json` records the older local baseline. `voice-integrated-baseline-sha256.json` records the authoritative integrated remote baseline. All production voice directory files and TextCommandPanel are byte-identical to the integrated base. No recognizer implementation/configuration/launch-path changes are part of ATLAS. Manual draft confirmation retained.

## Verification

- Integrated isolated Kotlin audit: 196 passed / 0 failed in each of UTC, Asia/Aden and America/New_York. This assertion-shim check is not an Android/Compose build. Harness updated to retain the newer export ordering helper and support message-bearing assertions; production exporter untouched.
- Browser: 27 Node tests; 15 Playwright tests, including palette persistence without financial storage changes, private-mode DOM removal, 320px viewport with 125% text, credit/repayment and draft confirmation.
- Vite production build and standalone export checked separately.
- No emulator used. Actual Android build/lint/APK-size verification must be evidenced by the CI run for the redesign commit, not the older repair run. No physical-phone/offline/signing validation claimed.

## Physical-device acceptance still required

Install as a compatible signed update without uninstalling/clearing data. Confirm Android 10 system speech entry still launches and returns an editable draft, never auto-saves; check Arabic large fonts/RTL, all three palettes after restart, private mode across home tabs, real empty data, debt purchase/repayment statement and bill/tool deep links. Verify the produced APK is below 30 MB using CI's actual artifact measurement.

## Comprehensive workspace expansion

- Shared illustrated chapter headers, real-record metric strips, outlined cards and a complete bundled Tajawal Arabic type system (regular, medium and bold; ~183 KB uncompressed font data; OFL license in `docs/licenses`). No runtime font download.
- Nine-tool financial directory with explicit destinations and selected state; collapses after choosing a tool. Wallets have dedicated balance cards. Categories and monthly budgets include actual counts.
- Journal: Arabic/Persian numeric decimal search, currency + day/month + kind/category filters, deterministic order toggle, clear filters and optional exact per-currency results summary. New read-only `FinanceJournal` tested independently; mutations unchanged.
- Reports: dedicated analysis and encrypted-vault modes. Backup is no longer the first form. Current summary and category totals follow the actual filtered/exported rows; historical context explicitly labeled independent of search. Status feedback visible in either mode. Export/password/restore callbacks preserved.
- Debts: separate people/purchase/statement flow from general loans. Purchase and statement/repayment are distinct tabs; names, dates, directions, repayment confirmation and statement generation retained.
- Savings, bills and recurring income/expense: unique chapter art, real record counts, collapsible creation form, consistent outlined record cards. Existing payment/withdrawal/notification/occurrence logic retained. Amount progress ratios computed from BigDecimal rather than converting money to Double.
- Added physical-device-only workspace navigation tests (CI compilation, not emulator execution). Full `VoiceLandingScreen`, all voice files and TextCommandPanel remain byte-identical; automated SHA-256 CI guard now enforces this boundary.
- Isolated audit after expansion: **203 passed / 0 failed in each of three timezones**. This remains a JVM shim, not Android validation. The successful initial ATLAS Android build is run `46943269375`, source `4188b2f`; expansion requires its own CI evidence.

### Comprehensive expansion evidence

Android CI run **46945217029** for `f49c5ef` succeeded: **222 JVM tests passed**, 23 XML reports, debug APK **18,639,138 bytes** (18.639138 MB), instrumentation compilation and lint passed. Signing/release steps skipped; no device execution. This run covers the workspace/font/journal redesign, but not the subsequent launch-theme and shared-report-card polish; those require the final run.

Browser expansion now covers all five workspaces: illustrated chapter banners, six explicit demo-tool cards, wallet art, assistant review journey, Arabic decimal journal search, day/month filters, sort/clear controls and exact result summaries. Demo-only budgets/goals/bills remain explicitly labeled, not passed off as real functionality. **31 Node tests / 18 Playwright tests passed**, including every money tool at 320px with 125% text. Ten desktop/mobile screenshots are in this directory; all checked without horizontal overflow. Browser and Android are separate implementations.

Launch window polished for pre-Android-12 and Android-12+ system splash: dark ink background and existing MK icon, no artificial delay, no recognition/permission/launch-intent changes. Final report controls use shared card surfaces. Full speech workspace guard still passes.

### Final verified source

**`e9c2237702a7a63b9dad1536a84dddea0a7ef58e`**: Android run [46946659568, attempt 2](https://github.com/alshwqazf70-svg/MalekFinance-Android/actions/runs/46946659568) completed **successfully**. Exact check-run annotations: **222 JVM tests passed, 0 failures/errors/skips; 23 XML reports; APK 18,640,226 bytes (18.640226 MB)**. [Debug APK artifact](https://github.com/alshwqazf70-svg/MalekFinance-Android/actions/runs/46946659568/artifacts/15643309192). Signed release skipped. No emulator or physical-device execution. Some earlier duplicate builds were cancelled by workflow concurrency after delayed push events; they were not code failures. Per-step API status lagged the successful overall run/job conclusion during evidence capture.

Browser CI [46948909170](https://github.com/alshwqazf70-svg/MalekFinance-Android/actions/runs/46948909170) also completed successfully for the same source. Local evidence: 31 Node tests, 18 Playwright tests, production and standalone bundle exports passed. Offline `file://` smoke check showed the home heading and six money-tool cards with no runtime errors. The standalone HTML/ZIP exports are ignored build deliverables and regenerable using `npm run export:bundle`.

Machine-readable final evidence is in `verification.json`; this final entry supersedes earlier pending-build notes. Physical-phone acceptance remains required before claiming visual perfection, speech/offline behavior or signed-update compatibility on the owner's device.
