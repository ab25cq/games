#!/usr/bin/env python3
"""Build an APK and optionally a signed release AAB using Android SDK tools."""
import argparse
import getpass
import os
from pathlib import Path
import shutil
import subprocess
import xml.etree.ElementTree as ET
import zipfile

ROOT = Path(__file__).resolve().parents[1]
parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('--release', action='store_true', help='Sign APK and AAB with the release key')
args = parser.parse_args()
if args.release:
    release_key = Path(os.environ.get('PACMAZE_KEYSTORE', str(ROOT.parent.parent / 'my-release-key.jks')))
    if not release_key.is_file():
        raise SystemExit(f'Keystore not found: {release_key}')
    release_alias = os.environ.get('PACMAZE_KEY_ALIAS', 'my-key-alias')
    os.environ['PACMAZE_STORE_PASSWORD'] = os.environ.get('PACMAZE_STORE_PASSWORD') or getpass.getpass('Keystore password: ')
    os.environ['PACMAZE_KEY_PASSWORD'] = os.environ.get('PACMAZE_KEY_PASSWORD') or os.environ['PACMAZE_STORE_PASSWORD']
    bundle_cp = os.environ.get('BUNDLETOOL_CLASSPATH') or os.environ.get('BUNDLETOOL_JAR')
    if not bundle_cp:
        raise SystemExit('Set BUNDLETOOL_JAR or BUNDLETOOL_CLASSPATH for release AAB generation.')
SDK = os.environ.get('ANDROID_HOME') or os.environ.get('ANDROID_SDK_ROOT')
if not SDK:
    local = ROOT / 'local.properties'
    if local.exists():
        SDK = next((line.split('=', 1)[1].strip() for line in local.read_text().splitlines() if line.startswith('sdk.dir=')), None)
if not SDK:
    raise SystemExit('Set ANDROID_HOME or sdk.dir in local.properties.')
SDK = Path(SDK)
versions = [p for p in (SDK / 'build-tools').iterdir() if (p / 'aapt2').exists() and p.name.replace('.', '').isdigit()]
TOOLS = max(versions, key=lambda p: tuple(map(int, p.name.split('.'))))
ANDROID = SDK / 'platforms/android-36/android.jar'
BUILD = ROOT / 'build/direct'
BUILD.mkdir(parents=True, exist_ok=True)
for directory in ('classes', 'dex'):
    path = BUILD / directory
    if path.exists():
        shutil.rmtree(path)
    path.mkdir()

def run(*args):
    subprocess.run([str(a) for a in args], check=True, cwd=ROOT)

ns = 'http://schemas.android.com/apk/res/android'
ET.register_namespace('android', ns)
manifest = ET.parse(ROOT / 'app/src/main/AndroidManifest.xml')
manifest.getroot().set('package', 'com.ab25cq.pacmaze')
manifest.getroot().set(f'{{{ns}}}versionCode', '1')
manifest.getroot().set(f'{{{ns}}}versionName', '1.0')
manifest.getroot().insert(0, ET.Element('uses-sdk', {f'{{{ns}}}minSdkVersion': '36', f'{{{ns}}}targetSdkVersion': '36'}))
manifest.write(BUILD / 'AndroidManifest.xml', encoding='utf-8', xml_declaration=True)
run(TOOLS / 'aapt2', 'compile', '--dir', ROOT / 'app/src/main/res', '-o', BUILD / 'resources.zip')
run(TOOLS / 'aapt2', 'link', '-o', BUILD / 'resources.apk', '--manifest', BUILD / 'AndroidManifest.xml', '-I', ANDROID,
    '--min-sdk-version', '36', '--target-sdk-version', '36', '--version-code', '1', '--version-name', '1.0', BUILD / 'resources.zip')
sources = sorted((ROOT / 'app/src/main/java').rglob('*.java'))
run('javac', '--release', '17', '-encoding', 'UTF-8', '-classpath', ANDROID, '-d', BUILD / 'classes', *sources)
run('jar', 'cf', BUILD / 'classes.jar', '-C', BUILD / 'classes', '.')
run(TOOLS / 'd8', '--lib', ANDROID, '--min-api', '36', '--output', BUILD / 'dex', BUILD / 'classes.jar')
shutil.copyfile(BUILD / 'resources.apk', BUILD / 'unsigned.apk')
with zipfile.ZipFile(BUILD / 'unsigned.apk', 'a', zipfile.ZIP_DEFLATED) as apk:
    for dex in sorted((BUILD / 'dex').glob('*.dex')):
        apk.write(dex, dex.name)
run(TOOLS / 'zipalign', '-f', '4', BUILD / 'unsigned.apk', BUILD / 'aligned.apk')
if args.release:
    key = release_key
    alias = release_alias
    store_pass = 'env:PACMAZE_STORE_PASSWORD'
    key_pass = 'env:PACMAZE_KEY_PASSWORD'
else:
    key = ROOT / 'build/debug.keystore'
    alias = 'androiddebugkey'
    store_pass = key_pass = 'pass:android'
if not args.release and not key.exists():
    run('keytool', '-genkeypair', '-keystore', key, '-storepass', 'android', '-keypass', 'android', '-alias', 'androiddebugkey',
        '-dname', 'CN=Android Debug,O=Android,C=US', '-keyalg', 'RSA', '-keysize', '2048', '-validity', '10000')
run(TOOLS / 'apksigner', 'sign', '--ks', key, '--ks-key-alias', alias, '--ks-pass', store_pass, '--key-pass', key_pass, '--out', ROOT / 'pacman.apk', BUILD / 'aligned.apk')
run(TOOLS / 'apksigner', 'verify', '--verbose', ROOT / 'pacman.apk')
print(f'APK: {ROOT / "pacman.apk"}')

if args.release:
    # App bundles use protobuf resources and a base module with manifest/ and dex/ entries.
    run(TOOLS / 'aapt2', 'link', '--proto-format', '-o', BUILD / 'proto.apk',
        '--manifest', BUILD / 'AndroidManifest.xml', '-I', ANDROID,
        '--min-sdk-version', '36', '--target-sdk-version', '36',
        '--version-code', '1', '--version-name', '1.0', BUILD / 'resources.zip')
    with zipfile.ZipFile(BUILD / 'proto.apk') as resources, zipfile.ZipFile(BUILD / 'base.zip', 'w', zipfile.ZIP_DEFLATED) as module:
        for entry in resources.namelist():
            dest = 'manifest/AndroidManifest.xml' if entry == 'AndroidManifest.xml' else entry
            module.writestr(dest, resources.read(entry))
        for dex in sorted((BUILD / 'dex').glob('*.dex')):
            module.write(dex, 'dex/' + dex.name)
    def bundletool(*arguments):
        run('java', '-cp', bundle_cp, 'com.android.tools.build.bundletool.BundleToolMain', *arguments)
    bundletool('build-bundle', '--modules=' + str(BUILD / 'base.zip'), '--output=' + str(BUILD / 'unsigned.aab'), '--overwrite')
    run('jarsigner', '-keystore', key, '-storepass:env', 'PACMAZE_STORE_PASSWORD', '-keypass:env', 'PACMAZE_KEY_PASSWORD',
        '-sigalg', 'SHA256withRSA', '-digestalg', 'SHA-256', '-signedjar', ROOT / 'pacman.aab', BUILD / 'unsigned.aab', alias)
    run('jarsigner', '-verify', ROOT / 'pacman.aab')
    bundletool('validate', '--bundle=' + str(ROOT / 'pacman.aab'))
    print(f'AAB: {ROOT / "pacman.aab"}')
