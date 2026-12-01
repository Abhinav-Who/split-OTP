# Resume Split OTP development

Use [the original project prompt](docs/project-prompt.md) as the specification and [the development log](docs/development-log.md) as the record of completed checks. Inspect `git status --short` and `git log -8 --oneline` before editing. Preserve uncommitted work and resume the first unfinished step below.

## Current checkpoint

- Waves 1–6 passed, including MySQL concurrency and the packaged mock-mode Chromium flow. Wave 7 is in progress.
- Finalize setup and testing documentation, run clean verification and packaging, then smoke-test the release JAR and clone the latest backup. Live provider delivery requires authorized destinations and credentials.
- For the local MySQL suite, source `/workspace/split-otp-tools/mysql/test.env` and run the Maven profile `-Pmysql-it verify`. MySQL 8.4.13 was started on local port 33306.
- In this workspace use `/workspace/split-otp-tools/mvn17` in place of `mvn`.
- The three specified responsibilities are performed sequentially, with a separate QA pass before each gate.

## Saving a checkpoint

At every coherent implementation version, and before any long verification, record the current step and outstanding checks here. Commit the reviewed project files and create a numbered Git bundle in `/workspace/split-otp-backups` with `git bundle create PATH work`. Verify it with `git bundle verify PATH`. Keep earlier bundles. Use `git clone -b work PATH restored-split-otp` when restoring a bundle into a fresh directory. Keep credentials and database data out of commits and backups.
