import unittest
import xml.etree.ElementTree as ET

from check_execution_ui import CHAT_BUTTON, CORE_DISCLOSURE, MAIN_BUTTON, TERMUX_TITLE, check_execution_route, launch_coordinates


class ExecutionUiTests(unittest.TestCase):
    def tree(self, package, labels):
        root = ET.Element("hierarchy")
        for label, enabled in labels:
            ET.SubElement(root, "node", package=package, text=label, enabled=enabled, bounds="[10,20][60,80]")
        return root

    def test_validates_exact_variant_and_disabled_live_chat(self):
        core, stable = "fixture.core", "fixture.mobileagent"
        base = [("Execution mode", "true"), (CHAT_BUTTON, "false")]
        check_execution_route(self.tree(core, base + [(CORE_DISCLOSURE, "true")]), core)
        check_execution_route(self.tree(stable, base + [(TERMUX_TITLE, "true")]), stable)
        with self.assertRaises(ValueError):
            check_execution_route(self.tree(core, base + [(TERMUX_TITLE, "true")]), core)
        with self.assertRaises(ValueError):
            check_execution_route(self.tree(core, [("Execution mode", "true"), (CHAT_BUTTON, "true"), (CORE_DISCLOSURE, "true")]), core)

    def test_other_visible_live_routes_cannot_be_enabled_before_activation(self):
        stable = "fixture.mobileagent"
        base = [("Execution mode", "true"), (CHAT_BUTTON, "false"), (TERMUX_TITLE, "true")]
        for label in ("Automatic advisory loop", "Open Mobile Agent"):
            check_execution_route(self.tree(stable, base + [(label,"false")]), stable)
            with self.assertRaises(ValueError):
                check_execution_route(self.tree(stable, base + [(label,"true")]), stable)

    def test_launch_action_requires_the_expected_package_and_unique_button(self):
        button = (MAIN_BUTTON, "true")
        self.assertEqual(launch_coordinates(self.tree("fixture", [button]), "fixture"), (35, 50))
        for package, labels in (("other", [button]), ("fixture", [button, button]), ("fixture", [(MAIN_BUTTON, "false")])):
            with self.subTest(package=package, labels=labels), self.assertRaises(ValueError):
                launch_coordinates(self.tree(package, labels), "fixture")
