"""Verify unsigned RC identity and manifest; definitive signing is not authorized."""
import hashlib,json,os,pathlib,re,subprocess,sys,xml.etree.ElementTree as ET
apk=pathlib.Path(sys.argv[1]);commit=sys.argv[2]
assert apk.is_file() and re.fullmatch(r"[a-f0-9]{64}",commit)
sdk=pathlib.Path(os.environ["ANDROID_HOME"])
tools=sdk/"build-tools/36.0.0"
def run(*args):
    return subprocess.check_output([str(a) for a in args],text=True)
manifest=ET.fromstring(run(sdk/"cmdline-tools/latest/bin/apkanalyzer","manifest","print",apk))
a="{http://schemas.android.com/apk/res/android}"
assert manifest.get("package")=="com.printium.consign"
assert manifest.get(a+"versionCode")=="2" and manifest.get(a+"versionName")=="1.0.0-rc.1"
uses=manifest.find("uses-sdk")
assert uses.get(a+"minSdkVersion")=="26" and uses.get(a+"targetSdkVersion")=="36"
app=manifest.find("application")
assert app.get(a+"debuggable","false")=="false" and app.get(a+"allowBackup")=="false" and app.get(a+"usesCleartextTraffic")=="false"
permissions=[x.get(a+"name") for x in manifest.findall("uses-permission")]
assert set(permissions)<={"com.printium.consign.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"},permissions
exported=[]
for x in app:
    if x.tag in ("activity","activity-alias","receiver","service","provider"):
        effective=x.get(a+"exported")
        if effective=="true" or (effective is None and x.find("intent-filter") is not None):
            exported.append(x.get(a+"name"))
assert set(exported)<={"com.printium.consign.MainActivity",".MainActivity"},exported
subprocess.check_call([str(tools/"zipalign"),"-c","4",str(apk)])
signed=subprocess.run([str(tools/"apksigner"),"verify",str(apk)],capture_output=True,text=True)
assert signed.returncode!=0,"expected unsigned candidate, not release signed"
evidence={"commit":commit,"sha256":hashlib.sha256(apk.read_bytes()).hexdigest(),"package":manifest.get("package"),"versionCode":2,"versionName":"1.0.0-rc.1","minSdk":26,"targetSdk":36,"signed":False,"permissions":permissions,"exported":exported}
print(json.dumps(evidence,sort_keys=True))
