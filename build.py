"""Build with Windows Android SDK and JBR. Download and verify the pinned AAR if missing."""
from pathlib import Path
import os,sys,subprocess,zipfile,shutil,hashlib
os.chdir(Path(__file__).resolve().parent)
sdk=Path(os.environ.get("ANDROID_HOME", str(Path.home()/"AppData/Local/Android/Sdk")))
java=Path(os.environ.get("JBR_HOME",r"C:\Program Files\Android\Android Studio\jbr"))/"bin"
tools=sdk/"build-tools/36.0.0"
jar=sdk/"platforms/android-36/android.jar"
def run(*args):subprocess.run([str(a) for a in args],check=True)
def j(*args):run(java/'java.exe',*args)
for d in ['build','build/v8/gen','build/v8/classes','build/v8/dex']:Path(d).mkdir(parents=True,exist_ok=True)
aar=Path("vendor/onnxruntime-android-1.32.0.aar")
model=Path("assets/ai/tiny3-w8.onnx")
vocab=Path("assets/ai/vocab.txt")
# Optional full build reads only pinned data entries, never executable code from the APK.
import argparse
parser=argparse.ArgumentParser()
parser.add_argument("--full-apk",type=Path,help="Dotlet 0.10.0 APK used as an asset source")
args=parser.parse_args()
full={}
if args.full_apk:
    with zipfile.ZipFile(args.full_apk) as source:
        for line in Path("docs/assets.sha256").read_text("ascii").splitlines():
            digest,name=line.split()
            if not name.startswith("assets/") or source.getinfo(name).file_size>16*1024*1024:
                raise ValueError(name)
            blob=source.read(name)
            if hashlib.sha256(blob).hexdigest()!=digest:raise ValueError("Asset mismatch: "+name)
            full[name]=blob
    if len(full)!=331:raise ValueError("Incomplete asset set")
risk=bool(full) or (model.is_file() and vocab.is_file())
directory=bool(full) or Path("assets/brands.tsv").is_file()
if not aar.is_file():
    import urllib.request
    url="https://repo.maven.apache.org/maven2/com/microsoft/onnxruntime/"+aar.stem.rsplit("-",1)[0]+"/1.32.0/"+aar.name
    urllib.request.urlretrieve(url,aar)
for f,digest in [(aar,"8e8dbb412ed4939675a157702f0c1e3621b436a645af7f7244536ac20bfad628"),
                 (model,"f578fb8494ae0ec4cdf3adc1cfc01d6c85d481366bab3a9809c2f719bc70dbf7"),
                 (vocab,"366fe2b1318c774fd28bdea58dbcfbd6d6aeae313fdcd9063d170cdc602fd51a")]:
    if f!=aar and (full or not risk):continue
    if hashlib.sha256(f.read_bytes()).hexdigest()!=digest:raise ValueError("Digest mismatch: "+str(f))
ort="build/v8/ort.jar"
with zipfile.ZipFile(aar) as dep:Path(ort).write_bytes(dep.read('classes.jar'))
a=tools/'aapt2.exe'
run(a,'compile','--dir','res','-o','build/v8/res.zip')
run(a,'link','-I',jar,'--manifest','AndroidManifest.xml','--java','build/v8/gen','-o','build/v8/resources.apk','build/v8/res.zip')
Path('build/v8/gen/Bundled.java').write_text("package cn.oneuiplus.sms; final class Bundled {static final boolean risk=%s,directory=%s;}"%(str(risk).lower(),str(directory).lower()),encoding="utf8")
run(java/'javac.exe','--release','8','-Xlint:-options','-encoding','UTF-8','-classpath',os.pathsep.join([str(jar),ort]),'-d','build/v8/classes',*Path('src').glob('*.java'),*Path('vendor/mms').rglob('*.java'),*Path('build/v8/gen').rglob('*.java'))
with zipfile.ZipFile('build/v8/classes.jar','w') as z:
    for f in Path('build/v8/classes').rglob('*.class'):z.write(f,f.relative_to('build/v8/classes'))
j('-cp',tools/'lib/d8.jar','com.android.tools.r8.D8','--release','--lib',jar,'--min-api','29','--output','build/v8/dex','build/v8/classes.jar',ort)
shutil.copyfile('build/v8/resources.apk','build/v8/unpacked.apk')
with zipfile.ZipFile('build/v8/unpacked.apk','a') as z:
    z.write('build/v8/dex/classes.dex','classes.dex')
    for name,blob in full.items():z.writestr(name,blob,compress_type=zipfile.ZIP_STORED if name.endswith(".png") else zipfile.ZIP_DEFLATED)
    for f in ((model,vocab) if risk and not full else ()):z.write(f,f.as_posix(),compress_type=zipfile.ZIP_DEFLATED)
    for f in ('LICENSE','ThirdPartyNotices.txt'):
        z.write('vendor/'+f,'assets/onnxruntime/'+f,compress_type=zipfile.ZIP_DEFLATED)
    with zipfile.ZipFile(aar) as dep:
        for abi in ('arm64-v8a','x86_64'):
            for lib in ('libonnxruntime.so','libonnxruntime4j_jni.so'):
                item=abi+'/'+lib
                z.writestr('lib/'+item,dep.read('jni/'+item),compress_type=zipfile.ZIP_DEFLATED)
    files=sorted(Path('assets/brands').glob('*.png'))
    if full or not directory:files=[]
    for f in files:z.write(f,f.as_posix())
    if directory and not full:z.write('assets/brands.tsv','assets/brands.tsv',compress_type=zipfile.ZIP_DEFLATED)
    z.write('vendor/mms/LICENSE','assets/mms/LICENSE')
    if not full:z.write('assets/topics.bin','assets/topics.bin',compress_type=zipfile.ZIP_DEFLATED)
    z.write('NOTICE.md','assets/NOTICE.md',compress_type=zipfile.ZIP_DEFLATED)
run(tools/'zipalign.exe','-P','16','-f','4','build/v8/unpacked.apk','build/v8/aligned.apk')
key=Path(os.environ.get('CNPLUS_SMS_KEY','build/local-test.p12'))
if 'CNPLUS_SMS_KEY' in os.environ and not key.is_file():raise FileNotFoundError("missing existing SMS keystore")
if not key.exists():
    run(java/'keytool.exe','-genkeypair','-storetype','PKCS12','-keystore',key,'-storepass','android','-alias','localdemo','-keyalg','RSA','-keysize','2048','-validity','3650','-dname','CN=CNPlus SMS Lab')
signer=tools/'lib/apksigner.jar'
apk='build/v8/Dotlet-0.10.0.apk'
j('-jar',signer,'sign','--ks',key,'--ks-pass','pass:android','--out',apk,'build/v8/aligned.apk')
j('-jar',signer,'verify','--verbose',apk)
run(tools/'aapt.exe','dump','permissions',apk)
print(hashlib.sha256(Path(apk).read_bytes()).hexdigest())
