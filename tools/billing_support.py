"""Prepare locked Google Play runtime artifacts for the direct SDK build.

Gradle remains the normal dependency manager. This fallback reads only its Maven cache;
it never replaces a missing library with stubs or silently omits runtime dependencies.
"""
import hashlib
import json
import os
from pathlib import Path
import shutil
import subprocess
import xml.etree.ElementTree as ET
import zipfile

ROOT = Path(__file__).resolve().parents[1]

def artifact(dep):
    homes = [Path(os.environ.get('GRADLE_USER_HOME', str(Path.home() / '.gradle')))]
    if 'GAMES_MAVEN_CACHE' in os.environ:
        caches = [Path(os.environ['GAMES_MAVEN_CACHE'])]
    else:
        caches = [h / 'caches/modules-2/files-2.1' for h in homes]
    for cache in caches:
        matches = list((cache / dep['group'] / dep['name'] / dep['version']).glob('*/' + dep['file']))
        if matches:
            path = matches[0]
            if dep.get('sha256') and hashlib.sha256(path.read_bytes()).hexdigest() != dep['sha256']:
                raise SystemExit('Library checksum mismatch: ' + str(path))
            return path
    raise SystemExit('Missing cached dependency: ' + ':'.join((dep['group'],dep['name'],dep['version'])) + '. Run ./gradlew assembleRelease lintRelease first, or set GAMES_MAVEN_CACHE.')

def prepare(build, tools, run):
    destination = build / 'libraries'
    if destination.exists():
        shutil.rmtree(destination)
    destination.mkdir()
    deps = json.loads((ROOT / 'tools/billing-dependencies.json').read_text())
    jars, manifests, packages, resources, packaged = [], [], [], [], {}
    for index, dep in enumerate(deps):
        path = artifact(dep)
        if path.suffix == '.jar':
            jars.append(path)
            continue
        folder = destination / str(index)
        folder.mkdir()
        with zipfile.ZipFile(path) as aar:
            aar.extractall(folder)
        if (folder / 'classes.jar').exists():
            jars.append(folder / 'classes.jar')
        jars.extend(sorted((folder / 'libs').glob('*.jar')))
        manifest = folder / 'AndroidManifest.xml'
        if manifest.exists():
            manifests.append(manifest)
            package = ET.parse(manifest).getroot().get('package')
            if package:
                packages.append(package)
        res = folder / 'res'
        if res.exists() and any(p.is_file() for p in res.rglob('*')):
            output = folder / 'compiled.zip'
            run(tools / 'aapt2', 'compile', '--dir', res, '-o', output)
            resources.append(output)
        for prefix, target in [('assets', 'assets'), ('jni', 'lib')]:
            for file in sorted((folder / prefix).rglob('*')):
                if file.is_file():
                    packaged[target + '/' + str(file.relative_to(folder / prefix))] = file.read_bytes()
    # Preserve Java service registrations used by coroutines and AndroidX.
    for jar in jars:
        with zipfile.ZipFile(jar) as archive:
            for name in archive.namelist():
                if name.startswith('META-INF/services/') and not name.endswith('/'):
                    value = archive.read(name)
                    packaged[name] = packaged.get(name, b'') + value + b'\n'
    return dict(jars=jars, manifests=manifests, packages=sorted(set(packages)), resources=resources, packaged=packaged)

def merge_manifest(source, output, libraries, run):
    entries = json.loads((ROOT / 'tools/manifest-tool-dependencies.json').read_text())
    classpath = os.pathsep.join(str(artifact(d)) for d in entries)
    run('java', '-cp', classpath, 'com.android.manifmerger.Merger', '--main', source,
        '--libs', os.pathsep.join(str(m) for m in libraries), '--out', output,
        '--placeholder', 'applicationId=com.ab25cq.games', '--remove-tools-declarations', '--log', 'ERROR')

def dex(build, android, jars, run):
    builder = artifact(dict(group='com.android.tools.build', name='builder', version='8.10.1', file='builder-8.10.1.jar'))
    args = ['--lib', str(android), '--min-api', '36', '--output', str(build / 'dex'), str(build / 'classes.jar')]
    args.extend(str(j) for j in jars)
    run('java', '-Xmx2g', '-cp', builder, 'com.android.tools.r8.D8', *args)
