#!/usr/bin/env python3
"""Update the local F-Droid recipe's Builds entry without rebuilding anything.

Keeps AntiFeatures, descriptions, AutoUpdateMode and UpdateCheckData untouched.
F-Droid requires every Builds entry of an app to share the same applicationId,
so only the master release (`com.deelabs.untisplus`) goes in Builds; the dev
channel (`com.deelabs.untisplus.dev`) is recorded in MaintainerNotes.
"""
import argparse
import re
from pathlib import Path

RECIPE = Path(__file__).resolve().parent.parent / "fdroid" / "metadata" / "com.deelabs.untisplus.yml"

PREBUILD = """    prebuild:
      - sdkmanager "platforms;android-36" "build-tools;36.0.0"
      - export SOURCE_DATE_EPOCH=$(git log -1 --format=%ct)
      - printf '%s\\n' 'org.gradle.configuration-cache=false' >> gradle.properties
"""

DEV_NOTE_PREFIX = "Dev pre-release channel:"


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--master-version", required=True)
    ap.add_argument("--master-code", required=True)
    ap.add_argument("--master-commit", required=True)
    ap.add_argument("--dev-version", required=True)
    ap.add_argument("--dev-code", required=True)
    ap.add_argument("--dev-commit", required=True)
    args = ap.parse_args()

    text = RECIPE.read_text(encoding="utf-8")
    entry = (
        f"  - versionName: {args.master_version}\n"
        f"    versionCode: {args.master_code}\n"
        f"    commit: {args.master_commit}\n"
        f"    gradle:\n"
        f"      - yes\n"
        f"    output: app/build/outputs/apk/release/app-release-unsigned.apk\n"
        f"{PREBUILD}"
    ).rstrip("\n")
    builds = "Builds:\n" + entry + "\n\n"
    text, count = re.subn(
        r"^Builds:.*?(?=^[A-Za-z])", lambda _: builds, text, count=1, flags=re.M | re.S
    )
    if count != 1:
        raise SystemExit("Could not locate Builds block in F-Droid recipe")

    dev_note = (
        f"{DEV_NOTE_PREFIX} {args.dev_version} (versionCode {args.dev_code}, "
        f"package com.deelabs.untisplus.dev, commit {args.dev_commit}) is "
        "published as a GitHub pre-release; it cannot be an F-Droid Builds "
        "entry here because its applicationId differs from com.deelabs.untisplus."
    )
    indented_note = "  " + dev_note
    if DEV_NOTE_PREFIX in text:
        text = re.sub(
            rf"^\s*{re.escape(DEV_NOTE_PREFIX)}.*$",
            lambda _: indented_note,
            text,
            count=1,
            flags=re.M,
        )
    else:
        # Insert just before the blank line that ends the MaintainerNotes block.
        text, count = re.subn(
            r"(?<=NonFreeNet alone is sufficient\.\n)(\n)",
            lambda _: indented_note + "\n\n",
            text,
            count=1,
        )
        if count != 1:
            raise SystemExit("Could not locate MaintainerNotes block for dev note")

    text = re.sub(r"^CurrentVersion: .*$", f"CurrentVersion: {args.master_version}", text, count=1, flags=re.M)
    text = re.sub(r"^CurrentVersionCode: .*$", f"CurrentVersionCode: {args.master_code}", text, count=1, flags=re.M)
    RECIPE.write_text(text, encoding="utf-8")
    print(f"Updated {RECIPE} with {args.master_version} and dev note {args.dev_version}")


if __name__ == "__main__":
    main()
