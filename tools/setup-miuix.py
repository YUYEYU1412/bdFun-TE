#!/usr/bin/env python3
"""由固定的 AdaptiveTeakUI 快照准备共享 Miuix。"""
import os
from pathlib import Path
import subprocess
import sys

root = Path(__file__).resolve().parents[1]
revision = (root / 'gradle/adaptive-teakui/revision').read_text().strip()
source = Path(os.environ.get('ADAPTIVE_TEAKUI_SOURCE', root / '.local' / f'AdaptiveTeakUI-{revision}'))
script = source / 'tools/setup-miuix.py'
if not script.is_file():
    raise SystemExit('请先运行 python3 tools/setup-adaptive-teakui.py')
subprocess.run([sys.executable, str(script), *sys.argv[1:]], check=True)

# 让固定 Miuix 快照提供 0.9.5-rc06 的 MiuixIcons.Symbol 命名空间；
# 具体符号扩展属性来自 miuix-icons-symbol-android:0.9.5-rc06。
miuix = source / '.local' / 'miuix-bc1024d78a154f5167efff262ae5ed66264c481e'
icons = miuix / 'miuix-core/src/commonMain/kotlin/top/yukonga/miuix/kmp/icon/MiuixIcons.kt'
if icons.is_file():
    text = icons.read_text(encoding='utf-8')
    marker = '    object Symbol\n'
    if marker not in text:
        anchor = 'object MiuixIcons {\n'
        if anchor not in text:
            raise SystemExit('MiuixIcons.kt 结构不匹配，无法补齐 Symbol 命名空间')
        icons.write_text(text.replace(anchor, anchor + '    /** 0.9.5-rc06 符号图标命名空间。 */\n' + marker, 1), encoding='utf-8')
