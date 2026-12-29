# Using FINORA

[FINORA](../README.md) · [Troubleshooting](Troubleshooting.md)

## Setup

Download and extract the [Tomcat 10.1 Core archive](https://tomcat.apache.org/download-10.cgi) outside the project folder. Use the ZIP for Windows or the tar.gz for macOS and Linux.

### Windows

Install the JDK and extract Maven. In **Edit environment variables for your account**, add these variables using the folders on your computer.

| Variable | Example |
| --- | --- |
| `JAVA_HOME` | `C:\Program Files\Java\jdk-17` |
| `MAVEN_HOME` | `C:\Tools\apache-maven-3.9.9` |
| `CATALINA_HOME` | `C:\Tools\apache-tomcat-10.1.30` |

Add `%MAVEN_HOME%\bin` to your user Path to run Maven commands in a new terminal. Double-click [run.bat](../run.bat) to start FINORA. To stop it, run `bin\shutdown.bat` inside your Tomcat folder.

### macOS

With Homebrew installed, run these commands in Terminal.

```sh
brew install openjdk@17 maven git
export JAVA_HOME="$(brew --prefix openjdk@17)/libexec/openjdk.jdk/Contents/Home"
export PATH="$JAVA_HOME/bin:$PATH"
```

### Linux

On Ubuntu or Debian, install the tools with APT.

```sh
sudo apt update
sudo apt install openjdk-17-jdk maven git sqlite3
```

On macOS and Linux, check `mvn -version` for Java 17 or newer. Follow [Compile and run](../README.md#compile-and-run) in the same terminal. Keep it open while using FINORA and press **Ctrl+C** to stop the server.

## Demo accounts

Skip this section if you want to register your own account. The [sample data](../demo-data.sql) contains three fictional users with a public password.

1. Start FINORA with a new database. Attempt to sign in once to create the tables.
2. Stop Tomcat. With the SQLite CLI installed, run the following command **once on the empty database** from the project folder.

   ```sh
   sqlite3 -bail src/db/finora.db ".read demo-data.sql"
   ```

3. Restart FINORA and sign in with a demo account.

| Username | Password |
| --- | --- |
| `demo1` | `Demo@123` |
| `demo2` | `Demo@123` |
| `demo3` | `Demo@123` |

## Track spending

1. Open **Transactions** and add an income or expense entry. Give it a recognizable title such as “Weekly groceries”.
2. Search for “groceries” and filter by expense type or category. You can edit or delete an entry from the results.
3. Open **Home** to check the updated balance. Use **Reports** to compare spending across months.

Use the theme shortcut in the header to switch between light and dark mode. Your current page and transaction filters stay in place.

## Plan a budget

Set a monthly budget and daily limit. FINORA shows alerts as spending reaches 50%, 75%, 90% and 100% of the budget. For a savings goal, enter a target amount and date, then update the saved amount as you go. Savings progress is tracked separately from transactions.

## Split a bill

1. In **Friends**, send a request by username. Save a group if you often share bills with the same people.
2. Open **Split expenses** and choose a saved expense. Add friends or guests and include yourself if you share the cost.
3. Choose equal shares or enter amounts that add up to the bill. For example, a 600 bill shared equally among three people costs 200 each.
4. Select **Save split and notify**. Track outstanding shares as people pay.

## Manage recurring payments and debts

- **Subscription splitter.** Enter the plan, price, billing frequency, renewal date and participants. Select **Save Subscription**. Members report payments and the owner confirms or rejects them.
- **Debt Manager.** Record whether you lent or borrowed money. Enter each repayment to update the remaining balance and repayment history.

## Back up your data

Stop Tomcat and copy `src/db/finora.db` to a private location outside the repository. If you changed `-Dfinora.db.path`, back up that file instead. Git ignores the default database.