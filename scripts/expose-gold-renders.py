#!/usr/bin/env python3
"""Publish ONLY isolated test-render previews as API-readable notices (not device evidence).

The sandbox can read check annotations but cannot reach Actions' artifact CDN.
The full-resolution renders are also included in verification artifacts.
"""
import os
import base64
import sys
from pathlib import Path

root = Path(os.environ.get('RENDER_PREVIEW_ROOT', 'app/build/outputs/gold-screenshots/review-300px'))
for file in sorted(root.glob(sys.argv[1] if len(sys.argv) > 1 else '*.jpg')):
    data = file.read_bytes()
    if len(data) > 1_000_000:
        raise SystemExit('Unexpectedly large test-render preview')
    text = base64.b64encode(data).decode('ascii')
    parts = [text[i:i + 3000] for i in range(0, len(text), 3000)]
    for i, part in enumerate(parts, 1):
        print(f'::notice title=GoldRender {file.name} {i}/{len(parts)}::{part}')
