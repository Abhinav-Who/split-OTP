# Split OTP Authentication

Split OTP is a Java 17 and Spring Boot application backed by MySQL. Sign-in requires a password and an eight-digit one-time code split into four SMS digits and four email digits. Successful verification opens a protected dashboard.

- [Build the JAR](#build-the-jar)
- [Prepare MySQL](#prepare-mysql)
- [Run locally in mock mode](#run-locally-in-mock-mode)
- [Deploy with real SMS and email](#deploy-with-real-sms-and-email)
- [Run the tests](#run-the-tests)
- [Troubleshoot setup](#troubleshoot-setup)

## Build the JAR

Install a Java 17 JDK and Maven 3.6.3 or newer. If you already have the runnable JAR, go to [Prepare MySQL](#prepare-mysql). To build from source, clone the `work` branch or extract the source ZIP and open the folder containing `pom.xml`.

```sh
git clone --branch work https://github.com/Abhinav-Who/split-OTP.git
cd split-OTP
java -version
mvn -version
mvn clean package
```

A successful build creates `target/split-otp-authentication-1.0.0.jar` in the project folder. This is the runnable Spring Boot JAR.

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
```

Copy the generated password to your password manager. If the account already exists, use its current password. If you lost it and the account is dedicated to this app, an administrator can reset it with `ALTER USER 'split_otp'@'localhost' IDENTIFIED BY RANDOM PASSWORD;`.

Exit the administrator session, then verify the credentials from the same environment where you will run Java:

```sh
mysql --protocol=TCP -h 127.0.0.1 -P 3306 -u split_otp -p -D split_otp -e "SELECT DATABASE();"
```

Type the **MySQL account password** when prompted. The result should show `split_otp`. The app creates its tables on startup. Its browser login is a separate account.

## Run locally in mock mode

Mock mode sends no external messages. It displays both OTP portions in the **Simulated delivery inbox** after the password step. Keep the mock server local to your machine.

On the first run, use a demo sign-in password of at least 12 characters and at most 72 UTF-8 bytes. The example username is `demo_user`. On later runs, use the demo account's original password in the browser. Startup provisioning creates the account only when the configured username is absent.

### WSL or Linux

Open the project folder containing `pom.xml`. For example, run `cd /mnt/d/split_otp/split-OTP` if that is where you cloned it. Paste the entire Bash block. It prompts for the MySQL password first, then for the browser login password. Password entry is hidden. WSL users opening the page in Windows Edge can set `OPEN_FROM_WINDOWS=yes` if Windows localhost forwarding has failed before.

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
  export DEMO_USERNAME=demo_user
  export DEMO_EMAIL=demo@example.test
  export DEMO_PHONE=+15550100000
  read -rsp 'Demo login password: ' DEMO_PASSWORD || exit 1
  echo
  export DEMO_PASSWORD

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

$env:DEMO_USERNAME = 'demo_user'
$env:DEMO_EMAIL = 'demo@example.test'
$env:DEMO_PHONE = '+15550100000'
$env:DEMO_PASSWORD = [System.Net.NetworkCredential]::new('', (Read-Host 'Demo login password' -AsSecureString)).Password

java -jar .\target\split-otp-authentication-1.0.0.jar
```

Environment variables set in PowerShell or WSL are scoped to the shell that launches Java. Enter the passwords again after opening a new terminal.

### Try the sign-in flow

1. Wait for `Started SplitOtpApplication` and leave the terminal open.
2. Open [http://127.0.0.1:3000/](http://127.0.0.1:3000/), or the printed WSL IP URL if you chose that option.
3. Sign in as `demo_user` with the **demo login password**. Expand **Simulated delivery inbox** on the verification screen.
4. Enter the four digits from each channel and choose **Verify and sign in**. The protected dashboard should show your username.
5. Choose **Sign out**. Use **Ctrl+C** in the Java terminal when you want to stop the app.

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

DEMO_USERNAME=demo_user
DEMO_PASSWORD="<initial sign-in password>"
DEMO_EMAIL="<authorized recipient email>"
DEMO_PHONE="<authorized recipient number in E.164 format>"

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

Spring Boot provisions the sign-in account at first startup when all three `DEMO_PASSWORD`, `DEMO_EMAIL`, and `DEMO_PHONE` values are supplied. Once it exists, remove all three provisioning values from the environment file if the account is managed in MySQL. The stored destinations govern delivery. Use authorized recipients and provider-verified sender identities. SMTP uses authenticated STARTTLS. [Twilio Messages API contract](https://github.com/twilio/twilio-oai/blob/main/spec/json/twilio_api_v2010.json)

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

1. Open your configured HTTPS hostname and port, for example `https://otp.example.com:8443/`.
2. Sign in with the provisioned account. Confirm that the SMS half and email half reach their authorized destinations. The simulated inbox is available only in mock mode.
3. Submit both portions and confirm that the dashboard opens. Sign out and confirm that protected access requires sign-in again.
4. Check application logs and both providers' delivery status if a real message fails. A provider accepting a submission can still report a delivery failure later.

Keep the service single-instance unless you add shared HTTP session storage. The application limits OTP issuance per user, but has no separate password-attempt throttle. Configure that control at the trusted gateway before exposing the sign-in page publicly. Live delivery depends on your SMTP and Twilio accounts and must be checked on your deployment.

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
| WSL says `Unable to access jarfile` | Use `target/split-otp-authentication-1.0.0.jar` with a forward slash. Check that the file exists and your current directory is the project root. |
| MySQL error 1396 on `CREATE USER` | Check whether `'split_otp'@'localhost'` already exists and reuse it. |
| JDBC says `Connection refused` | Start MySQL and verify its host and port with the TCP client command in [Prepare MySQL](#prepare-mysql). Windows and WSL can have different localhost addresses. |
| MySQL says `using password: NO` | Start Java from the shell where you set `DB_PASSWORD`, or rerun the complete launch block and enter the database account password. |
| MySQL says `using password: YES` and `Access denied` | Test the same username, password, host, and port with the MySQL TCP client. If the client succeeds but Java fails, check whether `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`, or `SPRING_DATASOURCE_PASSWORD` overrides the launcher settings. |
| Edge refuses `127.0.0.1:3000`, but the app started in WSL | In a second WSL tab, run `curl -I http://127.0.0.1:3000/`. If WSL returns HTTP 200, stop Java in the first tab and rerun the WSL launch block with `OPEN_FROM_WINDOWS=yes`. Open the printed WSL IP URL once startup completes. |
| Demo login fails after choosing a new password | An existing account keeps the password from its first successful provisioning. Use the original browser password. |
| Real-mode startup reports missing SMTP or Twilio settings | Confirm that the service loads the correct environment file. Check the variable names and restart after editing the file. |

## Project documentation

- [Architecture](docs/architecture.md), [database design](docs/database-design.md), and [API contract](docs/api-contract.md)
- [Testing report and browser smoke procedure](docs/testing-report.md)
- [Seven-wave development log](docs/development-log.md) and [resume checkpoint](RESUME.md)
- [Original implementation prompt](docs/project-prompt.md)
