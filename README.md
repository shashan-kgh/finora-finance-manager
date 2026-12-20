# FINORA

<img src="src/main/webapp/assets/icons/finora-logo.png" alt="FINORA wallet logo" width="100">

FINORA is a student-focused personal finance and expense-sharing web application. It helps users record income and expenses, set budgets, save toward goals, split bills with friends, manage shared subscriptions, and track debts.

Built with Java 17, Jakarta Servlets, JSP, SQLite, HTML, CSS and JavaScript. FINORA runs locally in Apache Tomcat and stores records across restarts.

## Table of contents

- [Quick start](#quick-start)
- [Features](#features)
- [Architecture and workflow](#architecture-and-workflow)
- [Technology stack](#technology-stack)
- [Database](#database)
- [Project structure](#project-structure)
- [Installation](#installation)
  - [Windows](#windows)
  - [macOS](#macos)
  - [Linux / Ubuntu](#linux--ubuntu)
- [Demo accounts](#demo-accounts)
- [Screenshots](#screenshots)
- [Tests](#tests)
- [Deployment](#deployment)
- [Troubleshooting](#troubleshooting)
- [Limitations and future improvements](#limitations-and-future-improvements)
- [License](#license)

## Quick start

On Windows, double-click [run.bat](run.bat). It builds the project, deploys it to Tomcat and opens the website automatically.

Open [http://localhost:8080/finora/](http://localhost:8080/finora/) in your browser. The launcher requires JDK 17 or newer, Maven and Tomcat 10.1. See [installation](#installation) for the full setup.

Setup instructions are available for [Windows](#windows), [macOS](#macos) and [Linux / Ubuntu](#linux--ubuntu).

Register a new account or load the optional fictional [demo data](#demo-accounts).

## Features

FINORA provides a local workspace for everyday finance and group expenses. Its features are intended for students, roommates and anyone who manually tracks shared costs.

| Feature | How it works | Result |
| --- | --- | --- |
| Authentication | Register with a unique username, phone and password. Sign in with username or phone. Sessions and optional remember-me tokens protect authenticated routes. | Personal account and dashboard. |
| Dashboard | Aggregates transactions, settled split payments, budgets, goals and debt records. | Available balance, monthly cash flow, spending charts and recent activity. |
| Transactions | Add, edit or delete income/expense entries. Search the title, description, category or payment method, and filter by income/expense and category. | Updated ledger, filtered records and analytics. |
| Budgets | Set a monthly budget and daily limit. The server checks 50%, 75%, 90% and 100% thresholds on relevant page requests. | Remaining budget, progress bars and in-app alerts. |
| Savings goals | Enter a target, already-saved amount and target date. Add to or delete a goal. | Goal progress stored independently of cash-flow transactions. |
| Friends and groups | Send, accept, reject or cancel friend requests by username. Create reusable groups of registered users. | Connected friends and quick selection when sharing expenses. |
| Bill splitting | Add registered participants or name-only guests, include yourself optionally, select a saved expense, and split equally or manually. | Individual shares, pending payments, notifications and settlement tracking. |
| Subscriptions | Record a plan, cost, billing frequency, renewal date and participants. Members report payment and owners confirm or reject claims. | Payment status/history, reminders and ledger entries for confirmed payments. |
| Debts | Record money lent or borrowed, optionally link a registered person, and enter partial/full repayments. | Remaining balance, repayment history, overdue status and corresponding cash-flow entries. |
| Reports | Group transactions by month, category, week and payment method. Compare current and previous spending. | Six-month cash flow charts, expense analysis and subscription summaries. |
| Profile and themes | Update username, switch light/dark mode and review notifications. | Saved account preferences. |

For equal splitting, ₹100 divided among three participants becomes ₹33.34, ₹33.33 and ₹33.33. Manual shares must match the total in paise.

All payment-related actions record money movements or statuses entered by users. FINORA does not transfer funds.

## Architecture and workflow

The application follows a lightweight MVC architecture with eight Java source files. Tomcat handles HTTP requests, Servlets process user actions, and JSP renders the interface. The service handles validation and calculations, while the DAO executes SQL against SQLite.

```mermaid
flowchart TD
    A["run.bat or Maven build"] --> B["Deploy WAR to Tomcat"]
    B --> C["Login / register"]
    C --> D{"Authenticated?"}
    D -->|No| C
    D -->|Yes| E["LoginFilter and protected pages"]
    E --> F["FinanceServlet / SocialServlet"]
    F --> G{"GET or POST?"}
    G -->|GET| H["Read data and aggregate"]
    G -->|POST| I["Validate input and process action"]
    I --> J{"Valid?"}
    J -->|No| K["Display form error"]
    J -->|Yes| L["Save or update database"]
    L --> H
    H --> M["Render JSP and charts"]
    K --> M
    M --> E
```

```mermaid
flowchart LR
    UI["Browser"] --> S["Servlets + LoginFilter"]
    S --> B["FinoraService"]
    S --> D["FinoraDAO"]
    B --> D
    D --> DB[("SQLite")]
    D --> M["Java models"]
    S --> V["JSP views"]
    M --> V
    V --> UI
```

| Component | Responsibility |
| --- | --- |
| [AuthServlet.java](src/main/java/com/finora/AuthServlet.java) | Login, registration and logout. |
| [LoginFilter.java](src/main/java/com/finora/LoginFilter.java) | Session and remember-token authentication for `/app/*`. |
| [FinanceServlet.java](src/main/java/com/finora/FinanceServlet.java) | Dashboard, transactions, budgets, savings, debts, reports, notifications and settings. |
| [SocialServlet.java](src/main/java/com/finora/SocialServlet.java) | Friends, groups, bill splits and subscriptions. |
| [FinoraService.java](src/main/java/com/finora/FinoraService.java) | Account validation, monetary calculations, password and token utilities. |
| [FinoraDAO.java](src/main/java/com/finora/FinoraDAO.java) | Parameterized SQL, database operations and aggregates. |
| [FinoraDatabase.java](src/main/java/com/finora/FinoraDatabase.java) | Database connection and automatic schema initialization. |
| [FinoraModels.java](src/main/java/com/finora/FinoraModels.java) | User, transaction, debt, budget, savings and report models. |

## Technology stack

| Technology | Version | Purpose |
| --- | --- | --- |
| Java | 17 or newer | Backend logic, JDBC and models. |
| Jakarta Servlet API | 6.0.0 | HTTP requests, sessions and filters. |
| Jakarta JSP / EL | 3.1.1 / 5.0.1 | Server-rendered web pages. |
| HTML, CSS, JavaScript | Browser standards | Responsive interface, themes, charts and form controls. |
| SQLite JDBC | 3.46.1.0 | Local database storage and queries. |
| Maven | 3.9.x | Dependency management and WAR build. |
| Maven WAR Plugin | 3.4.0 | Create `target/finora.war`. |
| JUnit / Surefire | 5.11.4 / 3.2.5 | Automated Java and database tests. |
| Apache Tomcat | 10.1.x | Servlet and JSP container. |
| Silkscreen | Regular / Bold | Local interface font. |

Dependency versions are defined in [pom.xml](pom.xml).

## Database

The application automatically creates `src/db/finora.db` and its tables on the first database operation. It uses SQLite JDBC, parameterized SQL, foreign-key enforcement and database transactions for related updates. Passwords are stored as salted PBKDF2 hashes, and persistent login tokens are stored as hashes.

The file path may also be specified with the Java system property `-Dfinora.db.path`. The runtime database and build output are excluded from Git.

### Schema (20 tables)

**PK** denotes a primary key, **?** indicates a nullable field, and declared foreign keys are shown in the last column.

### Account and personal finance

| Table | Purpose | All columns and types | Declared foreign keys |
| --- | --- | --- | --- |
| `users` | Account profile and password hash metadata. | `id INTEGER PK`, `full_name TEXT`, `dob TEXT`, `email TEXT`, `phone TEXT`, `password_hash TEXT`, `password_salt TEXT`, `username TEXT?`, `created_at TEXT` | None |
| `remember_tokens` | Persistent sign-in token hashes and expiration times. | `id INTEGER PK`, `user_id INTEGER`, `token_hash TEXT`, `expires_at INTEGER` | `user_id` → `users.id` |
| `transactions` | Per-user income and expense ledger. | `id INTEGER PK`, `user_id INTEGER`, `type TEXT`, `title TEXT`, `amount REAL`, `category TEXT?`, `transaction_date TEXT`, `payment_method TEXT?`, `description TEXT?` | `user_id` → `users.id` |
| `budgets` | One monthly spending ceiling per user and month. | `id INTEGER PK`, `user_id INTEGER`, `month TEXT`, `amount REAL` | `user_id` → `users.id` |
| `daily_limits` | One current daily spending limit per user. | `user_id INTEGER PK`, `amount REAL` | `user_id` → `users.id` |
| `savings_goals` | Target, saved amount, and target date. | `id INTEGER PK`, `user_id INTEGER`, `name TEXT`, `target_amount REAL`, `saved_amount REAL`, `target_date TEXT` | `user_id` → `users.id` |
| `user_settings` | Persisted theme preference. | `user_id INTEGER PK`, `theme TEXT` | `user_id` → `users.id` |
| `budget_alerts` | Threshold history used to deduplicate alerts. | `id INTEGER PK`, `user_id INTEGER`, `alert_type TEXT`, `period_key TEXT`, `threshold INTEGER`, `created_at TEXT` | `user_id` → `users.id` |
| `notifications` | Messages and read/unread flags. | `id INTEGER PK`, `user_id INTEGER`, `message TEXT`, `created_at TEXT`, `is_read INTEGER` | `user_id` → `users.id` |

### Friends and expense sharing

| Table | Purpose | All columns and types | Declared foreign keys |
| --- | --- | --- | --- |
| `friend_requests` | Request sender, receiver and relationship status. | `id INTEGER PK`, `sender_id INTEGER`, `receiver_id INTEGER`, `status TEXT`, `created_at TEXT`, `updated_at TEXT` | `receiver_id` → `users.id`, `sender_id` → `users.id` |
| `split_groups` | Named groups owned by a user. | `id INTEGER PK`, `user_id INTEGER`, `name TEXT` | `user_id` → `users.id` |
| `split_friends` | Saved group participants. `friend_user_id` is an optional logical account reference. | `id INTEGER PK`, `group_id INTEGER`, `name TEXT`, `friend_user_id INTEGER?` | `group_id` → `split_groups.id` |
| `shared_expenses` | Shared bill record and optional linked ledger transaction. | `id INTEGER PK`, `group_id INTEGER`, `title TEXT`, `total_amount REAL`, `paid_by TEXT`, `expense_date TEXT`, `transaction_id INTEGER?` | `group_id` → `split_groups.id` |
| `expense_splits` | Individual shares and settlement flag. `member_user_id` optionally identifies a registered user. | `id INTEGER PK`, `shared_expense_id INTEGER`, `friend_name TEXT`, `share_amount REAL`, `settled INTEGER`, `member_user_id INTEGER?`, `member_phone TEXT?` | `shared_expense_id` → `shared_expenses.id` |

### Subscriptions

| Table | Purpose | All columns and types | Declared foreign keys |
| --- | --- | --- | --- |
| `subscriptions` | Owned subscription, billing metadata, total cost, participant count and optional expense transaction link. | `id INTEGER PK`, `user_id INTEGER`, `name TEXT`, `plan_name TEXT`, `monthly_cost REAL`, `billing_frequency TEXT`, `next_date TEXT`, `participants TEXT`, `expense_transaction_id INTEGER?` | `user_id` → `users.id` |
| `custom_platforms` | Custom platform names saved per owner. | `id INTEGER PK`, `user_id INTEGER`, `name TEXT` | `user_id` → `users.id` |
| `subscription_members` | Individual membership, payment state, claim/confirmation timestamps and optional ledger links. | `id INTEGER PK`, `subscription_id INTEGER`, `member_name TEXT`, `member_user_id INTEGER?`, `member_phone TEXT?`, `share_amount REAL`, `payment_status TEXT`, `notified_at TEXT?`, `claimed_at TEXT?`, `confirmed_at TEXT?`, `owner_transaction_id INTEGER?`, `member_transaction_id INTEGER?` | `member_user_id` → `users.id`, `subscription_id` → `subscriptions.id` |
| `subscription_payment_history` | History of payment claim, rejection or confirmation actions. | `id INTEGER PK`, `subscription_member_id INTEGER`, `action TEXT`, `amount REAL`, `action_date TEXT`, `note TEXT?` | `subscription_member_id` → `subscription_members.id` |

### Debt management

| Table | Purpose | All columns and types | Declared foreign keys |
| --- | --- | --- | --- |
| `debts` | Recorded loan, optional counterparty account ID, original/remaining balance, due date and status. | `id INTEGER PK`, `user_id INTEGER`, `person_name TEXT`, `person_user_id INTEGER?`, `debt_type TEXT`, `total_amount REAL`, `remaining_amount REAL`, `due_date TEXT?`, `description TEXT?`, `status TEXT`, `created_at TEXT` | `user_id` → `users.id` |
| `debt_payments` | Installment payment records and optional linked ledger transaction. | `id INTEGER PK`, `debt_id INTEGER`, `amount REAL`, `payment_date TEXT`, `transaction_id INTEGER?`, `status TEXT`, `created_at TEXT` | `debt_id` → `debts.id` |

### Relationships

```mermaid
erDiagram
    users ||--o{ remember_tokens : authenticates
    users ||--o{ transactions : owns
    users ||--o{ budgets : sets
    users ||--o| daily_limits : sets
    users ||--o{ savings_goals : saves
    users ||--o{ split_groups : owns
    split_groups ||--o{ split_friends : contains
    split_groups ||--o{ shared_expenses : contains
    shared_expenses ||--o{ expense_splits : allocates
    users ||--o{ subscriptions : owns
    users ||--o{ custom_platforms : saves
    subscriptions ||--o{ subscription_members : contains
    users o|--o{ subscription_members : participates
    subscription_members ||--o{ subscription_payment_history : records
    users ||--o{ budget_alerts : receives
    users ||--o{ debts : records
    debts ||--o{ debt_payments : contains
    users ||--o{ notifications : receives
    users ||--o| user_settings : configures
    users ||--o{ friend_requests : sends
    users ||--o{ friend_requests : receives
```

The schema defines cascading deletes for dependent records, except that deletion of a user sets the optional subscription member reference to null. Username uniqueness is case-insensitive. Monthly budgets and budget alert records have unique combinations of fields. Some optional participant and ledger links are logical references rather than declared foreign keys.

### Inspect or back up

With Tomcat stopped, run the following from the project root using the optional SQLite CLI.

```sh
sqlite3 src/db/finora.db '.tables'
sqlite3 src/db/finora.db 'PRAGMA integrity_check;'
```

A healthy database returns `ok`. To back up your records, copy the database file to a private location outside the repository while the server is stopped. To start with an empty database, configure a new database path or move the previous file to a private backup location before restarting.

## Project structure

```text
./
├── README.md
├── LICENSE
├── .gitignore
├── pom.xml
├── run.bat
├── demo-data.sql
├── src/
│   ├── db/finora.db         # Generated locally, ignored by Git
│   ├── test/java/com/finora/
│   │   ├── SplitCalculationTest.java
│   │   └── DatabaseIntegrationTest.java
│   └── main/
│       ├── java/com/finora/
│       │   ├── AuthServlet.java
│       │   ├── FinanceServlet.java
│       │   ├── SocialServlet.java
│       │   ├── LoginFilter.java
│       │   ├── FinoraService.java
│       │   ├── FinoraDAO.java
│       │   ├── FinoraDatabase.java
│       │   └── FinoraModels.java
│       └── webapp/
│           ├── assets/
│           │   ├── css/finora.css
│           │   ├── js/finora.js
│           │   ├── fonts/   # Silkscreen fonts and OFL license
│           │   └── icons/   # Project logo and SVG icons
│           └── WEB-INF/
│               ├── web.xml
│               └── views/   # 13 JSP pages and shared includes
└── target/finora.war        # Generated by Maven
```

## Installation

### Prerequisites

- JDK 17 or newer
- [Apache Maven](https://maven.apache.org/download.cgi), tested with 3.9.9
- [Apache Tomcat 10.1](https://tomcat.apache.org/download-10.cgi), tested with 10.1.30
- Git and a current browser
- SQLite CLI (optional, for loading demo data and inspecting the database)

Clone the repository after replacing the placeholder URL with its actual GitHub URL.

```sh
git clone https://github.com/YOUR-USERNAME/FINORA.git finora
cd finora
```

### Windows

Install the JDK and extract Maven and Tomcat outside the project. The launcher uses this default layout.

```text
parent-folder/
├── finora/run.bat
└── finora-tools/
    ├── apache-maven-3.9.9/
    └── apache-tomcat-10.1.30/
```

Double-click **run.bat** to build, start the server and open the browser. If tools are installed elsewhere, set `MAVEN_HOME` and `CATALINA_HOME` to their actual installation directories. Java is detected through `JAVA_HOME` or the `java` command.

For a manual PowerShell installation, run from the directory containing `pom.xml` and substitute your actual tool paths.

```powershell
$env:JAVA_HOME = 'C:\Program Files\Java\jdk-17'
$env:MAVEN_HOME = 'C:\Tools\apache-maven-3.9.9'
$env:CATALINA_HOME = 'C:\Tools\apache-tomcat-10.1.30'
$env:CATALINA_BASE = $env:CATALINA_HOME

& "$env:MAVEN_HOME\bin\mvn.cmd" clean package
Copy-Item target\finora.war "$env:CATALINA_BASE\webapps\finora.war" -Force
$env:CATALINA_OPTS = '-Dfinora.db.path="' + (Join-Path (Get-Location) 'src\db\finora.db') + '"'
& "$env:CATALINA_HOME\bin\catalina.bat" run
```

Visit [http://localhost:8080/finora/](http://localhost:8080/finora/) and confirm that the login page loads. Keep the server window open. Stop the foreground server with Ctrl+C or use Tomcat's shutdown script.

### macOS

Install the JDK, Maven and Git using Homebrew.

```bash
brew install openjdk@17 maven git
export JAVA_HOME="$(brew --prefix openjdk@17)/libexec/openjdk.jdk/Contents/Home"
export PATH="$JAVA_HOME/bin:$PATH"
```

Continue with [installing Tomcat and running FINORA](#run-on-macos-or-linux), then open the website in your browser.

### Linux / Ubuntu

Install dependencies with APT.

```bash
sudo apt update
sudo apt install openjdk-17-jdk maven git sqlite3
export JAVA_HOME="$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")"
export PATH="$JAVA_HOME/bin:$PATH"
```

Continue with [installing Tomcat and running FINORA](#run-on-macos-or-linux), then open the website in your browser.

### Run on macOS or Linux

Download the Tomcat 10.1 Core tar.gz from the official download page. Extract it and set the variables below to your actual installation. Replace the example version with the one downloaded.

```bash
TOMCAT_VERSION=10.1.63
mkdir -p "$HOME/finora-tools"
tar -xzf "$HOME/Downloads/apache-tomcat-$TOMCAT_VERSION.tar.gz" -C "$HOME/finora-tools"
export CATALINA_HOME="$HOME/finora-tools/apache-tomcat-$TOMCAT_VERSION"
export CATALINA_BASE="$CATALINA_HOME"
```

From the project root, build and deploy.

```bash
mvn clean package
cp target/finora.war "$CATALINA_BASE/webapps/finora.war"
mkdir -p src/db
export CATALINA_OPTS="-Dfinora.db.path=\"$PWD/src/db/finora.db\""
"$CATALINA_HOME/bin/catalina.sh" run
```

Visit [http://localhost:8080/finora/](http://localhost:8080/finora/). A successful build displays `BUILD SUCCESS`. Stop Tomcat with Ctrl+C. The database is created when a registration or login form is submitted.

Installation references: [Maven setup](https://maven.apache.org/install.html), [Tomcat setup](https://tomcat.apache.org/tomcat-10.1-doc/appdev/installation.html), [Homebrew JDK 17](https://formulae.brew.sh/formula/openjdk%4017) and [Ubuntu Java installation](https://ubuntu.com/developers/docs/howto/java-setup/).

## Demo accounts

The optional [demo-data.sql](demo-data.sql) contains three fictional users.

| Username | Display name |
| --- | --- |
| `demo1` | Demo Student 1 |
| `demo2` | Demo Student 2 |
| `demo3` | Demo Student 3 |

First start FINORA and attempt login to initialize the database. Stop Tomcat, ensure the selected database is empty, and run the seed file once from the project root.

```sh
sqlite3 -bail src/db/finora.db ".read demo-data.sql"
```

Sign in with a demo username and the demonstration password documented in the SQL file. The examples include transactions, budgets, goals, friendships, bills, subscriptions, debts and notifications.

## Screenshots

No application screenshots are committed yet. The logo above is a repository asset. Suggested screenshots to capture using fictional data include:

| Screen | Suggested filename |
| --- | --- |
| Login and registration | `screenshots/login.png` |
| Dashboard with charts | `screenshots/dashboard.png` |
| Transactions and budgets | `screenshots/transactions.png`, `screenshots/budgets.png` |
| Savings, friends and split bills | `screenshots/savings.png`, `screenshots/friends.png`, `screenshots/split.png` |
| Subscriptions and debts | `screenshots/subscriptions.png`, `screenshots/debts.png` |
| Reports, notifications and dark mode | `screenshots/reports.png`, `screenshots/notifications.png`, `screenshots/settings-dark.png` |

## Tests

FINORA uses Maven's build and test lifecycle. The following checks have been carried out during development and verification.

| Check | What it covers |
| --- | --- |
| [SplitCalculationTest](src/test/java/com/finora/SplitCalculationTest.java) | Checks equal and manual split calculations, paise rounding and invalid inputs. |
| [DatabaseIntegrationTest](src/test/java/com/finora/DatabaseIntegrationTest.java) | Checks login/token handling, transaction CRUD, search, filters and user isolation, budgets, savings, subscription claims, payment confirmation/rejection, guest settlement, reminders, lent/borrowed debt repayments, rejection of invalid repayments, debt totals in paise and foreign-key enforcement. |
| Maven build ([pom.xml](pom.xml)) | Compiles Java, resolves dependencies and packages the web application as a WAR. |
| Application smoke checks | Registration, login, all 11 authenticated pages, transaction editing, budgets, savings, friendships, bill splitting, subscription payment confirmation, partial debt repayment and theme switching. |
| SQLite integrity | Checks database integrity and declared foreign-key relationships. |

The application smoke checks were performed using a temporary database with fictional accounts. The automated JUnit tests run without Tomcat. Database tests use an isolated temporary SQLite file, leaving the normal application database outside the test. No automated browser test suite is committed.

### Set up the test tools

Install JDK 17 or newer and Maven using the [installation instructions](#installation). Tomcat is required to check the running web application, and the SQLite command-line tool is optional for database inspection. Maven downloads the libraries declared in `pom.xml`.

From the project folder, verify your installation and run the test lifecycle.

```sh
java -version
mvn -version
mvn test
```

### Run the checks

| Command | What happens |
| --- | --- |
| `mvn test` | Compiles the source and invokes Maven's test phase. Runs the JUnit tests. |
| `mvn -Dtest=SplitCalculationTest test` | Runs only the split-calculation tests. |
| `mvn -Dtest=DatabaseIntegrationTest test` | Runs only the database integration tests. |
| `mvn clean package` | Rebuilds the application from scratch and produces `target/finora.war`. |
| `run.bat` | On Windows, builds, deploys and opens FINORA for manual testing. |
| `sqlite3 src/db/finora.db 'PRAGMA integrity_check;'` | Checks the local database file. A successful check returns `ok`. |

The following build output was verified on Windows.

```text
[INFO] Tests run: 19, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

The smoke checks passed, and the local SQLite database integrity check returned `ok` with no foreign-key violations. macOS and Ubuntu setup commands were syntax-checked; execution was verified on Windows.

## Deployment

FINORA is deployed as `finora.war` to Apache Tomcat 10.1. The Windows launcher and manual [installation instructions](#installation) provide the deployment steps.

- **Local deployment** builds the application with Maven, copies the WAR into Tomcat's `webapps` folder and starts the server. The application is available at [http://localhost:8080/finora/](http://localhost:8080/finora/).
- **Continuous integration (CI)** is a possible future addition. No GitHub Actions workflow is configured. A CI workflow could use JDK 17 and run `mvn clean package` on pushes and pull requests.
- **Continuous deployment (CD)** is also a possible future addition. Hosting the full application requires a Java server and persistent SQLite storage. GitHub Pages supports static websites, so it cannot execute FINORA's Servlet and JSP backend. [GitHub Pages documentation](https://docs.github.com/en/pages/getting-started-with-github-pages/what-is-github-pages)

No public deployment URL is currently configured.

## Troubleshooting

| Problem | Solution |
| --- | --- |
| Java or Maven missing | Verify `java -version`, `javac -version` and Maven's version. Set the correct installation environment variables. |
| Launcher cannot find Tomcat | Set `CATALINA_HOME` to the extracted Tomcat 10.1 folder. |
| Port 8080 in use | Stop the other service or configure a different port in Tomcat's `server.xml`. |
| 404 or login page missing | Verify `finora.war` is deployed in the active Tomcat `webapps` directory and check server logs. |
| Database missing or login fails | Create an account or load demo data in the intended database. Check the configured `finora.db.path` and folder permissions. |
| Project changes not visible | Stop Tomcat, rebuild the WAR, and start the application again. |

## Limitations and future improvements

- Payments, renewal dates and reminders are tracked manually. Automatic recurring billing, bank integrations and background alerts are potential future features.
- Guest bill participants cannot settle through an account. Debt reminders are informational.
- The ledger displays up to 100 matching transactions and stores amounts as SQLite REAL. Pagination, export and exact decimal accounting could improve it.
- Account recovery, expanded automated test coverage, a production deployment and a GitHub Actions build workflow are planned possibilities.

## Contributing

For contributions, create a focused branch, preserve the existing architecture, verify the affected workflow with fictional data and submit a pull request. Keep private databases and account details out of the repository.

## License

FINORA is released under the [MIT License](LICENSE). Copyright (c) 2026 Shashank Kumar.

The bundled Silkscreen fonts retain their [SIL Open Font License](src/main/webapp/assets/fonts/OFL.txt), and third-party dependencies retain their respective licenses.
