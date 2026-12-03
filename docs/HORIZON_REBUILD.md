# Horizon 2 — inspection before implementation

## Findings from the source (not a diagnosis of the owner's installed APK)

- All delivered redesign commits retained versionCode 2 / versionName 1.0.1. There was no visible source/build identifier on the main screen, so the owner cannot reliably distinguish builds. This does not establish which APK was installed.
- Three named atmospheres changed primary/accent colors only. Background, surface and text stayed almost identical. A palette name overstated the visual change.
- Most home content remained a vertical stack of the same dark cards. New features existed below the fold and behind tabs, not an obvious first-launch transformation.
- The assistant was explicitly frozen by a guard covering the entire panel and screen, not just recognition. Its appearance and affordances were therefore barely improved. The real boundary should protect the speech controller, launch configuration, permissions/lifecycle handling, parser and manual financial confirmation—not prevent a new presentation layer.
- System-recognizer UI claimed compulsory Internet, while availability depends on the installed service; no offline success may be claimed from code/builds.
- Production Compose and browser demo are distinct. Browser screenshots do not demonstrate the Android UI as seen by the owner.

## Chosen implementation

1. **A genuinely different default:** warm ivory canvas, deep teal typography, emerald/lime accents, dark sculpted balance hero. Daylight and ink atmospheres change the entire surface/text system. Existing dark palettes remain selectable. No purple.
2. **Immediate identity:** Horizon 2 name, versionCode 3 / versionName 2.0.0, visible version badge with source revision and a build-information dialog. Unique APK filename and embedded build identity for the artifact. Preserve applicationId/database/data.
3. **Assistant studio:** prominent microphone portal using the exact existing recognition callbacks, separate write/examples/session modes, categorized command library, live non-saving intent preview, copy-back of recent session phrases, clear-session control, transparent capability/status area. Examples fill the editor only; financial changes still require the original draft confirmation.
4. **Financial radar:** exact weekly spending vs preceding comparable week, local-calendar activity, largest current-week expense and period boundaries. Explainable read-only analysis, currency-isolated, future records excluded, no financial score or invented prediction.
5. **Home/navigation:** new editorial launch section, radar and explicit feature routes; globally accessible financial destination finder and full-palette chooser, identity visible from the first screen.
6. **All sections:** the complete day/ink design system applies to journal, reports/vault, wallets, planning, debts, goals, bills and recurring records; retain real operations and all data-integrity policies.

## Verification boundary

No emulators. Verify pure features with JVM tests across local-calendar timezones, protect unchanged recognition and confirmation code with hashes, compile actual Android plus instrumentation/lint in CI, measure the actual APK. Do not describe the installed-device problem as solved without physical-phone evidence. Do not ask the owner to uninstall/clear data for signature mismatch.

## Implemented in this rebuild

- Daylight default with an entirely different background/surface/text system, not just a primary tint. New key `horizon_atmosphere` deliberately introduces the new default once; old palette preferences remain untouched and the five modes are available in the chooser.
- Version 2.0.0/code 3, visible build dialog/source badge, new green portal launcher icon and ivory launch window. Financial application ID/database stay unchanged. CI names the APK with version and source revision and includes its SHA-256.
- Assistant presentation now lives in `AssistantStudio.kt`. Original recognizer/controller/lifecycle and microphone action are byte-identical in protected sections; parser and every financial confirmation callback are unchanged. The guard verifies those code blocks instead of freezing presentation. Added full-palette styling, large microphone portal, categorized examples (all tested against actual unchanged parser), live intent preview, clear editor, private in-memory recent typed-review history, service details and explicit no-auto-save guidance.
- Query/validation result now appears in its own result card above the composer; scrolls to it on a new transcript/status, so the answer is no longer buried beneath the entire manual form. No mutation callbacks moved or changed.
- Home has an obvious Horizon greeting, assistant/goal launch tiles, sculpted dark balance hero, read-only weekly radar and original real-data command-center features.
- Global destination finder reaches all financial tools, reports or encrypted vault directly.
- Added nine domain tests: real parser compatibility of every example, preview/session contracts and calendar-exact radar aggregates. Isolated audit: 212 passed in each of UTC, Asia/Aden, America/New_York. Not an Android build.

Actual Android/Compose compilation and physical-device acceptance remain separate. No emulator used. No installed-device root cause or offline success claimed.

## Planning tools added after the first build

- Savings goal **كيف أصل إلى هذا الهدف؟**: choose 1/3/6/12/24 months, calculate a rounded-up monthly contribution from the actual remaining goal balance. No yield assumption, scheduled debit or fake contribution.
- Monthly budget **بوصلة بقية الشهر**: distribute the nonnegative remaining limit over remaining local-calendar dates including today. Explicitly not wallet cash or spending authorization; over-budget state never displays a negative allowance.
- Five additional planning tests; isolated total now **217 passed / zero failures in each of three timezones**.
- Added physical-device UI test sources verifying library selection doesn't invoke microphone/review, a review invokes exactly one callback, and day/ink changes canvas, surfaces AND text. Compilation is not device execution.

## Artifact/update audit follow-up

The Gradle debug build uses the default debug signing configuration, and no persistent debug-keystore setup is present in the workflow. A fresh hosted runner may sign with a different debug key. This is an **update-compatibility risk, not a proven explanation of the owner's installed screen**. Protected release signing is optional. The integration did not permit listing repository secrets (HTTP 403); no credentials or private keys were requested, exposed or changed.

Added public installed signing-certificate fingerprint to the build dialog and public APK certificate report to CI. An incompatible signature must not be bypassed by uninstalling or clearing data. Matching a specific installed signing key requires an authorized copy/configuration of that key; not something a UI redesign can guarantee.

Added actual-APK verification: `aapt` checks package/versionCode/versionName, and the compiled DEX must contain the exact source revision plus implemented assistant/radar markers. Artifact includes `APK-IDENTITY.txt`, `APK-SIGNING.txt`, checksum and unique version/revision filename. This distinguishes source work from the packaged application, without claiming physical-device verification.

No web preview was updated or presented as evidence for Horizon 2. The older ATLAS web preview was stopped to avoid confusing it with this Android-only rebuild.

## Final native Android verification

Source **`afc9943b62144acd366fef5d598a39c1a0e1ed0a`** passed [Android CI 47110600336](https://github.com/alshwqazf70-svg/MalekFinance-Android/actions/runs/47110600336):

- **236 JVM tests passed**, zero failures/errors/skips, 26 XML reports.
- Actual debug APK **18,705,758 bytes** (18.705758 MB), below 30 MB.
- Actual APK identity/source/UI-marker inspection passed, not merely the checkout inspection.
- Instrumentation-test compilation and Android lint passed. Those UI tests were **not executed** on a phone/emulator.
- Recognition/parser/lifecycle/launch/financial-confirmation preservation guard passed.
- [Artifact `MK-Finance-Horizon-2.0.0-679`](https://github.com/alshwqazf70-svg/MalekFinance-Android/actions/runs/47110600336/artifacts/15721888386) contains **`MK-Finance-Horizon-2.0.0-afc9943b.apk`**, checksum, size report, build identity and public certificate report. It is an Actions ZIP containing an APK, not an app-store release.
- Visible in-app identity: **HORIZON 2.0.0 · afc9943b**, update code **3**. Tap the badge to see installed build and public certificate identity.
- Machine-readable evidence: `docs/horizon/verification.json`.

The first successful Horizon workspace build was `b22b8cb` / run 47109099416; the final run above additionally covers packaged-APK identity checking, public signing fingerprint, system bar contrast and stable assistant item keys. Earlier concurrent builds cancelled by newer commits are not counted as passing evidence.

### Physical-device acceptance (still open)

1. Back up current financial data before updating; never uninstall/clear it to bypass a signature mismatch. If update is rejected, preserve the exact message and compare signing information.
2. Open the actual app, not the old browser demo. Confirm ivory/teal default, green portal icon and the exact source badge above. A different badge is evidence of a different build, not proof of a recognition issue.
3. Check assistant library fill-only behavior, intent preview, query/result card, session clear and explicit draft saving. The microphone must retain the working system Activity behavior.
4. Check day/ink switching, RTL, large system fonts, reader focus, all nine financial tools, goal planner, budget pace and privacy on home/radar.
5. Confirm real financial balances, scheduled vs posted records, debt purchases from عبده مهدي and repayment statements. No fabricated data should appear in Android.

The old web preview has not been used as visual evidence. No claim of phone-perfect visuals, offline recognition or a production-signed compatible update is made without the corresponding phone/signing evidence.
