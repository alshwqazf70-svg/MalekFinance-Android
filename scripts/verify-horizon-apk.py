#!/usr/bin/env python3
"""Inspect the actual APK, not just the checkout: version/package, UI markers and source revision."""
import argparse
import os
import subprocess
from pathlib import Path
from zipfile import ZipFile

parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('apk', type=Path)
parser.add_argument('--aapt', required=True)
args = parser.parse_args()
revision = os.environ.get('GITHUB_SHA', '')[:8]
if len(revision) != 8:
    raise SystemExit('GITHUB_SHA required to identify the APK source')
badging = subprocess.check_output([args.aapt, 'dump', 'badging', str(args.apk)], text=True)
for marker in ["name='com.malekfinance'", "versionCode='3'", "versionName='2.0.0'"]:
    if marker not in badging.splitlines()[0]:
        raise SystemExit('Wrong APK identity: ' + marker)
with ZipFile(args.apk) as apk:
    dex = b'\n'.join(apk.read(name) for name in apk.namelist() if name.startswith('classes') and name.endswith('.dex'))
    for marker in [revision, 'HORIZON INTELLIGENCE / 02', 'YOUR WEEK, DECODED', 'horizon-assistant', 'horizon-radar']:
        if marker.encode() not in dex:
            raise SystemExit('APK missing implemented UI/source marker: ' + marker)
report = f'PASS actual APK: com.malekfinance / 2.0.0 (3) / source {revision}\nHorizon assistant and radar markers present in compiled DEX.\n'
args.apk.with_name('APK-IDENTITY.txt').write_text(report)
print(report)
summary = os.environ.get('GITHUB_STEP_SUMMARY')
if summary:
    with open(summary, 'a') as out:
        out.write('\n### Packaged UI identity\n\n' + report)
