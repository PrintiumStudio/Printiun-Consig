"""Synthetic contract checks; no cryptographic or physical-device claims."""
import importlib.util,pathlib,tempfile,unittest,zipfile
spec=importlib.util.spec_from_file_location("pc083",pathlib.Path(__file__).with_name("verify-pc083.py"))
v=importlib.util.module_from_spec(spec);spec.loader.exec_module(v)
class SigningContract(unittest.TestCase):
    def setUp(self):
        tmp=tempfile.TemporaryDirectory();self.addCleanup(tmp.cleanup)
        self.apk=pathlib.Path(tmp.name)/"fixture.apk"
        with zipfile.ZipFile(self.apk,"w") as z:z.writestr("AndroidManifest.xml","synthetic")
        self.data=dict(package=v.PACKAGE,versionCode=3,versionName="1.0.0-rc.2",sha256=v.sha256(self.apk),commit="a"*64,signed=False)
    def reject(self,**fields):
        with self.assertRaises(ValueError):v.check_metadata(self.data|fields,self.apk)
    def test_S01_hash_correct(self):v.check_metadata(self.data,self.apk)
    def test_S02_hash_tampered(self):
        self.apk.write_bytes(b"changed");self.reject()
    def test_S03_package_correct(self):
        self.assertEqual(self.data["package"],"com.printium.consign");v.check_metadata(self.data,self.apk)
    def test_S04_package_wrong(self):self.reject(package="other.app")
    def test_S05_higher_version(self):v.check_metadata(self.data|{"versionCode":4},self.apk)
    def test_S06_same_version(self):self.reject(versionCode=2)
    def test_S07_lower_version(self):self.reject(versionCode=1)
    def test_S08_fingerprint_valid(self):v.check_fingerprint("a"*64,"a"*64)
    def test_S09_fingerprint_mismatch(self):
        with self.assertRaises(ValueError):v.check_fingerprint("a"*64,"b"*64)
    def test_S10_malformed_metadata(self):
        for fields in ({"versionCode":True},{"versionCode":"3"},{"sha256":"bad"},{"signed":True},{"extra":1},{"commit":"bad"},{"versionName":"bad"}):
            with self.subTest(fields=fields):self.reject(**fields)
        with self.assertRaises(ValueError):v.check_metadata([],self.apk)
    def test_S12_unsigned_zip_control(self):
        v.unsigned_zip(self.apk)
        with zipfile.ZipFile(self.apk,"a") as z:z.writestr("META-INF/TEST.RSA","synthetic")
        with self.assertRaises(ValueError):v.unsigned_zip(self.apk)
    def test_S12b_signing_block_marker(self):
        with zipfile.ZipFile(self.apk) as z:start=z.start_dir
        raw=self.apk.read_bytes();eocd=raw.rfind(b"PK\x05\x06")
        updated=bytearray(raw[:start]+b"APK Sig Block 42"+raw[start:])
        updated[eocd+32:eocd+36]=(start+16).to_bytes(4,"little")
        self.apk.write_bytes(updated)
        with self.assertRaises(ValueError):v.unsigned_zip(self.apk)
    def test_bad_fingerprint_format(self):
        with self.assertRaises(ValueError):v.check_fingerprint("invalid","a"*64)
if __name__=="__main__":unittest.main(verbosity=2)
