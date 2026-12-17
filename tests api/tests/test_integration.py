import os, subprocess, sys, tempfile, unittest
from pathlib import Path
from install_gateway import integrate, install

LEGACY = "def legacy(): return 'old'\nif __name__=='__main__':\n    print(legacy())\n"

class IntegrationTest(unittest.TestCase):
    def test_preserves_legacy_and_dispatches(self):
        with tempfile.TemporaryDirectory() as d:
            p=Path(d); s=p/'server.py'; s.write_text(LEGACY)
            (p/'gateway_server.py').write_text("import sys\ndef main(): print('gateway', *sys.argv[1:])\n")
            install(s); before=s.read_bytes(); install(s); self.assertEqual(s.read_bytes(),before)
            self.assertEqual(subprocess.check_output([sys.executable,str(s)],text=True).strip(),'old')
            self.assertEqual(subprocess.check_output([sys.executable,str(s),'--v3','serve'],text=True).strip(),'gateway serve')
    def test_refuses_unsupported_layout(self):
        with self.assertRaises(ValueError): integrate('print(1)\n')
    def test_crlf_and_bom(self):
        with tempfile.TemporaryDirectory() as d:
            s=Path(d)/'server.py'; s.write_bytes(b'\xef\xbb\xbf'+LEGACY.replace('\n','\r\n').encode()); install(s)
            raw=s.read_bytes(); self.assertTrue(raw.startswith(b'\xef\xbb\xbf')); self.assertNotIn(b'\n',raw.replace(b'\r\n',b''))
