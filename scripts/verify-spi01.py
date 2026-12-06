import hashlib, importlib.util, json, os, pathlib, re, subprocess, sys, xml.etree.ElementTree as ET
ROOT=pathlib.Path(__file__).resolve().parents[1]
BASE="25ce9a0490322bb72ac68cd05cda0404787f2e36f8089d1e77f8ef0f3292c4b9"
FROZEN="b4116e917a61b1e78e0fb47750429fe4adb6166ddc1ae869700e640ab4ea1497"
PACKAGE="com.printium.consign"
SCHEMA="app/schemas/com.printium.consign.data.ConsignDatabase/3.json"
def require(ok,msg):
    if not ok: raise SystemExit(msg)
def git(*args): return subprocess.check_output(["git",*args],cwd=ROOT)
def scope():
    require(os.environ.get("GITHUB_ACTIONS")=="true","CI only")
    require(os.environ.get("GITHUB_REPOSITORY")=="PrintiumStudio/Printiun-Consig","wrong repo")
    require(os.environ.get("GITHUB_REF")=="refs/heads/feature/spi-01-smart-xml-import","wrong ref")
    require(git("rev-parse","HEAD").decode().strip()==os.environ.get("GITHUB_SHA"),"wrong commit")
    plan=git("show",BASE+":docs/SPI-01-SMART-XML-IMPORT-PLAN.md").decode()
    allowed=set(re.findall(r"(?m)^\d+ ((?:app/|scripts/|\.github/|docs/).+)$",plan))
    changed=set(git("diff","--name-only",BASE,"HEAD").decode().splitlines())
    require(len(allowed)==24 and changed==allowed,"exact 24-path scope differs")
    require(hashlib.sha256((ROOT/SCHEMA).read_bytes()).hexdigest()=="187e55aeaf0b90e2db3485fabcec906167c9e8eb2ba20468fde24117224d0080","Room schema bytes changed")
    require(len(json.loads((ROOT/SCHEMA).read_text())["database"]["entities"])==14,"schema table count")
    print("SPI01_SCOPE_OK 24 paths, 14 tables, frozen tests untouched",flush=True)
def identities(path):
    rows=[]
    for p in sorted(path.rglob("*.kt")):
        src=p.read_text()
        names=re.findall(r"@Test\s+fun\s+(\w+)\s*\(",src)
        if names:
            package=re.search(r"(?m)^package\s+([\w.]+)",src)
            require(package is not None,"test package missing")
            rows.extend((package.group(1)+"."+p.stem,n) for n in names)
    require(len(rows)==len(set(rows)),"duplicate source test IDs")
    return set(rows)
def junit():
    cases=[e for p in (ROOT/"app/build/test-results/testDebugUnitTest").rglob("*.xml") for e in ET.parse(p).iter("testcase")]
    names=[(e.get("classname"),e.get("name")) for e in cases]
    require(len(names)==len(set(names))==252,"unit count mismatch")
    require(not any(any(e.find(t) is not None for t in ("failure","error","skipped")) for e in cases),"unit failure/skip")
    new={(c,n) for c,n in names if c.endswith((".XmlInventoryParserTest",".XmlImportRulesTest"))}
    expected=identities(ROOT/"app/src/test/java")
    require(len(new)==24 and new=={(c,n) for c,n in expected if c.endswith((".XmlInventoryParserTest",".XmlImportRulesTest"))},"missing new unit tests")
    require({n[:3] for _,n in new}=={p+f"{i:02d}" for p in ("P","R") for i in range(1,13)},"unit scenario IDs")
    print("SPI01_JVM_VERIFIED 252 (228+24)",flush=True)
def instrument(frozen):
    require(os.environ.get("GITHUB_ACTIONS")=="true","disposable CI only")
    lines=subprocess.check_output(["adb","devices"],text=True).splitlines()
    devices=[l.split()[0] for l in lines[1:] if len(l.split())>=2]
    require(len(devices)==1 and re.fullmatch(r"emulator-\d+",devices[0]),"no physical devices")
    serial=devices[0]
    def adb(*args,timeout=180):
        r=subprocess.run(["adb","-s",serial,*map(str,args)],text=True,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,timeout=timeout)
        require(r.returncode==0,"ADB failed: "+r.stdout)
        return r.stdout
    require(adb("shell","getprop","ro.kernel.qemu").strip()=="1" or adb("shell","getprop","ro.boot.qemu").strip()=="1","not an emulator")
    frozen=pathlib.Path(frozen)
    spec=importlib.util.spec_from_file_location("spi_frozen_verify",frozen/"scripts/verify-pc07.py")
    legacy=importlib.util.module_from_spec(spec);spec.loader.exec_module(legacy)
    old=identities(frozen/"app/src/androidTest/java")
    expected=identities(ROOT/"app/src/androidTest/java")
    new=expected-old
    require(len(old)==338 and old<=expected and len(expected)==354 and len(new)==16,"instrumentation inventory mismatch")
    require({n[:8] for _,n in new}=={"SPI01I%02d"%i for i in range(1,17)},"missing SPI scenario IDs")
    runner=PACKAGE+".test/androidx.test.runner.AndroidJUnitRunner"
    apk=ROOT/"app/build/outputs/apk/debug/app-debug.apk"
    test=ROOT/"app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk"
    predecessor=frozen/"app/build/outputs/apk/debug/app-debug.apk"
    for a in (predecessor,test):
        require(re.search(r"(?m)^Success\s*$",adb("install","-t",a)),"fixture install failed")
    case=("com.printium.consign.data.FinalUpgradeTest","PC07I38Replay")
    def upgrade(mode):
        def markers():return re.findall(r"mode="+mode+r" digest=([a-f0-9]{64})",adb("logcat","-b","main","-d","-s","PC07_UPGRADE:I","*:S"))
        previous=markers()
        raw=adb("shell","am","instrument","-w","-r","-e","class",case[0]+"#"+case[1],"-e","pc07Upgrade",mode,runner,timeout=240)
        print(raw,flush=True);legacy.parse_instrumentation(raw,{case})
        found=markers()
        require(len(found)==len(previous)+1 and found[:-1]==previous,"missing new upgrade digest")
        return found[-1]
    before=upgrade("seed")
    require(re.search(r"(?m)^Success\s*$",adb("install","-r","-t",apk)),"candidate update failed")
    after=upgrade("verify")
    require(before==after,"upgrade data changed")
    print("SPI01_RC5_SAME_KEY_UPGRADE_VERIFIED",before,flush=True)
    require("Success" in adb("shell","pm","clear",PACKAGE),"fixture cleanup failed")
    raw=adb("shell","am","instrument","-w","-r",runner,timeout=3000)
    print(raw,flush=True)
    require(legacy.parse_instrumentation(raw,expected)==expected,"instrumentation failed")
    logs=adb("logcat","-d","-s","PC02_BENCH:I","PC03_BENCH:I","PC04_BENCH:I","PC05_BENCH:I","PC06_BENCH:I","PC07_BENCH:I","*:S")
    print(logs,flush=True)
    for label in ("combined fixture 5000 SKU 200 stands 50000 movements 2000","rank28 samples=20","rank56 samples=20","stand-plan samples=20","dashboard samples=20","report samples=20","backup-photo-fixture bytes=","backup-export elapsedMs=","backup-verify elapsedMs=","backup-restore elapsedMs="):
        require(label in logs,"missing prior benchmark "+label)
    print("SPI01_ANDROID_VERIFIED 354 (338+16)",flush=True)
if __name__=="__main__":
    if sys.argv[1]=="scope":scope()
    elif sys.argv[1]=="junit":junit()
    elif sys.argv[1]=="instrument":instrument(sys.argv[2])
    else:raise SystemExit("unknown mode")
