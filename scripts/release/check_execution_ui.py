"""Inspect the bounded UI tree of a clean CI emulator. No sign-in or provider access."""
import argparse
from pathlib import Path
import re
import xml.etree.ElementTree as ET

MAIN_BUTTON = "Execution mode (VM optional)"
CHAT_BUTTON = "Open AI chat"
TERMUX_TITLE = "Mobile relay / Termux"
CORE_DISCLOSURE = "Local Termux relay is not available in this reduced-permission build."


def read_tree(path):
    with path.open("rb") as stream:
        raw = stream.read(512 * 1024 + 1)
    if len(raw) > 512 * 1024 or b"<!DOCTYPE" in raw.upper() or b"<!ENTITY" in raw.upper():
        raise ValueError("Invalid UI dump")
    return ET.fromstring(raw)


def matching(tree, package, label):
    return [node for node in tree.iter("node") if node.get("package") == package
            and label in (node.get("text"), node.get("content-desc"))]


def launch_coordinates(tree, package, label=MAIN_BUTTON):
    matches = matching(tree, package, label)
    if len(matches) != 1 or matches[0].get("enabled") != "true":
        raise ValueError("Execution navigation unavailable")
    bounds = re.fullmatch(r"\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]", matches[0].get("bounds", ""))
    if bounds is None:
        raise ValueError("Invalid navigation bounds")
    left, top, right, bottom = map(int, bounds.groups())
    if not (0 <= left < right <= 8192 and 0 <= top < bottom <= 8192):
        raise ValueError("Invalid navigation bounds")
    return (left + right) // 2, (top + bottom) // 2


def check_execution_route(tree, package, locale="en"):
    labels = execution_labels(locale)
    if tree.tag != "hierarchy" or any(node.get("password") == "true" for node in tree.iter("node")):
        raise ValueError("Expected a non-sensitive synthetic UI tree")
    if len(matching(tree, package, labels["title"])) != 1:
        raise ValueError("Execution screen did not open")
    links = matching(tree, package, labels["chat"])
    if len(links) != 1:
        raise ValueError("Expected one live chat entry")
    parents = {child: parent for parent in tree.iter() for child in parent}
    node = links[0]
    while node is not None and node.get("enabled") != "false":
        node = parents.get(node)
    if node is None:
        raise ValueError("Live chat must require explicit activation")
    advisory = matching(tree, package, labels["advisory"])
    mobile = matching(tree, package, labels["mobile"])
    if len(advisory) > 1 or len(mobile) > 1:
        raise ValueError("Ambiguous live route")
    for node in advisory + mobile:
        if node.get("enabled") != "false":
            parent = parents.get(node)
            while parent is not None and parent.get("enabled") != "false":
                parent = parents.get(parent)
            if parent is None:
                raise ValueError("A live advisory or mobile route is enabled before activation")
    stable = package.endswith(".mobileagent")
    if stable:
        if len(matching(tree, package, labels["termux"])) != 1:
            raise ValueError("Mobile route missing")
    elif mobile or matching(tree, package, labels["termux"]) or len(matching(tree, package, labels["core_disclosure"])) != 1:
        raise ValueError("Unexpected permission route in Core")


RELAY_PACKAGE = "io.github.rsssss00123654_web.agentsetu.mobileagent"
LOCALES = {"en": "values", "hi": "values-hi", "ar": "values-ar", "ko": "values-ko"}


def execution_labels(locale):
    if locale not in LOCALES:
        raise ValueError("Unsupported observation locale")
    resources = Path(__file__).resolve().parents[2] / "phase1/overlay/app/src/main/res"
    tree = ET.parse(resources / LOCALES[locale] / "execution_mode.xml")
    labels = {}
    for key in ("title", "chat", "advisory", "mobile", "termux", "core_disclosure"):
        node = tree.find(f"./string[@name='agentsetu_execution_{key}']")
        if node is None or not node.text:
            raise ValueError("Missing reviewed execution label")
        labels[key] = node.text
    return labels


def relay_labels(locale):
    if locale not in LOCALES:
        raise ValueError("Unsupported observation locale")
    resources = Path(__file__).resolve().parents[2] / "phase1/overlay/app/src/main/res"
    tree = ET.parse(resources / LOCALES[locale] / "agentsetu_relay.xml")
    labels = {}
    for key in ("start", "stop"):
        node = tree.find(f"./string[@name='agentsetu_relay_{key}']")
        if node is None or not node.text:
            raise ValueError("Missing reviewed relay label")
        labels[key] = node.text
    return labels


def check_blocked_relay(tree, package, locale):
    """Observe the two controls in the same clean, owner-prepared screen only.
    This is not a STOP action, permission check, signed APK or device attestation.
    """
    if package != RELAY_PACKAGE or tree.tag != "hierarchy":
        raise ValueError("Unexpected relay variant or UI tree")
    if any(node.get("password") == "true" for node in tree.iter("node")):
        raise ValueError("Password surface; use only an empty synthetic fixture")
    labels = relay_labels(locale)
    parents = {child: parent for parent in tree.iter() for child in parent}

    def control(label):
        nodes = matching(tree, package, label)
        if len(nodes) != 1:
            raise ValueError("Expected exactly one relay control")
        node = nodes[0]
        bounds = re.fullmatch(r"\[([0-9]+),([0-9]+)\]\[([0-9]+),([0-9]+)\]", node.get("bounds", ""))
        if bounds is None:
            raise ValueError("Missing relay bounds")
        left, top, right, bottom = map(int, bounds.groups())
        if not (0 <= left < right <= 8192 and 0 <= top < bottom <= 8192):
            raise ValueError("Invalid relay bounds")
        enabled, disabled = False, False
        while node is not None:
            if node.tag == "node":
                if node.get("package") not in (None, package):
                    raise ValueError("Unexpected relay ancestor")
                enabled |= node.get("enabled") == "true"
                disabled |= node.get("enabled") == "false"
            node = parents.get(node)
        if not enabled and not disabled:
            raise ValueError("Unknown relay control state")
        return enabled and not disabled

    if control(labels["start"]) or not control(labels["stop"]):
        raise ValueError("Expected blocked start and enabled visible STOP")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("mode", choices=("navigate", "verify", "verify-blocked-relay"))
    parser.add_argument("package")
    parser.add_argument("dump", type=Path)
    parser.add_argument("--locale", choices=LOCALES, default="en")
    args = parser.parse_args()
    tree = read_tree(args.dump)
    if args.mode == "navigate":
        print(*launch_coordinates(tree, args.package))
    elif args.mode == "verify-blocked-relay":
        check_blocked_relay(tree, args.package, args.locale)
        print("Blocked start and enabled visible STOP observed in supplied UI tree; no action performed")
    else:
        check_execution_route(tree, args.package, args.locale)
        print("Execution navigation and live activation boundary observed")


if __name__ == "__main__":
    main()
