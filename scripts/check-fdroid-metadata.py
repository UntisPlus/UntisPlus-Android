#!/usr/bin/env python3
"""Guard the local F-Droid recipe and (optionally) fdroiddata against buildserver pitfalls.

Checks that mirror the exact conditions that caused F-Droid's buildserver to fail
`fdroid build --all --server --verbose` with:

    FDroidException: Found invalid versionCodes for some apps

On the buildserver, fdroidserver parses the appid:versionCode arguments given to
`fdroid build` with `int(vercode, 0)` (`version_code_string_to_int`). A versionCode
with a leading zero (e.g. `02000099`, which `fdroid fastlane import` can generate
from a `v2.0.0` tag) raises ValueError there, so the whole build fails before the
VM is even created. Keeping versionCode as a plain decimal int in metadata avoids
it.

Usage:
  python3 scripts/check-fdroid-metadata.py
  python3 scripts/check-fdroid-metadata.py --fdroiddata /path/to/fdroiddata

Reproducibility verification (local, no account access):
  mkdir -p /tmp/fdroid-repro/metadata
  cp fdroid/metadata/com.deelabs.untisplus.yml /tmp/fdroid-repro/metadata/
  (cd /tmp/fdroid-repro && git init -q && git config user.name t && git config user.email t@t && git add metadata && git commit -qm recipe)
  (cd /tmp/fdroid-repro && fdroid build --test --no-refresh --skip-scan com.deelabs.untisplus:<versionCode>)
  # Repeat in a second directory and compare sha256 of tmp/com.deelabs.untisplus_<versionCode>.apk
"""
import argparse
import re
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
LOCAL_RECIPE = ROOT / "fdroid" / "metadata" / "com.deelabs.untisplus.yml"
APP_ID = "com.deelabs.untisplus"
VERSION_FILE = ROOT / "fdroid" / "version.txt"
BUILD_GRADLE = ROOT / "app" / "build.gradle.kts"


def parse_simple_yaml(text: str) -> dict:
    """Parse top-level fields and Builds using PyYAML (installed with fdroidserver)."""
    import yaml
    return yaml.safe_load(text) or {}


def check_recipe(path: Path, strict_fdroiddata_format: bool) -> list[str]:
    errors: list[str] = []
    text = path.read_text(encoding="utf-8")
    data = parse_simple_yaml(text)

    builds = data.get("Builds") or []
    builds = [b for b in builds if isinstance(b, dict)]
    if not builds:
        errors.append(f"{path}: no Builds entries")
    codes = []
    for idx, b in enumerate(builds):
        name = b.get("versionName", "")
        raw = b.get("versionCode", "")
        codes.append(int(str(raw)) if str(raw).isdigit() else str(raw))
        # Exact reproduction of fdroidserver.common.version_code_string_to_int().
        try:
            code = int(str(raw).replace("_", ""), 0)
        except ValueError:
            errors.append(f"{path}: Builds[{idx}] versionCode {raw!r} is not parseable by fdroidserver's int(vercode, 0)")
            continue
        if str(raw) != str(code):
            errors.append(
                f"{path}: Builds[{idx}] versionCode {raw!r} is not plain decimal "
                f"(fdroidserver buildserver would reject it: Found invalid versionCodes)"
            )
        if not b.get("commit"):
            errors.append(f"{path}: Builds[{idx}] missing commit")
        if strict_fdroiddata_format and not b.get("subdir"):
            errors.append(f"{path}: Builds[{idx}] missing subdir: app")

    if len(codes) != len(set(codes)):
        errors.append(f"{path}: duplicate versionCodes {codes}")
    current = data.get("CurrentVersionCode", "")
    current_int = int(current) if str(current).isdigit() else str(current)
    if current and current_int not in codes:
        errors.append(f"{path}: CurrentVersionCode {current} not present in Builds {codes}")
    anti = data.get("AntiFeatures") or {}
    if "NonFreeNet" not in anti:
        errors.append(f"{path}: missing NonFreeNet AntiFeature")
    if "Tracking" in anti:
        errors.append(f"{path}: app-level Tracking AntiFeature must be per-build instead")

    # Reproducible build settings in our local recipe (fdroiddata itself gets
    # SOURCE_DATE_EPOCH from the buildserver, so only enforce for our recipe).
    if path == LOCAL_RECIPE:
        prebuilds = [b.get("prebuild") or [] for b in builds]
        for idx, cmds in enumerate(prebuilds):
            joined = "\n".join(str(c) for c in cmds)
            if "SOURCE_DATE_EPOCH" not in joined:
                errors.append(f"{path}: Builds[{idx}] missing SOURCE_DATE_EPOCH")
            if "org.gradle.configuration-cache=false" not in joined:
                errors.append(f"{path}: Builds[{idx}] missing configuration-cache=false")
        gradle = BUILD_GRADLE.read_text(encoding="utf-8")
        for setting in ("isPreserveFileTimestamps = false", "isReproducibleFileOrder = true"):
            if setting not in gradle:
                errors.append(f"{BUILD_GRADLE}: missing reproducible archive setting {setting!r}")
    return errors


def check_local_sync() -> list[str]:
    errors: list[str] = []
    text = BUILD_GRADLE.read_text(encoding="utf-8")
    m = re.search(r'versionNameValue\s*=\s*"v(\d+)\.(\d+)\.(\d+)"', text)
    if not m:
        return [f"{BUILD_GRADLE}: could not read versionNameValue"]
    expected_code = int(m.group(1)) * 1_000_000 + int(m.group(2)) * 10_000 + int(m.group(3)) * 100 + 99
    expected_name = "v" + ".".join(m.groups())
    vt = dict(
        line.split("=", 1) for line in VERSION_FILE.read_text(encoding="utf-8").splitlines() if "=" in line
    )
    if vt.get("versionName") != expected_name or vt.get("versionCode") != str(expected_code):
        errors.append(
            f"{VERSION_FILE}: got {vt}, expected versionName={expected_name}, versionCode={expected_code}"
        )
    local_data = parse_simple_yaml(LOCAL_RECIPE.read_text(encoding="utf-8"))
    if local_data.get("CurrentVersion") != expected_name or int(local_data.get("CurrentVersionCode", -1)) != expected_code:
        errors.append(f"{LOCAL_RECIPE}: CurrentVersion/Code out of sync with {expected_name}/{expected_code}")
    if expected_code not in [int(b.get("versionCode", -1)) for b in (local_data.get("Builds") or []) if isinstance(b, dict)]:
        errors.append(f"{LOCAL_RECIPE}: Builds missing current versionCode {expected_code}")
    return errors


def main() -> int:
    ap = argparse.ArgumentParser()
    ap.add_argument("--fdroiddata", type=Path, help="optional fdroiddata checkout to check too")
    args = ap.parse_args()

    errors = check_recipe(LOCAL_RECIPE, strict_fdroiddata_format=False) + check_local_sync()
    if args.fdroiddata:
        fdroid_recipe = args.fdroiddata / "metadata" / f"{APP_ID}.yml"
        errors += check_recipe(fdroid_recipe, strict_fdroiddata_format=True)

    if errors:
        for e in errors:
            print("ERROR:", e)
        return 1
    print("F-Droid metadata OK (versionCode parseable, in sync, NonFreeNet present)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
