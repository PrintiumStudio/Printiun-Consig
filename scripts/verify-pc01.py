"""PC-01 fail-closed source, supply-chain and JUnit checks."""
import hashlib
import json
import pathlib
import re
import subprocess
import sys
import time
import urllib.request
import urllib.parse
from concurrent.futures import ThreadPoolExecutor
import xml.etree.ElementTree as ET

root = pathlib.Path(__file__).resolve().parents[1]
scope = root / "docs/PC-01-CORE-ARCHITECTURE-SCOPE.md"
base = "ce4da2856b0a49d82cd1e23b4e39808b1a31f8f8d6654ffb366a76834c52f3d9"
generated = ["gradle/verification-metadata.xml", "app/gradle.lockfile",
             "app/schemas/com.printium.consign.data.ConsignDatabase/1.json"]

def require(ok, message):
    if not ok:
        raise SystemExit(message)

def source():
    paths = set(re.findall(r"^- `([^`]+)`$", scope.read_text(), re.M))
    require(len(paths) == 42, "scope path count differs")
    diff = set(subprocess.check_output(["git","diff","--name-only",base,"HEAD"],cwd=root,text=True).splitlines())
    require(diff <= paths, "unexpected paths: " + str(diff-paths))
    require(hashlib.sha256((root/"gradle/wrapper/gradle-wrapper.jar").read_bytes()).hexdigest() ==
            "81a82aaea5abcc8ff68b3dfcb58b3c3c429378efd98e7433460610fecd7ae45f", "wrapper checksum differs")
    manifest = ET.parse(root/"app/src/main/AndroidManifest.xml").getroot()
    ns = "{http://schemas.android.com/apk/res/android}"
    require(not manifest.findall("uses-permission"), "unexpected runtime permission")
    require(manifest.find("application").get(ns+"allowBackup") == "false", "automatic backup enabled")
    for path in diff:
        require(not path.endswith((".jks",".keystore",".db",".apk",".aab")), "private binary tracked")
        if path.endswith(".jar"):
            continue
        content = (root/path).read_text(errors="replace")
        require(not re.search(r"-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----|gh[pousr]_[A-Za-z0-9]{30,}|AKIA[A-Z0-9]{16}",content), "possible secret in " + path)
    missing = [p for p in paths if not (root/p).is_file()]
    require(set(missing) <= set(generated), "unexpected missing source: " + str(missing))
    print("source scope and wrapper checked; generated files missing:", missing)
    return missing

def supply_chain():
    require(not source(), "generated lock/schema/verification metadata not committed")
    schema=json.loads((root/generated[2]).read_text())["database"]
    require(schema["version"]==1 and len(schema["entities"])==14, "schema mismatch")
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

def junit(directory,minimum):
    reports=list((root/directory).rglob("*.xml"))
    cases=[]
    for p in reports:
        tree=ET.parse(p)
        cases.extend(tree.iter("testcase"))
    names={(e.get("classname"),e.get("name")) for e in cases}
    require(len(names)>=minimum, f"Only {len(names)} distinct cases, expected {minimum}")
    require(not any(e.find("failure") is not None or e.find("error") is not None or e.find("skipped") is not None for e in cases), "Failed or skipped test")
    print(f"JUnit evidence: {len(names)} distinct passing cases")

def offline():
    # This procedure targets only the disposable Android emulator in CI.
    def adb(*args, check=True):
        result=subprocess.run(["adb", *args], text=True, capture_output=True,
                              check=False, timeout=60)
        if check:
            require(result.returncode==0,"ADB failed: "+str(args)+" "+result.stderr)
        return result
    def shell(*args, check=True):
        return adb("shell", *args, check=check)
    def setting(key):
        return shell("settings","get","global",key).stdout.strip()
    adb("wait-for-device")
    require(adb("devices").stdout.count("emulator-")==1,"Expected exactly one CI emulator")
    require(shell("getprop","ro.kernel.qemu").stdout.strip()=="1" or
            shell("getprop","ro.boot.qemu").stdout.strip()=="1","Refusing non-emulator device")
    if setting("airplane_mode_on")!="1":
        result=shell("cmd","connectivity","airplane-mode","enable",check=False)
        if result.returncode or re.search(r"unknown|exception|not found|denied|error",result.stdout+result.stderr,re.I) or setting("airplane_mode_on")!="1":
            adb("root")
            adb("wait-for-device")
            require(shell("id","-u").stdout.strip()=="0","Legacy emulator root unavailable")
            shell("settings","put","global","airplane_mode_on","1")
            shell("am","broadcast","-a","android.intent.action.AIRPLANE_MODE","--ez","state","true")
    # Allow airplane-mode transition to finish before invoking extra services.
    # Do not invoke legacy svc wifi when Wi-Fi is already disabled (API26 returned 137).
    for _ in range(10):
        if setting("airplane_mode_on")=="1" and setting("wifi_on")=="0":
            break
        time.sleep(2)
    if setting("wifi_on")!="0":
        result=shell("cmd","wifi","set-wifi-enabled","disabled",check=False)
        if result.returncode or setting("wifi_on")!="0":
            result=shell("svc","wifi","disable",check=False)
            print("PC01_WIFI_DISABLE",result.returncode,result.stderr,flush=True)
    # mobile_data is a saved user preference, not the actual connection state.
    # Require airplane mode, Wi-Fi disabled, no active default network AND no
    # default route in the device's routing tables. Fail closed on query errors.
    # svc data is best effort; actual network state is the acceptance criterion.
    if setting("mobile_data")!="0":
        result=shell("svc","data","disable",check=False)
        print("PC01_DATA_DISABLE",result.returncode,result.stderr,flush=True)
    consecutive=0
    for _ in range(20):
        airplane=setting("airplane_mode_on")
        wifi=setting("wifi_on")
        data=setting("mobile_data")
        connectivity=shell("dumpsys","connectivity").stdout
        default=re.search(r"Active default network:\s*([^\r\n]+)",connectivity,re.I)
        # Android may have dormant routes in non-default tables. Query main
        # table plus effective route lookup, rather than assuming preference=connection.
        # A default route on main or an effective route to a public address fails.
        routes4=shell("ip","-4","route","show","table","main").stdout
        routes6=shell("ip","-6","route","show","table","main").stdout
        route4=shell("ip","-4","route","get","1.1.1.1",check=False)
        route6=shell("ip","-6","route","get","2606:4700:4700::1111",check=False)
        def unreachable(result):
            # API26 iproute2 can return success for a kernel unreachable route.
            # Accept only explicit negative routing evidence; normal routes,
            # unknown errors, timeouts and empty successful output remain failures.
            output=(result.stdout+result.stderr).strip()
            if result.returncode!=0:
                return bool(re.fullmatch(r"(?:RTNETLINK answers:\s*)?(?:Network is unreachable|No route to host)",output,re.I))
            return bool(re.fullmatch(
                r"unreachable\s+\S+\s+dev\s+lo\s+proto\s+kernel\s+src\s+::1\s+metric\s+4294967295\s+error\s+-101",
                output,re.I))
        # Exercise the exact legacy kernel result and negative controls before
        # accepting it as evidence. No external network probe is sent.
        def simulated(code,stdout="",stderr=""):
            return subprocess.CompletedProcess([],code,stdout,stderr)
        require(unreachable(simulated(2,stderr="RTNETLINK answers: Network is unreachable\n")),"IPv4 unreachable parser regression")
        require(unreachable(simulated(0,"unreachable 2606:4700:4700::1111 dev lo  proto kernel  src ::1  metric 4294967295  error -101\n")),"API26 IPv6 unreachable parser regression")
        require(not unreachable(simulated(0,"2606:4700:4700::1111 via fe80::1 dev wlan0 src 2001:db8::1")),"Reachable IPv6 route must fail")
        require(not unreachable(simulated(0,"")),"Empty success must fail")
        require(not unreachable(simulated(1,stderr="Permission denied")),"Unknown error must fail")
        no_route=not re.search(r"(?m)^default\b",routes4+"\n"+routes6) and unreachable(route4) and unreachable(route6)
        no_default=default is not None and default.group(1).strip().lower() in ("none","null","-1")
        ok=airplane=="1" and wifi=="0" and no_default and no_route
        consecutive=consecutive+1 if ok else 0
        print("PC01_OFFLINE_STATE",airplane,wifi,data,"default="+(default.group(1) if default else "unknown"),"no_route="+str(no_route),flush=True)
        if not no_route:
            print("PC01_ROUTE_DIAG",repr(routes4),repr(routes6),route4.returncode,repr(route4.stdout+route4.stderr),route6.returncode,repr(route6.stdout+route6.stderr),flush=True)
        if consecutive>=2:
            print("Offline emulator verified twice: airplane enabled, Wi-Fi disabled, no active default network, no IPv4/IPv6 route to public addresses")
            return
        time.sleep(2)
    raise SystemExit("Could not verify fully offline emulator; see PC01_OFFLINE_STATE evidence")

def provenance():
    # Compare the exact marker bytes from two official repositories against the committed checksum.
    # Diagnostic only: never auto-add or replace hashes, nor accept a mismatched artifact.
    metadata=ET.parse(root/generated[0]).getroot()
    group="org.jetbrains.kotlin.android"
    name="org.jetbrains.kotlin.android.gradle.plugin"
    version=re.search(r'(?m)^kotlin = "([^"]+)"', (root/"gradle/libs.versions.toml").read_text()).group(1)
    filename=name+"-"+version+".pom"
    expected=set()
    for c in metadata.iter():
        if c.tag.split("}")[-1]=="component" and (c.get("group"),c.get("name"),c.get("version"))==(group,name,version):
            for a in c:
                if a.get("name")==filename:
                    expected.update(h.get("value") for h in a if h.tag.split("}")[-1]=="sha256")
    if not expected:
        print("PC01_PROVENANCE_PENDING",version,"new marker checksum requires reviewed candidate",flush=True)
        return
    suffix=group.replace(".","/")+"/"+name+"/"+version+"/"+filename
    for origin in ("https://repo.maven.apache.org/maven2/","https://plugins.gradle.org/m2/"):
        try:
            with urllib.request.urlopen(origin+suffix,timeout=30) as response:
                data=response.read(1048577)
                require(len(data)<=1048576,"marker exceeds expected size")
                actual=hashlib.sha256(data).hexdigest()
                print("PC01_PROVENANCE",origin,"actual="+actual,"matches="+str(actual in expected),"final="+response.geturl(),flush=True)
                pom=ET.fromstring(data)
                for dep in pom.iter():
                    if dep.tag.split("}")[-1]=="dependency":
                        print("PC01_MARKER_DEP",[(child.tag.split("}")[-1],child.text) for child in dep],flush=True)
        except Exception as exc:
            print("PC01_PROVENANCE_ERROR",origin,type(exc).__name__,str(exc),flush=True)
    print("PC01_EXPECTED_MARKER_HASH",sorted(expected),flush=True)
    # Actual verification stays mandatory in Gradle; diagnostics cannot pass that gate.

def review_candidate(old_metadata,old_lock):
    def hashes(path):
        tree=ET.parse(path).getroot()
        require(not any(e.tag.split("}")[-1] in ("trusted-artifact","ignored-key") for e in tree.iter()),"unexpected trust bypass")
        out={}
        for c in tree.iter():
            if c.tag.split("}")[-1]!="component": continue
            for a in c:
                if a.tag.split("}")[-1]!="artifact": continue
                key=(c.get("group"),c.get("name"),c.get("version"),a.get("name"))
                out[key]={h.get("value") for h in a if h.tag.split("}")[-1]=="sha256"}
                require(out[key],"missing SHA256 "+str(key))
        return out
    old=hashes(old_metadata); new=hashes(root/generated[0])
    for key in sorted(old.keys() & new.keys()):
        require(old[key]==new[key],"checksum changed for existing artifact "+str(key))
    print("PC01_CANDIDATE_ARTIFACTS",len(new),"unchanged",len(old.keys() & new.keys()),"new",len(new.keys()-old.keys()),"removed",len(old.keys()-new.keys()))
    def coords(path):
        return {x.split("=",1)[0] for x in pathlib.Path(path).read_text().splitlines() if x.count(":")>=2 and "=" in x and not x.startswith("#")}
    before=coords(old_lock); after=coords(root/generated[1])
    print("PC01_LOCK_COORDINATE_ADDITIONS",sorted(after-before))
    print("PC01_LOCK_COORDINATE_REMOVALS",sorted(before-after))
    # Independently compare new artifacts to bytes from official repositories.
    # No trust override, no accepting a second hash, no credentials sent.
    origins=("https://repo.maven.apache.org/maven2/",
             "https://dl.google.com/dl/android/maven2/",
             "https://plugins.gradle.org/m2/")
    def verify_new(key):
        group,module,version,filename=key
        if not all(re.fullmatch(r"[A-Za-z0-9_.+~-]+",part or "") and ".." not in part for part in key):
            return (key,False,"invalid Maven path")
        if len(new[key])!=1:
            return (key,False,"new artifact has ambiguous hashes")
        expected=next(iter(new[key]))
        suffix=group.replace(".","/")+"/"+module+"/"+version+"/"+filename
        ordered=(origins[1],origins[0],origins[2]) if group.startswith(("androidx.","com.android.")) else origins
        if group=="org.jetbrains.kotlin.android" and module=="org.jetbrains.kotlin.android.gradle.plugin":
            ordered=(origins[0],)
        problems=[]
        for origin in ordered:
            url=origin+suffix
            try:
                # Re-download the actual bytes; metadata-generated checksum alone is insufficient.
                with urllib.request.urlopen(url,timeout=60) as response:
                    digest=hashlib.sha256()
                    while True:
                        block=response.read(1024*1024)
                        if not block: break
                        digest.update(block)
                    actual=digest.hexdigest()
                    if actual==expected:
                        return (key,True,origin+" "+actual)
                    problems.append(origin+" hash="+actual)
            except Exception as exc:
                problems.append(origin+" "+type(exc).__name__+" "+str(exc))
        return (key,False,"; ".join(problems))
    failures=[]
    with ThreadPoolExecutor(max_workers=6) as pool:
        for key,ok,detail in pool.map(verify_new,sorted(new.keys()-old.keys())):
            print("PC01_NEW_ARTIFACT_PROVENANCE",":".join(key),ok,detail,flush=True)
            if not ok: failures.append(key)
    require(not failures,"New artifact provenance unresolved: "+str(failures))
    print("PC01_CANDIDATE_PROVENANCE_VERIFIED",len(new.keys()-old.keys()),flush=True)

def deny_superseded():
    # Remove authorization for exact vulnerable artifacts, not alerts.
    # This is a candidate only. A clean strict replay MUST reject any access to them.
    denied={
        ("com.google.guava","guava","33.3.1-jre"),
        ("org.apache.commons","commons-compress","1.21"),
        ("org.apache.commons","commons-lang3","3.14.0"),
        ("org.apache.httpcomponents","httpclient","4.5.6"),
        ("org.bouncycastle","bcpkix-jdk18on","1.79"),
        ("org.bouncycastle","bcprov-jdk18on","1.79"),
    }
    lock=(root/generated[1]).read_text()
    locked={tuple(x.split("=",1)[0].split(":")) for x in lock.splitlines() if x.count(":")>=2 and "=" in x and not x.startswith("#")}
    require(not denied & locked,"Vulnerable coordinate still in app lock: "+str(denied & locked))
    path=root/generated[0]
    original=path.read_text()
    seen=set()
    def remove(match):
        key=match.group(1),match.group(2),match.group(3)
        if key not in denied:
            return match.group(0)
        seen.add(key)
        print("PC01_DENIED_ARTIFACT",":".join(key),flush=True)
        return ""
    updated=re.sub(r'(?m)^ +<component group="([^"]+)" name="([^"]+)" version="([^"]+)">[\s\S]*?</component>\n',remove,original)
    root_xml=ET.fromstring(updated)
    require(any(e.tag.split("}")[-1]=="verify-metadata" and e.text=="true" for e in root_xml.iter()),"POM verification must remain enabled")
    require(not any(e.tag.split("}")[-1] in ("trusted-artifact","ignored-key") for e in root_xml.iter()),"Unexpected trust bypass")
    require(not any((c.get("group"),c.get("name"),c.get("version")) in denied for c in root_xml.iter() if c.tag.split("}")[-1]=="component"),"Denied coordinate remained authorized")
    path.write_text(updated)
    print("PC01_DENIAL_CANDIDATE",len(seen),"requires clean strict replay",flush=True)

if __name__=="__main__":
    mode=sys.argv[1]
    if mode=="source": source()
    elif mode=="strict": supply_chain()
    elif mode=="offline": offline()
    elif mode=="provenance": provenance()
    elif mode=="review-candidate": review_candidate(sys.argv[2],sys.argv[3])
    elif mode=="deny-superseded": deny_superseded()
    elif mode=="junit": junit(sys.argv[2],int(sys.argv[3]))
    else: raise SystemExit("Unknown mode")
