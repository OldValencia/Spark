"""Builds the Windows installer and does what is needed with it.

    py tools/installer.py install   build Spark and install it here: closes Spark, keeps your data, opens the new one
    py tools/installer.py test      try the setup's windows and steps on a stand-in; your Spark is not touched
    py tools/installer.py release   build the installer and put it into a draft release on GitHub

The full output of the build is in build/last-gradle.log.
"""
import re
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
LOG = ROOT / "build" / "last-gradle.log"
REPOSITORY = "OldValencia/spark"


def gradle(*tasks):
    LOG.parent.mkdir(exist_ok=True)
    with LOG.open("w", encoding="utf-8") as log:
        code = subprocess.run([str(ROOT / "gradlew.bat"), *tasks, "--console=plain"], cwd=ROOT, stdout=log,
                              stderr=subprocess.STDOUT).returncode
    if code:
        print("\n".join(LOG.read_text(encoding="utf-8", errors="replace").strip().split("\n")[-25:]))
        sys.exit(code)


def version():
    return re.search(r"^app\.version=(\S+)", (ROOT / "gradle.properties").read_text(encoding="utf-8"), re.MULTILINE).group(1)


def build():
    print("Building the installer, about a minute. A Spark window opens for a moment: it trains the fast start.")
    gradle("createInstaller")
    name = "Spark-" + re.sub(r"(?<=\d)-.*", "", version())
    signed, unsigned = (ROOT / "build" / "installer" / f"{name}{suffix}.exe" for suffix in ("", "-unsigned"))
    has_key = (Path.home() / ".spark" / "release-key").is_file()
    installer = signed if has_key else unsigned
    print(f"{installer} ({installer.stat().st_size / 1e6:.0f} MB, {'signed' if has_key else 'not signed: no release key here'})")
    return installer, has_key


def install():
    installer, _ = build()
    # /UPDATE=1 replaces an installed Spark without questions; a first installation still asks for the folder.
    code = subprocess.run([str(installer), "/UPDATE=1"]).returncode
    print("Spark is installed." if code == 0 else f"Spark was not installed: the setup ended with {code}")
    return code


def test():
    gradle("innoSetup", "webViewSetup")
    return subprocess.run([sys.executable, str(ROOT / "tools" / "testing" / "setup_trial.py")]).returncode


def release():
    changes = subprocess.run(["git", "status", "--porcelain"], cwd=ROOT, capture_output=True, text=True, check=True).stdout
    if changes:
        print("Commit your changes first: the release would hold code that is in no commit.")
        return 1

    installer, signed = build()
    if not signed:
        print("Without the release key no installed Spark would take this installer.")
        return 1

    code = subprocess.run(["gh", "release", "create", version(), str(installer), "--repo", REPOSITORY, "--draft",
                           "--title", f"{version()} Release", "--notes", ""]).returncode
    if code == 0:
        print("This is a draft that only you see. Write its notes and press Publish release on GitHub.")
    return code


if __name__ == "__main__":
    commands = {"install": install, "test": test, "release": release}
    if len(sys.argv) != 2 or sys.argv[1] not in commands:
        print(__doc__)
        sys.exit(2)
    sys.exit(commands[sys.argv[1]]())
