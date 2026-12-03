"""Build the isolated module for one explicitly named local test application."""
from pathlib import Path
import argparse, hashlib, json, os, re, shutil, subprocess, zipfile

ROOT = Path(__file__).resolve().parents[1]
p = argparse.ArgumentParser(description=__doc__)
p.add_argument('--application-id', default='com.example.helloword')
p.add_argument('--sdk', default=os.getenv('ANDROID_SDK_ROOT') or os.getenv('ANDROID_HOME'))
p.add_argument('--platform', default='35')
args = p.parse_args()
if not args.sdk: p.error('Provide --sdk or set ANDROID_SDK_ROOT / ANDROID_HOME')
if not re.fullmatch(r'[a-zA-Z_][\w]*(\.[a-zA-Z_][\w]*)+', args.application_id, flags=re.ASCII):
    p.error('Expected a Java-style applicationId')
sdk = Path(args.sdk).resolve()
android = sdk / ('platforms/android-' + args.platform) / 'android.jar'
assert android.is_file(), 'SDK platform missing: ' + str(android)
versions = sorted((sdk/'build-tools').iterdir(), key=lambda x: tuple(int(v) if v.isdigit() else 0 for v in x.name.replace('-', '.').split('.')))
bt = versions[-1]
build = ROOT/'build'
assert build.resolve().parent == ROOT.resolve() and build.name == 'build'
if build.exists(): shutil.rmtree(build)  # Resolved and checked against the fixed kit root.
src = build/'src'; classes = build/'classes'; dex = build/'dex'; host_classes = build/'host-classes'
shutil.copytree(ROOT/'module-src', src)
for directory in (classes, dex, host_classes): directory.mkdir(parents=True, exist_ok=True)
entry = src/'demo/payload/ModuleEntry.java'
entry.write_text(entry.read_text(encoding='utf-8').replace('com.example.signatureadaptdemo', args.application_id), encoding='utf-8')

def run(command):
    subprocess.run([str(x) for x in command], check=True, cwd=ROOT)

def compile_java(source, destination, name):
    files = sorted(source.rglob('*.java'))
    argfile = build/(name + '.sources')
    argfile.write_text('\n'.join('"' + str(f).replace('\\', '/') + '"' for f in files), encoding='utf-8')
    run([shutil.which('javac') or 'javac', '-encoding', 'UTF-8', '-source', '8', '-target', '8',
         '-Xlint:-options', '-classpath', android, '-d', destination, '@' + str(argfile)])

compile_java(src, classes, 'module')
compile_java(ROOT/'copy-to-app/src/main/java', host_classes, 'host')
jar = build/'module.jar'
with zipfile.ZipFile(jar, 'w', zipfile.ZIP_DEFLATED) as z:
    for f in sorted(classes.rglob('*.class')): z.write(f, f.relative_to(classes).as_posix())
run([bt/('d8.bat' if os.name == 'nt' else 'd8'), '--min-api', '28', '--lib', android, '--output', dex, jar])
assets = ROOT/'copy-to-app/src/main/assets'
assets.mkdir(parents=True, exist_ok=True)
shutil.copyfile(dex/'classes.dex', assets/'signature-module.dex')
metadata = {'applicationId': args.application_id, 'minSdk': 28, 'abi': 'arm64-v8a',
            'files': {str(f.relative_to(ROOT)).replace('\\', '/'): hashlib.sha256(f.read_bytes()).hexdigest()
                      for f in sorted((ROOT/'copy-to-app').rglob('*')) if f.is_file()}}
(ROOT/'payload-info.json').write_text(json.dumps(metadata, indent=2), encoding='utf-8')
print('Ready to copy: ' + str(ROOT/'copy-to-app'))
print('Host applicationId: ' + args.application_id)
