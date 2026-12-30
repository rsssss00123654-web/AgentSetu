import unittest

from device_performance import ACTIVITY, PACKAGES, launch_metrics, measure, pss_kib, report


class DevicePerformanceTest(unittest.TestCase):
    def test_launch_refuses_wrong_activity_and_hot_launch(self):
        pkg = PACKAGES["core"]
        out = f"Status: ok\nLaunchState: COLD\nActivity: {pkg}/{ACTIVITY}\nTotalTime: 115\nWaitTime: 130"
        self.assertEqual(launch_metrics(out, pkg)["TotalTimeMs"], 115)
        for invalid in (out.replace("COLD", "HOT"), out.replace(ACTIVITY, "wrong.Activity"), out.replace("Status: ok", "Status: error")):
            with self.assertRaises(ValueError):
                launch_metrics(invalid, pkg)
        self.assertEqual(launch_metrics(out.replace("LaunchState: COLD\n", ""), pkg)["launchState"], "NOT_REPORTED")

    def test_pss_parses_bounded_metrics_without_raw_output(self):
        self.assertEqual(pss_kib(" TOTAL PSS: 42000 TOTAL RSS: 52000"), 42000)
        self.assertEqual(pss_kib(" TOTAL  42000 1234 5678"), 42000)
        with self.assertRaises(ValueError):
            pss_kib("TOTAL PSS: 0")

    def test_exact_three_samples_stop_only_target_and_record_median(self):
        pkg = PACKAGES["core"]
        commands = []
        def fake(*args):
            commands.append(args)
            if "start" in args:
                return f"Status: ok\nActivity: {pkg}/{ACTIVITY}\nTotalTime: 120\nWaitTime: 140"
            if "meminfo" in args:
                return "TOTAL PSS: 40000"
            return ""
        samples = measure("fixture-serial", "core", fake, lambda _: None)
        self.assertEqual(len(samples), 3)
        self.assertEqual(sum("force-stop" in command for command in commands), 3)
        self.assertTrue(all(pkg in command or f"{pkg}/{ACTIVITY}" in command for command in commands))
        evidence = report("core", "a"*40, {}, 12345, samples, {})
        self.assertEqual(evidence["median"]["pssKiB"], 40000)
        self.assertNotIn("fixture-serial", str(evidence))
