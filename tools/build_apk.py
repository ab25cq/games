#!/usr/bin/env python3
"""Build an APK and optionally a signed release AAB using Android SDK tools."""
import argparse
import getpass
import os
import re
from pathlib import Path
import shutil
import subprocess
import xml.etree.ElementTree as ET
import zipfile
import billing_support

ROOT = Path(__file__).resolve().parents[1]
build_config = (ROOT / 'app/build.gradle').read_text()
VERSION_CODE = re.search(r'versionCode\s+(\d+)', build_config).group(1)
VERSION_NAME = re.search(r"versionName\s+'([^']+)'", build_config).group(1)
parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument('--release', action='store_true', help='Sign APK and AAB with the release key')
args = parser.parse_args()
if args.release:
    release_key = Path(os.environ.get('GAMES_KEYSTORE', str(ROOT.parent / 'my-release-key.jks')))
    if not release_key.is_file():
        raise SystemExit(f'Keystore not found: {release_key}')
    release_alias = os.environ.get('GAMES_KEY_ALIAS', 'my-key-alias')
    os.environ['GAMES_STORE_PASSWORD'] = os.environ.get('GAMES_STORE_PASSWORD') or getpass.getpass('Keystore password: ')
    os.environ['GAMES_KEY_PASSWORD'] = os.environ.get('GAMES_KEY_PASSWORD') or os.environ['GAMES_STORE_PASSWORD']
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
for directory in ('classes', 'dex', 'generated'):
    path = BUILD / directory
    if path.exists():
        shutil.rmtree(path)
    path.mkdir()

def run(*args):
    subprocess.run([str(a) for a in args], check=True, cwd=ROOT)

ns = 'http://schemas.android.com/apk/res/android'
ET.register_namespace('android', ns)
manifest = ET.parse(ROOT / 'app/src/main/AndroidManifest.xml')
manifest.getroot().set('package', 'com.ab25cq.games')
manifest.getroot().set(f'{{{ns}}}versionCode', VERSION_CODE)
manifest.getroot().set(f'{{{ns}}}versionName', VERSION_NAME)
manifest.getroot().insert(0, ET.Element('uses-sdk', {f'{{{ns}}}minSdkVersion': '36', f'{{{ns}}}targetSdkVersion': '36'}))
manifest.write(BUILD / 'app-manifest.xml', encoding='utf-8', xml_declaration=True)
runtime = billing_support.prepare(BUILD, TOOLS, run)
billing_support.merge_manifest(BUILD / 'app-manifest.xml', BUILD / 'AndroidManifest.xml', runtime['manifests'], run)
run(TOOLS / 'aapt2', 'compile', '--dir', ROOT / 'app/src/main/res', '-o', BUILD / 'resources.zip')
link_args = [TOOLS / 'aapt2', 'link', '--proto-format', '-o', BUILD / 'proto.apk',
    '--manifest', BUILD / 'AndroidManifest.xml', '-I', ANDROID, '--auto-add-overlay',
    '--java', BUILD / 'generated', '--extra-packages', ':'.join(runtime['packages']),
    '--min-sdk-version', '36', '--target-sdk-version', '36', '--version-code', VERSION_CODE, '--version-name', VERSION_NAME]
for resources in runtime['resources']:
    link_args.extend(['-R', resources])
link_args.extend(['-R', BUILD / 'resources.zip'])
run(*link_args)
run(TOOLS / 'aapt2', 'convert', '--output-format', 'binary', '-o', BUILD / 'resources.apk', BUILD / 'proto.apk')
sources = sorted((ROOT / 'app/src/main/java').rglob('*.java')) + sorted((BUILD / 'generated').rglob('*.java'))
classpath = os.pathsep.join(str(p) for p in [ANDROID, *runtime['jars']])
run('javac', '--release', '17', '-encoding', 'UTF-8', '-classpath', classpath, '-d', BUILD / 'classes', *sources)
run('jar', 'cf', BUILD / 'classes.jar', '-C', BUILD / 'classes', '.')
billing_support.dex(BUILD, ANDROID, runtime['jars'], run)
shutil.copyfile(BUILD / 'resources.apk', BUILD / 'unsigned.apk')
with zipfile.ZipFile(BUILD / 'unsigned.apk', 'a', zipfile.ZIP_DEFLATED) as apk:
    for dex in sorted((BUILD / 'dex').glob('*.dex')):
        apk.write(dex, dex.name)
    for name, data in runtime['packaged'].items():
        apk.writestr(name, data)
run(TOOLS / 'zipalign', '-f', '4', BUILD / 'unsigned.apk', BUILD / 'aligned.apk')
if args.release:
    key = release_key
    alias = release_alias
    store_pass = 'env:GAMES_STORE_PASSWORD'
    key_pass = 'env:GAMES_KEY_PASSWORD'
else:
    key = ROOT / 'build/debug.keystore'
    alias = 'androiddebugkey'
    store_pass = key_pass = 'pass:android'
if not args.release and not key.exists():
    run('keytool', '-genkeypair', '-keystore', key, '-storepass', 'android', '-keypass', 'android', '-alias', 'androiddebugkey',
        '-dname', 'CN=Android Debug,O=Android,C=US', '-keyalg', 'RSA', '-keysize', '2048', '-validity', '10000')
run(TOOLS / 'apksigner', 'sign', '--ks', key, '--ks-key-alias', alias, '--ks-pass', store_pass, '--key-pass', key_pass, '--out', ROOT / 'games.apk', BUILD / 'aligned.apk')
run(TOOLS / 'apksigner', 'verify', '--verbose', ROOT / 'games.apk')
print(f'APK: {ROOT / "games.apk"}')

if args.release:
    # App bundles use protobuf resources and a base module with manifest/ and dex/ entries.
    with zipfile.ZipFile(BUILD / 'proto.apk') as resources, zipfile.ZipFile(BUILD / 'base.zip', 'w', zipfile.ZIP_DEFLATED) as module:
        for entry in resources.namelist():
            dest = 'manifest/AndroidManifest.xml' if entry == 'AndroidManifest.xml' else entry
            module.writestr(dest, resources.read(entry))
        for dex in sorted((BUILD / 'dex').glob('*.dex')):
            module.write(dex, 'dex/' + dex.name)
        for name, data in runtime['packaged'].items():
            target = 'root/' + name if name.startswith('META-INF/') else name
            module.writestr(target, data)
    def bundletool(*arguments):
        run('java', '-cp', bundle_cp, 'com.android.tools.build.bundletool.BundleToolMain', *arguments)
    bundletool('build-bundle', '--modules=' + str(BUILD / 'base.zip'), '--output=' + str(BUILD / 'unsigned.aab'), '--overwrite')
    run('jarsigner', '-keystore', key, '-storepass:env', 'GAMES_STORE_PASSWORD', '-keypass:env', 'GAMES_KEY_PASSWORD',
        '-sigalg', 'SHA256withRSA', '-digestalg', 'SHA-256', '-signedjar', ROOT / 'games.aab', BUILD / 'unsigned.aab', alias)
    run('jarsigner', '-verify', ROOT / 'games.aab')
    bundletool('validate', '--bundle=' + str(ROOT / 'games.aab'))
    print(f'AAB: {ROOT / "games.aab"}')
