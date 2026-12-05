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
    def adb(*args, check=True):
        return subprocess.run(["adb", *args], text=True, capture_output=True,
                              check=check, timeout=60)
    def shell(*args, check=True):
        return adb("shell", *args, check=check)
    adb("wait-for-device")
    # Modern Android exposes a supported shell command; older Google APIs
    # test images may require an emulator-only root shell for the protected broadcast.
    result = shell("cmd", "connectivity", "airplane-mode", "enable", check=False)
    if result.returncode or re.search(r"unknown|exception|not found|denied|error", result.stdout + result.stderr, re.I):
        adb("root")
        adb("wait-for-device")
        require(shell("id", "-u").stdout.strip() == "0", "emulator root unavailable for legacy airplane-mode toggle")
        shell("settings", "put", "global", "airplane_mode_on", "1")
        shell("am", "broadcast", "-a", "android.intent.action.AIRPLANE_MODE", "--ez", "state", "true")
    shell("svc", "wifi", "disable")
    shell("svc", "data", "disable")
    for _ in range(15):
        airplane = shell("settings", "get", "global", "airplane_mode_on").stdout.strip()
        wifi = shell("settings", "get", "global", "wifi_on").stdout.strip()
        data = shell("settings", "get", "global", "mobile_data").stdout.strip()
        connectivity = shell("dumpsys", "connectivity").stdout
        default = re.search(r"Active default network:\s*([^\r\n]+)", connectivity, re.I)
        if airplane == "1" and wifi == "0" and data == "0" and default and default.group(1).strip().lower() in ("none", "null", "-1"):
            print("Offline emulator verified: airplane=1 wifi=0 mobile_data=0; active default network absent")
            return
        time.sleep(2)
    raise SystemExit("Could not verify fully offline emulator: airplane=%s wifi=%s data=%s active_default=%s" %
                     (airplane, wifi, data, default.group(1) if default else "unavailable"))

def provenance():
    # Compare the exact marker bytes from two official repositories against the committed checksum.
    # Diagnostic only: never auto-add or replace hashes, nor accept a mismatched artifact.
    metadata=ET.parse(root/generated[0]).getroot()
    group="org.jetbrains.kotlin.android"
    name="org.jetbrains.kotlin.android.gradle.plugin"
    version="2.2.21"
    filename=name+"-"+version+".pom"
    expected=set()
    for c in metadata.iter():
        if c.tag.split("}")[-1]=="component" and (c.get("group"),c.get("name"),c.get("version"))==(group,name,version):
            for a in c:
                if a.get("name")==filename:
                    expected.update(h.get("value") for h in a if h.tag.split("}")[-1]=="sha256")
    require(expected,"missing committed Kotlin marker checksums")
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

if __name__=="__main__":
    mode=sys.argv[1]
    if mode=="source": source()
    elif mode=="strict": supply_chain()
    elif mode=="offline": offline()
    elif mode=="provenance": provenance()
    elif mode=="junit": junit(sys.argv[2],int(sys.argv[3]))
    else: raise SystemExit("Unknown mode")
