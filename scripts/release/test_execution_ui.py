import unittest
import xml.etree.ElementTree as ET

from check_execution_ui import CHAT_BUTTON, CORE_DISCLOSURE, MAIN_BUTTON, TERMUX_TITLE, check_execution_route, launch_coordinates, RELAY_PACKAGE, relay_labels, check_blocked_relay, execution_labels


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


    def test_blocked_relay_observes_controls_in_each_reviewed_locale(self):
        for locale in ("en", "hi", "ar", "ko"):
            labels = relay_labels(locale)
            root = self.tree(RELAY_PACKAGE, [(labels["start"], "false"), (labels["stop"], "true")])
            check_blocked_relay(root, RELAY_PACKAGE, locale)
            for node in root:
                node.set("enabled", "true")
            with self.assertRaises(ValueError):
                check_blocked_relay(root, RELAY_PACKAGE, locale)

    def test_blocked_relay_refuses_wrong_variant_hidden_duplicate_and_password(self):
        labels = relay_labels("en")
        data = [(labels["start"], "false"), (labels["stop"], "true")]
        for root, package in (
            (self.tree("fixture", data), "fixture"),
            (self.tree(RELAY_PACKAGE, data + [data[1]]), RELAY_PACKAGE),
            (self.tree(RELAY_PACKAGE, [(labels["start"], "false"), (labels["stop"], "false")]), RELAY_PACKAGE),
        ):
            with self.assertRaises(ValueError):
                check_blocked_relay(root, package, "en")
        root = self.tree(RELAY_PACKAGE, data)
        root[1].set("bounds", "[0,0][0,0]")
        with self.assertRaises(ValueError):
            check_blocked_relay(root, RELAY_PACKAGE, "en")
        root = self.tree(RELAY_PACKAGE, data)
        ET.SubElement(root, "node", password="true")
        with self.assertRaises(ValueError):
            check_blocked_relay(root, RELAY_PACKAGE, "en")

    def test_blocked_relay_checks_disabled_ancestor(self):
        labels = relay_labels("en")
        root = self.tree(RELAY_PACKAGE, [(labels["stop"], "true")])
        parent = ET.SubElement(root, "node", package=RELAY_PACKAGE, enabled="false")
        ET.SubElement(parent, "node", package=RELAY_PACKAGE, text=labels["start"],
                      enabled="true", bounds="[0,10][100,20]")
        check_blocked_relay(root, RELAY_PACKAGE, "en")
        parent.set("enabled", "true")
        with self.assertRaises(ValueError):
            check_blocked_relay(root, RELAY_PACKAGE, "en")


    def test_localized_execution_observation_rejects_core_mobile_entry(self):
        for locale in ("en", "hi", "ar", "ko"):
            labels = execution_labels(locale)
            core = "fixture.core"
            base = [(labels["title"], "true"), (labels["chat"], "false"),
                    (labels["advisory"], "false"), (labels["core_disclosure"], "true")]
            check_execution_route(self.tree(core, base), core, locale)
            with self.assertRaises(ValueError):
                check_execution_route(self.tree(core, base + [(labels["mobile"], "false")]), core, locale)
            with self.assertRaises(ValueError):
                check_execution_route(self.tree(core, base + [(labels["advisory"], "false")]), core, locale)
