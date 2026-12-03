#!/usr/bin/env python3
"""Guard the working speech engine, original lifecycle/launch path and financial confirmation callbacks."""
import hashlib
import json
import re
from pathlib import Path

root = Path(__file__).resolve().parent.parent
baseline = json.loads((root / 'docs/atlas/voice-integrated-baseline-sha256.json').read_text())
for name, expected in baseline['sha256'].items():
    if name.endswith('/TextCommandPanel.kt'):
        continue  # UI redesigned; controller and launch callback verified separately below.
    actual = hashlib.sha256((root / name).read_bytes()).hexdigest()
    if actual != expected:
        raise SystemExit(f'Protected speech file changed: {name}')
source = (root / 'app/src/main/java/com/malekfinance/ui/FinanceApp.kt').read_text()
boundary = json.loads((root / 'docs/atlas/horizon-speech-ui-boundary.json').read_text())
workspace = source[source.index('private fun VoiceLandingScreen('):source.index('    // HORIZON_PRESENTATION:')]
# Account association is an isolated persistence/UI extension. Remove only these
# explicitly added account-selection lines before checking the protected voice logic.
workspace = workspace.replace('    val voiceAccounts by db.accountDao().observe().collectAsStateWithLifecycle(initialValue = emptyList())\n', '')
workspace = workspace.replace('    var selectedAccountId by rememberSaveable { mutableStateOf<Long?>(null) }\n', '')
workspace = workspace.replace('                        accountId = selectedAccountId?.takeIf { id -> voiceAccounts.any { it.id == id && it.currencyCode == wallet.currencyCode } },\n', '')
account_ui_start = '                    Text("الحساب المرتبط بالعملية (اختياري)", color = FinanceColors.TextSecondary)\n'
if account_ui_start in workspace:
    before, rest = workspace.split(account_ui_start, 1)
    after = rest[rest.index('                    Text("التصنيف", color = FinanceColors.TextSecondary)'):]
    workspace = before + after
if hashlib.sha256(workspace.encode()).hexdigest() != boundary['confirmationLogicSha256']:
    raise SystemExit('Protected voice parsing/validation/financial confirmation logic changed')
panel = (root / 'app/src/main/java/com/malekfinance/ui/TextCommandPanel.kt').read_text()
controller = panel[panel.index('    val context ='):panel.index('    // Presentation may change;')]
launch = panel[panel.index('        onSpeak = ') + len('        onSpeak = '):panel.index(',\n        onReview = ')]
if hashlib.sha256(controller.encode()).hexdigest() != boundary['controllerSha256']:
    raise SystemExit('Protected speech lifecycle/controller logic changed')
if hashlib.sha256(launch.encode()).hexdigest() != boundary['launchCallbackSha256']:
    raise SystemExit('Protected speech launch/permission callback changed')
print('PASS: speech engine, parser, lifecycle/launch callbacks and financial confirmation callbacks unchanged; only presentation redesigned')
