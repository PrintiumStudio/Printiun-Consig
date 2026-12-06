"""PC084 synthetic negative/positive contract controls; no signing or device claims."""
import importlib.util,pathlib,tempfile,unittest,zipfile
import xml.etree.ElementTree as ET
spec=importlib.util.spec_from_file_location("pc084",pathlib.Path(__file__).with_name("verify-pc084.py"))
v=importlib.util.module_from_spec(spec);spec.loader.exec_module(v)
class PremiumContract(unittest.TestCase):
    def setUp(self):
        tmp=tempfile.TemporaryDirectory();self.addCleanup(tmp.cleanup)
        self.apk=pathlib.Path(tmp.name)/"fixture.apk"
        with zipfile.ZipFile(self.apk,"w") as z:z.writestr("AndroidManifest.xml","synthetic")
        self.data=dict(package=v.PACKAGE,versionCode=4,versionName="1.0.0-rc.3",sha256=v.sha256(self.apk),commit="a"*64,signed=False)
    def test_S01_scope(self):
        self.assertEqual(48,len(v.ALLOWED));v.check_scope(v.ALLOWED)
        with self.assertRaises(ValueError):v.check_scope(set(list(v.ALLOWED)[1:]))
    def test_S02_outside(self):
        with self.assertRaises(ValueError):v.check_scope(v.ALLOWED|{"app/src/main/AndroidManifest.xml"})
    def test_S03_frozen(self):
        v.check_frozen(b"schema",b"schema")
        with self.assertRaises(ValueError):v.check_frozen(b"schema",b"changed")
    def test_S04_identity(self):
        old='versionCode = 3\nversionName = "1.0.0-rc.2"\n'
        v.check_version(old,old.replace("= 3","= 4").replace("rc.2","rc.3"))
        v.check_exact_metadata(self.data,self.apk)
        for fields in ({"package":"other.app"},{"versionCode":5},{"versionName":"1.0.0-rc.4"}):
            with self.assertRaises(ValueError):v.check_exact_metadata(self.data|fields,self.apk)
    def test_S05_hash(self):
        with self.assertRaises(ValueError):v.check_exact_metadata(self.data|{"sha256":"0"*64},self.apk)
    def test_S06_unsigned(self):
        v.unsigned_zip(self.apk)
        with zipfile.ZipFile(self.apk,"a") as z:z.writestr("META-INF/TEST.RSA","fake")
        with self.assertRaises(ValueError):v.unsigned_zip(self.apk)
    def test_S07_inventory(self):
        cases=[("Old","test"+str(i)) for i in range(286)]+[("x.PremiumExperienceUiTest","PC084I%02d"%i) for i in range(1,21)]
        v.check_inventory(cases)
        with self.assertRaises(ValueError):v.check_inventory(cases[:-1])
        with self.assertRaises(ValueError):v.check_inventory(cases[:-1]+[cases[0]])
    def test_S08_results(self):
        e=ET.Element("testcase",classname="Fixture",name="test")
        v.check_results([e],{("Fixture","test")})
        for tag in ("failure","error","skipped"):
            child=ET.SubElement(e,tag)
            with self.assertRaises(ValueError):v.check_results([e],{("Fixture","test")})
            e.remove(child)
        with self.assertRaises(ValueError):v.check_results([],{("Fixture","test")})
        with self.assertRaises(SystemExit):v.parse_instrumentation("INSTRUMENTATION_CODE: -1",{("Fixture","test")})
if __name__=="__main__":unittest.main(verbosity=2)
