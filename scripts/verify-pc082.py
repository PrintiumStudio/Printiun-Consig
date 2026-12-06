"""PC08.2 exact scope over successful PC07; historical tests and security untouched."""
import hashlib, importlib.util, pathlib, subprocess, sys, re, os
import xml.etree.ElementTree as ET
root=pathlib.Path(__file__).resolve().parents[1]
base="56391fbb018c624efc57286d58fb52c730f0193d3eb279fb9349ffc89c26ff66"
allowed=set([".github/workflows/pc-082-branding-quality-gate.yml","app/src/main/AndroidManifest.xml","app/src/main/java/com/printium/consign/MainActivity.kt","app/src/main/java/com/printium/consign/ui/ConsigniumBrand.kt","app/src/main/java/com/printium/consign/ui/DashboardScreen.kt","app/src/main/java/com/printium/consign/ui/PrintiumNavigation.kt","app/src/main/java/com/printium/consign/ui/PrintiumTheme.kt","app/src/main/res/drawable-nodpi/consignium_logo.webp","app/src/main/res/drawable/consignium_icon_foreground.xml","app/src/main/res/drawable/consignium_splash.xml","app/src/main/res/mipmap-anydpi-v26/consignium_launcher.xml","app/src/main/res/mipmap-anydpi/consignium_launcher.xml","app/src/main/res/values-v31/consignium_splash.xml","app/src/main/res/values/consignium_colors.xml","app/src/main/res/values/strings.xml","app/src/main/res/values/themes.xml","docs/PC-08-2-BRANDING-HOMOLOGATION.md","scripts/verify-pc082.py"])
def require(ok,reason):
    if not ok: raise SystemExit(reason)
def git(*args):
    return subprocess.check_output(["git",*args],cwd=root)
def load07():
    spec=importlib.util.spec_from_file_location("pc07",root/"scripts/verify-pc07.py")
    mod=importlib.util.module_from_spec(spec);spec.loader.exec_module(mod);return mod
def source():
    require(git("merge-base",base,"HEAD").decode().strip()==base,"wrong approved baseline")
    changed=set(git("diff","--name-only",base,"HEAD").decode().splitlines())
    require(changed==allowed,"scope mismatch "+str(changed^allowed))
    for p in sorted(changed):
        require((root/p).is_file(),"missing "+p)
        if not p.endswith((".py",".webp")):
            require(not re.search(r"-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----|gh[pousr]_[A-Za-z0-9]{30,}|AKIA[A-Z0-9]{16}",(root/p).read_text()),"possible secret")
    m="app/src/main/AndroidManifest.xml"
    original=git("show",base+":"+m)
    old=b'android:label="@string/app_name" android:theme="@style/Theme.PrintiumConsign"'
    new=b'android:label="@string/app_name" android:icon="@mipmap/consignium_launcher"\n        android:roundIcon="@mipmap/consignium_launcher" android:theme="@style/Theme.PrintiumConsign.Starting"'
    require(original.count(old)==1 and (root/m).read_bytes()==original.replace(old,new),"manifest non-branding change")
    logo=root/"app/src/main/res/drawable-nodpi/consignium_logo.webp"
    require(hashlib.sha256(logo.read_bytes()).hexdigest()=="dc8e60536e70314584b1dda6d4d880b89ef1fe68480f4fdca71da2bc2a6a4cce","approved image derivative changed")
    strings=ET.parse(root/"app/src/main/res/values/strings.xml").getroot()
    require([x.text for x in strings if x.get("name")=="app_name"]==["Consignium"],"app label mismatch")
    legacy=load07();legacy.pc02.security_metadata();legacy.pc02.generated_schema();legacy.generated()
    print("PC082_SCOPE",len(changed),"unchanged PC07 tests, dependencies and 14 tables",flush=True)
def strict():
    source();load07().pc02.supply_chain(True)
def apk(path):
    sdk=pathlib.Path(os.environ["ANDROID_HOME"])
    tool=sdk/"build-tools/36.0.0/aapt2"
    out=subprocess.check_output([str(tool),"dump","badging",path],text=True)
    require("application-label:'Consignium'" in out,"compiled APK label mismatch")
    require("application-icon-" in out,"compiled APK icon missing")
    print("PC082_APK_BRAND_VERIFIED Consignium",flush=True)
if __name__=="__main__":
    if sys.argv[1]=="source":source()
    elif sys.argv[1]=="strict":strict()
    elif sys.argv[1]=="apk":apk(sys.argv[2])
    else:raise SystemExit("unknown mode")
