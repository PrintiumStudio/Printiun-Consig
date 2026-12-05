"""PC04 scope, additive Room migration, strict dependencies and real test evidence."""
import hashlib,json,pathlib,re,subprocess,sys,importlib.util,base64
import xml.etree.ElementTree as ET
root=pathlib.Path(__file__).resolve().parents[1]
base="20cf7665f891c67de09dc181fc90b7f4ce203a5d4476f6c6de72bd37d973f71d"
scope=root/"docs/PC-04-WEEKLY-SETTLEMENT-FINANCE-SCOPE.md"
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
def source():
    paths=set(re.findall(r"^- \x60([^\x60]+)\x60 — ",scope.read_text(),re.M))
    require(len(paths)==41,"approved scope count differs")
    require(git("merge-base",base,"HEAD").decode().strip()==base,"wrong base")
    diff=set(git("diff","--name-only",base,"HEAD").decode().splitlines())
    require(diff<=paths and paths-diff<={schema},"scope differs: missing "+str(paths-diff)+" extra "+str(diff-paths))
    for p in diff:
        require((root/p).is_file(),"missing "+p)
        if not p.endswith(".py"):
            require(not re.search(r"-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----|gh[pousr]_[A-Za-z0-9]{30,}|AKIA[A-Z0-9]{16}",(root/p).read_text(errors="replace")),"possible secret in "+p)
    for p in ["app/gradle.lockfile","gradle/verification-metadata.xml","app/build.gradle.kts","app/src/main/AndroidManifest.xml",v2,v2.replace("/2.json","/1.json")]:
        require((root/p).read_bytes()==git("show",base+":"+p),"protected bytes changed: "+p)
    pc02.security_metadata()
    pc02.generated_schema()
    print("PC04_SCOPE",len(diff),"missing",sorted(paths-diff),flush=True)
    return schema in diff
def generated():
    require((root/schema).is_file(),"Room v3 schema absent")
    a=json.loads((root/v2).read_text())["database"]
    b=json.loads((root/schema).read_text())["database"]
    require(a["version"]==2 and b["version"]==3,"version differs")
    old={x["tableName"]:x for x in a["entities"]};new={x["tableName"]:x for x in b["entities"]}
    require(len(old)==len(new)==14 and old.keys()==new.keys(),"table set differs")
    additions={"visits":{"draftRevision":("INTEGER",True,"0"),"draftTaxCents":("INTEGER",True,"0")},"count_lines":{"draftDiscountCents":("INTEGER",True,"0")},"settlements":{"merchantNameSnapshot":("TEXT",False,None),"standCodeSnapshot":("TEXT",False,None)}}
    for name,x in old.items():
        y=new[name]
        if name not in additions:
            require(x==y,"unchanged entity differs "+name);continue
        for key in x:
            if key not in ("fields","createSql"):
                require(x[key]==y.get(key),"constraint differs "+name+" "+key)
        fields={f["columnName"]:f for f in x["fields"]};fresh={f["columnName"]:f for f in y["fields"]}
        require(set(fresh)-set(fields)==set(additions[name]) and all(fresh.get(k)==v for k,v in fields.items()),"field changes "+name)
        for k,(aff,nn,default) in additions[name].items():
            f=fresh[k];require(f["affinity"]==aff and f.get("notNull",False)==nn and f.get("defaultValue")==default,"invalid field "+k)
    raw=(root/schema).read_bytes()
    print("PC04_SCHEMA_V3_VERIFIED",hashlib.sha256(raw).hexdigest(),flush=True)
    if source():
        require(raw==git("show","HEAD:"+schema),"generated schema differs from reviewed commit")
    else:
        print("PC04_GENERATED_BEGIN "+schema+" "+hashlib.sha256(raw).hexdigest())
        encoded=base64.b64encode(raw).decode()
        for i in range(0,len(encoded),3000):print("PC04_GENERATED_CHUNK "+encoded[i:i+3000])
        print("PC04_GENERATED_END "+schema,flush=True)
def strict():
    committed=source()
    pc02.supply_chain(True)
    require(committed,"Room v3 candidate not reviewed and committed")
    generated()
def junit(directory,expected):
    cases=[]
    for p in (root/directory).rglob("*.xml"):cases.extend(ET.parse(p).iter("testcase"))
    names={(e.get("classname"),e.get("name")) for e in cases}
    require(len(names)==expected and len(cases)==expected,f"case count {len(names)}/{len(cases)} expected {expected}")
    require(not any(any(e.find(tag) is not None for tag in ("failure","error","skipped")) for e in cases),"failed/skipped tests")
    prefix,counts=("U",(24,24,30)) if expected==114 else ("I",(36,30,42))
    for stage,count in zip(("","PC03","PC04"),counts):
        found={name[:len(stage)+3] for _,name in names if re.match(r"^"+stage+prefix+r"\d\d",name or "")}
        require(found=={stage+prefix+f"{i:02d}" for i in range(1,count+1)},"missing scenario IDs "+stage)
    print(f"PC04_JUNIT {len(names)} distinct passing cases",flush=True)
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
    require(len(expected)==138,"source test inventory differs")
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
    for filename in ("app.apk","test.apk"):
        out=adb("install","-t",str(directory/filename))
        require(re.search(r"(?m)^Success\s*$",out),"APK install failed on disposable emulator")
    runner="com.printium.consign.test/androidx.test.runner.AndroidJUnitRunner"
    require("instrumentation:"+runner+" (target=com.printium.consign)" in adb("shell","pm","list","instrumentation"),"unexpected instrument runner")
    reports=root/"app/build/outputs/androidTest-results/connected"
    reports.mkdir(parents=True,exist_ok=True)
    r=subprocess.run(["adb","-s",serial,"shell","am","instrument","-w","-r",runner],
        text=True,stdout=subprocess.PIPE,stderr=subprocess.STDOUT,timeout=1200)
    (reports/"instrumentation.txt").write_text(r.stdout)
    print(r.stdout,flush=True)
    # Preserve the synthetic performance measurement emitted by the existing I36 test.
    log=adb("logcat","-d","-s","PC02_BENCH:I","PC03_BENCH:I","PC04_BENCH:I","*:S")
    (reports/"benchmark.txt").write_text(log)
    print(log,flush=True)
    require(r.returncode==0,"instrumentation process failed")
    passed=parse_instrumentation(r.stdout,expected)
    suite=ET.Element("testsuite",name="AndroidJUnitRunner",tests=str(len(passed)),failures="0",errors="0",skipped="0")
    for cls,name in sorted(passed):
        ET.SubElement(suite,"testcase",classname=cls,name=name)
    ET.ElementTree(suite).write(reports/"TEST-pc04.xml",encoding="utf-8",xml_declaration=True)
    print("PC04_DIRECT_INSTRUMENTATION_VERIFIED",len(passed),flush=True)



if __name__=="__main__":
    mode=sys.argv[1]
    if mode=="source":source()
    elif mode=="strict":strict()
    elif mode=="generated":generated()
    elif mode=="instrument-shared":instrument_shared(sys.argv[2])
    elif mode=="junit":junit(sys.argv[2],int(sys.argv[3]))
    else:raise SystemExit("Unknown mode")
