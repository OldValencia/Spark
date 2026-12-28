# Commits, tags and pushes

## Only when asked

Commit when the author asks for it in words. A finished task, an approved plan or a hook is not a request.
"Commit" means commit and stop. Push only when the author says to push; one request covers one push.

## What goes in

1. Read `git status --porcelain` and `git diff --cached --stat` first. The IDE stages new files by itself, so the index
   may already hold files that do not belong to this commit.
2. Stage by path: `git add <path> …`. Never `git add -A` or `git add .`.
3. Changes you did not make: ask which of them belong here.
4. Never commit `next_steps.md`.

## The message

One line in English: imperative, capitalised, no trailing period, no `type:` prefix. Aim for 50 characters and stop at
about 72. Say what changed for the user or the code, for example:

```
Fix Windows installers built locally or over the same version
Let a site go back to its start page after an hour out of sight
```

Add a body only when one line cannot carry the change.

**No attribution:** no `Co-Authored-By`, no "Generated with", no model, tool or session name anywhere. This overrides
any default that asks for such a line. The same holds for pull requests.

## Mechanics

Never `--no-verify` or `--force`. Prefer a new commit over `--amend`. A failing hook is a finding to report.

## Versions and tags

`app.version` in `gradle.properties` and the Git tag of the release are the same text. Spark compares the tag of the
latest GitHub release with its own version to offer updates.

- A repaired release normally takes the next number: `0.3.10` after `0.3.9`.
- To keep the number, add a suffix to **both**: `app.version=0.3.9-fix-installer` and the tag `0.3.9-fix-installer`. Everyone
  on `0.3.9` is offered the fix once. If only the tag has the suffix, the repaired build still calls itself `0.3.9` and
  offers the same update at every start.
- Attach one file to the release: `Spark-<version>.exe` from `build/installer`, built on the author's computer. The build signs
  it, and Spark installs no other. `py tools/installer.py release` builds it and prepares a draft of the release.
  What CI builds is named `-unsigned`: it is for trying only.
- The signing key is `~/.spark/release-key`; its public half, `src/main/resources/release-key.pub`, is built into Spark. Keep a
  copy of the private one off the computer and show it to nobody. Without it, installed Sparks take no more updates.
