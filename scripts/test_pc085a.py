"""PC085A positive/negative controls; all fixtures synthetic."""
import importlib.util,pathlib,tempfile,unittest,zipfile
import xml.etree.ElementTree as ET
spec=importlib.util.spec_from_file_location("pc085a",pathlib.Path(__file__).with_name("verify-pc085a.py"))
v=importlib.util.module_from_spec(spec);spec.loader.exec_module(v)
class VisualContract(unittest.TestCase):
    def setUp(self):
        tmp=tempfile.TemporaryDirectory();self.addCleanup(tmp.cleanup)
        self.apk=pathlib.Path(tmp.name)/"fixture.apk"
        with zipfile.ZipFile(self.apk,"w") as z:z.writestr("AndroidManifest.xml","synthetic")
        self.data=dict(package=v.PACKAGE,versionCode=6,versionName="1.0.0-rc.5",sha256=v.sha256(self.apk),commit="a"*64,signed=False)
    def test_S01_scope(self):
        self.assertEqual(12,len(v.ALLOWED));v.check_scope(v.ALLOWED);v.check_scope(v.REQUIRED)
        with self.assertRaises(ValueError):v.check_scope(v.ALLOWED-{"app/build.gradle.kts"})
    def test_S02_outside_deletion(self):
        with self.assertRaises(ValueError):v.check_scope(v.ALLOWED|{"app/src/main/AndroidManifest.xml"})
        with self.assertRaises(ValueError):v.check_changes(["D\tapp/build.gradle.kts"])
        v.check_changes([("M" if p=="app/build.gradle.kts" else "A")+"\t"+p for p in v.REQUIRED])
    def test_S03_frozen(self):
        v.check_frozen(b"schema",b"schema")
        with self.assertRaises(ValueError):v.check_frozen(b"schema",b"changed")
    def test_S04_version(self):
        old='versionCode = 5\nversionName = "1.0.0-rc.4"\n'
        v.check_version(old,old.replace("= 5","= 6").replace("rc.4","rc.5"))
        v.check_exact_metadata(self.data,self.apk)
        with self.assertRaises(ValueError):v.check_version(old,old.replace("= 5","= 6").replace("rc.4","rc.5")+"extra")
        for fields in ({"package":"other.app"},{"versionCode":5},{"versionName":"1.0.0-rc.6"}):
            with self.assertRaises(ValueError):v.check_exact_metadata(self.data|fields,self.apk)
    def test_S05_unsigned_hash(self):
        v.unsigned_zip(self.apk)
        with self.assertRaises(ValueError):v.check_exact_metadata(self.data|{"sha256":"0"*64},self.apk)
        with zipfile.ZipFile(self.apk,"a") as z:z.writestr("META-INF/TEST.RSA","fake")
        with self.assertRaises(ValueError):v.unsigned_zip(self.apk)
    def test_S06_inventory(self):
        old={("Old","test"+str(i)) for i in range(322)}
        cases=list(old)+[("com.printium.consign.ui.PremiumLightRefinementUiTest","PC085AI%02d"%i) for i in range(1,17)]
        v.check_inventory(cases,old)
        with self.assertRaises(ValueError):v.check_inventory(cases[:-1],old)
        with self.assertRaises(ValueError):v.check_inventory(cases[:-1]+[cases[0]],old)
        with self.assertRaises(ValueError):v.check_inventory(cases,old-{cases[0]}|{("Old","different")})
    def test_S07_results(self):
        e=ET.Element("testcase",classname="Fixture",name="test")
        v.check_results([e],{("Fixture","test")})
        for tag in ("failure","error","skipped"):
            child=ET.SubElement(e,tag)
            with self.assertRaises(ValueError):v.check_results([e],{("Fixture","test")})
            e.remove(child)
        with self.assertRaises(ValueError):v.check_results([],{("Fixture","test")})
        with self.assertRaises(SystemExit):v.parse_instrumentation("INSTRUMENTATION_CODE: -1",{("Fixture","test")})
    def test_S08_aggregate_upgrade(self):
        e=ET.Element("testcase",classname="Fixture",name="test")
        line="INSTRUMENTATION_STATUS: class=Fixture\nINSTRUMENTATION_STATUS: test=test\n"
        raw=line+"INSTRUMENTATION_STATUS_CODE: 1\n"+line+"INSTRUMENTATION_STATUS_CODE: 0\nOK (1 test)\nINSTRUMENTATION_CODE: -1\n"
        r3=dict(before="b"*64,after="b"*64,fromCode=4,toCode=6)
        r4=dict(before="c"*64,after="c"*64,fromCode=5,toCode=6)
        evidence=dict(upgrades={"rc3":r3,"rc4":r4},commit="a"*64)
        v.check_aggregate("228","37",evidence,"a"*64,raw,{("Fixture","test")},[e])
        for bad in ({},evidence|{"upgrades":{"rc4":r4}},evidence|{"upgrades":{"rc3":r3|{"after":"d"*64},"rc4":r4}},evidence|{"commit":"c"*64},evidence|{"upgrades":{"rc3":r3,"rc4":r4|{"fromCode":4}}}):
            with self.assertRaises(ValueError):v.check_aggregate("228","37",bad,"a"*64,raw,{("Fixture","test")},[e])
        with self.assertRaises(ValueError):v.check_aggregate("227","37",evidence,"a"*64,raw,{("Fixture","test")},[e])
if __name__=="__main__":unittest.main(verbosity=2)
