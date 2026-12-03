"""Offline Android SDK build; no Gradle/Maven downloads or password logging."""
from pathlib import Path
import argparse, hashlib, json, os, secrets, shutil, subprocess, sys, zipfile

ROOT=Path(__file__).resolve().parents[1]
p=argparse.ArgumentParser(description=__doc__)
p.add_argument('--sdk',default=os.getenv('ANDROID_SDK_ROOT') or os.getenv('ANDROID_HOME'))
p.add_argument('--keystore',required=True)
p.add_argument('--password-file',required=True)
p.add_argument('--alias',required=True)
args=p.parse_args()
if not args.sdk: p.error('Provide --sdk or set ANDROID_SDK_ROOT / ANDROID_HOME')
sdk=Path(args.sdk).resolve(); ks=Path(args.keystore).resolve(); password=Path(args.password_file).resolve()
android=sdk/'platforms/android-35/android.jar'
versions=sorted((sdk/'build-tools').iterdir(),key=lambda x:tuple(int(v) if v.isdigit() else 0 for v in x.name.replace('-','.').split('.')))
bt=versions[-1]
build=ROOT/'build'; artifacts=ROOT/'artifacts'; assets=build/'assets'
for d in [build,artifacts,assets,build/'keys',build/'app-classes',build/'module-classes',build/'app-dex',build/'module-dex']:
    d.mkdir(parents=True,exist_ok=True)
assert android.is_file(), 'Android SDK platform android-35 is required'
assert ks.is_file() and password.is_file(), 'Signing keystore/password file missing'

def exe(name):
    found=shutil.which(name)
    if not found: raise RuntimeError('Missing JDK tool: '+name)
    return found

def run(command,env=None):
    command=[str(x) for x in command]
    result=subprocess.run(command,cwd=ROOT,capture_output=True,text=True,errors='replace',env=env)
    if result.returncode:
        print(result.stdout);print(result.stderr,file=sys.stderr)
        raise SystemExit('Build step failed: '+Path(command[0]).name)
    return result.stdout

def compile_tree(source,destination,jar_name):
    files=sorted(source.rglob('*.java'))
    argfile=build/(jar_name+'.sources')
    argfile.write_text('\n'.join('"'+str(f).replace('\\','/')+'"' for f in files),encoding='utf-8')
    run([exe('javac'),'-encoding','UTF-8','-source','8','-target','8','-Xlint:-options','-classpath',android,'-d',destination,'@'+str(argfile)])
    jar=build/(jar_name+'.jar')
    with zipfile.ZipFile(jar,'w',compression=zipfile.ZIP_DEFLATED) as z:
        for f in sorted(destination.rglob('*.class')):z.write(f,f.relative_to(destination).as_posix())
    return jar

demo_ks=build/'keys/demonstration.jks';demo_pw=build/'keys/demonstration-password.txt'
if not demo_ks.exists():
    demo_pw.write_text(secrets.token_urlsafe(24),encoding='utf-8')
    run([exe('keytool'),'-genkeypair','-keystore',demo_ks,'-storepass:file',demo_pw,'-keypass:file',demo_pw,
         '-alias','demonstration','-keyalg','RSA','-keysize','2048','-validity','3650',
         '-dname','CN=Signature Adaptation Demo B,O=Local Test,C=ZZ','-storetype','JKS'])
run([exe('keytool'),'-exportcert','-keystore',demo_ks,'-storepass:file',demo_pw,'-alias','demonstration','-file',assets/'demonstration-cert.der'])
run([exe('keytool'),'-exportcert','-keystore',ks,'-storepass:file',password,'-alias',args.alias,'-file',build/'installed-cert.der'])
print('Compiling isolated payload and host application...',flush=True)
module_jar=compile_tree(ROOT/'module/src/main/java',build/'module-classes','signature-module')
app_jar=compile_tree(ROOT/'app/src/main/java',build/'app-classes','host-app')
for source,out in [(module_jar,build/'module-dex'),(app_jar,build/'app-dex')]:
    run([bt/'d8.bat','--min-api','28','--lib',android,'--output',out,source])
shutil.copyfile(build/'module-dex/classes.dex',assets/'signature-module.dex')
resources=build/'resources.apk'
run([bt/'aapt.exe','package','-f','-M',ROOT/'app/src/main/AndroidManifest.xml','-I',android,'-A',assets,'-F',resources])
unaligned=build/'unaligned.apk';aligned=build/'aligned.apk'
native=ROOT/'app/src/main/jniLibs/arm64-v8a/libpinecompat.so'
with zipfile.ZipFile(resources) as src,zipfile.ZipFile(unaligned,'w') as dst:
    for info in src.infolist():dst.writestr(info,src.read(info.filename))
    dst.write(build/'app-dex/classes.dex','classes.dex',compress_type=zipfile.ZIP_DEFLATED)
    dst.write(native,'lib/arm64-v8a/libpinecompat.so',compress_type=zipfile.ZIP_STORED)
run([bt/'zipalign.exe','-P','16','-f','4',unaligned,aligned])
apk=artifacts/'SignatureAdaptDemo.apk'
signing_env=dict(os.environ)
signing_env['SIGNATURE_DEMO_KEY_PASSWORD']=password.read_text(encoding='utf-8-sig').strip()
run([bt/'apksigner.bat','sign','--ks',ks,'--ks-key-alias',args.alias,'--ks-pass','file:'+str(password),
     '--key-pass','env:SIGNATURE_DEMO_KEY_PASSWORD','--v1-signing-enabled','false','--v2-signing-enabled','true',
     '--v3-signing-enabled','true','--out',apk,aligned],env=signing_env)
verified=run([bt/'apksigner.bat','verify','--verbose','--print-certs',apk])
(artifacts/'signature-verification.txt').write_text(verified,encoding='utf-8')
run([bt/'zipalign.exe','-c','-P','16','4',apk])
metadata={'package':'com.example.signatureadaptdemo','minSdk':28,'targetSdk':35,'abi':'arm64-v8a',
          'apk_sha256':hashlib.sha256(apk.read_bytes()).hexdigest(),
          'installed_certificate_sha256':hashlib.sha256((build/'installed-cert.der').read_bytes()).hexdigest(),
          'demonstration_certificate_sha256':hashlib.sha256((assets/'demonstration-cert.der').read_bytes()).hexdigest(),
          'reused_native_sha256':hashlib.sha256(native.read_bytes()).hexdigest(),
          'signing_alias':args.alias,'signing_keystore':str(ks),'payload_bytes':(assets/'signature-module.dex').stat().st_size}
(artifacts/'build-info.json').write_text(json.dumps(metadata,indent=2),encoding='utf-8')
assert metadata['installed_certificate_sha256']!=metadata['demonstration_certificate_sha256']
print('Built '+str(apk),flush=True)
print(json.dumps(metadata,indent=2),flush=True)
