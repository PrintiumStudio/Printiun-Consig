"""PC08.3 exact scope and unsigned artifact evidence. No private key handling."""
import hashlib, importlib.util, json, os, pathlib, re, subprocess, sys, zipfile
import xml.etree.ElementTree as ET
ROOT=pathlib.Path(__file__).resolve().parents[1]
BASE="d2c671db3764814aa0a4fff4481bd0ce1bfb630f6133783c41824036539d509c"
PACKAGE="com.printium.consign"
ALLOWED={"app/build.gradle.kts","scripts/pc083-sign-local.ps1","scripts/verify-pc083.py","scripts/test_pc083.py",".github/workflows/pc-083-signing-quality-gate.yml","docs/PC-08-3-SMART-APK-SIGNING.md"}
HEX=re.compile(r"[0-9a-f]{64}")
A="{http://schemas.android.com/apk/res/android}"
def require(ok,msg):
    if not ok: raise ValueError(msg)
def run(*args):
    return subprocess.check_output([str(x) for x in args],cwd=ROOT,text=True)
def sha256(path):
    with pathlib.Path(path).open("rb") as f:
        return hashlib.file_digest(f,"sha256").hexdigest()
def digest(value):
    require(isinstance(value,str) and HEX.fullmatch(value) is not None,"invalid SHA256")
    return value
def check_metadata(d,apk,baseline=2):
    require(type(d) is dict and set(d)=={"package","versionCode","versionName","sha256","commit","signed"},"unexpected metadata")
    require(d["package"]==PACKAGE,"package mismatch")
    require(type(d["versionCode"]) is int and baseline<d["versionCode"]<=2100000000,"version must increase")
    require(isinstance(d["versionName"],str) and re.fullmatch(r"\d+\.\d+\.\d+-rc\.\d+",d["versionName"]),"version name invalid")
    require(d["signed"] is False,"expected unsigned candidate")
    digest(d["commit"])
    require(digest(d["sha256"])==sha256(apk),"APK hash mismatch")
def check_fingerprint(actual,expected):
    require(digest(actual)==digest(expected),"certificate mismatch")
def unsigned_zip(apk):
    with zipfile.ZipFile(apk) as z:
        names=z.namelist()
        require(z.testzip() is None and "AndroidManifest.xml" in names and len(names)==len(set(names)),"invalid APK ZIP")
        require(not any(re.fullmatch(r"META-INF/(?:[^/]+\.(?:SF|RSA|DSA|EC)|SIG-[^/]+)",n,re.I) for n in names),"v1 signature present")
        with pathlib.Path(apk).open("rb") as f:
            require(z.start_dir>=16,"invalid central directory")
            f.seek(z.start_dir-16)
            require(f.read(16)!=b"APK Sig Block 42","v2/v3 signing block present")
def source(strict=False):
    require(run("git","merge-base",BASE,"HEAD").strip()==BASE,"wrong base")
    changed=set(run("git","diff","--name-only",BASE,"HEAD").splitlines())
    require(changed==ALLOWED,"scope mismatch "+str(changed^ALLOWED))
    p="app/build.gradle.kts"
    old=run("git","show",BASE+":"+p)
    require(old.count("versionCode = 2")==1 and old.count('versionName = "1.0.0-rc.1"')==1,"wrong baseline version")
    require((ROOT/p).read_text()==old.replace("versionCode = 2","versionCode = 3").replace('versionName = "1.0.0-rc.1"','versionName = "1.0.0-rc.2"'),"non-version Gradle change")
    require(all((ROOT/p).is_file() for p in ALLOWED),"missing authorized file")
    spec=importlib.util.spec_from_file_location("legacy",ROOT/"scripts/verify-pc07.py")
    legacy=importlib.util.module_from_spec(spec);spec.loader.exec_module(legacy)
    legacy.pc02.security_metadata();legacy.pc02.generated_schema();legacy.generated()
    if strict: legacy.pc02.supply_chain(True)
    print("PC083_SCOPE 6; frozen branding, dependencies, tests and 14 tables",flush=True)
def candidate(apk,commit):
    digest(commit)
    require(commit==run("git","rev-parse","HEAD").strip(),"commit mismatch")
    apk=pathlib.Path(apk).resolve(strict=True)
    sdk=pathlib.Path(os.environ["ANDROID_HOME"]);tools=sdk/"build-tools/36.0.0"
    unsigned_zip(apk)
    manifest=ET.fromstring(run(sdk/"cmdline-tools/latest/bin/apkanalyzer","manifest","print",apk))
    require(manifest.get("package")==PACKAGE and manifest.get(A+"versionCode")=="3" and manifest.get(A+"versionName")=="1.0.0-rc.2","manifest identity mismatch")
    uses=manifest.find("uses-sdk")
    require(uses is not None and uses.get(A+"minSdkVersion")=="26" and uses.get(A+"targetSdkVersion")=="36","SDK mismatch")
    app=manifest.find("application")
    require(app is not None and app.get(A+"debuggable","false")=="false" and app.get(A+"allowBackup")=="false" and app.get(A+"usesCleartextTraffic")=="false","manifest security mismatch")
    perms={e.get(A+"name") for e in manifest.findall("uses-permission")}
    require(perms<={PACKAGE+".DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"},"unexpected permissions")
    exported={e.get(A+"name") for e in app if e.tag in ("activity","activity-alias","receiver","service","provider") and (e.get(A+"exported")=="true" or (e.get(A+"exported") is None and e.find("intent-filter") is not None))}
    require(exported<={PACKAGE+".MainActivity",".MainActivity"},"unexpected exported component")
    run(tools/"zipalign","-c","4",apk)
    result=subprocess.run([str(tools/"apksigner"),"verify",str(apk)],capture_output=True)
    require(result.returncode!=0,"candidate unexpectedly signed")
    evidence=dict(package=PACKAGE,versionCode=3,versionName="1.0.0-rc.2",sha256=sha256(apk),commit=commit,signed=False)
    check_metadata(evidence,apk);print(json.dumps(evidence,sort_keys=True))
if __name__=="__main__":
    if sys.argv[1] in ("source","strict"): source(sys.argv[1]=="strict")
    elif sys.argv[1]=="candidate": candidate(sys.argv[2],sys.argv[3])
    else: raise SystemExit("unknown mode")
