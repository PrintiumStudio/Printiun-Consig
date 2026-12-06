"""PC08.5A exact scope and unsigned artifact evidence. No private key handling."""
import hashlib, importlib.util, json, os, pathlib, re, subprocess, sys, zipfile
import xml.etree.ElementTree as ET
ROOT=pathlib.Path(__file__).resolve().parents[1]
BASE="58ada3b0e08596b8f1ece973cffcc987f22d84b6d3163a8f887ecd167611605a"
PACKAGE="com.printium.consign"
ALLOWED=["app/src/main/java/com/printium/consign/MainActivity.kt","app/src/main/java/com/printium/consign/ui/PrintiumTheme.kt","app/src/main/java/com/printium/consign/ui/PremiumHomeScreen.kt","app/src/main/java/com/printium/consign/ui/PremiumComponents.kt","app/src/main/java/com/printium/consign/ui/PrintiumNavigation.kt","app/src/main/java/com/printium/consign/ui/ConsigniumBrand.kt","app/build.gradle.kts","app/src/androidTest/java/com/printium/consign/ui/PremiumLightRefinementUiTest.kt","scripts/verify-pc085a.py","scripts/test_pc085a.py",".github/workflows/pc-085a-light-quality-gate.yml","docs/PC-08-5A-PREMIUM-LIGHT-REFINEMENT.md"]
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
def check_metadata(d,apk,baseline=5):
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

ALLOWED=set(ALLOWED)
PLAN="5d45473c93ca47d0ae64b04f6d6fe18c5772ebacdc4c62f89019d39ff6114487"
SCHEMA="app/schemas/com.printium.consign.data.ConsignDatabase/3.json"
SCHEMA_HASH="187e55aeaf0b90e2db3485fabcec906167c9e8eb2ba20468fde24117224d0080"
root=ROOT
def load_legacy():
    spec=importlib.util.spec_from_file_location("legacy",ROOT/"scripts/verify-pc07.py")
    m=importlib.util.module_from_spec(spec);spec.loader.exec_module(m)
    return m
REQUIRED={p for p in ALLOWED if p.startswith(("scripts/",".github/","docs/","app/src/androidTest/")) or p=="app/build.gradle.kts"}
def check_scope(changed):
    require(REQUIRED<=set(changed)<=ALLOWED,"scope mismatch "+str((set(changed)-ALLOWED)|(REQUIRED-set(changed))))
def check_changes(lines):
    changes={}
    for line in lines:
        parts=line.split("\t")
        require(len(parts)==2 and parts[0] in ("A","M"),"deletion, rename or unexpected change")
        require(parts[1] not in changes,"duplicate change")
        changes[parts[1]]=parts[0]
    check_scope(changes)
    require(all(changes[p]=="A" for p in REQUIRED if p!="app/build.gradle.kts"),"new evidence must be added")
    require(changes["app/build.gradle.kts"]=="M","version path not modified")
def check_frozen(actual,expected):
    require(actual==expected,"protected content changed")
def check_version(old,new):
    require(old.count("versionCode = 5")==1 and old.count('versionName = "1.0.0-rc.4"')==1,"baseline version")
    require(new==old.replace("versionCode = 5","versionCode = 6").replace('versionName = "1.0.0-rc.4"','versionName = "1.0.0-rc.5"'),"non-version Gradle change")
def check_exact_metadata(d,apk):
    check_metadata(d,apk)
    require(d["versionCode"]==6 and d["versionName"]=="1.0.0-rc.5","candidate version mismatch")
def source(strict=False):
    require(run("git","merge-base",BASE,"HEAD").strip()==BASE,"wrong base")
    approved=set(re.findall(r"^\d+\. (\S+) — ",run("git","show",PLAN+":docs/PC-08-5A-PREMIUM-LIGHT-REFINEMENT.md"),re.M))
    require(len(approved)==12 and approved==ALLOWED,"immutable approved scope differs")
    require(run("git","merge-base",PLAN,"HEAD").strip()==PLAN,"missing frozen plan")
    check_changes(run("git","diff","--no-renames","--name-status",BASE,"HEAD").splitlines())
    require(all((ROOT/p).is_file() for p in ALLOWED),"missing authorized file")
    p="app/build.gradle.kts"
    check_version(run("git","show",BASE+":"+p),(ROOT/p).read_text())
    protected=run("git","ls-tree","-r","--name-only",BASE).splitlines()
    for p in protected:
        if p not in ALLOWED:
            check_frozen(subprocess.check_output(["git","show",BASE+":"+p],cwd=ROOT),(ROOT/p).read_bytes())
    require(sha256(ROOT/SCHEMA)==SCHEMA_HASH,"Room schema hash changed")
    require(len(json.loads((ROOT/SCHEMA).read_text())["database"]["entities"])==14,"table count changed")
    m=load_legacy()
    m.pc02.security_metadata();m.pc02.generated_schema();m.generated()
    if strict:m.pc02.supply_chain(True)
    print("PC085A_SCOPE 12 maximum; 14 tables and baseline tests frozen",flush=True)
def cases_from(path,s):
    names=re.findall(r"@Test\s+fun\s+(\w+)\s*\(",s)
    if not names:return []
    package=re.search(r"(?m)^package\s+([\w.]+)",s)
    require(package is not None,"missing package")
    return [(package.group(1)+"."+pathlib.Path(path).stem,n) for n in names]
def baseline_inventory():
    cases=[]
    for p in run("git","ls-tree","-r","--name-only",BASE,"--","app/src/androidTest/java").splitlines():
        if p.endswith(".kt"):cases.extend(cases_from(p,run("git","show",BASE+":"+p)))
    require(len(cases)==322 and len(set(cases))==322,"baseline inventory mismatch")
    return set(cases)
def inventory():
    cases=[]
    for p in sorted((ROOT/"app/src/androidTest/java").rglob("*.kt")):cases.extend(cases_from(p,p.read_text()))
    check_inventory(cases,baseline_inventory())
    return set(cases)
def check_inventory(cases,old):
    require(len(old)==322 and len(cases)==338 and len(set(cases))==338 and old<=set(cases),"expected all 322 baseline and 16 new cases")
    new=set(cases)-old
    require(all(c=="com.printium.consign.ui.PremiumLightRefinementUiTest" for c,n in new) and {n[:9] for c,n in new}=={"PC085AI%02d"%i for i in range(1,17)},"missing PC085A tests")
def check_results(cases,expected):
    identities=[(e.get("classname"),e.get("name")) for e in cases]
    require(len(identities)==len(expected) and set(identities)==expected,"result inventory mismatch")
    require(not any(any(e.find(tag) is not None for tag in ("failure","error","skipped")) for e in cases),"failed/skipped tests")
def junit(directory):
    cases=[]
    for p in (ROOT/directory).rglob("*.xml"):cases.extend(ET.parse(p).iter("testcase"))
    check_results(cases,inventory())
    print("PC085A_JUNIT 338 distinct passing cases",flush=True)
def parse_instrumentation(raw,expected):
    return load_legacy().parse_instrumentation(raw,expected)
def candidate(apk,commit):
    digest(commit)
    require(commit==run("git","rev-parse","HEAD").strip(),"commit mismatch")
    apk=pathlib.Path(apk).resolve(strict=True)
    sdk=pathlib.Path(os.environ["ANDROID_HOME"]);tools=sdk/"build-tools/36.0.0"
    unsigned_zip(apk)
    manifest=ET.fromstring(run(sdk/"cmdline-tools/latest/bin/apkanalyzer","manifest","print",apk))
    require(manifest.get("package")==PACKAGE and manifest.get(A+"versionCode")=="6" and manifest.get(A+"versionName")=="1.0.0-rc.5","manifest identity mismatch")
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
    evidence=dict(package=PACKAGE,versionCode=6,versionName="1.0.0-rc.5",sha256=sha256(apk),commit=commit,signed=False)
    check_exact_metadata(evidence,apk);print(json.dumps(evidence,sort_keys=True))
def instrument_shared(directory):
    require(os.environ.get("GITHUB_ACTIONS")=="true","disposable CI runner required")
    # Same disposable emulator guard as the offline verifier, with explicit device selection.
    devices=subprocess.check_output(["adb","devices"],text=True).splitlines()
    attached=[line.split()[0] for line in devices[1:] if len(line.split())>=2]
    require(len(attached)==1 and re.fullmatch(r"emulator-\d+",attached[0]),"refusing non-CI device")
    serial=attached[0]
    def adb(*args,timeout=180):
        r=subprocess.run(["adb","-s",serial,*args],text=True,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,timeout=timeout)
        require(r.returncode==0,"ADB failed: "+str(args)+" "+r.stdout)
        return r.stdout
    require(adb("shell","getprop","ro.kernel.qemu").strip()=="1" or adb("shell","getprop","ro.boot.qemu").strip()=="1","refusing physical device")
    directory=pathlib.Path(directory)
    expected=inventory()
    # Exercise parser with a valid sample and negative controls before real execution.
    sample=("Fixture","test")
    line="INSTRUMENTATION_STATUS: class=Fixture\nINSTRUMENTATION_STATUS: test=test\n"
    good=line+"INSTRUMENTATION_STATUS_CODE: 1\n"+line+"INSTRUMENTATION_STATUS_CODE: 0\nOK (1 test)\nINSTRUMENTATION_CODE: -1\n"
    require(parse_instrumentation(good,{sample})=={sample},"parser positive control")
    for bad in (good.replace("CODE: 0","CODE: -2"),good.replace("CODE: 1","CODE: 0"),good.replace("CODE: -1","CODE: 0"),good.replace("OK (1 test)",""),good+line+"INSTRUMENTATION_STATUS_CODE: 1\n"):
        try:
            parse_instrumentation(bad,{sample})
        except SystemExit:
            continue
        raise SystemExit("instrumentation parser accepted failure control")
    # Two independent synthetic predecessor installs on a guarded disposable CI emulator.
    upgrade_runner="com.printium.consign.test/androidx.test.runner.AndroidJUnitRunner"
    case=("com.printium.consign.data.FinalUpgradeTest","PC07I38Replay")
    def upgrade(mode):
        pattern=r"mode="+re.escape(mode)+r" digest=([a-f0-9]{64})"
        def markers():
            log=adb("logcat","-b","main","-d","-s","PC07_UPGRADE:I","*:S")
            return re.findall(pattern,log)
        previous=markers()
        raw=adb("shell","am","instrument","-w","-r","-e","class",case[0]+"#"+case[1],"-e","pc07Upgrade",mode,upgrade_runner,timeout=240)
        print(raw,flush=True)
        parse_instrumentation(raw,{case})
        found=markers()
        require(len(found)==len(previous)+1 and found[:-1]==previous,"fresh upgrade digest missing or ambiguous")
        return found[-1]
    def installed_version(code):
        info=adb("shell","dumpsys","package",PACKAGE)
        require(re.search(r"\bversionCode="+str(code)+r"\b",info) is not None,"installed predecessor/candidate mismatch")
    upgrades={}
    for label,filename,code in (("rc3","old-rc3.apk",4),("rc4","old.apk",5)):
        for apk in (filename,"test.apk"):
            require(re.search(r"(?m)^Success\s*$",adb("install","-t",str(directory/apk))),"upgrade fixture install failed")
        installed_version(code)
        before=upgrade("seed")
        require(re.search(r"(?m)^Success\s*$",adb("install","-r","-t",str(directory/"app.apk"))),"update failed")
        installed_version(6)
        after=upgrade("verify")
        check_upgrade(before,after)
        upgrades[label]=dict(before=before,after=after,fromCode=code,toCode=6)
        print("PC085A_UPGRADE_VERIFIED",label,before,flush=True)
        if label=="rc3":
            # Reset only the synthetic packages on this disposable CI emulator for the second independent upgrade.
            for package in (PACKAGE+".test",PACKAGE):
                require(re.search(r"(?m)^Success\s*$",adb("uninstall",package)),"CI fixture reset failed")
    require("Success" in adb("shell","pm","clear",PACKAGE),"CI fixture cleanup failed")
    for filename in ("app.apk","test.apk"):
        require(re.search(r"(?m)^Success\s*$",adb("install","-r","-t",str(directory/filename))),"CI replacement failed")
    runner="com.printium.consign.test/androidx.test.runner.AndroidJUnitRunner"
    require("instrumentation:"+runner+" (target=com.printium.consign)" in adb("shell","pm","list","instrumentation"),"unexpected instrument runner")
    reports=root/"app/build/outputs/androidTest-results/connected"
    reports.mkdir(parents=True,exist_ok=True)
    (reports/"upgrade.json").write_text(json.dumps(dict(upgrades=upgrades,commit=run("git","rev-parse","HEAD").strip())))
    r=subprocess.run(["adb","-s",serial,"shell","am","instrument","-w","-r",runner],
        text=True,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,timeout=3000)
    (reports/"instrumentation.txt").write_text(r.stdout)
    print(r.stdout,flush=True)
    # Preserve the synthetic performance measurement emitted by the existing I36 test.
    log=adb("logcat","-d","-s","PC02_BENCH:I","PC03_BENCH:I","PC04_BENCH:I","PC05_BENCH:I","PC06_BENCH:I","PC07_BENCH:I","PC07_UPGRADE:I","*:S")
    (reports/"benchmark.txt").write_text(log)
    print(log,flush=True)
    require(r.returncode==0,"instrumentation process failed")
    passed=parse_instrumentation(r.stdout,expected)
    for label in ("combined fixture 5000 SKU 200 stands 50000 movements 2000","rank28 samples=20","rank56 samples=20","stand-plan samples=20","dashboard samples=20","report samples=20","backup-photo-fixture bytes=","backup-export elapsedMs=","backup-verify elapsedMs=","backup-restore elapsedMs="):
        require(label in log,"missing PC07 measurement "+label)
    suite=ET.Element("testsuite",name="AndroidJUnitRunner",tests=str(len(passed)),failures="0",errors="0",skipped="0")
    for cls,name in sorted(passed):
        ET.SubElement(suite,"testcase",classname=cls,name=name)
    ET.ElementTree(suite).write(reports/"TEST-pc085a.xml",encoding="utf-8",xml_declaration=True)
    print("PC085A_DIRECT_INSTRUMENTATION_VERIFIED",len(passed),flush=True)




def check_upgrade(before,after):
    require(digest(before)==digest(after),"upgrade lost data")
def check_aggregate(unit_count,contract_count,upgrade,commit,raw,expected,cases):
    require(unit_count=="228" and contract_count=="37","missing build or contract evidence")
    require(set(upgrade)=={"upgrades","commit"} and digest(upgrade["commit"])==digest(commit),"upgrade evidence missing/wrong commit")
    require(set(upgrade["upgrades"])=={"rc3","rc4"},"both predecessor upgrades required")
    for label,code in (("rc3",4),("rc4",5)):
        evidence=upgrade["upgrades"][label]
        require(set(evidence)=={"before","after","fromCode","toCode"} and evidence["fromCode"]==code and evidence["toCode"]==6,"upgrade version mismatch")
        check_upgrade(evidence["before"],evidence["after"])
    require(parse_instrumentation(raw,expected)==expected,"missing direct instrumentation")
    check_results(cases,expected)
def aggregate(unit_count,contract_count,directory):
    expected=inventory()
    commit=run("git","rev-parse","HEAD").strip()
    for api in (26,36):
        p=pathlib.Path(directory)/str(api)
        cases=list(ET.parse(p/"TEST-pc085a.xml").iter("testcase"))
        check_aggregate(unit_count,contract_count,json.loads((p/"upgrade.json").read_text()),commit,(p/"instrumentation.txt").read_text(),expected,cases)
        print("PC085A_AGGREGATE_API",api,"338 passing, upgrade verified",flush=True)
    print("PC085A_AGGREGATE 941 executions; permanent signature and physical acceptance separate",flush=True)
def contracts():
    total=0
    for filename,count in (("test_pc083.py",13),("test_pc084.py",8),("test_pc085.py",8),("test_pc085a.py",8)):
        p=subprocess.run([sys.executable,str(ROOT/"scripts"/filename)],cwd=ROOT,text=True,stdout=subprocess.PIPE,stderr=subprocess.STDOUT)
        print(p.stdout,flush=True)
        require(p.returncode==0 and re.search(r"(?m)^Ran "+str(count)+r" tests? in ",p.stdout) and re.search(r"(?m)^OK$",p.stdout),"contract execution failed: "+filename)
        total+=count
    require(total==37,"contract count mismatch")
    print("PC085A_CONTRACTS 37",flush=True)

if __name__=="__main__":
    mode=sys.argv[1]
    if mode in ("source","strict"):source(mode=="strict")
    elif mode=="candidate":candidate(sys.argv[2],sys.argv[3])
    elif mode=="instrument-shared":instrument_shared(sys.argv[2])
    elif mode=="junit":junit(sys.argv[2])
    elif mode=="contracts":contracts()
    elif mode=="aggregate":aggregate(sys.argv[2],sys.argv[3],sys.argv[4])
    else:raise SystemExit("unknown mode")
