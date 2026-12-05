"""PC04 scope, additive Room migration, strict dependencies and real test evidence."""
import hashlib,json,pathlib,re,subprocess,sys,importlib.util,base64
import xml.etree.ElementTree as ET
root=pathlib.Path(__file__).resolve().parents[1]
base="02c21e87ca671be38c5e1b89fb0143802de7ec95e4b7d7b7a4a6b69b19696033"
scope=root/"docs/PC-07-FINAL-HOMOLOGATION-APK-SCOPE.md"
schema="app/schemas/com.printium.consign.data.ConsignDatabase/3.json"
v2=schema.replace("/3.json","/2.json")
def require(ok,message):
    if not ok: raise SystemExit(message)
def git(*args):
    return subprocess.check_output(["git",*args],cwd=root)
def sha(path):
    return hashlib.sha256((root/path).read_bytes()).hexdigest()
spec=importlib.util.spec_from_file_location("pc02",root/"scripts/verify-pc02.py")
pc02=importlib.util.module_from_spec(spec)
spec.loader.exec_module(pc02)
def generated():
    for p in sorted((root/"app/schemas").rglob("*.json")):
        rel=p.relative_to(root).as_posix()
        require(p.read_bytes()==git("show",base+":"+rel),"Room schema changed "+rel)
    require(len(json.loads((root/schema).read_text())["database"]["entities"])==14,"table count changed")
    print("PC07_SCHEMA_V3_VERIFIED",sha(schema),flush=True)
def source():
    paths=set(re.findall(r"^- \x60([^\x60]+)\x60 — ",scope.read_text(),re.M))
    require(len(paths)==65,"approved scope count differs")
    # PC-07.1: owner-approved exact lock membership correction; no version or checksum changes.
    paths.add("app/gradle.lockfile")
    # PC-07.3: owner-approved manifest merger removal of the extra exported receiver.
    paths.add("app/src/main/AndroidManifest.xml")
    require(git("merge-base",base,"HEAD").decode().strip()==base,"wrong base")
    diff=set(git("diff","--name-only",base,"HEAD").decode().splitlines())
    require(diff<=paths,"unexpected scope: "+str(diff-paths))
    print("PC07_UNCHANGED_AUTHORIZED",sorted(paths-diff),flush=True)
    original=git("show",base+":app/build.gradle.kts").decode()
    require((root/"app/build.gradle.kts").read_text()==original.replace("versionCode = 1","versionCode = 2").replace('versionName = "0.1.0"','versionName = "1.0.0-rc.1"'),"unapproved build change")
    for p in git("ls-tree","-r","--name-only",base,"app/src/test","app/src/androidTest","app/schemas",".github/workflows").decode().splitlines():
        require((root/p).read_bytes()==git("show",base+":"+p),"frozen predecessor changed "+p)
    for p in diff:
        require((root/p).is_file(),"missing "+p)
        if not p.endswith(".py"):
            require(not re.search(r"-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----|gh[pousr]_[A-Za-z0-9]{30,}|AKIA[A-Z0-9]{16}",(root/p).read_text(errors="replace")),"possible secret in "+p)
    locked=git("show",base+":app/gradle.lockfile")
    old=b"org.jetbrains.kotlin:kotlin-stdlib-common:2.4.21=releaseRuntimeClasspath,releaseUnitTestRuntimeClasspath\n"
    require(locked.count(old)==1,"unexpected baseline lock membership")
    require((root/"app/gradle.lockfile").read_bytes()==locked.replace(old,b""),"unauthorized lock change")
    manifest_path="app/src/main/AndroidManifest.xml"
    original_manifest=git("show",base+":"+manifest_path)
    ns=b'xmlns:android="http://schemas.android.com/apk/res/android">'
    ns_new=b'xmlns:android="http://schemas.android.com/apk/res/android"\n    xmlns:tools="http://schemas.android.com/tools">'
    launcher=b'        <activity android:name=".MainActivity" android:exported="true">\n'
    removal=b'        <receiver android:name="androidx.profileinstaller.ProfileInstallReceiver" tools:node="remove" tools:ignore="MissingClass"/>\n'
    require(original_manifest.count(ns)==1 and original_manifest.count(launcher)==1,"unexpected baseline manifest")
    expected_manifest=original_manifest.replace(ns,ns_new).replace(launcher,removal+launcher)
    require((root/manifest_path).read_bytes()==expected_manifest,"unauthorized manifest change")
    for p in ["gradle/verification-metadata.xml",schema,v2,v2.replace("/2.json","/1.json")]:
        require((root/p).read_bytes()==git("show",base+":"+p),"protected bytes changed: "+p)
    pc02.security_metadata()
    pc02.generated_schema()
    generated()
    print("PC07_SCOPE",len(diff),"14 unchanged tables",flush=True)
def strict():
    source()
    pc02.supply_chain(True)
def junit(directory,expected):
    cases=[]
    for p in (root/directory).rglob("*.xml"):cases.extend(ET.parse(p).iter("testcase"))
    names={(e.get("classname"),e.get("name")) for e in cases}
    require(len(names)==expected and len(cases)==expected,f"case count {len(names)}/{len(cases)} expected {expected}")
    require(not any(any(e.find(tag) is not None for tag in ("failure","error","skipped")) for e in cases),"failed/skipped tests")
    prefix,counts=("U",(24,24,30,32,50,32)) if expected==228 else ("I",(36,30,42,40,60,48))
    for stage,count in zip(("","PC03","PC04","PC05","PC06","PC07"),counts):
        found={name[:len(stage)+3] for _,name in names if re.match(r"^"+stage+prefix+r"\d\d",name or "")}
        require(found=={stage+prefix+f"{i:02d}" for i in range(1,count+1)},"missing scenario IDs "+stage)
    print(f"PC07_JUNIT {len(names)} distinct passing cases",flush=True)
def parse_instrumentation(raw,expected):
    """Pair real runner start/finish events. Never infer passing tests from count alone."""
    fields={}
    running=set()
    passed=set()
    final_codes=[]
    for line in raw.splitlines():
        if line.startswith("INSTRUMENTATION_STATUS: "):
            pair=line[len("INSTRUMENTATION_STATUS: "):]
            key,sep,value=pair.partition("=")
            if sep and key in ("class","test","numtests"):
                fields[key]=value.strip()
        elif line.startswith("INSTRUMENTATION_STATUS_CODE: "):
            code=int(line.split(":",1)[1].strip())
            case=(fields.get("class"),fields.get("test"))
            require(code in (0,1),"instrumentation reported failure/skip/status "+str(code))
            require(case in expected,"unexpected or unidentified test "+str(case))
            if "numtests" in fields:
                require(fields["numtests"]==str(len(expected)),"runner test count differs")
            if code==1:
                require(case not in running and case not in passed,"duplicate start "+str(case))
                running.add(case)
            else:
                require(case in running and case not in passed,"finish without start "+str(case))
                running.remove(case)
                passed.add(case)
            fields={}
        elif line.startswith("INSTRUMENTATION_CODE: "):
            final_codes.append(int(line.split(":",1)[1].strip()))
        elif line.startswith(("INSTRUMENTATION_FAILED:","INSTRUMENTATION_ABORTED:")):
            raise SystemExit(line)
    require(final_codes==[-1],"instrumentation did not complete successfully")
    require(not running and passed==expected,"incomplete or unexpected test set: "+str(sorted(expected-passed)))
    require(re.search(r"(?m)^OK \("+str(len(expected))+r" tests?\)\s*$",raw),"missing runner OK summary")
    require(not re.search(r"(?im)^FAILURES!!!|^INSTRUMENTATION_RESULT: shortMsg=|^INSTRUMENTATION_RESULT: longMsg=",raw),"runner failure reported")
    return passed

def instrument_shared(directory):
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
    expected=set()
    for p in sorted((root/"app/src/androidTest/java").rglob("*.kt")):
        src=p.read_text()
        names=re.findall(r"@Test\s+fun\s+(\w+)\s*\(",src)
        if not names:continue
        package=re.search(r"(?m)^package\s+([\w.]+)",src)
        require(package is not None,"test package missing")
        for name in names:
            expected.add((package.group(1)+"."+p.stem,name))
    require(len(expected)==286,"source test inventory differs")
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
    # Same disposable emulator, actual predecessor binary then update in place.
    for filename in ("old.apk","test.apk"):
        require(re.search(r"(?m)^Success\s*$",adb("install","-t",str(directory/filename))),"upgrade fixture install failed")
    upgrade_runner="com.printium.consign.test/androidx.test.runner.AndroidJUnitRunner"
    case=("com.printium.consign.data.FinalUpgradeTest","PC07I38Replay")
    def upgrade(mode):
        # Read-only log collection: API 26 can deny clearing the main buffer.
        # A fresh guarded CI emulator must not already contain a marker for this mode.
        pattern=r"mode="+re.escape(mode)+r" digest=([a-f0-9]{64})"
        def markers():
            log=adb("logcat","-b","main","-d","-s","PC07_UPGRADE:I","*:S")
            return re.findall(pattern,log)
        require(not markers(),"stale upgrade digest before "+mode)
        raw=adb("shell","am","instrument","-w","-r","-e","class",case[0]+"#"+case[1],"-e","pc07Upgrade",mode,upgrade_runner,timeout=240)
        print(raw,flush=True)
        parse_instrumentation(raw,{case})
        found=markers()
        require(len(found)==1,"fresh upgrade digest missing or ambiguous")
        return found[0]
    before=upgrade("seed")
    require(re.search(r"(?m)^Success\s*$",adb("install","-r","-t",str(directory/"app.apk"))),"update failed")
    after=upgrade("verify")
    require(before==after,"upgrade lost data")
    print("PC07_UPGRADE_VERIFIED",before,flush=True)
    # Clear synthetic fixture only after proving update on explicitly guarded disposable CI emulator.
    require("Success" in adb("shell","pm","clear","com.printium.consign"),"CI fixture cleanup failed")
    # Both packages are already installed after the verified upgrade. API 26
    # requires explicit replacement; retain signing compatibility and fail on errors.
    for filename in ("app.apk","test.apk"):
        out=adb("install","-r","-t",str(directory/filename))
        require(re.search(r"(?m)^Success\s*$",out),"APK install failed on disposable emulator")
    runner="com.printium.consign.test/androidx.test.runner.AndroidJUnitRunner"
    require("instrumentation:"+runner+" (target=com.printium.consign)" in adb("shell","pm","list","instrumentation"),"unexpected instrument runner")
    reports=root/"app/build/outputs/androidTest-results/connected"
    reports.mkdir(parents=True,exist_ok=True)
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
    ET.ElementTree(suite).write(reports/"TEST-pc07.xml",encoding="utf-8",xml_declaration=True)
    print("PC07_DIRECT_INSTRUMENTATION_VERIFIED",len(passed),flush=True)



if __name__=="__main__":
    mode=sys.argv[1]
    if mode=="source":source()
    elif mode=="strict":strict()
    elif mode=="generated":generated()
    elif mode=="instrument-shared":instrument_shared(sys.argv[2])
    elif mode=="junit":junit(sys.argv[2],int(sys.argv[3]))
    else:raise SystemExit("Unknown mode")
