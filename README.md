# Split OTP Authentication

Split OTP is a Java 17 and Spring Boot application backed by MySQL. Sign-in requires a password and an eight-digit one-time code split into four SMS digits and four email digits. Successful verification opens a protected dashboard.

- [Get this branch](#get-this-branch)
- [Native prerequisites](#native-prerequisites)
- [Optional Docker quick start](#optional-docker-quick-start)
- [Build the JAR](#build-the-jar)
- [Prepare MySQL](#prepare-mysql)
- [Run locally in mock mode](#run-locally-in-mock-mode)
- [Create an account](#create-an-account)
- [Deploy with real SMS and email](#deploy-with-real-sms-and-email)
- [Run the tests](#run-the-tests)
- [Troubleshoot setup](#troubleshoot-setup)

## Get this branch

For a new checkout, use PowerShell or Ubuntu WSL:

```sh
git clone --branch signup-real-delivery https://github.com/Abhinav-Who/split-OTP.git
cd split-OTP
```

If you already cloned the repository, open that folder and run:

```sh
git status --short
git fetch origin
git switch --track origin/signup-real-delivery
```

If the branch already exists locally, run `git switch signup-real-delivery` followed by `git pull --ff-only`. Save local edits before switching if Git reports a conflict. Run the commands below from the folder containing `pom.xml`.

## Native prerequisites

| Environment | Install and run here |
| --- | --- |
| Ubuntu 24.04 in WSL | Open the Ubuntu terminal. Run the install commands below there, then use the WSL launch block. |
| Windows PowerShell | Install a [JDK 17](https://adoptium.net/temurin/releases/?version=17), [Maven](https://maven.apache.org/install.html) and [MySQL Community Server 8](https://dev.mysql.com/downloads/mysql/). Add their command directories to PATH, set `JAVA_HOME` to the JDK, then open a new PowerShell window. Use the Windows launch block. |

For Ubuntu 24.04 in WSL:

```bash
sudo apt update
sudo apt install git openjdk-17-jdk maven mysql-server openssl curl
sudo service mysql start
```

The native sequence is [Build the JAR](#build-the-jar), [Prepare MySQL](#prepare-mysql), [Run locally in mock mode](#run-locally-in-mock-mode), then [Create an account](#create-an-account). Keep Java and MySQL in the same environment. You can use Edge on Windows with either setup.

## Optional Docker quick start

1. Install and start [Docker Desktop](https://docs.docker.com/desktop/setup/install/windows-install/) with Linux containers. Use Windows PowerShell, or enable your distribution under **Settings → Resources → WSL Integration** to run the same commands inside WSL. Run `docker info` to confirm your terminal can reach Docker.
2. Open your checkout of the project and change to the folder containing `compose.yaml`.
3. Start the app and its database from that folder:

   ```sh
   docker compose up --build -d
   docker compose logs -f app
   ```

4. Wait for `Started SplitOtpApplication`. Open [http://127.0.0.1:3000/](http://127.0.0.1:3000/) in your Windows browser and follow [Create an account](#create-an-account). For a quick sign-in test, use the preconfigured `demo_user` account with password `split-otp-demo`.
5. Press **Ctrl+C** to exit the log view. Run `docker compose down` to stop the services. The local database volume persists across runs.

Compose builds and tests the app with Java 17 and Maven, starts MySQL, and configures mock delivery. The demo credentials and signing key are for local testing only. For a manual setup with an existing MySQL installation or a standalone JAR, follow the sections below.

If port 3000 is already in use, set `$env:SPLIT_OTP_PORT = '3001'` in PowerShell or run `export SPLIT_OTP_PORT=3001` in WSL before starting Compose, then open [http://127.0.0.1:3001/](http://127.0.0.1:3001/). If startup fails, run `docker compose ps -a` and `docker compose logs app db` from the project folder.

## Build the JAR

Build from the project folder. If you already have the JAR built from this branch, go to [Prepare MySQL](#prepare-mysql).

```sh
java -version
mvn -version
mvn clean package
```

Check that `mvn -version` reports JDK 17 and Maven 3.6.3 or newer. Wait for `BUILD SUCCESS`. A successful build creates `target/split-otp-authentication-1.0.0.jar` in the project folder. This is the runnable Spring Boot JAR.

In **IntelliJ IDEA**, open the folder containing `pom.xml` as a Maven project, set the project SDK to Java 17, and use **Maven → Lifecycle → clean**, then **package**. Run the JAR using one of the terminal instructions below. Maven's `deploy` goal publishes artifacts to a configured Maven repository and is unnecessary for running the web application.

## Prepare MySQL

Use MySQL 8.0 or 8.4. The simplest setup keeps Java and MySQL in the same environment.

| Where MySQL runs | Where to run Java | Where to open the app |
| --- | --- | --- |
| Inside WSL | Inside the same WSL distribution | Windows browser using localhost or the WSL IP |
| On Windows | In Windows PowerShell | Windows browser using localhost |
| On a Linux server | In a service on that server or with a reachable database | Browser using the deployment's HTTPS hostname |

Start the MySQL service. On a WSL distribution with MySQL installed, run `sudo service mysql start`. For MySQL installed on Windows, open **Services** and start the MySQL service. Open a MySQL administrator session on that same server, for example with `sudo mysql` inside WSL or `mysql -u root -p` where the MySQL client is in your PATH.

Create the database, a dedicated local application account, and its permissions:

```sql
CREATE DATABASE IF NOT EXISTS split_otp;
CREATE USER IF NOT EXISTS 'split_otp'@'localhost' IDENTIFIED BY RANDOM PASSWORD;
GRANT SELECT, INSERT, UPDATE, DELETE, CREATE, REFERENCES
    ON split_otp.* TO 'split_otp'@'localhost';
EXIT;
```

Copy the generated password to your password manager. If the account already exists, use its current password. If you lost it and the account is dedicated to this app, an administrator can reset it with `ALTER USER 'split_otp'@'localhost' IDENTIFIED BY RANDOM PASSWORD;`.

Exit the administrator session, then verify the credentials from the same environment where you will run Java:

```sh
mysql --protocol=TCP -h 127.0.0.1 -P 3306 -u split_otp -p -D split_otp -e "SELECT DATABASE();"
```

Type the **MySQL account password** when prompted. The result should show `split_otp`. The app creates its tables on startup. Its browser login is a separate account.

## Run locally in mock mode

Mock mode shows both code halves in the **Simulated delivery inbox** and sends no external messages. Keep the mock app on your machine. The launch blocks ask for the **MySQL app account password**. Choose your separate **browser password** later on the **Create account** page.

### WSL or Linux

Open the project folder containing `pom.xml`. For example, run `cd /mnt/d/split_otp/split-OTP` if that is where you cloned it. Paste the entire Bash block. It prompts for the MySQL app account password with input hidden. WSL users opening the page in Windows Edge can set `OPEN_FROM_WINDOWS=yes` if Windows localhost forwarding has failed before.

```bash
(
  OPEN_FROM_WINDOWS=no  # Set to yes to use the WSL IP from Windows.

  APP_ADDRESS=127.0.0.1
  if [[ "$OPEN_FROM_WINDOWS" == yes ]]; then
    APP_ADDRESS=$(hostname -I | awk '{print $1}')
    [[ -n "$APP_ADDRESS" ]] || { echo 'Could not find the WSL IP.' >&2; exit 1; }
  fi

  export SPRING_PROFILES_ACTIVE=mock
  export PORT=3000
  export DB_URL='jdbc:mysql://localhost:3306/split_otp?connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true'
  export DB_USERNAME=split_otp
  read -rsp 'MySQL password for split_otp: ' DB_PASSWORD || exit 1
  echo
  export DB_PASSWORD

  OTP_HMAC_KEY=${OTP_HMAC_KEY:-$(openssl rand -base64 32)}
  [[ -n "$OTP_HMAC_KEY" ]] || exit 1
  export OTP_HMAC_KEY
  echo "After startup, open http://$APP_ADDRESS:$PORT/"
  exec java -jar target/split-otp-authentication-1.0.0.jar --server.address="$APP_ADDRESS"
)
```

Install OpenSSL if `openssl rand` is unavailable. If you have the standalone JAR, replace `target/split-otp-authentication-1.0.0.jar` with its path.

### Windows PowerShell

Open PowerShell in the project folder. Run the following with MySQL running on Windows. If you built in IntelliJ, the JAR is in the same `target` folder.

```powershell
$env:SPRING_PROFILES_ACTIVE = 'mock'
$env:PORT = '3000'
$env:DB_URL = 'jdbc:mysql://localhost:3306/split_otp?connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true'
$env:DB_USERNAME = 'split_otp'
$env:DB_PASSWORD = [System.Net.NetworkCredential]::new('', (Read-Host 'MySQL password for split_otp' -AsSecureString)).Password

if (-not $env:OTP_HMAC_KEY) {
    $bytes = [byte[]]::new(32)
    $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
    $env:OTP_HMAC_KEY = [Convert]::ToBase64String($bytes)
}

Write-Host "After startup, open http://127.0.0.1:$env:PORT/"
java -jar .\target\split-otp-authentication-1.0.0.jar
```

If you set `OPEN_FROM_WINDOWS=yes` in WSL, use the printed WSL IP URL in Edge. If the default localhost URL fails, follow [Troubleshoot setup](#troubleshoot-setup).

Open the printed URL after the log says `Started SplitOtpApplication`. Leave that terminal open. Use **Ctrl+C** to stop Java. In PowerShell, close the launch terminal after stopping the app to clear its environment values.

## Create an account

1. On the sign-in page, choose **Create account**. Enter an unused username and a browser password of at least 12 characters and at most 72 UTF-8 bytes. For mock testing you can use `learn@example.test` and `+15550100000`.
2. Select **Review contact details**, confirm both destinations, then select **Send verification codes**.
3. Expand **Simulated delivery inbox** in mock mode. In real mode, check your phone and email. Enter each four-digit code in its matching field and choose **Verify and create account**.
4. Sign in with the username and browser password from step 1. Sign-in sends a fresh pair of codes. Enter that pair to reach the dashboard.

In mock mode, use the **Simulated delivery inbox**. In real mode, the server sends to the confirmed destinations through the configured SMTP and Twilio accounts. The browser keeps a pending registration for up to ten minutes. Each pair expires after two minutes and resends replace both halves. Contact details can be shared across accounts. Usernames are unique.

## Deploy with real SMS and email

A deployment runs the packaged JAR on a host with Java and access to MySQL. Build and test the JAR first, then copy it to the deployment host. The instructions below cover direct HTTPS on a Linux host managed with systemd. Supply provider credentials and destinations you are authorized to use.

### Prepare the host and database

- Use a dedicated OS service account and install the JAR at a stable path, such as `/opt/split-otp/split-otp-authentication-1.0.0.jar`.
- Use a dedicated MySQL account whose host matches the incoming application connection. If the database is remote, require TLS with certificate verification, for example `sslMode=VERIFY_IDENTITY` in the JDBC URL, and configure trust for the database's certificate issuer.
- The app initializes the schema by default. For a deployment where the runtime account should have only `SELECT`, `INSERT`, `UPDATE` and `DELETE`, apply [schema.sql](src/main/resources/schema.sql) as a database administrator, then set `SPRING_SQL_INIT_MODE=never`. The app still validates the schema on startup.
- Obtain a PKCS#12 keystore containing a certificate and private key valid for the hostname users will open. Give the service account read access to the keystore.
- Keep real-mode secrets in your service manager or secret store. Generate the HMAC key once with `openssl rand -base64 32` and keep it stable across restarts. Changing the key invalidates outstanding OTP challenges.

### Configure real mode

Create a root-owned, mode-`0600` environment file, such as `/etc/split-otp/app.env`. Replace the placeholder values with your own settings. The example assumes local MySQL and direct application TLS on port 8443.

```ini
SPRING_PROFILES_ACTIVE=real
PORT=8443
DB_URL="jdbc:mysql://localhost:3306/split_otp?connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true"
DB_USERNAME=split_otp
DB_PASSWORD="<MySQL account password>"
OTP_HMAC_KEY="<Base64-encoded 32-byte key>"

SMTP_HOST="<provider SMTP hostname>"
SMTP_PORT=587
SMTP_USERNAME="<SMTP username>"
SMTP_PASSWORD="<SMTP password>"
SMTP_FROM="<provider-verified sender address>"

TWILIO_ACCOUNT_SID="<Twilio account SID>"
TWILIO_AUTH_TOKEN="<Twilio auth token>"
TWILIO_FROM="<SMS-capable Twilio number in E.164 format>"

SERVER_SSL_ENABLED=true
SERVER_SSL_KEY_STORE=file:/etc/split-otp/server.p12
SERVER_SSL_KEY_STORE_TYPE=PKCS12
SERVER_SSL_KEY_STORE_PASSWORD="<keystore password>"
```

Self-service signup creates user accounts after verification. Keep provider credentials in the environment file. SMTP uses authenticated STARTTLS on port 587. In Twilio, check that your sender supports SMS, enable the destination country as needed, and complete any sender registration the country requires. [Twilio Messages API contract](https://github.com/twilio/twilio-oai/blob/main/spec/json/twilio_api_v2010.json)

### Start the service

After creating the unprivileged `splitotp` OS account and installing the files, create `/etc/systemd/system/split-otp.service`:

```ini
[Unit]
Description=Split OTP Authentication
Wants=network-online.target
After=network-online.target

[Service]
User=splitotp
Group=splitotp
WorkingDirectory=/opt/split-otp
EnvironmentFile=/etc/split-otp/app.env
ExecStart=/usr/bin/java -jar /opt/split-otp/split-otp-authentication-1.0.0.jar
Restart=on-failure

[Install]
WantedBy=multi-user.target
```

Adjust `ExecStart` if Java is installed elsewhere. Start the service and check its logs:

```sh
sudo systemctl daemon-reload
sudo systemctl enable --now split-otp
sudo systemctl status split-otp --no-pager
sudo journalctl -u split-otp -n 50 --no-pager
```

If you already use a TLS-terminating reverse proxy, configure HTTPS there and restrict backend access to that proxy. Forward the original scheme as HTTPS, have the proxy strip incoming forwarding headers and set its own trusted values, and configure Spring Boot to use them for the trusted proxy connection. The real profile requires a secure request and sets Secure and HttpOnly session cookies.

### Verify the deployment

1. Verify your SMTP sender and confirm that your Twilio sender can deliver to the destination country. Trial accounts can require recipient verification.
2. Open the deployed HTTPS URL, such as `https://otp.example.com:8443/`, and choose **Create account**. Use an email address and phone number you control for the first test.
3. Confirm that both messages arrive. Enter both code halves and then sign in with the new account. Sign-in sends a fresh pair.
4. Check application logs and both providers' delivery status if a message fails. A provider can accept a message and report a delivery failure later.

Keep the service single-instance. Pending signups and signup rate limits are held in memory and reset when the process restarts. Share both session storage and rate limits before scaling to multiple instances. The application limits OTP issuance per user, but has no separate password-attempt throttle. Configure that control at the trusted gateway before exposing the sign-in page publicly. Live delivery depends on your SMTP and Twilio accounts and must be checked on your deployment.

## Run the tests

Run the default unit and API suite from the directory containing `pom.xml`:

```sh
mvn clean verify
```

For database integration tests, create a separate MySQL schema named `split_otp_test` and give a test-only account the same schema-scoped permissions described above. In Bash:

```bash
(
  export MYSQL_TEST_URL='jdbc:mysql://localhost:3306/split_otp_test?connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true'
  export MYSQL_TEST_USERNAME=split_otp_test
  read -rsp 'MySQL test account password: ' MYSQL_TEST_PASSWORD || exit 1
  echo
  export MYSQL_TEST_PASSWORD
  mvn -Pmysql-it verify
)
```

The default suite runs without MySQL. Integration tests use the dedicated schema, and automated tests do not send live messages.

## Troubleshoot setup

| Symptom | What to check |
| --- | --- |
| Maven says there is no POM | Run Maven from the directory containing `pom.xml`. In WSL, `find /mnt/d/split_otp -maxdepth 4 -name pom.xml` locates it for the example workspace. |
| IntelliJ shows a deploy repository error | Run Maven **package**. If the log already shows Spring Boot repackaged the JAR, you can run it directly. |
| The app reports that port 3000 is in use | Change `PORT` to `3001` in your native launch block and use the printed URL. For Docker, set `SPLIT_OTP_PORT` as shown in the quick start. |
| WSL says `Unable to access jarfile` | Use `target/split-otp-authentication-1.0.0.jar` with a forward slash. Check that the file exists and your current directory is the project root. |
| MySQL error 1396 on `CREATE USER` | Check whether `'split_otp'@'localhost'` already exists and reuse it. |
| JDBC says `Connection refused` | Start MySQL and verify its host and port with the TCP client command in [Prepare MySQL](#prepare-mysql). Windows and WSL can have different localhost addresses. |
| MySQL says `using password: NO` | Start Java from the shell where you set `DB_PASSWORD`, or rerun the complete launch block and enter the database account password. |
| MySQL says `using password: YES` and `Access denied` | Test the same username, password, host, and port with the MySQL TCP client. If the client succeeds but Java fails, check whether `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, or `SPRING_DATASOURCE_PASSWORD` overrides the launcher settings. |
| Edge refuses `127.0.0.1:3000`, but the app started in WSL | In a second WSL tab, run `curl -I http://127.0.0.1:3000/`. If WSL returns HTTP 200, stop Java in the first tab and rerun the WSL launch block with `OPEN_FROM_WINDOWS=yes`. Open the printed WSL IP URL once startup completes. If the first curl also refuses the connection, check the launch terminal for a startup error. |
| Sign-in says invalid username or password | Use the username and browser password from **Create account**. If registration is still pending, finish both code halves first. For a local test with a forgotten password, you can create an account with another unused username. |
| **Create account** is missing | Check `git branch --show-current` for `signup-real-delivery`. Rebuild, stop the old Java process, and start the newly built JAR. |
| Real OTP arrives on only one channel | Check Twilio message status and SMTP delivery logs. Review the destinations and sender settings. Wait for the resend cooldown, then use the newest pair. |
| Real verification redirects to HTTPS or loses the session | Open the configured HTTPS hostname and port. For a reverse proxy, confirm the app sees the request as HTTPS and the browser accepts its Secure session cookie. |
| Real-mode startup reports missing SMTP or Twilio settings | Confirm that the service loads the correct environment file. Check the variable names and restart after editing the file. |

## Project documentation

- [Architecture](docs/architecture.md), [database design](docs/database-design.md), and [API contract](docs/api-contract.md)
- [Testing report and browser smoke procedure](docs/testing-report.md)
- [Seven-wave development log](docs/development-log.md) and [resume checkpoint](RESUME.md)
- [Original implementation prompt](docs/project-prompt.md)
