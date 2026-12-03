#!/usr/bin/env python3
"""Publish ONLY isolated test-render previews as API-readable notices (not device evidence).

The sandbox can read check annotations but cannot reach Actions' artifact CDN.
The full-resolution renders are also included in verification artifacts.
"""
import base64
from pathlib import Path

root = Path('app/build/outputs/gold-screenshots/review-411px')
for file in sorted(root.glob('*.png')):
    data = file.read_bytes()
    if len(data) > 1_000_000:
        raise SystemExit('Unexpectedly large test-render preview')
    text = base64.b64encode(data).decode('ascii')
    parts = [text[i:i + 30000] for i in range(0, len(text), 30000)]
    for i, part in enumerate(parts, 1):
        print(f'::notice title=GoldRender {file.name} {i}/{len(parts)}::{part}')
