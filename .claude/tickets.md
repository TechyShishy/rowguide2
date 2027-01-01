---
repo: TechyShishy/rowguide2
milestone: "2.1"
commands:
  test: "./gradlew testDebugUnitTest --tests <class>; instrumented: scripts/instrumented.sh -Pandroid.testInstrumentationRunnerArguments.class=<class>"
  heavy_guard: memguard
worktrees:
  ignore: ["docs/**", "*.md"]
  copy: [local.properties, app/google-services.json]
---

# Tickets

## The tracker is GitHub, not Gitea

The plugin's `gt`, `ci-status` and ticket pulse talk to Gitea and do not work here. Wherever the skills name them:

- Read, comment on and file tickets with `gh issue` (`-R TechyShishy/rowguide2`).
- Read CI with `gh run list` and `gh run view`. CI runs on `main` and pull requests, not on session branches.
- The spec gate, `/gitea-tickets:go`, and the `session-*` scripts work from git alone and are used as written.

The repository is public: every spec, comment and commit is readable by anyone. Write "user", not a name, and
show only made-up patterns, never purchased ones.

**Never close a ticket** and never use `Fixes #N`. The owner closes it, or says to, once the user has tried the
build. Where the skill says "comment with evidence, close", comment and leave it open.

## Labels

As in the Issues section of `CLAUDE.md`.

## Ticket kinds

The templates in `.github/ISSUE_TEMPLATE/`.

## Milestone

The user-facing release a change ships in. Its description holds the work order.

## Project rules

- Read the Test section of `CLAUDE.md`. A failing test is committed before the code that passes it.
- Commit messages end with `Refs #N`.
- Screen changes need an instrumented test on the `rowguide_tablet` emulator (port 5580) and a screenshot
  judged against the ticket's criteria. One emulator and one heavy job at a time, each behind `memguard &&`.
- Behavior changes update `docs/SPECIFICATION.md` in the same ticket.
- Never point a test at the live Firebase project. Do not tag: a `v*` tag releases to testers, and only the
  owner asks for that.
- Export `ANDROID_SERIAL=emulator-5580` in every call that installs, tests or uses adb: a physical device may be
  attached, and a command that names no device reaches it too.
- Disk is tight: remove a session worktree's `app/build` once its ticket has landed.
- The version name and code come from git, so a few build tests compare them with `git describe` and the commit
  count.
