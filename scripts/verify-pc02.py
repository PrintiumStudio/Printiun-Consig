"""PC-02 exact-scope, schema, supply-chain and test evidence checks. No trust bypass."""
import hashlib, json, pathlib, re, subprocess, sys, urllib.request, urllib.parse
from concurrent.futures import ThreadPoolExecutor
import xml.etree.ElementTree as ET
root=pathlib.Path(__file__).resolve().parents[1]
base="724b7b2a956b2756b7348fea64ae5b5e18ccb9e57f3bd1a6c625059fa6a8cdd1"
scope=root/"docs/PC-02-SMART-CATALOG-INVENTORY-SCOPE.md"
schema_path="app/schemas/com.printium.consign.data.ConsignDatabase/2.json"
generated=["gradle/verification-metadata.xml","app/gradle.lockfile","app/schemas/com.printium.consign.data.ConsignDatabase/1.json"]
def require(ok,message):
    if not ok: raise SystemExit(message)
def git(*args):
    return subprocess.check_output(["git",*args],cwd=root)
def sha(path):
    return hashlib.sha256((root/path).read_bytes()).hexdigest()
def source():
    paths=set(re.findall(r"^- \x60([^\x60]+)\x60 — ",scope.read_text(),re.M))
    require(len(paths)==36,"original scope count differs")
    # Owner-approved security addendum: exactly these three extra files.
    security={"app/build.gradle.kts","app/gradle.lockfile","gradle/verification-metadata.xml"}
    paths |= security
    diff=set(git("diff","--name-only",base,"HEAD").decode().splitlines())
    require(diff<=paths,"unexpected paths: "+str(diff-paths))
    require(git("merge-base",base,"HEAD").decode().strip()==base,"approved baseline not ancestor")
    missing={p for p in paths if not (root/p).is_file()}
    require(missing<= {schema_path},"unexpected missing paths: "+str(missing))
    require((paths-security)-missing<=diff,"original scope changes incomplete")
    require("app/build.gradle.kts" in diff,"tooling remediation missing")
    for p in [generated[2],"gradle/wrapper/gradle-wrapper.jar","gradle/wrapper/gradle-wrapper.properties","build.gradle.kts","settings.gradle.kts","gradle/libs.versions.toml","app/src/main/AndroidManifest.xml","app/src/main/res/xml/backup_rules.xml","app/src/main/res/xml/data_extraction_rules.xml"]:
        require((root/p).read_bytes()==git("show",base+":"+p),"protected baseline changed: "+p)
    require(sha(generated[2])=="60e6aa4680898aa5c21a3611f4f33f41d94b558388d63df4aa7db73190d14a4f","v1 schema hash")
    # Compare exact reviewed security files to HEAD; candidate review validates changes separately.
    for p in generated[:2]:
        require((root/p).read_bytes()==git("show","HEAD:"+p),"uncommitted security file: "+p)
    security_metadata()
    require(sha(generated[0])=="30e3ee3faf08e41428e87a1b52a6e315e6a6c78384c5211393219c2c2124a5b5","reviewed metadata hash differs")
    require(sha(generated[1])=="df082faf93c92809bb33e72e150abc1ffaae9635781bf1ecda3d887a70e30f94","reviewed lock hash differs")
    manifest=ET.parse(root/"app/src/main/AndroidManifest.xml").getroot()
    require(not manifest.findall("uses-permission"),"unexpected permissions")
    require(manifest.find("application").get("{http://schemas.android.com/apk/res/android}allowBackup")=="false","backup enabled")
    for p in diff:
        require(not re.search(r"-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----|gh[pousr]_[A-Za-z0-9]{30,}|AKIA[A-Z0-9]{16}",(root/p).read_text(errors="replace")),"possible secret in "+p)
    print("PC02_SCOPE",len(diff),"missing",sorted(missing),flush=True)
    return missing
def generated_schema():
    require((root/schema_path).is_file(),"Room did not export schema")
    old=json.loads((root/generated[2]).read_text())["database"]
    new=json.loads((root/schema_path).read_text())["database"]
    require(new["version"]==2,"not schema v2")
    a={e["tableName"]:e for e in old["entities"]}
    b={e["tableName"]:e for e in new["entities"]}
    require(len(a)==len(b)==14 and a.keys()==b.keys(),"table set changed")
    for name in a:
        if name!="products":
            require(a[name]==b[name],"unexpected table mutation: "+name)
    old_p,new_p=a["products"],b["products"]
    old_cols={x["columnName"]:x for x in old_p["fields"]}
    new_cols={x["columnName"]:x for x in new_p["fields"]}
    require(set(new_cols)-set(old_cols)=={"catalogRevision","reorderPointQty"},"wrong additions")
    require(all(new_cols.get(k)==v for k,v in old_cols.items()),"old fields changed")
    rev=new_cols["catalogRevision"];point=new_cols["reorderPointQty"]
    require(rev["affinity"]=="INTEGER" and rev["notNull"] and str(rev.get("defaultValue"))=="0","bad revision")
    require(point["affinity"]=="INTEGER" and point.get("notNull",False) is False and point.get("defaultValue") in (None,"NULL"),"bad threshold")
    for k in ("indices","foreignKeys","primaryKey"):
        require(old_p.get(k)==new_p.get(k),"products constraint changed "+k)
    if schema_path in git("ls-files",schema_path).decode().splitlines():
        require((root/schema_path).read_bytes()==git("show","HEAD:"+schema_path),"committed schema differs from generated")
    print("PC02_SCHEMA_V2_VERIFIED",sha(schema_path),flush=True)

def security_metadata():
    tree=ET.parse(root/generated[0]).getroot()
    tags=lambda e:e.tag.split("}")[-1]
    require(any(tags(e)=="verify-metadata" and e.text=="true" for e in tree.iter()),"POM verification disabled")
    require(not any(tags(e) in ("trusted-artifact","ignored-key","trusted-key") for e in tree.iter()),"verification bypass")
    for c in tree.iter():
        if tags(c)=="artifact":
            hashes=[h.get("value") for h in c if tags(h)=="sha256"]
            require(hashes and all(re.fullmatch(r"[a-f0-9]{64}",h or "") for h in hashes),"invalid SHA256 entry")

def lock_by_config(text):
    result={}
    for line in text.splitlines():
        if line.startswith("#") or "=" not in line: continue
        coord,configs=line.split("=",1)
        if coord=="empty": continue
        require(coord.count(":")==2,"invalid locked coordinate")
        for cfg in configs.split(","):
            if cfg:result.setdefault(cfg,set()).add(coord)
    return result


OBSOLETE={"kotlinBouncyCastleConfiguration","swiftExportClasspathResolvable"}
def prove_absent(path):
    rows=pathlib.Path(path).read_text().splitlines()
    require(rows and all(len(x.split("|"))==3 for x in rows),"invalid live Gradle inventory")
    require(any(x.startswith(":app|project|") for x in rows),"app configuration inventory missing")
    require(any(x.startswith(":|buildscript|") for x in rows),"root buildscript inventory missing")
    require(any(x.startswith(":app|buildscript|") for x in rows),"app buildscript inventory missing")
    found={x.rsplit("|",1)[1] for x in rows}
    require(not OBSOLETE & found,"obsolete names still exist; must resolve actual tooling")
    print("PC02_OBSOLETE_CONFIGS_PROVEN_ABSENT",sorted(OBSOLETE),flush=True)

def reconcile_lock(inventory):
    prove_absent(inventory)
    path=root/generated[1]
    original=path.read_text()
    before=lock_by_config(original)
    require(OBSOLETE<=before.keys(),"expected legacy configurations absent from old lock")
    lines=[]
    for line in original.splitlines(keepends=True):
        if line.startswith("#") or "=" not in line:
            lines.append(line);continue
        raw=line.rstrip("\r\n")
        ending=line[len(raw):]
        coord,config=raw.split("=",1)
        cfgs=config.split(",")
        kept=[c for c in cfgs if c not in OBSOLETE]
        if kept:
            lines.append(coord+"="+",".join(kept)+ending)
        elif coord=="empty":
            lines.append("empty="+ending)
    candidate="".join(lines)
    after=lock_by_config(candidate)
    require(after=={k:v for k,v in before.items() if k not in OBSOLETE},"unrelated lock membership changed")
    path.write_text(candidate)
    print("PC02_LOCK_RECONCILED",sha(generated[1]),flush=True)

def active_tooling_lock(inventory):
    prove_absent(inventory)
    lock=lock_by_config((root/generated[1]).read_text())
    require(not OBSOLETE & lock.keys(),"proven obsolete tooling configurations still locked")

def candidate(old_metadata,old_lock):
    security_metadata()
    # Reuse the exact previously proven independent artifact provenance routine.
    import importlib.util
    spec=importlib.util.spec_from_file_location("pc01_verifier",root/"scripts/verify-pc01.py")
    module=importlib.util.module_from_spec(spec);spec.loader.exec_module(module)
    module.review_candidate(old_metadata,old_lock)
    before=lock_by_config(pathlib.Path(old_lock).read_text())
    after=lock_by_config((root/generated[1]).read_text())
    target={"kotlinBouncyCastleConfiguration","swiftExportClasspathResolvable"}
    for cfg in (before.keys()|after.keys())-target:
        require(before.get(cfg,set())==after.get(cfg,set()),"unrelated lock configuration changed: "+cfg)
    for cfg in sorted(target):
        require(cfg not in after,"obsolete configuration remains in lock: "+cfg)
        print("PC02_TOOLING_LOCK_DELTA",cfg,"removed",sorted(before.get(cfg,set())),"added",[],flush=True)
    require(pathlib.Path(old_metadata).read_bytes()==(root/generated[0]).read_bytes(),"unexpected verification metadata change for absent configurations")
    prove_absent(root/"app/build/reports/pc02-tooling-configurations.txt")
    forbidden={"io.opentelemetry:opentelemetry-api:1.41.0","org.bouncycastle:bcpg-jdk18on:1.80","org.bouncycastle:bcpkix-jdk18on:1.80","org.bouncycastle:bcprov-jdk18on:1.80.2"}
    require(not forbidden & set().union(*after.values()),"old vulnerable locks still present")
    generated_schema()
    print("PC02_CANDIDATE_REVIEWED",flush=True)

def supply_chain(candidate_mode=False):
    missing=set() if candidate_mode else source()
    security_metadata()
    # Audit even on bootstrap, but a missing generated schema keeps validate red.
    metadata=ET.parse(root/generated[0]).getroot()
    components=[e for e in metadata.iter() if e.tag.split("}")[-1]=="component"]
    require(components, "verification metadata empty")
    require(any(e.tag.split("}")[-1]=="sha256" for e in metadata.iter()), "no SHA-256 verification entries")
    lock=(root/generated[1]).read_text()
    require(any(x.count(":")>=2 and "=" in x for x in lock.splitlines() if not x.startswith("#")), "lockfile empty")
    queries=[]
    for c in components:
        if all(c.get(x) for x in ("group","name","version")):
            queries.append({"package":{"ecosystem":"Maven","name":c.get("group")+":"+c.get("name")},"version":c.get("version")})
    # Union of exact lock coordinates and verification metadata; scan all, not only JARs.
    known={(q["package"]["name"],q["version"]) for q in queries}
    for line in lock.splitlines():
        if line.startswith("#") or "=" not in line: continue
        coord=line.split("=",1)[0].split(":")
        if len(coord)==3 and (coord[0]+":"+coord[1],coord[2]) not in known:
            name=coord[0]+":"+coord[1]
            known.add((name,coord[2]))
            queries.append({"package":{"ecosystem":"Maven","name":name},"version":coord[2]})
    require(queries,"no Maven components to check")
    # Only public Maven coordinates, never local/customer data.
    findings=set()
    for i in range(0,len(queries),50):
        body=json.dumps({"queries":queries[i:i+50]}).encode()
        req=urllib.request.Request("https://api.osv.dev/v1/querybatch",data=body,headers={"Content-Type":"application/json"})
        with urllib.request.urlopen(req,timeout=40) as response:
            result=json.load(response)
        require(len(result.get("results",[]))==len(queries[i:i+50]),"incomplete vulnerability response")
        for query, item in zip(queries[i:i+50],result["results"]):
            for v in item.get("vulns",[]):
                advisory=v["id"]
                findings.add(advisory)
                print("PC01_ADVISORY",query["package"]["name"],query["version"],advisory,flush=True)
    # OSV querybatch returns abbreviated advisory records; fetch full details by ID.
    def fetch_advisory(advisory):
        url="https://api.osv.dev/v1/vulns/"+urllib.parse.quote(advisory,safe="")
        with urllib.request.urlopen(url,timeout=30) as response:
            detail=json.load(response)
        require(detail.get("id")==advisory,"advisory response ID mismatch")
        return detail
    if findings:
        with ThreadPoolExecutor(max_workers=6) as pool:
            for detail in pool.map(fetch_advisory,sorted(findings)):
                for affected in detail.get("affected",[]):
                    pkg=affected.get("package",{})
                    if pkg.get("ecosystem")!="Maven":
                        continue
                    fixes=sorted({event["fixed"] for version_range in affected.get("ranges",[]) for event in version_range.get("events",[]) if "fixed" in event})
                    print("PC01_ADVISORY_FIXES",detail["id"],pkg.get("name"),json.dumps(fixes),flush=True)
    require(not findings,"OSV reported known advisories: "+str(sorted(findings)))
    print("OSV Maven check: no advisories returned; ecosystem coverage is not exhaustive")
    require(not missing,"generated Room v2 schema not yet committed")
    generated_schema()

def junit(directory,expected):
    cases=[]
    for p in (root/directory).rglob("*.xml"): cases.extend(ET.parse(p).iter("testcase"))
    names={(e.get("classname"),e.get("name")) for e in cases}
    require(len(names)==expected,f"Distinct cases {len(names)}, expected {expected}")
    require(not any(e.find("failure") is not None or e.find("error") is not None or e.find("skipped") is not None for e in cases),"failed/skipped tests")
    new=[name for _,name in names if re.match(r"^[UI]\d\d",name or "")]
    prefix,count=("U",24) if expected==60 else ("I",36)
    require({x[:3] for x in new}=={prefix+f"{i:02d}" for i in range(1,count+1)},"missing new test ID")
    print(f"PC02_JUNIT {len(names)} distinct passing cases, {count} new IDs")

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
    require(len(expected)==66,"source test inventory differs")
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
    log=adb("logcat","-d","-s","PC02_BENCH:I","*:S")
    (reports/"benchmark.txt").write_text(log)
    print(log,flush=True)
    require(r.returncode==0,"instrumentation process failed")
    passed=parse_instrumentation(r.stdout,expected)
    suite=ET.Element("testsuite",name="AndroidJUnitRunner",tests=str(len(passed)),failures="0",errors="0",skipped="0")
    for cls,name in sorted(passed):
        ET.SubElement(suite,"testcase",classname=cls,name=name)
    ET.ElementTree(suite).write(reports/"TEST-pc02.xml",encoding="utf-8",xml_declaration=True)
    print("PC02_DIRECT_INSTRUMENTATION_VERIFIED",len(passed),flush=True)

if __name__=="__main__":
    mode=sys.argv[1]
    if mode=="source":source()
    elif mode=="strict":supply_chain()
    elif mode=="generated":generated_schema()
    elif mode=="reconcile-lock":reconcile_lock(sys.argv[2])
    elif mode=="tooling-lock":active_tooling_lock(sys.argv[2])
    elif mode=="review-candidate":candidate(sys.argv[2],sys.argv[3])
    elif mode=="candidate-audit":supply_chain(True)
    elif mode=="instrument-shared":instrument_shared(sys.argv[2])
    elif mode=="junit":junit(sys.argv[2],int(sys.argv[3]))
    else:raise SystemExit("Unknown mode")
