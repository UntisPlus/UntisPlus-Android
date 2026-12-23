#!/usr/bin/env python3
"""Update the local F-Droid recipe's Builds entries without rebuilding anything.

Keeps AntiFeatures, descriptions, AutoUpdateMode and UpdateCheckData untouched.
Only the master (release) and dev (pre-release) build entries and CurrentVersion*
are refreshed from the latest green GitHub Actions build.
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


def build_entry(name: str, code: str, commit: str, gradle_task: str, output: str) -> str:
    return (
        f"  - versionName: {name}\n"
        f"    versionCode: {code}\n"
        f"    commit: {commit}\n"
        f"    gradle:\n"
        f"      - {gradle_task}\n"
        f"    output: {output}\n"
        f"{PREBUILD}"
    )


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
    entries = [
        build_entry(
            args.master_version, args.master_code, args.master_commit,
            "yes", "app/build/outputs/apk/release/app-release-unsigned.apk",
        ).rstrip("\n"),
        build_entry(
            args.dev_version, args.dev_code, args.dev_commit,
            "dev", "app/build/outputs/apk/dev/app-dev-unsigned.apk",
        ).rstrip("\n"),
    ]
    builds = "Builds:\n" + "\n\n".join(entries) + "\n\n"
    text, count = re.subn(
        r"^Builds:.*?(?=^[A-Za-z])", lambda _: builds, text, count=1, flags=re.M | re.S
    )
    if count != 1:
        raise SystemExit("Could not locate Builds block in F-Droid recipe")

    text = re.sub(r"^CurrentVersion: .*$", f"CurrentVersion: {args.master_version}", text, count=1, flags=re.M)
    text = re.sub(r"^CurrentVersionCode: .*$", f"CurrentVersionCode: {args.master_code}", text, count=1, flags=re.M)
    RECIPE.write_text(text, encoding="utf-8")
    print(f"Updated {RECIPE} with {args.master_version} and {args.dev_version}")


if __name__ == "__main__":
    main()
