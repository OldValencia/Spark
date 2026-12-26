# Project rules

Spark is a JavaFX desktop app (Java 25, Gradle, Windows first) that shows websites through WebView2.
Speak Russian with the author. Write code, comments, commit messages, documentation and user-facing
text in English. The local, uncommitted roadmap may remain in Russian.

## Hard rules

- **Git only on an explicit request.** Do not commit, push, branch, stash or tag on your own initiative. A commit
  request is not a push request. How to commit: [docs/conventions/commits.md](docs/conventions/commits.md).
- **No unasked changes.** Fix what was asked. Something else worth doing is named in the report, not done.
- **Do not guess.** If the cause or the requirement is unclear, add logging, ask, or both. After a second hypothesis
  that did not hold, instrument the suspects and hand over the log lines. Mark such code `TEMPORARY (reason)`
  and remove it once the cause is known.
- **Do not test the running app by hand** (launching Spark, clicking through it, taking screenshots). The author does
  that; run the automated tests instead. Tests run locally, not as a new CI job.
- Keep `next_steps.md` (including `docs/next_steps.md`) out of commits.

## Workflow

Plan (ask when the choice is the author's) → code → check → short report → stop.

- One compile per batch of edits, and one full test run at the end. After a few failures rerun those tests alone.
- Never report success on a failing build. Say which checks were not run.
- `py tools/finish_check.py` runs by itself at the end of an answer (the Stop hook); mend what it reports.
- The report is short: the result, the checks, open questions. When users will notice the change, add a release-note
  bullet, written by [docs/conventions/release-notes.md](docs/conventions/release-notes.md).

### Fixing a bug

1. Write a failing test first, by the steps of the bug, and see it fail for the bug's own reason.
2. Repair the cause. Look for other places with the same mistake and name them in the report.
3. Switch the repair off for a moment: the test must fail again. A test that passes without the repair proves nothing.

When no automated test can show the bug, say so and describe what the author should try by hand.

## Commands

Use the scripts first; they print only what needs attention. It is `py`, not `python`, on Windows.

```powershell
py tools/gradle.py compile              # main and test code
py tools/gradle.py test [Class ...]     # unit and regression tests, all or chosen
py tools/gradle.py native [Class ...]   # tests with real windows and WebView2
py tools/finish_check.py                # rules a script can check, over the changed files
py tools/check_versions.py              # newer library versions; before a release or on request
```

Report newer versions with what they give Spark, security fixes first. Update nothing without the author's word.

For exploration that takes more than two or three searches, use the `scout` agent and read yourself only what you are
about to edit.

## Java code style

- **Files stay readable for a person.** This matters more than any number. Readability comes from object-oriented
  design: clear abstractions, small classes with one responsibility, composition over inheritance. About 130–150
  lines is a guide, not a limit: a longer class that reads well is fine, and a short one that mixes concerns is not.
  Split by responsibility, never by line count, and never cram lines to look shorter.
- Use descriptive names, short methods, and blank lines between logical steps. Follow SOLID.
- Import classes instead of using fully qualified names in expressions, declarations or constructor calls. Use static
  imports only when they improve readability. A fully qualified name is acceptable only to resolve a collision.
- Always use braces for `if`, `else`, and loop bodies. Put each statement and variable declaration on its own line.
- Put annotations on separate lines above declarations, including Lombok annotations.
- Prefer `var` for local variables when type inference preserves the intended type. Use Java 25 syntax and APIs where
  they improve clarity.
- Prefer Lombok for boilerplate getters, setters, and constructors. Keep methods with validation, persistence, or
  lifecycle behavior explicit.
- Extract repeated logic into named methods or focused classes. Keep constructors and event handlers short; avoid
  deeply nested lambdas.
- Do not swallow failures. A failure is logged, handled or passed on; when it is ignored on purpose, a comment in the
  `catch` says why.
- Comments explain why, not what the line does.
- Code must remain correct after IntelliJ formatting. Do not rely on compact layout or formatter suppression.
- Preserve behavior during refactoring. Build and run relevant tests before reporting completion.
- Line ends are LF, except in `.bat` and `.cmd` files. A Python script on Windows writes with `newline="\n"`.
