import hashlib
from io import BytesIO
from pathlib import Path
import tempfile
import unittest
import zipfile

from artifact_checksum_gate import HEADER
from dependency_reachability import MAX_R8_LINE, MAX_R8_REPORT, r8_classes, report

class DependencyReachabilityTest(unittest.TestCase):
    def test_checksum_bound_inventory_and_ambiguity(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = Path(tmp)
            a, b = root/'a.jar', root/'b.aar'
            with zipfile.ZipFile(a, 'w') as f:
                for name in ('Mapped', 'Removed', 'Unknown', 'Shared', 'Conflict'):
                    f.writestr('test/'+name+'.class', b'fixture')
            nested = BytesIO()
            with zipfile.ZipFile(nested, 'w') as f:
                f.writestr('test/Shared.class', b'fixture')
            with zipfile.ZipFile(b, 'w') as f:
                f.writestr('classes.jar', nested.getvalue())
            fields = [['releaseRuntimeClasspath','fixture',f.stem,'1',f.name] for f in (a,b)]
            paths, checksums, mapping, usage = [root/n for n in ('paths','hashes','mapping','usage')]
            paths.write_text('configuration\tgroup\tmodule\tversion\tfile\tpath\n' + ''.join('\t'.join(row+[str(f)])+'\n' for row,f in zip(fields,(a,b))))
            checksums.write_text('\t'.join(HEADER)+'\n'+''.join('\t'.join(row+[str(f.stat().st_size),hashlib.sha256(f.read_bytes()).hexdigest()])+'\n' for row,f in zip(fields,(a,b)))+
                                 'rootBuildscriptClasspath\tfixture\tplugin\t1\tplugin.jar\t1\t'+'a'*64+'\n')
            mapping.write_text('test.Mapped -> a:\ntest.Conflict -> b:\ntest.Shared -> c:\n')
            usage.write_text('test.Removed\ntest.Conflict\ntest.Unknown:\n    void member()\n')
            result = report(paths,checksums,mapping,usage,'a'*40,'b'*64)
            row = result['artifacts'][0]
            self.assertEqual([row[k] for k in ('mappingReportedClasses','usageReportedRemovedClasses','unattributedClasses','ambiguousOwners','conflictingEvidence')],[1,1,1,1,1])
            self.assertEqual(result['artifacts'][1]['ambiguousOwners'],1)
            self.assertFalse(report(paths,checksums,root/'missing',usage,'a'*40,'b'*64)['mappingPresent'])
            a.write_bytes(b'changed')
            with self.assertRaises(ValueError):
                report(paths,checksums,mapping,usage,'a'*40,'b'*64)


    def test_bounded_streaming_r8_reports_and_diagnostics(self):
        with tempfile.TemporaryDirectory() as tmp:
            path = Path(tmp) / "mapping.txt"
            path.write_bytes(b"a.Class -> a:\r\n    void member() -> x\r\n")
            self.assertEqual(r8_classes(path), {"a.Class"})
            link = Path(tmp) / "link.txt"
            link.symlink_to(path)
            with self.assertRaisesRegex(ValueError, "symlink"):
                r8_classes(link)
            path.write_bytes(b"x" * (MAX_R8_LINE + 1))
            with self.assertRaisesRegex(ValueError, "line or byte"):
                r8_classes(path)
            with path.open("wb") as stream:
                stream.truncate(MAX_R8_REPORT + 1)
            with self.assertRaisesRegex(ValueError, "byte ceiling"):
                r8_classes(path)
