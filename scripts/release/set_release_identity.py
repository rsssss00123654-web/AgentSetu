"""Apply the reviewed release identity to an already materialized Android variant."""
import argparse
from pathlib import Path
import re

APP_PREFIX = "io.github.rsssss00123654_web.agentsetu"
VARIANTS = {
    "stable": ("mobiletest.mobileagent", "mobileagent", "AgentSetu Mobile Agent", "AgentSetu"),
    "core": ("mobiletest", "core", "AgentSetu Mobile Test", "AgentSetu Core"),
}


def set_release_identity(root, variant, code, name):
    if (not re.fullmatch(r"[1-9][0-9]{0,8}", code) or not 10000 < int(code) < 2100000000
            or not re.fullmatch(r"1\.0\.[1-9][0-9]{0,8}", name) or int(code) != 10000 + int(name.split(".")[-1])):
        raise ValueError("Unexpected release version")
    previous_id, package_id, previous_label, label = VARIANTS[variant]
    gradle = root / "app/build.gradle.kts"
    manifest = root / "app/src/main/AndroidManifest.xml"
    content = gradle.read_text()
    for old, new in (
        (f'applicationId = "{APP_PREFIX}.{previous_id}"', f'applicationId = "{APP_PREFIX}.{package_id}"'),
        ("versionCode = 1", "versionCode = " + code),
        ('versionName = "0.1.0-dev"', f'versionName = "{name}"'),
    ):
        if content.count(old) != 1:
            raise ValueError("Unexpected source build identity")
        content = content.replace(old, new)
    manifest_text = manifest.read_text()
    old = f'android:label="{previous_label}"'
    if old not in manifest_text:
        raise ValueError("Unexpected source manifest identity")
    gradle.write_text(content)
    # The accessibility service keeps its original distinct label.
    manifest.write_text(manifest_text.replace(old, f'android:label="{label}"', 1))


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("baseline", type=Path)
    parser.add_argument("variant", choices=VARIANTS)
    parser.add_argument("version_code")
    parser.add_argument("version_name")
    args = parser.parse_args()
    set_release_identity(args.baseline, args.variant, args.version_code, args.version_name)
