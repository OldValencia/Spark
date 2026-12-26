# Release notes

Notes are written from what shipped: `git log --oneline master..HEAD` on the release branch, and the code where a
commit leaves a label unclear.

## What goes in

Only what a user of the installed app notices: something new, changed, faster or no longer broken.

- No class names, file names, tests, refactoring or fixes of problems that no user met.
- A fixed problem says what went wrong for the user, not why.
- A number only if it was measured, with what it was measured on.

## Form

- One bullet for each change, one to three sentences, present tense, "you" for the user.
- The largest change comes first.
- Controls and menu items exactly as Spark shows them, in bold: **Settings → Backup → Import…**
- Plain English without marketing words such as "powerful" or "seamless".

For example:

- The window keeps its size and place after Win + D; the hotkey brings a minimized Spark back instead of hiding it.
