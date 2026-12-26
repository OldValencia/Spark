"""Checks the changed files against the project rules a script can judge.

    py tools/finish_check.py

Reported as problems (exit code 1):
  - diagnostics marked TEMPORARY, an empty catch block without a comment, printStackTrace(), and an if, else or
    loop without braces, among the added lines;
  - fully qualified names and unused imports, in every changed Java file;
  - CRLF line ends in files that need LF.
Only listed: deleted files, and Java files long enough to look at again.

With --hook it is Claude Code's Stop hook (.claude/settings.json): silent when clean; otherwise the problems go back
once, through exit code 2, before the answer counts as finished.
"""
import json
import re
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
TEXT = {".java", ".gradle", ".properties", ".xml", ".json", ".css", ".js", ".mjs", ".md", ".py", ".yml", ".ps1"}
MARKER = "TEMPORARY" + " ("  # split, so that this file does not find itself
LONG = 200  # a hint to look, not a limit
QUALIFIED = re.compile(r"\b(?:java|javax|javafx|com|org|to\.sparkapp)(?:\.[a-z_]\w*)+\.[A-Z]\w*")
NO_BRACES = re.compile(r"^\s*(?:\} )?(?:(?:else )?if|for|while) ?\(.*\)\s+[^\s{&|?:.+\-*/].*;\s*$|^\s*(?:\} )?else\s+(?!if\b)[^\s{].*;\s*$")
EMPTY_CATCH = re.compile(r"catch \([^)]*\) \{\s*\}")
NOT_CODE = re.compile(r'"""[\s\S]*?"""|"(?:\\.|[^"\\\n])*"|\'(?:\\.|[^\'\\\n])+\'|//[^\n]*|/\*[\s\S]*?\*/')


def git(*args):
    result = subprocess.run(["git", *args], cwd=ROOT, capture_output=True, text=True, encoding="utf-8", check=True)
    return result.stdout


def without_text(code):
    """The code with strings and comments blanked, on the same lines."""
    return NOT_CODE.sub(lambda match: re.sub(r"[^\n]", " ", match.group()), code)


def changed_files():
    changed, deleted = [], []
    entries = iter(git("status", "--porcelain", "-z", "--untracked-files=all").split("\0"))
    for entry in entries:
        if not entry:
            continue
        state, path = entry[:2], entry[3:]
        if "R" in state:
            next(entries)  # the old name
        (changed if (ROOT / path).is_file() else deleted).append(path)
    return changed, deleted


def added_lines(path):
    """Numbers of the lines the working copy adds to HEAD; every line of a new file."""
    diff = git("diff", "HEAD", "--unified=0", "--ignore-space-at-eol", "--", path)
    if not diff:
        tracked = git("ls-files", "--", path)
        return set() if tracked else None
    lines = set()
    for start, count in re.findall(r"^@@ -\S+ \+(\d+)(?:,(\d+))? @@", diff, re.MULTILINE):
        lines.update(range(int(start), int(start) + int(count or 1)))
    return lines


def java_problems(code, is_added):
    bare = without_text(code)
    for number, line in enumerate(bare.split("\n"), start=1):
        if line.startswith(("import ", "package ")):
            continue
        if QUALIFIED.search(line):
            yield number, "fully qualified name; import it"
        if is_added(number) and NO_BRACES.match(line):
            yield number, "no braces"
        if is_added(number) and "printStackTrace()" in line:
            yield number, "printStackTrace(); log it"
    for match in EMPTY_CATCH.finditer(code):
        number = code.count("\n", 0, match.start()) + 1
        if is_added(number):
            yield number, "swallowed failure; handle it, log it or say why not"
    # Javadoc links count as a use, so names are looked up in the full text.
    body = re.sub(r"^import .*$", "", code, flags=re.MULTILINE)
    for match in re.finditer(r"^import (?:static )?[\w.]+\.(\w+);", code, re.MULTILINE):
        if not re.search(rf"\b{match.group(1)}\b", body):
            yield code.count("\n", 0, match.start()) + 1, "unused import"


def check(path):
    file = ROOT / path
    if file.suffix not in TEXT:
        return
    raw = file.read_bytes()
    if b"\r\n" in raw:
        yield f"{path}: CRLF line ends"
    code = raw.decode("utf-8", errors="replace").replace("\r\n", "\n")
    added = added_lines(path)

    def is_added(number):
        return added is None or number in added

    for number, line in enumerate(code.split("\n"), start=1):
        if MARKER in line and file.suffix != ".md" and is_added(number):
            yield f"{path}:{number}: temporary diagnostics"
    if file.suffix == ".java":
        for number, problem in java_problems(code, is_added):
            yield f"{path}:{number}: {problem}"


def main():
    hook = "--hook" in sys.argv
    if hook and json.load(sys.stdin).get("stop_hook_active"):
        return 0  # already sent back once

    changed, deleted = changed_files()
    problems = [problem for path in changed for problem in check(path)]

    if hook:
        if problems:
            print("tools/finish_check.py found:\n" + "\n".join(problems), file=sys.stderr)
        return 2 if problems else 0

    print("\n".join(problems) or "No problems.")
    if deleted:
        print("Deleted: " + ", ".join(deleted))
    lengths = [(len((ROOT / path).read_bytes().splitlines()), path) for path in changed if path.endswith(".java")]
    for length, path in sorted(lengths, reverse=True):
        if length > LONG:
            print(f"Long, does it still read well? {length} {path}")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
