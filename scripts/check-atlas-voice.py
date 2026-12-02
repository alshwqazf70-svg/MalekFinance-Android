#!/usr/bin/env python3
"""Guard the working speech engine AND its full draft/confirmation workspace during UI work."""
import hashlib
import json
from pathlib import Path

root = Path(__file__).resolve().parent.parent
baseline = json.loads((root / 'docs/atlas/voice-integrated-baseline-sha256.json').read_text())
for name, expected in baseline['sha256'].items():
    actual = hashlib.sha256((root / name).read_bytes()).hexdigest()
    if actual != expected:
        raise SystemExit(f'Protected speech file changed: {name}')
source = (root / 'app/src/main/java/com/malekfinance/ui/FinanceApp.kt').read_text()
workspace = source[source.index('private fun VoiceLandingScreen('):source.index('private fun normalizeFinanceAmount(')]
if hashlib.sha256(workspace.encode()).hexdigest() != baseline['voiceWorkspaceSha256']:
    raise SystemExit('Protected speech draft/confirmation workspace changed')
print('PASS: recognition implementation, configuration, panel and full voice workspace unchanged from integrated baseline')
