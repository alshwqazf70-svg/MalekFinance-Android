# MK Finance 2.1 — sorting, statements and account review

## Scope

Preserves the user's independent PERSON/BUSINESS/ENTITY account additions through fe3bb04, Room v13 and the voice recognition engine/launch path. Restores the exact original launcher label from 1bc3a18: **MK Finance إدارة أموالك**. Application ID remains `com.malekfinance`; this is an update, not another app. Version 2.1.0 / code 4.

## Journal and reports

- One deterministic ordering implementation: newest, oldest, amount descending/ascending, Arabic category, Arabic operation type. Date ties resolve by record ID. Amount ordering groups currencies first and does not imply conversion.
- Journal adds exact-ID account / unlinked filters and all recorded transaction kinds, alongside existing text, period, currency and category filters.
- Reports add exact-ID account and kind filters and use the same journal query (including Arabic-digit amount search). The report summary, category chart, preview and exports use the matching rows; the historical timeline remains explicitly unfiltered for context.
- Account-book transaction sorting shares the same six modes. Equal names remain distinct; filter chips show account type, currency and ID.
- A save operation captures the approved wallet, rows, account identities, order and period **before** opening Android's document picker. Changes while the picker is open must not silently change the exported data. If Android recreates the screen and loses the in-memory snapshot, export asks the user to retry rather than exporting another scope. It does not persist a financial snapshot in saved-instance state.

## File structure and integrity

### Excel

- RTL worksheet, frozen heading, ten stable columns (original six plus account, account type, transaction ID, sequence), filters, named striped table, explicit widths, wrapped cells and long-description row heights.
- Separate summary sheet: selected wallet/currency, count/order/scope, actual first/last records, requested interval, income/expense/net, timezone and creation time.
- Repeated print header and landscape layout. User content is literal inline strings, never formulas. IDs are text. Amounts beyond Excel's 15-digit precision are preserved as exact text; summary arithmetic uses BigInteger, not Long or floating-point sums.
- Empty reports retain headings and summary, without an invalid zero-row structured table.

### PDF

- A4 landscape table with Arabic shaping/direction, account identity, amount/currency, category/description/transaction ID, dates and sequence.
- Repeated report/column headers, page numbers and generation timezone/time.
- Long descriptions continue by **complete layout lines** across pages. No substring truncation; independent per-column cursors avoid dropping the remainder of a tall row.
- Scope and requested period appear after the table without clipping long filter descriptions.

### CSV

- Rectangular UTF-8 BOM table, ten stable columns, quoted multiline text and formula-prefix protection (including leading whitespace/BOM).
- No decorative summary rows mixed into importable transactions. Use Excel/PDF for summary presentation. CSV cannot encode spreadsheet data types; use XLSX when exact large IDs/amounts must survive opening directly in Excel.

All three formats default to newest-first and honor the selected mode. Export independently enforces both wallet ID and currency even when supplied mixed records. Income/expense/net exclude cash-neutral principal/savings movements; net is explicitly **not** the wallet balance. Repayments follow the existing ledger's income/expense classification (not a change to accounting policy).

## Findings in user additions

- Fixed a compile-breaking undefined `debt` reference in FIFO person settlement; each allocation now obtains its own debt before copying its account link.
- Name-only settlement rejects multiple independent account IDs under the same name and currency, rather than allocating money across unrelated identities. Use the existing individual-debt repayment flow in that case; the UI explains this.
- Corrected OWED_TO_ME wording to `لي مبلغ عند هذا الحساب`.
- Account debt count excludes legacy account ID 0; label describes links, not unpaid balance.
- No schema bump or destructive migration. No changes to recognition engine, parser, speech configuration or automatic-save behavior.

## Validation and device acceptance

Local fallback: 233 isolated JVM assertions passed in UTC, Asia/Aden and America/New_York. This is a compiler/assertion shim, **not Gradle/JUnit or Android execution**. Includes 14 new sorting/export tests and two same-name settlement tests. Voice guard, no-emulator policy, migration/SQL structural audit and whitespace checks passed. Native CI results are recorded separately once available.

Physical-device checks still required (no emulator execution):

1. Back up financial data; install only with a compatible signing certificate. Never uninstall/clear data to bypass a signature mismatch.
2. Launcher displays the restored name. In build info verify 2.1.0, code 4 and source revision matching the delivered APK.
3. Create person and business accounts with the same name; filter each separately. Check unlink/other currency does not leak into results.
4. Try all six orderings, equal dates/amounts, Arabic numeric search, unlinked rows and combined date/type/category/account filters.
5. Export each format; compare ordered IDs/counts against preview. Repeat after changing filters while document picker is open (the captured scope should win).
6. Open XLSX in Excel/LibreOffice: Arabic direction, stripes, filter, frozen heading, summary, long notes and exact very large amounts/IDs. Empty report opens cleanly.
7. Open PDF with a several-page Arabic note, same-name accounts and 100+ rows: repeated headers, complete note continuation, totals, page numbers and account alignment.
8. Confirm individual debt repayment points to the correct account and same-name aggregate settlement is blocked with guidance. Verify voice still creates an editable draft and never auto-saves.

## Final native build evidence — 2026-11-25

- Source: `25bc44897c88d50a60c132f79b676fa1ff132453` on `arena/92bb740d-malekfinance-android`.
- [Android CI run 47133094921](https://github.com/alshwqazf70-svg/MalekFinance-Android/actions/runs/47133094921), job `144347843659`: **success**.
- Actual Gradle/JUnit result: **252 passed, 0 failed, 0 errors, 0 skipped**, 27 XML reports.
- Actual debug APK: **18,787,690 bytes (18.787690 MB)**, below 30 MB.
- Actual packaged original Arabic label, application ID, version 2.1.0/code 4, source revision, new sorting/PDF classes and preserved assistant/radar markers verified by the packaging check.
- Debug build, public signing certificate/checksum recording, instrumentation test APK compilation and Android lint all passed. Optional protected release-signing steps were skipped; this is **not** a production-signed release.
- [APK artifact 15738656825](https://github.com/alshwqazf70-svg/MalekFinance-Android/actions/runs/47133094921/artifacts/15738656825), `MK-Finance-2.1.0-694`, contains **`MK-Finance-2.1.0-25bc4489.apk`** plus identity, checksum and public certificate reports. ZIP size 18,277,961 bytes is not the APK size.
- [Verification reports 15739226157](https://github.com/alshwqazf70-svg/MalekFinance-Android/actions/runs/47133094921/artifacts/15739226157).
- Independent local openpyxl reading of an XLSX generated by the production exporter passed: two sheets, RTL, structured table, frozen heading, exact account/type, Long.MAX_VALUE transaction identity and exact large amount/summary (text when beyond spreadsheet precision).
- No emulator and no physical-device execution. Native compilation/lint cannot establish PDF visual acceptance or an existing installation's signing compatibility. The physical-device checklist above still applies.
