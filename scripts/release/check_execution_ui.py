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


def check_execution_route(tree, package):
    if len(matching(tree, package, "Execution mode")) != 1:
        raise ValueError("Execution screen did not open")
    links = matching(tree, package, CHAT_BUTTON)
    if len(links) != 1:
        raise ValueError("Expected one live chat entry")
    parents = {child: parent for parent in tree.iter() for child in parent}
    node = links[0]
    while node is not None and node.get("enabled") != "false":
        node = parents.get(node)
    if node is None:
        raise ValueError("Live chat must require explicit activation")
    advisory = matching(tree, package, "Automatic advisory loop")
    mobile = matching(tree, package, "Open Mobile Agent")
    for node in advisory + mobile:
        if node.get("enabled") != "false":
            parent = parents.get(node)
            while parent is not None and parent.get("enabled") != "false":
                parent = parents.get(parent)
            if parent is None:
                raise ValueError("A live advisory or mobile route is enabled before activation")
    stable = package.endswith(".mobileagent")
    if stable:
        if len(matching(tree, package, TERMUX_TITLE)) != 1:
            raise ValueError("Mobile route missing")
    elif matching(tree, package, TERMUX_TITLE) or len(matching(tree, package, CORE_DISCLOSURE)) != 1:
        raise ValueError("Unexpected permission route in Core")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("mode", choices=("navigate", "verify"))
    parser.add_argument("package")
    parser.add_argument("dump", type=Path)
    args = parser.parse_args()
    tree = read_tree(args.dump)
    if args.mode == "navigate":
        print(*launch_coordinates(tree, args.package))
    else:
        check_execution_route(tree, args.package)
        print("Execution navigation and live activation boundary observed")


if __name__ == "__main__":
    main()
