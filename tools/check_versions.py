"""Lists the libraries of build.gradle, and Gradle itself, that have a newer stable version. Changes nothing.

    py tools/check_versions.py
"""
import json
import re
import sys
import urllib.request
import xml.etree.ElementTree as ElementTree
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
UNSTABLE = re.compile(r"alpha|beta|rc|-m\d|snapshot|-ea|\+", re.IGNORECASE)


def fetch(address):
    with urllib.request.urlopen(address, timeout=20) as response:
        return response.read()


def numbers(version):
    return [int(part) for part in re.findall(r"\d+", version)]


def newest(library):
    group, name = library
    address = f"https://repo.maven.apache.org/maven2/{group.replace('.', '/')}/{name}/maven-metadata.xml"
    versions = [entry.text for entry in ElementTree.fromstring(fetch(address)).iter("version")]
    return max((version for version in versions if not UNSTABLE.search(version)), key=numbers)


def newest_gradle(_):
    return json.loads(fetch("https://services.gradle.org/versions/current"))["version"]


def used_versions():
    script = (ROOT / "build.gradle").read_text(encoding="utf-8")
    variables = dict(re.findall(r"^def (\w+) = '([\d.]+)'$", script, re.MULTILINE))
    for group, name, version in re.findall(r"""['"]([\w.-]+):([\w.-]+):([\w.$-]+)['"]""", script):
        yield (group, name), variables.get(version.lstrip("$"), version), newest
    yield ("org.openjfx", "javafx-controls"), re.search(r'version = "([\d.]+)"', script).group(1), newest
    wrapper = (ROOT / "gradle/wrapper/gradle-wrapper.properties").read_text(encoding="utf-8")
    yield ("gradle", "gradle"), re.search(r"gradle-([\d.]+)-", wrapper).group(1), newest_gradle


def look_up(entry):
    library, used, source = entry
    try:
        return library, used, source(library), None
    except Exception as failure:  # one library without an answer must not hide the others
        return library, used, None, failure


def main():
    with ThreadPoolExecutor(8) as pool:
        results = list(pool.map(look_up, dict.fromkeys(used_versions())))
    failed = False
    for (group, name), used, latest, failure in results:
        if failure:
            failed = True
            print(f"{group}:{name} {used}: could not be checked ({failure})")
        elif numbers(latest) > numbers(used):
            print(f"{group}:{name} {used} -> {latest}")
    print(f"{len(results)} checked.")
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main())
