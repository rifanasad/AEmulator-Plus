#!/usr/bin/env python3
"""Write a short JUnit/APK summary to the GitHub Actions step summary.

Used by .github/workflows/android-ci.yml. Missing files are not an error: the
step also runs when the Gradle task failed before producing a report.
"""
from __future__ import annotations

import glob
import os
import xml.etree.ElementTree as ET


def junit_summary() -> str:
    files = sorted(glob.glob("app/build/test-results/testReleaseUnitTest/*.xml"))
    tests = failures = errors = skipped = 0
    for path in files:
        try:
            root = ET.parse(path).getroot()
        except ET.ParseError:
            continue
        tests += int(root.get("tests", 0))
        failures += int(root.get("failures", 0))
        errors += int(root.get("errors", 0))
        skipped += int(root.get("skipped", 0))
    if not files:
        return "### JVM unit tests\n\nNo JUnit XML was produced.\n"
    status = "passed" if failures == 0 and errors == 0 else "failed"
    return (
        "### JVM unit tests\n\n"
        f"**{status}**: {tests} tests in {len(files)} classes, "
        f"{failures} failures, {errors} errors, {skipped} skipped.\n"
    )


def apk_summary() -> str:
    rows = []
    for kind in ("debug", "release"):
        for path in sorted(glob.glob(f"app/build/outputs/apk/{kind}/*.apk")):
            mb = os.path.getsize(path) / (1024 * 1024)
            rows.append(f"| {kind} | `{os.path.basename(path)}` | {mb:.1f} MB |")
    if not rows:
        return "### APKs\n\nNo APK was produced.\n"
    return "### APKs\n\n| Variant | File | Size |\n|---|---|---|\n" + "\n".join(rows) + "\n"


def main() -> None:
    summary = "\n".join(part for part in (junit_summary(), apk_summary()) if part)
    target = os.environ.get("GITHUB_STEP_SUMMARY")
    if target:
        with open(target, "a", encoding="utf-8") as fh:
            fh.write(summary)
    else:
        print(summary)


if __name__ == "__main__":
    main()
