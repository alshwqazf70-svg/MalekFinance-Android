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
