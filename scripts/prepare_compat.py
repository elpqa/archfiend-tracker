"""Prepare an exact-version compatibility build in a disposable checkout.
Run from GitHub Actions; never run on your main working tree without a backup.
"""
import argparse
import json
import re
from pathlib import Path

TARGETS = {
    '26.1': ('0.144.3+26.1', '18.0.1', '0.19.3'),
    '26.1.1': ('0.145.4+26.1.1', '18.0.1', '0.19.3'),
    '26.1.2': ('0.155.3+26.1.2', '18.0.1', '0.19.3'),
    '26.2': ('0.161.2+26.2', '20.0.5', '0.19.3'),
    '26.3': ('0.165.0+26.3', '21.0.1', '0.19.5'),
}


def replace_one(text, pattern, replacement):
    result, n = re.subn(pattern, lambda m: replacement, text)
    if n != 1:
        raise ValueError(f'Expected exactly one match for {pattern}, found {n}')
    return result


def prepare(root, target):
    api, menu, loader = TARGETS[target]
    build = root / 'build.gradle'
    meta = root / 'src/main/resources/fabric.mod.json'
    tracker = root / 'src/main/java/archfiend/Tracker.java'
    config = json.loads(meta.read_text())
    if config['depends']['minecraft'] != '26.2' or config['id'] != 'archfiend_tracker':
        raise ValueError('Expected the working Archfiend Tracker 26.2 source as input')
    gradle = build.read_text()
    for group, value in [('com.mojang:minecraft', target), ('net.fabricmc:fabric-loader', loader), ('net.fabricmc.fabric-api:fabric-api', api), ('com.terraformersmc:modmenu', menu)]:
        gradle = replace_one(gradle, re.escape(group) + r':[^\s\'\"]+', group + ':' + value)
    # Pin the Loom version already demonstrated by the successful 26.2 build.
    gradle = replace_one(gradle, r"(1\.17-SNAPSHOT|1\.17\.21)", '1.17.21')
    src = tracker.read_text()
    if target.startswith('26.1'):
        if '.gui.setScreen(' not in src or '.gui.screen()' not in src:
            raise ValueError('Expected the 26.2 screen access methods')
        src = src.replace('.gui.setScreen(', '.setScreen(').replace('.gui.screen()', '.screen')
    if target == '26.3':
        # SDL changed mouse numbering. Use the game constants instead of numeric literals.
        if not re.search(r'e\.button\(\)\s*==\s*0', src):
            raise ValueError('Expected old mouse button comparisons')
        src = re.sub(r'e\.button\(\)(\s*[!=]=\s*)0\b', r'e.button()\1com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT', src)
        src = re.sub(r'e\.button\(\)(\s*[!=]=\s*)1\b', r'e.button()\1com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT', src)
        # Vanilla EditBox manages its own text input focus. Test both search and price fields in-game.
    config['depends']['minecraft'] = target
    config['depends']['fabricloader'] = '>=' + loader
    config['depends']['fabric-api'] = '>=' + api
    build.write_text(gradle)
    meta.write_text(json.dumps(config, indent=2) + '\n')
    tracker.write_text(src)
    print(f'Prepared Minecraft {target}: Fabric API {api}, Mod Menu {menu}, Loader {loader}')

if __name__ == '__main__':
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('target', choices=TARGETS)
    p.add_argument('--root', type=Path, default=Path.cwd())
    args = p.parse_args()
    prepare(args.root, args.target)
