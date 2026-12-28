"""Takes the setup through its whole life: old MSI, replacing it, update, uninstall. Run by tools/installer.py test.

A stand-in is installed as SparkSetupPreview (/DPreview in spark.iss), so the Spark installed here is not touched. Its
Spark.exe is Windows' ping, which can be left running. Without WiX 3 the steps with the old MSI are left out.
"""
import os
import shutil
import subprocess
import sys
import time
import winreg
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

import hidden_desktop as desktop

ROOT = Path(__file__).resolve().parent.parent.parent
TOOLS = ROOT / "build" / "installer-tools"
WORK = ROOT / "build" / "setup-trial"
PAYLOAD = WORK / "payload"
OWN = "SparkSetupPreview"
LOCAL = Path(os.environ["LOCALAPPDATA"])
APP = LOCAL / "Programs" / OWN
DATA = LOCAL / "OldValencia" / OWN
MENU = Path(os.environ["APPDATA"], "Microsoft/Windows/Start Menu/Programs", OWN + ".lnk")
RUN = r"Software\Microsoft\Windows\CurrentVersion\Run"
UNINSTALL = r"Software\Microsoft\Windows\CurrentVersion\Uninstall"
SILENT = ["/VERYSILENT", "/SUPPRESSMSGBOXES", "/NORESTART"]
NO_WINDOW = 0x08000000

problems = []


def check(what, is_right):
    print(("ok    " if is_right else "FAIL  ") + what)
    if not is_right:
        problems.append(what)


def run(*command):
    return subprocess.run([str(part) for part in command], timeout=60, creationflags=NO_WINDOW).returncode


def until(condition, seconds=10):
    end = time.time() + seconds
    while not condition() and time.time() < end:
        time.sleep(0.1)
    return condition()


# Building the stand-ins


def make_payload():
    (PAYLOAD / "app").mkdir(parents=True)
    (PAYLOAD / "runtime").mkdir()
    shutil.copy(Path(os.environ["SystemRoot"], "System32", "PING.EXE"), PAYLOAD / "Spark.exe")
    (PAYLOAD / "runtime" / "release").write_text("runtime")
    library = PAYLOAD / "app" / "Spark-new.jar"
    library.write_text("library")
    # An odd second: rounding to two, as the MSIs did, shows.
    os.utime(library, (1798460927.449, 1798460927.449))


def make_setup(version):
    compiler = TOOLS / "inno-setup-7.1.1" / "ISCC.exe"
    subprocess.run([str(compiler), "/Qp", f"/DAppVersion={version}", f"/DNumericVersion={version}", f"/DPayload={PAYLOAD}",
                    "/DPayloadSize=1", f"/DWebViewSetup={TOOLS / 'webview2-setup.exe'}", "/DPreview", f"/O{WORK}",
                    f"/F{version}", str(ROOT / "src/installer/windows/spark.iss")], check=True)
    # As the build does it: a signature after the end of the program must not disturb the setup.
    with (WORK / f"{version}.exe").open("ab") as setup:
        setup.write(b"\nSPARK-SIGNATURE\nnot a real one\n")


def make_old_msi():
    wix = Path(os.environ.get("WIX", "missing"), "bin")
    if not (wix / "candle.exe").is_file():
        return None
    script, msi = Path(__file__).with_name("old_spark.wxs"), WORK / "old.msi"
    for command in ([wix / "candle.exe", "-nologo", "-arch", "x64", f"-dPayload={PAYLOAD}", "-out", WORK / "old.wixobj", script],
                    [wix / "light.exe", "-nologo", "-sval", "-out", msi, WORK / "old.wixobj"]):
        subprocess.run([str(part) for part in command], check=True, stdout=subprocess.DEVNULL)
    return msi


# Looking at Windows


def installed_versions():
    versions = []
    with winreg.OpenKey(winreg.HKEY_CURRENT_USER, UNINSTALL) as programs:
        for index in range(winreg.QueryInfoKey(programs)[0]):
            with winreg.OpenKey(programs, winreg.EnumKey(programs, index)) as program:
                try:
                    if winreg.QueryValueEx(program, "DisplayName")[0] == OWN:
                        versions.append(winreg.QueryValueEx(program, "DisplayVersion")[0])
                except FileNotFoundError:
                    continue  # a program without a name or version is not ours
    return versions


def auto_start(name):
    with winreg.OpenKey(winreg.HKEY_CURRENT_USER, RUN) as key:
        try:
            return winreg.QueryValueEx(key, name)[0]
        except FileNotFoundError:
            return None


def running(folder):
    return subprocess.Popen([str(folder / "Spark.exe"), "-t", "127.0.0.1"], stdout=subprocess.DEVNULL, creationflags=NO_WINDOW)


# The steps


def replace_msi(msi):
    run("msiexec", "/i", msi, "/qn")
    foreign = APP / "my photos.txt"
    foreign.write_text("mine")
    code = run(WORK / "0.4.4.exe", *SILENT)
    check("a user's file in the MSI's folder stops the setup", code != 0 and foreign.exists() and (APP / "app/Spark-0.4.3.jar").exists())
    foreign.unlink()

    two = [running(APP), running(APP)]
    code = run(WORK / "0.4.4.exe", *SILENT)
    check("the MSI is replaced", code == 0 and installed_versions() == ["0.4.4"] and not (APP / "app/Spark-0.4.3.jar").exists())
    check("both processes of the running Spark are closed", all(process.poll() is not None for process in two))


def update():
    (APP / "app" / "stale.jar").write_text("old")
    process = running(APP)
    code = run(WORK / "0.4.5.exe", *SILENT)
    check("a running Spark is closed and updated", code == 0 and installed_versions() == ["0.4.5"] and process.poll() is not None)
    check("libraries of the old version are gone", not (APP / "app/stale.jar").exists())
    check("the time of a library is kept for the AOT cache",
          int((APP / "app/Spark-new.jar").stat().st_mtime) == int((PAYLOAD / "app/Spark-new.jar").stat().st_mtime))
    check("Spark is in the start menu", MENU.exists())


def uninstall(real_auto_start):
    kept = APP / "mine.txt"
    kept.write_text("mine")
    DATA.mkdir(parents=True, exist_ok=True)
    (DATA / "settings").write_text("settings")
    with winreg.OpenKey(winreg.HKEY_CURRENT_USER, RUN, 0, winreg.KEY_SET_VALUE) as key:
        winreg.SetValueEx(key, OWN, 0, winreg.REG_SZ, f'"{APP}\\Spark.exe"')

    run(APP / "unins000.exe", *SILENT, "/REMOVEDATA=1")
    check("Spark is uninstalled", until(lambda: not (APP / "unins000.exe").exists() and not DATA.exists())
          and installed_versions() == [] and not MENU.exists())
    check("nothing but the user's file is left", [path.name for path in APP.rglob("*")] == [kept.name])
    check("only its own auto start entry is removed", auto_start(OWN) is None and auto_start("Spark") == real_auto_start)
    kept.unlink()
    APP.rmdir()


def press_through():
    started = []

    def start(*command):
        started.append(desktop.start(*command))
        return started[-1]

    try:
        setup = start(WORK / "0.4.4.exe")
        pressed = desktop.press("Spark Setup", "Install") and desktop.press("Spark Setup", "Finish")
        check("Install and Finish install it", pressed and desktop.ends(setup) and installed_versions() == ["0.4.4"])

        setup = start(WORK / "0.4.5.exe", "/UPDATE=1")
        check("an update started by Spark goes on by itself", desktop.ends(setup) and installed_versions() == ["0.4.5"])

        start(APP / "unins000.exe")
        pressed = desktop.press("Remove Spark", "Remove") and desktop.press("Remove Spark", "Close")
        check("Remove and Close remove it", pressed and until(lambda: not APP.exists()) and installed_versions() == [])
    finally:
        for program in started:
            desktop.end_tree(program)


def main():
    if APP.exists() or DATA.exists() or installed_versions():
        print(f"{OWN} is here already: uninstall it in Windows' settings, then look into {APP} and {DATA}")
        return 1

    shutil.rmtree(WORK, ignore_errors=True)
    make_payload()
    with ThreadPoolExecutor() as pool:
        msi = pool.submit(make_old_msi)
        list(pool.map(make_setup, ["0.4.4", "0.4.5"]))
    msi = msi.result()

    other_folder = WORK / "other"
    other_folder.mkdir()
    shutil.copy(PAYLOAD / "Spark.exe", other_folder)
    other = running(other_folder)
    real_auto_start = auto_start("Spark")
    try:
        if msi:
            replace_msi(msi)
        else:
            print("      WiX 3 is not installed: replacing an old MSI was not tried")
            run(WORK / "0.4.4.exe", *SILENT)
        update()
        uninstall(real_auto_start)
        check("another program named Spark.exe is left alone", other.poll() is None)
    finally:
        other.kill()

    desktop.enter()
    press_through()

    print(f"{len(problems)} problems" if problems else "All is well")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
