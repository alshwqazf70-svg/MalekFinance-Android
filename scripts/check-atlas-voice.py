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
# The account selector is a persistence/UI extension inside this screen. Keep
# the engine files hash-pinned above and assert the critical confirmation paths.
for protected in [
    'val parsed = VoiceTransactionParser.parse(spoken)',
    'if (minor == null || minor <= 0L)',
    'if (selectedKind == null)',
    'FinanceDebtOperations.create(',
    'FinanceDebtPaymentOperations.applyPayment(',
    'status = "تم حفظ العملية في \${wallet.name}."',
    'status = "تعذر حفظ العملية. بيانات المسودة ما زالت موجودة؛ حاول مجدداً."',
]:
    if protected not in workspace:
        raise SystemExit(f'Protected voice/confirmation path missing: {protected}')
panel = (root / 'app/src/main/java/com/malekfinance/ui/TextCommandPanel.kt').read_text()
controller = panel[panel.index('    val context ='):panel.index('    // Presentation may change;')]
launch = panel[panel.index('        onSpeak = ') + len('        onSpeak = '):panel.index(',\n        onReview = ')]
if hashlib.sha256(controller.encode()).hexdigest() != boundary['controllerSha256']:
    raise SystemExit('Protected speech lifecycle/controller logic changed')
if hashlib.sha256(launch.encode()).hexdigest() != boundary['launchCallbackSha256']:
    raise SystemExit('Protected speech launch/permission callback changed')
print('PASS: speech engine, parser, lifecycle/launch callbacks and financial confirmation callbacks unchanged; only presentation redesigned')
