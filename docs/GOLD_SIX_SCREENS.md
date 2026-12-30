# MK Finance 3.0 — six-screen black/gold rebuild

## Binding specification and scope

Implemented against the user's **text specification**, not an unavailable image. No image was requested/generated as a substitute. Work stays on `arena/92bb740d-malekfinance-android`; the original workspace overlay was safely stashed before fast-forwarding to the user's latest `160aeaa`. Do not reapply that old overlay over the synchronized branch.

The application remains `com.malekfinance` / **MK Finance إدارة أموالك**, Android 6+ (minSdk 23). Version 3.0.0 / code 5. No financial demo records are inserted into the production database.

## Inspection and architecture

Reviewed the project source/config/document inventory and the existing `FinanceApp`, `PremiumDashboard`, `FinanceAccountsSection`, `HorizonNavigation`, `FinanceTheme`, account/transaction/debt entities and operations, ledger, statements, reports, exports, backups, parser and recognition controller. The old design used five bottom destinations, combined account administration/statement content, a dense dashboard and unrelated appearance palettes.

### Stage 1 — shared design system

`ui/GoldDesignSystem.kt` owns reusable background, gradient/glowing cards, metallic buttons, capsule filters, golden icon medallions, lotus logo, header, four-item bottom bar, balance/debt tiles and backing for retained forms. `FinanceTheme.kt` uses black/brown surfaces, warm ivory text, gold accents, red/green financial meaning and existing bundled Tajawal fonts. Old stored appearance enum names remain compatible but all choices now stay within the black/gold family. There is no purple, blue or light primary theme.

Bounded translucent strokes provide glow, with ordinary Compose shadows, no bitmap blur library or perpetual animation. Wallet artwork and lotus are actual Compose Canvas paths. No full-screen mockup, emoji illustration or flattened interactive UI is used.

### Stage 2 — actual screen reconstruction

1. **Home (`GoldHome`)**: lotus/brand/notification header; prominent balance from `FinanceLedger`; real owed-by-me/owed-to-me positions; quick entry/accounts actions; recent actual account activity including credit purchases, repayments and unlinked transactions. Currency selection and privacy remain available. Heavy planning tools moved behind a real tools destination, not deleted.
2. **Accounts (`GoldAccountsScreen`)**: centered title, create/search controls, category pills, lazy account list, names/types/counts/positions and exact-ID navigation. Creation uses the existing `FinanceAccountOperations.getOrCreate`.
3. **Add operation (`AssistantStudio`, existing `VoiceLandingScreen`)**: voice/manual pills, large metallic microphone with static wave bars, example card, divider, manual-entry button. The microphone is wired to the original permission/lifecycle/Activity Result controller. Manual selection reveals the existing wallet/account/category/amount/description/type fields and existing confirmation callback. All special draft reviews remain intact. Written commands, command library, session history and privacy/service details are retained as secondary controls.
4. **Independent account statement (`GoldAccountDetail`)**: own header/back, account position card, all/purchases/payments filters, warm ivory transaction rows, local dates, real amounts and remaining-due summary. Links back to existing account administration/correction tools. No account selection by guessed name. Long-press on a statement event enters unified selection for deletion or text/PDF/Excel sharing; selection has a fixed counter and actions, and deletion of debt or payment warns about linked wallet movements and is revalidated in one Room transaction. Physical-device acceptance is still required.
5. **Reports (`GoldReports`)**: month/year/custom dates, selected currency, live green/red donut, remaining receivables/payables, income/expense cards, real detail navigation. The center is the currency's wallet balance at the report endpoint, not an invented difference between debt categories. Detail navigation carries currency/date scope into the retained wallet-specific analytics/export workspace.
6. **Services (`GoldServices`)**: common brand header, original vector-like wallet/coins/chart illustration, functional 2×2 wallets/add/reports/more grid.

The bottom navigation is **الرئيسية – الحسابات – التقارير – المزيد**. Add operation hides it; Android back and visible back controls return to the parent root. Existing categories, budgets, transfers, savings, bills, recurring income/expense, account correction, debt/credit purchases, planning, transaction edits/search, exports, backup/restore, appearance and build identity remain reachable through services → more/tools.

### Stage 3 — financial wiring and identity protection

New `FinanceAccountStatement.kt` is a **read-only projection**, not a replacement accounting engine:

- Debt balances call the existing `FinanceDebtPolicy.outstanding`, with BigInteger aggregation and exact account ID/currency selection.
- The timeline combines original debts and their payment records, suppressing matching cash-principal/payment ledger rows so a repayment is not shown twice.
- Ordinary settled cash transactions appear in the timeline but do not fabricate unpaid debt.
- Original debt/payment timestamps are retained and formatted with `FinanceTime` / phone-local timezone.
- Report positions exclude debt/payment records after the chosen endpoint; wallet balances still use the existing ledger.
- The schema and Room v13 migration set are unchanged. The only `MainActivity.kt` edit is the system-bar scrim color.
- Recognition engine/parser/configuration/lifecycle/permission/launch callbacks are protected by `scripts/check-atlas-voice.py`, which continues to pass.

**Supplier classification constraint:** the existing schema supports PERSON, BUSINESS and ENTITY, not a separate supplier role. The supplier/organization filter uses ENTITY and explains this; creation says `مورد / جهة`. No old party is silently inferred or migrated into a new role. Same-name entities stay separate by exact ID/type/currency.

**Balance labels:** the account summary's `ما له` means the remaining amount owed **to the account**; `ما عليه` means remaining amount owed **by the account to the user**. Net = owed-to-user minus owed-by-user. These are not sums of all cash activity. Debt repayment accounting classification remains unchanged.

## Validation methods and limits

- Local isolated Kotlin/assertion fallback: **247 passed, 0 failed**, separately in UTC, Asia/Aden and America/New_York. Not Gradle/JUnit/Android execution.
- Eight added projection tests cover grocery partial/full repayment, same-name account/currency/direction isolation, duplicate suppression, ordinary cash purchases, historical endpoints and Long overflow safety.
- Source protection, no-emulator policy, migration SQL/schema structural audits and whitespace checks passed.
- Updated instrumentation navigation/draft/appearance tests for the new destinations. Compiling them is not executing them.
- Added `GoldScreensRenderAndroidTest`: runs the real `FinanceApp` with Compose, Room and Robolectric native Android graphics on the JVM. Its fixtures are confined to an **in-memory test database**. Captures all six screens and a manual review, asserts navigation, and checks editing alone does not persist a transaction.
- Render PNGs are **JVM Android renders**, not physical-phone screenshots. They cannot validate a particular phone's font/system-inset behavior or real speech service. The separate real-phone requirement is not represented as complete by these images.
- No emulator setup or execution. No new runtime dependency or downloaded speech model. Compose testing dependencies are JVM-test-only and not packaged in the APK.

## Visual review checklist

For each render/device screenshot review: black/brown surface, gold hierarchy, thin borders, visible but bounded glow, Tajawal Arabic text, correct RTL, readable amounts, no clipped names, four bottom items, no unintended Material indicator/purple/blue/white background. Confirm the ivory region is restricted to statement rows. Check narrow and large-font layouts independently; these are not established by a single 411dp render.

## Required real-phone acceptance (still separate)

1. Back up existing data. Do not uninstall or clear data to bypass a signing mismatch.
2. Verify launcher name and build identity 3.0.0/code 5/source revision.
3. Open all six screens on the phone and capture each; inspect typography, insets, glow, amounts, touch targets and long Arabic names at default and larger font scale.
4. Use two same-name account types/currencies, cash purchase and credit purchase, partial/full repayment and account reassignment. Confirm grocery never shows another party's rows and no payment is doubled.
5. Add ordinary income/expense manually, review a spoken purchase/credit purchase and cancel/confirm deliberately. Confirm original recognition Activity still opens on the phone and no financial write occurs before confirmation.
6. Exercise date filters/report detail/export scope, currencies, transfers, savings, bills, recurrence, backup/restore and privacy. Capture screenshots after real data updates.

Native CI outcome, artifacts and actual render review are recorded below when available. Successful compilation alone is not a visual acceptance claim.


## Iterative native render review

The first successful six-screen execution (`466a0c0`, run 47175513578) passed 267 Gradle/JUnit tests. A second successful run (`a337e32`, run 47177096454) passed 268 tests including narrow 320dp rendering. Production APK size at that stage: 18,936,105 bytes. These are intermediate build results, not the final revision's evidence.

Reviewed actual native-View JVM renders of all six screens against the written specification. This revealed and led to corrections of:

- Physical left/right placement of the logo/name versus notification bell, independent of RTL body direction.
- Unnecessary chart icon and uncentered title in the add-operation header.
- Ambiguous RTL placement of minus signs/currency codes: new **presentation-only** grouping and Unicode isolation, with exact BigInteger/BigDecimal values, Arabic currency labels and dedicated tests. Export/storage formats are unchanged.
- Financial row height and amount alignment: amounts now have their own side column rather than extending every row vertically.
- Primary buttons in retained finance forms now share the metallic-gradient component instead of solid Material buttons.
- Report root back navigation returns home rather than selecting the already-active root.
- Decorative English chapter kickers removed from retained tools.

Full-resolution PNGs are retained in the verification artifact. Repository/API JPEG previews are scaled to 300px wide and compressed **only for review transport**; they do not represent the full-resolution text quality. Initial capture attempts using PixelCopy timed out in Robolectric; the test now captures the actual native-rendered Android View and asserts non-uniform pixels. No fake/manual screen raster was substituted.

A dedicated `GoldDeviceScreensUiTest` is supplied for later physical-phone captures using an isolated test DB. It has been compiled, not executed here. With both compatible debug APKs installed on a physical phone, run the instrumentation class via AndroidJUnitRunner; captures go under the app's external-files `gold-device-screenshots` directory. No emulator command is provided or required.

## Final verified production source and delivery

**Production source:** `7eba1557ca1446a19c5a952a3c10dc29263d6ae0`, branch `arena/92bb740d-malekfinance-android`.

**Successful Android CI:** [47179345604](https://github.com/alshwqazf70-svg/MalekFinance-Android/actions/runs/47179345604), check `144513906254`.

- **271 Gradle/JUnit test cases passed; 0 failed, 0 errors, 0 skipped; 32 XML reports.** Includes native Compose/Room rendering/navigation and financial projection/money-presentation checks.
- Debug APK: **18,936,099 bytes = 18.936099 MB = 18.058871 MiB**, below the 30MB limit. Version 3.0.0 / code 5, original app ID/name preserved.
- APK compilation, instrumentation-test compilation, lint and packaged-source verification passed. No instrumentation/physical-phone tests were executed here.
- Isolated non-Gradle audit: **247 assertions passed in each of UTC, Asia/Aden and America/New_York**. These are a separate assertion shim, not an additional 741 Android tests.
- Voice-engine/callback guard, deep SQL contract audit and no-emulator workflow guard passed.
- Final six JPEG previews were reconstructed completely from this check's annotations and **opened and visually inspected**. Logo/bell placement, centered add title, signed Arabic currency values, shorter operation rows and donut-center layout reflect the final source. [View all six actual JVM render previews](gold/renders-jvm/README.md).
- Download APK: [MK-Finance-3.0.0-758 artifact](https://github.com/alshwqazf70-svg/MalekFinance-Android/actions/runs/47179345604/artifacts/15762598385).
- Full native PNGs/test XML/lint reports: [Android-verification-reports artifact](https://github.com/alshwqazf70-svg/MalekFinance-Android/actions/runs/47179345604/artifacts/15762149316).

Subsequent documentation-only commits package this report and those previews; the verified application source above is unchanged. The APK binary is not checked into Git. Artifact download may require repository access and remains subject to GitHub retention.

### Remaining acceptance limits

No physical phone was connected; no real speech input, offline recognition, update installation/signature compatibility, phone screenshot, phone inset/font-scaling or TalkBack execution is claimed. Recognition still uses the protected system Activity and installed provider; no bundled Arabic model, new cloud service or app-controlled automatic fallback was added. System-provider offline availability is not guaranteed. Instrumentation source includes an isolated six-screen capture suite for a later physical-device run.

CI emitted action-maintenance warnings for Node 20 action versions and setup-java v4; the build passed. Upgrading unrelated workflow actions was not mixed into the requested financial/UI change. Full APK/log download through the sandbox's blocked artifact CDN was unavailable; the verified size/test counts are obtained from the successful check's API annotations and the artifacts are linked above.
