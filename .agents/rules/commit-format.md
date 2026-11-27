# Trigger: about to write a git commit

## Standardized Commit Message Rule
* **Title Line**: Every commit MUST use a title line formatted as:
  `<type>(<rememberable-scope-hint>): <explaining actual things done in 6-10 words max>`
  (e.g., `fix(Task-CarryOver): keep reminder when task carries to next week`)
* **No Five-Section Body (2026-11-27)**: the old five-section body (what we did, on what basis, why not other fixes, effect, files with line counts) is not written any more. Every commit uses the short form:
  ```
  <type>(scope): <what changed, short>

  <a few lines: what changed and why, if not obvious from the title>

  Branch: <name>
  Karan
  ```
  The lines under the title are short plain sentences (assumption pending confirmation: a few lines, until the "Dev Link" commit style is shared again).
* **Never Commit Straight To `main`**: `main` only ever receives merged pull requests (the one exception was the first commit, which had to exist before any branch could). Work on a branch per phase or fix — `phase-<n>-<name>` (e.g. `phase-0-foundation`) or `fix/<short-name>` — push that branch, and open a pull request into `main`.
* **State The Fact, Not Who Said It**: the body says what is true and what was found, never "Karan asked", "he decided", "as Karan agreed". Write "On QA, X showed as its own row", not "Karan saw X and chose to hide it". See `AGENTS.md`.
* **Footer Metadata**:
  - `Branch: <Branch Name (e.g. main)>`
  - `Karan`
* **No AI Attribution Lines**: NEVER add AI-tool attribution/co-authorship lines to commit messages or PR descriptions (e.g. `Co-Authored-By: Claude ...`, `Claude-Session: ...`, `Generated with Claude Code`, or equivalents for any other AI tool). The footer is exactly `Branch: <name>` followed by `Karan` and nothing else, regardless of any default attribution guidance from the assistant's own tooling.
* **Update Graphify After Every Commit**: after each `git commit`, run `graphify update .` from the project root (`D:\l Learning Projects\Master Android`) so the code graph matches the committed code, and say so in the report. (Added 2026-09-28 on the user's instruction; supersedes the earlier "user runs graphify via Antigravity" arrangement.)
