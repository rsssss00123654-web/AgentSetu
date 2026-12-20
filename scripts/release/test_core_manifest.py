"""Synthetic fixtures for the Core merged-manifest security gate."""
import pathlib
import subprocess
import sys
import tempfile
import unittest
import xml.etree.ElementTree as ET

CHECKER = pathlib.Path(__file__).resolve().parents[1] / "mobiletest/check_manifest.py"
NS = "{http://schemas.android.com/apk/res/android}"
CORE = "io.github.rsssss00123654_web.agentsetu.core"

def fixture():
    root = ET.Element("manifest", package=CORE)
    for perm in ("INTERNET", "ACCESS_NETWORK_STATE", "POST_NOTIFICATIONS", "WAKE_LOCK", "RECEIVE_BOOT_COMPLETED"):
        ET.SubElement(root, "uses-permission", {NS+"name": "android.permission."+perm})
    app = ET.SubElement(root, "application", {NS+"allowBackup":"false", NS+"usesCleartextTraffic":"false"})
    for tag, name, exported in (
        ("activity", "com.phoneuse.coding.AgentSetuActivity", "true"),
        ("provider", "androidx.startup.InitializationProvider", "false"),
        ("service", "androidx.work.impl.background.systemjob.SystemJobService", "true"),
        ("receiver", "androidx.work.impl.utils.ForceStopRunnable$BroadcastReceiver", "false"),
        ("receiver", "androidx.work.impl.background.systemalarm.RescheduleReceiver", "false"),
    ):
        component = ET.SubElement(app, tag, {NS+"name":name, NS+"exported":exported})
        if tag == "provider":
            ET.SubElement(component, "meta-data", {NS+"name":"androidx.work.WorkManagerInitializer"})
        if tag == "service":
            component.set(NS+"permission", "android.permission.BIND_JOB_SERVICE")
    return root

class CoreManifest(unittest.TestCase):
    def check(self, root, expected):
        with tempfile.TemporaryDirectory() as tmp:
            path = pathlib.Path(tmp) / "manifest.xml"
            ET.ElementTree(root).write(path)
            result = subprocess.run([sys.executable, str(CHECKER), str(path), "--core"], capture_output=True)
            self.assertEqual(result.returncode == 0, expected, result.stdout + result.stderr)

    def test_core(self):
        self.check(fixture(), True)

    def test_accessibility_denied(self):
        root = fixture()
        ET.SubElement(root.find("application"), "service", {NS+"name":"com.phoneuse.coding.MobileAgentService", NS+"permission":"android.permission.BIND_ACCESSIBILITY_SERVICE", NS+"exported":"true"})
        self.check(root, False)

    def test_termux_denied(self):
        root = fixture()
        ET.SubElement(root, "uses-permission", {NS+"name":"com.termux.permission.RUN_COMMAND"})
        self.check(root, False)

    def test_other_export_denied(self):
        root = fixture()
        root.find("application/provider").set(NS+"exported", "true")
        self.check(root, False)

    def test_wrong_identity_denied(self):
        root = fixture()
        root.set("package", "io.github.rsssss00123654_web.agentsetu.mobileagent")
        self.check(root, False)

    def test_cleartext_denied(self):
        root = fixture()
        root.find("application").set(NS+"usesCleartextTraffic", "true")
        self.check(root, False)
