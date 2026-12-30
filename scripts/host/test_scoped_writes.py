import os
from pathlib import Path
import tempfile
import subprocess
import unittest
from types import SimpleNamespace
from scoped_writes import FILE_RIGHTS, DIR_RIGHTS, abi, preflight, validated_roots, wrapped_command, metadata_mount_command, RUNTIME_RIGHTS, RUNTIME_TMP_BYTES, require_persistent_quota, mount_records, volume_capacity, PERSISTENT_VOLUME_BYTES


class ScopedWritesTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name).resolve()
        self.workspace = self.root / "workspace"
        self.workspace.mkdir()
        (self.workspace / "file").write_text("original")
        (self.workspace / "dir").mkdir()

    def test_exact_file_and_directory_have_distinct_rights(self):
        self.assertEqual(validated_roots(self.workspace, ["file", "dir"]),
                         [(self.workspace / "file", FILE_RIGHTS), (self.workspace / "dir", DIR_RIGHTS)])
        for scope in ("missing", "../workspace/file", ".", "/etc", ".git"):
            with self.subTest(scope=scope), self.assertRaises((ValueError, OSError)):
                validated_roots(self.workspace, [scope])

    def test_hardlinks_and_symlink_descendants_refused(self):
        outside = self.root / "outside"
        outside.write_text("fixture")
        os.link(outside, self.workspace / "dir" / "hardlink")
        with self.assertRaises(ValueError):
            validated_roots(self.workspace, ["dir"])
        (self.workspace / "dir" / "hardlink").unlink()
        (self.workspace / "dir" / "symlink").symlink_to(outside)
        with self.assertRaises(ValueError):
            validated_roots(self.workspace, ["dir"])
        (self.workspace / "link").symlink_to(self.workspace / "file")
        with self.assertRaises(ValueError):
            validated_roots(self.workspace, ["link"])

    def test_wrapper_uses_exact_arguments_without_shell(self):
        parts = wrapped_command(self.workspace, ["file"], [self.root / "runtime"], ["/bin/true", "arg with spaces"])
        self.assertEqual(parts[parts.index("--") + 1:], ["/bin/true", "arg with spaces"])
        self.assertEqual(parts[parts.index("--allow") + 1], "file")

    def test_dedicated_scratch_is_tmpfs_not_persistent_bind(self):
        scratch = self.root / "scratch"; scratch.mkdir()
        runtime = self.root / "runtime"; runtime.mkdir()
        bwrap = self.root / "bwrap"; bwrap.touch(); bwrap.chmod(0o700)
        rules = validated_roots(self.workspace, ["file"]) + [(runtime, RUNTIME_RIGHTS), (scratch, RUNTIME_RIGHTS)]
        command = metadata_mount_command(bwrap, self.workspace, rules, ["/bin/true"], scratch)
        index = command.index("--size")
        self.assertEqual(command[index:index+4], ["--size", str(RUNTIME_TMP_BYTES), "--tmpfs", str(scratch)])
        self.assertNotIn(["--bind", str(scratch), str(scratch)], [command[i:i+3] for i in range(len(command))])
        wrapper = wrapped_command(self.workspace, ["file"], [runtime, scratch], ["/bin/true"], bwrap=bwrap, bounded_runtime=scratch)
        self.assertEqual(wrapper[wrapper.index("--bounded-runtime")+1], str(scratch))

    def test_persistent_quota_rejects_unbounded_nested_and_bind_mounts(self):
        mount = self.root
        device = os.makedev(8, 17)
        records = [(Path("/"), Path("/"), (8, 1), "ext4"),
                   (mount, Path("/"), (8, 17), "ext4")]
        def stat_path(path):
            return SimpleNamespace(st_dev=device if path.is_relative_to(mount) else os.makedev(8, 1))
        def space(path):
            return SimpleNamespace(f_blocks=PERSISTENT_VOLUME_BYTES // 4096,
                                   f_frsize=4096, f_bavail=16384)
        require_persistent_quota(self.workspace, records=records, stat_path=stat_path, statvfs=space)
        for bad in (records[:1], records + [records[-1]],
                    records + [(self.workspace / "dir", Path("/"), (8, 18), "tmpfs")],
                    [records[0], (mount, Path("/other"), (8, 17), "ext4")]):
            with self.assertRaises(ValueError):
                require_persistent_quota(self.workspace, records=bad, stat_path=stat_path, statvfs=space)
        for blocks, available in ((PERSISTENT_VOLUME_BYTES // 4096 + 1, 16384), (4096, 0)):
            with self.assertRaises(ValueError):
                volume_capacity(self.workspace, lambda _: SimpleNamespace(f_blocks=blocks, f_frsize=4096, f_bavail=available))

    def test_mountinfo_escapes_and_wrapper_persistent_contract(self):
        rows = mount_records(br"12 1 8:17 / /quota\040drive rw - ext4 /dev/loop0 rw" + b"\n")
        self.assertEqual(rows, [(Path("/quota drive"), Path("/"), (8, 17), "ext4")])
        runtime = self.root / "runtime"; runtime.mkdir()
        args = wrapped_command(self.workspace, ["file"], [runtime], ["/bin/true"], persistent_runtime=runtime)
        self.assertEqual(args[args.index("--persistent-runtime")+1], str(runtime))
        readonly = wrapped_command(self.workspace, [], [runtime], ["/bin/true"], persistent_runtime=runtime, read_only=True)
        self.assertIn("--read-only", readonly)
        self.assertNotIn("--allow", readonly)
        with self.assertRaises(ValueError):
            wrapped_command(self.workspace, ["file"], [runtime], ["/bin/true"], read_only=True)

    def test_native_landlock_probe_when_kernel_supports_it(self):
        if os.environ.get("AGENTSETU_ISOLATED_CANDIDATE") == "1":
            # The independently verified outer runner intentionally disables
            # nested user namespaces. Exercise fail-closed behavior here; the
            # separate host native job still must pass real positive effects.
            probe = subprocess.run(["unshare", "--user", "--", "true"],
                                   stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL, timeout=5)
            self.assertNotEqual(probe.returncode, 0)
            with self.assertRaises(ValueError):
                preflight(self.root)
            return
        try:
            version = abi()
        except (OSError, ValueError) as exc:
            self.skipTest(f"Landlock unavailable on fixture host: {exc}")
        if version < 3:
            self.skipTest("Landlock ABI below 3")
        try:
            preflight(self.root, fixture_diagnostics=True)
        except ValueError as error:
            # Ubuntu hosted runners can deny unprivileged UID mappings; that is
            # not a positive isolation test. CI separately requires a positive
            # disposable privileged-launch probe. Production never uses sudo.
            if (os.environ.get("AGENTSETU_HOST_CI") == "1" and
                "bwrap: setting up uid map: Permission denied" in str(error)):
                with self.assertRaises(ValueError):
                    preflight(self.root)
                self.skipTest("Unprivileged UID map denied; positive launcher probe is mandatory in CI")
            raise


if __name__ == "__main__":
    unittest.main()
