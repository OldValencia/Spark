"""Runs Gradle and prints only what needs attention.

    py tools/gradle.py compile              main and test code
    py tools/gradle.py test [Class ...]     unit and regression tests
    py tools/gradle.py native [Class ...]   tests with real windows and WebView2

A class may be given as Class or Class.method. The full output is in build/last-gradle.log.
"""
import os
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ElementTree
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
LOG = ROOT / "build" / "last-gradle.log"
TASKS = {"compile": "compileTestJava", "test": "test", "native": "nativeTest"}


def report_tests(task, since):
    total = skipped = 0
    for file in (ROOT / "build" / "test-results" / task).glob("*.xml"):
        if file.stat().st_mtime < since:
            continue
        suite = ElementTree.parse(file).getroot()
        total += int(suite.get("tests"))
        skipped += int(suite.get("skipped"))
        for case in suite.iter("testcase"):
            for failure in [*case.findall("failure"), *case.findall("error")]:
                print(f"FAILED {case.get('classname').split('.')[-1]}.{case.get('name')}")
                lines = (failure.text or "").strip().split("\n")
                own = [line for line in lines[1:] if "to.sparkapp" in line][:3]
                print("\n".join(["  " + line.strip() for line in [lines[0], *own]]))
    print(f"{total} tests, {skipped} skipped" if total else "The tests were up to date and did not run again.")


def main():
    if len(sys.argv) < 2 or sys.argv[1] not in TASKS:
        print(__doc__)
        return 2

    task = TASKS[sys.argv[1]]
    command = [str(ROOT / ("gradlew.bat" if os.name == "nt" else "gradlew")), task, "--console=plain"]
    for name in sys.argv[2:]:
        command += ["--tests", f"*{name}"]

    started = time.time()
    LOG.parent.mkdir(exist_ok=True)
    with LOG.open("w", encoding="utf-8") as log:
        code = subprocess.run(command, cwd=ROOT, stdout=log, stderr=subprocess.STDOUT).returncode

    output = LOG.read_text(encoding="utf-8", errors="replace")
    errors = list(dict.fromkeys(re.findall(r"^\s*(\S.*\.java:\d+: error: .*)$", output, re.MULTILINE)))
    print("\n".join(errors[:30]))
    if task != "compileTestJava" and not errors:
        report_tests(task, started - 1)
    if code and not errors and "There were failing tests" not in output:
        print("\n".join(output.strip().split("\n")[-25:]))
    print(f"{'FAILED' if code else 'OK'} in {time.time() - started:.0f} s; full output: {LOG.relative_to(ROOT)}")
    return code


if __name__ == "__main__":
    sys.exit(main())
