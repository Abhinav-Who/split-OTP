# Resume Split OTP development

Use [the original project prompt](docs/project-prompt.md) as the specification and [the development log](docs/development-log.md) as the record of completed checks. Inspect `git status --short` and `git log -8 --oneline` before editing. Preserve uncommitted work and resume the first unfinished step below.

## Current checkpoint

- Wave 1 passed `mvn clean verify` with Java 17. Wave 2 is in progress.
- Wave 2 source and tests are implemented. Run `mvn clean verify` and `mvn -Pmysql-it verify` on the dedicated MySQL test schema. Record the Wave 2 gate before starting Wave 3. MySQL setup is in progress.
- In this workspace use `/workspace/split-otp-tools/mvn17` in place of `mvn`.
- The three specified responsibilities are performed sequentially, with a separate QA pass before each gate.

## Saving a checkpoint

At every coherent implementation version, and before any long verification, record the current step and outstanding checks here. Commit the reviewed project files and create a numbered Git bundle in `/workspace/split-otp-backups` with `git bundle create PATH work`. Verify it with `git bundle verify PATH`. Keep earlier bundles. Use `git clone -b work PATH restored-split-otp` when restoring a bundle into a fresh directory. Keep credentials and database data out of commits and backups.
