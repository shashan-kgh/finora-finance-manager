# FINORA

FINORA helps students and roommates manage personal expenses and shared bills. Track where your money goes, see how much you can spend this month and check who still owes a share of a group expense.

**Java 17+** · **Jakarta Servlets** · **JSP** · **SQLite** · **HTML, CSS and JavaScript** · [MIT License](LICENSE)

[Compile and run](#compile-and-run) · [Demo accounts](#demo-accounts) · [Split a bill](#split-a-bill) · [User guide](docs/Usage.md) · [Troubleshooting](docs/Troubleshooting.md) · [Source code](src/)

<img src="src/main/webapp/assets/icons/finora-logo.png" alt="FINORA wallet logo" width="100">

## Features

- **Dashboard.** Check your available balance, monthly cash flow and recent activity.
- **Transactions.** Add, edit and delete entries. Search by title, description, category or payment method.
- **Budgets.** Set a monthly budget and daily spending limit. Get alerts as you approach your budget.
- **Savings goals.** Set a target amount and date, then update your progress as you save.
- **Friends and groups.** Connect by username and save groups for expenses you share regularly.
- **Split expenses.** Divide a bill equally or enter individual shares for friends and guests.
- **Subscriptions.** Track renewals, send reminders and confirm payments from other members.
- **Debt Manager.** Record money lent or borrowed, partial repayments and outstanding balances.
- **Reports.** Compare monthly spending and review expenses by category or payment method.
- **Light and dark modes.** Switch themes from the header without losing your page or transaction filters.

## Compile and run

FINORA runs locally at [localhost:8080/finora](http://localhost:8080/finora/). Maven builds the application, Tomcat serves it and SQLite stores your data between runs.

### 1. Check the prerequisites

| Tool | Purpose |
| --- | --- |
| [JDK 17 or newer](https://adoptium.net/) | Compile and run the Java code |
| [Apache Maven](https://maven.apache.org/install.html) | Download dependencies, run tests and build the application |
| [Apache Tomcat 10.1](https://tomcat.apache.org/download-10.cgi) | Run the web application |
| [SQLite CLI](https://sqlite.org/download.html) | Optional, for loading sample data or inspecting the database |

For installation steps, see the user guide for [Windows](docs/Usage.md#windows), [macOS](docs/Usage.md#macos) or [Linux](docs/Usage.md#linux).

### 2. Open the project folder

Extract the downloaded ZIP and open the folder containing `pom.xml` and `run.bat`. If you use Git, run these commands instead.

```sh
git clone https://github.com/shashan-kgh/finora-finance-manager.git
cd finora-finance-manager
```

### 3. Start FINORA

**Windows — Double-click the launcher**

Set the following user environment variables to your installation folders. These paths are examples.

| Variable | Example path |
| --- | --- |
| `JAVA_HOME` | `C:\Program Files\Java\jdk-17` |
| `MAVEN_HOME` | `C:\Tools\apache-maven-3.9.9` |
| `CATALINA_HOME` | `C:\Tools\apache-tomcat-10.1.30` |

Double-click [run.bat](run.bat). The launcher builds FINORA, copies `finora.war` to Tomcat, starts the server and opens your browser. The first build may take a few minutes while Maven downloads dependencies.

**macOS and Linux — Start from Terminal**

Open a terminal in the project folder. Run `mvn -version` and check that it reports Java 17 or newer. Replace the example path below with your extracted Tomcat folder.

```sh
export CATALINA_HOME="$HOME/apache-tomcat-10.1.30"
export CATALINA_BASE="$CATALINA_HOME"
mvn clean package
```

After Maven displays `BUILD SUCCESS`, run the following in the same terminal.

```sh
cp target/finora.war "$CATALINA_BASE/webapps/"
export CATALINA_OPTS="-Dfinora.db.path=\"$PWD/src/db/finora.db\""
sh "$CATALINA_HOME/bin/catalina.sh" run
```

Keep the terminal open and visit [localhost:8080/finora](http://localhost:8080/finora/). If the login page does not appear, see [Troubleshooting](docs/Troubleshooting.md).

### 4. Stop and restart FINORA

- **Windows.** Run `bin\shutdown.bat` inside the Tomcat folder to stop the server. Double-click `run.bat` to start again. If FINORA is already running, the launcher opens the existing instance.
- **macOS and Linux.** Press **Ctrl+C** to stop Tomcat. In the same terminal, repeat the `catalina.sh` command to restart. In a new terminal, set the three environment variables again.

After changing the source code, stop Tomcat and repeat [step 3](#3-start-finora) to run the updated build.

## Using FINORA

Register with a username, phone number and password to start with your own records. You can sign in with your username or phone number. To explore a populated dashboard first, use the optional demo accounts.

### Demo accounts

The [sample data](demo-data.sql) includes three fictional students, six months of transactions, shared bills, subscriptions and repayments.

**Use an empty database for the demo.** If you already have personal records, keep them separate and [back up your data](docs/Usage.md#back-up-your-data) first.

1. Start FINORA and attempt to sign in once to create the database tables.
2. Stop Tomcat and open a terminal in the project folder.
3. With the SQLite CLI installed, run this command once.

```sh
sqlite3 -bail src/db/finora.db ".read demo-data.sql"
```

Restart FINORA and sign in with one of these public demo accounts.

| Username | Password | What to explore |
| --- | --- | --- |
| `demo1` | `Demo@123` | The student who paid for the study group lunch |
| `demo2` | `Demo@123` | A participant who has settled their share |
| `demo3` | `Demo@123` | A participant with a payment still due |

### Find a transaction

Sign in as `demo1` and open **Transactions**. Try these filters to find the lunch bill.

| Field | Value |
| --- | --- |
| Search | `Study group lunch` |
| Type | Expense |
| Category | Food |

Select **Apply filters** to see the ₹900 expense. Switch between light and dark modes to keep viewing the same results. Select **Clear** to return to the full list.

To record your own purchase, select **+ Add transaction**, enter the amount and details, then select **Save transaction**. Open **Home** to see the updated balance.

### Split a bill

1. Open **Split expenses** and choose a saved expense or enter a new one.
2. Select friends, choose a saved group or enter guest names separated by commas.
3. Check **Include me in the split** if you also owe a share.
4. Choose **Equal** or **Manual amounts**. For a manual split, enter the participants’ shares in order, with your own share last if included.
5. Check that the shares add up to the total and select **Save split and notify**.

```mermaid
flowchart LR
    A[New or saved expense] --> B[Choose participants]
    B --> C{Split type}
    C -->|Equal| D[Calculate shares]
    C -->|Manual| E[Enter shares]
    D --> F[Save split and notify]
    E --> F
    F --> G[Track repayments]
```

### Example split

In the demo, Student 1 paid ₹900 for lunch. Three students shared the bill equally, so each person's share is ₹300.

| Participant | Share | Status |
| --- | ---: | --- |
| Demo Student 1 | ₹300 | Paid the original bill |
| Demo Student 2 | ₹300 | Repaid Student 1 |
| Demo Student 3 | ₹300 | Still owes Student 1 |

**Student 1 is still owed ₹300.** Their own share is already covered, and Student 2 has paid. Open the same bill as `demo3` to see the outstanding share from the other side.

For recurring bills and loans, see [Manage recurring payments and debts](docs/Usage.md#manage-recurring-payments-and-debts).

## Local data and backups

FINORA creates `src/db/finora.db` when it first accesses the database. Your accounts and records stay in this file after Tomcat stops. Git ignores the database and the generated `target/` folder.

To make a backup, stop Tomcat and copy the database to a private folder outside the repository. If you set a custom `-Dfinora.db.path`, back up that file instead.

## Project structure

```text
finora-finance-manager/
├── docs/                       User guide and troubleshooting
├── src/
│   ├── main/
│   │   ├── java/com/finora/    Servlets, finance logic and database access
│   │   └── webapp/             JSP pages, styles, scripts and icons
│   └── test/java/com/finora/   JUnit tests
├── demo-data.sql               Optional sample records
├── pom.xml                     Maven dependencies and build settings
├── run.bat                     Windows launcher
├── LICENSE
└── README.md
```

## Testing

With the JDK and Maven on your PATH, run the following from the project folder.

```sh
mvn test
```

The 19 JUnit tests run without Tomcat. The database tests use a temporary SQLite file, so you can run them without loading the demo accounts or changing your personal records.

| Suite | Tests | Coverage |
| --- | ---: | --- |
| [Split calculations](src/test/java/com/finora/SplitCalculationTest.java) | 6 | Equal shares, rounding to paise, manual shares and invalid amounts |
| [Database integration](src/test/java/com/finora/DatabaseIntegrationTest.java) | 13 | Sign-in, account isolation, transaction filters, budgets, savings, subscriptions and debt repayments |

To run one suite or build the complete application, use the corresponding command.

| Command | Result |
| --- | --- |
| `mvn -Dtest=SplitCalculationTest test` | Run only the split calculations |
| `mvn -Dtest=DatabaseIntegrationTest test` | Run only the database checks |
| `mvn clean package` | Run both suites and build `target/finora.war` |

## Author and license

Created by **Shashank Kumar**. Released under the [MIT License](LICENSE).