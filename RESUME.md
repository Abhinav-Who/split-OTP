# Resume Split OTP development

Read [the original project prompt](docs/project-prompt.md) for the specification and [the development log](docs/development-log.md) for completed work. Check `git status --short` and `git log -8 --oneline` before editing. Preserve any work already in the checkout and continue from the first unfinished step below.

## Current checkpoint

- The GitHub-connected checkout is `/workspace/split-otp-github` on branch `work`. The earlier SHA-1 checkout and bundles remain available for restoring the original history.
- A follow-up fix isolated automated tests from runtime demo credentials and profile selection. All 49 tests passed with a partial demo configuration and the real profile set in the shell.
- The README now covers WSL, PowerShell, IntelliJ, MySQL troubleshooting and Linux deployment. The Bash mock launch and real-profile HTTPS startup were checked with the packaged JAR.
- Release 1.0.0 completed all seven development waves. Backend, integration and QA responsibilities were performed sequentially.
- `mvn clean verify`, `mvn -Pmysql-it verify` and `mvn clean package` passed on Java 17. The suite contains 38 default and 11 MySQL tests. The packaged mock sign-in was verified in Chromium.
- Live SMTP and Twilio delivery is the only pending validation. It requires provider credentials and authorized destinations. If supplied, continue from the real-mode section of [README.md](README.md) and update the testing report with the actual result.
- In this workspace use `/workspace/split-otp-tools/mvn17` in place of `mvn`. For the local MySQL suite, source `/workspace/split-otp-tools/mysql/test.env` before using the Maven profile. The workspace MySQL process uses local port 33306. A restored source bundle can also be built with any MySQL instance configured as shown in the README.

## Save or restore a checkpoint

Every version saved during development has a numbered, full-history Git bundle in `/workspace/split-otp-backups`. The latest one is `18-run-and-deploy-guide.bundle`. Restore it in a new directory using the following command. Change the bundle path if you downloaded it elsewhere.

```sh
git clone -b work /workspace/split-otp-backups/18-run-and-deploy-guide.bundle restored-split-otp
```

At each new implementation version, and before any long verification, update this file with the current step and outstanding checks. Commit the reviewed project files, create a new numbered bundle with `git bundle create BACKUP_PATH work`, and verify it with `git bundle verify BACKUP_PATH`. Keep previous bundles. Store credentials and database data separately.
