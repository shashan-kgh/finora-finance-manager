package com.finora;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

/** Database connection and initialization manager. */
public final class FinoraDatabase {

    // Resolves the absolute path to src/db/finora.db
    private static final Path DATABASE_FILE = findDatabaseFile();

    // JDBC connection URL string for SQLite
    private static final String DATABASE_URL = "jdbc:sqlite:" + DATABASE_FILE;

    // Flag indicating whether tables have been verified/created
    private static boolean isInitialized = false;

    // Private constructor prevents direct instantiation
    private FinoraDatabase() { }

    /**
     * Opens and returns an active JDBC Connection to the SQLite database.
     * Ensures tables exist before returning the first connection.
     * Enforces foreign key constraints in SQLite via PRAGMA foreign_keys = ON.
     */
    public static synchronized Connection open() throws SQLException {
        if (!isInitialized) {
            // Ensure parent directory (src/db) exists on disk
            if (DATABASE_FILE.getParent() != null) {
                DATABASE_FILE.getParent().toFile().mkdirs();
            }

            // Load SQLite JDBC Driver class
            try {
                Class.forName("org.sqlite.JDBC");
            } catch (ClassNotFoundException exception) {
                throw new SQLException("SQLite JDBC driver was not found in classpath", exception);
            }

            // Create any missing tables or columns
            createMissingTables();
            isInitialized = true;
        }

        // Open and return connection
        Connection connection = DriverManager.getConnection(DATABASE_URL);
        try (Statement statement = connection.createStatement()) {
            statement.execute("PRAGMA foreign_keys = ON");
            statement.execute("PRAGMA busy_timeout = 5000");
        }
        return connection;
    }

    /**
     * Searches parent directories for pom.xml to accurately locate src/db/finora.db
     * whether running from Tomcat root, project root, or an IDE.
     */
    private static Path findDatabaseFile() {
        String override = System.getProperty("finora.db.path");
        if (override != null) {
            return Path.of(override).toAbsolutePath();
        }

        String[] searchRoots = {
            System.getProperty("user.dir"),
            System.getProperty("catalina.base"),
            System.getProperty("catalina.home")
        };

        for (String root : searchRoots) {
            if (root == null) continue;
            Path folder = Path.of(root).toAbsolutePath();
            for (int level = 0; folder != null && level < 6; level++) {
                if (folder.resolve("pom.xml").toFile().isFile()) {
                    return folder.resolve("src/db/finora.db");
                }
                folder = folder.getParent();
            }
        }
        return Path.of("src/db/finora.db").toAbsolutePath();
    }

    /**
     * Executes DDL (Data Definition Language) SQL statements to create all
     * FINORA tables if they do not exist yet.
     */
    private static void createMissingTables() throws SQLException {
        try (Connection connection = DriverManager.getConnection(DATABASE_URL);
             Statement statement = connection.createStatement()) {

            // 1. Users table: stores student login & profile records
            statement.executeUpdate(
                "CREATE TABLE IF NOT EXISTS users (" +
                "  id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "  full_name TEXT NOT NULL," +
                "  dob TEXT NOT NULL," +
                "  email TEXT NOT NULL," +
                "  phone TEXT NOT NULL UNIQUE," +
                "  password_hash TEXT NOT NULL," +
                "  password_salt TEXT NOT NULL," +
                "  username TEXT," +
                "  created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP" +
                ")"
            );

            // 2. Remember tokens table: stores persistent login cookie tokens
            statement.executeUpdate(
                "CREATE TABLE IF NOT EXISTS remember_tokens (" +
                "  id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "  user_id INTEGER NOT NULL," +
                "  token_hash TEXT NOT NULL UNIQUE," +
                "  expires_at INTEGER NOT NULL," +
                "  FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE" +
                ")"
            );

            // 3. Transactions table: records each income and expense
            statement.executeUpdate(
                "CREATE TABLE IF NOT EXISTS transactions (" +
                "  id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "  user_id INTEGER NOT NULL," +
                "  type TEXT NOT NULL," +
                "  title TEXT NOT NULL," +
                "  amount REAL NOT NULL," +
                "  category TEXT," +
                "  transaction_date TEXT NOT NULL," +
                "  payment_method TEXT," +
                "  description TEXT," +
                "  FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE" +
                ")"
            );

            // 4. Budgets table: records monthly spending limits
            statement.executeUpdate(
                "CREATE TABLE IF NOT EXISTS budgets (" +
                "  id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "  user_id INTEGER NOT NULL," +
                "  month TEXT NOT NULL," +
                "  amount REAL NOT NULL," +
                "  UNIQUE(user_id, month)," +
                "  FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE" +
                ")"
            );

            // 5. Daily limits table: records daily spending limit ceiling
            statement.executeUpdate(
                "CREATE TABLE IF NOT EXISTS daily_limits (" +
                "  user_id INTEGER PRIMARY KEY," +
                "  amount REAL NOT NULL," +
                "  FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE" +
                ")"
            );

            // 6. Savings goals table: stores student savings milestones
            statement.executeUpdate(
                "CREATE TABLE IF NOT EXISTS savings_goals (" +
                "  id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "  user_id INTEGER NOT NULL," +
                "  name TEXT NOT NULL," +
                "  target_amount REAL NOT NULL," +
                "  saved_amount REAL NOT NULL," +
                "  target_date TEXT NOT NULL," +
                "  FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE" +
                ")"
            );

            // 7. Split groups table: custom peer groups for splitting
            statement.executeUpdate(
                "CREATE TABLE IF NOT EXISTS split_groups (" +
                "  id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "  user_id INTEGER NOT NULL," +
                "  name TEXT NOT NULL," +
                "  FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE" +
                ")"
            );

            // 8. Split friends table: members in a split group
            statement.executeUpdate(
                "CREATE TABLE IF NOT EXISTS split_friends (" +
                "  id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "  group_id INTEGER NOT NULL," +
                "  name TEXT NOT NULL," +
                "  friend_user_id INTEGER," +
                "  FOREIGN KEY(group_id) REFERENCES split_groups(id) ON DELETE CASCADE" +
                ")"
            );

            // 9. Shared expenses table: parent bill shared among friends
            statement.executeUpdate(
                "CREATE TABLE IF NOT EXISTS shared_expenses (" +
                "  id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "  group_id INTEGER NOT NULL," +
                "  title TEXT NOT NULL," +
                "  total_amount REAL NOT NULL," +
                "  paid_by TEXT NOT NULL," +
                "  expense_date TEXT NOT NULL," +
                "  transaction_id INTEGER," +
                "  FOREIGN KEY(group_id) REFERENCES split_groups(id) ON DELETE CASCADE" +
                ")"
            );

            // 10. Expense splits table: individual peer shares of a shared bill
            statement.executeUpdate(
                "CREATE TABLE IF NOT EXISTS expense_splits (" +
                "  id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "  shared_expense_id INTEGER NOT NULL," +
                "  friend_name TEXT NOT NULL," +
                "  share_amount REAL NOT NULL," +
                "  settled INTEGER NOT NULL DEFAULT 0," +
                "  member_user_id INTEGER," +
                "  member_phone TEXT," +
                "  FOREIGN KEY(shared_expense_id) REFERENCES shared_expenses(id) ON DELETE CASCADE" +
                ")"
            );

            // 11. Subscriptions table: shared platform subscriptions (Netflix, Spotify)
            statement.executeUpdate(
                "CREATE TABLE IF NOT EXISTS subscriptions (" +
                "  id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "  user_id INTEGER NOT NULL," +
                "  name TEXT NOT NULL," +
                "  plan_name TEXT NOT NULL DEFAULT ''," +
                "  monthly_cost REAL NOT NULL," +
                "  billing_frequency TEXT NOT NULL DEFAULT 'Monthly'," +
                "  next_date TEXT NOT NULL," +
                "  participants TEXT NOT NULL," +
                "  expense_transaction_id INTEGER," +
                "  FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE" +
                ")"
            );

            // 12. Custom platforms table: user-defined subscription platforms
            statement.executeUpdate(
                "CREATE TABLE IF NOT EXISTS custom_platforms (" +
                "  id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "  user_id INTEGER NOT NULL," +
                "  name TEXT NOT NULL," +
                "  UNIQUE(user_id, name)," +
                "  FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE" +
                ")"
            );

            // 13. Subscription members table: individual participant shares & statuses
            statement.executeUpdate(
                "CREATE TABLE IF NOT EXISTS subscription_members (" +
                "  id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "  subscription_id INTEGER NOT NULL," +
                "  member_name TEXT NOT NULL," +
                "  member_user_id INTEGER," +
                "  member_phone TEXT," +
                "  share_amount REAL NOT NULL," +
                "  payment_status TEXT NOT NULL DEFAULT 'PENDING'," +
                "  notified_at TEXT," +
                "  claimed_at TEXT," +
                "  confirmed_at TEXT," +
                "  owner_transaction_id INTEGER," +
                "  member_transaction_id INTEGER," +
                "  FOREIGN KEY(subscription_id) REFERENCES subscriptions(id) ON DELETE CASCADE," +
                "  FOREIGN KEY(member_user_id) REFERENCES users(id) ON DELETE SET NULL" +
                ")"
            );

            // 14. Subscription payment history table: audit log of subscription claims & confirmations
            statement.executeUpdate(
                "CREATE TABLE IF NOT EXISTS subscription_payment_history (" +
                "  id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "  subscription_member_id INTEGER NOT NULL," +
                "  action TEXT NOT NULL," +
                "  amount REAL NOT NULL," +
                "  action_date TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP," +
                "  note TEXT," +
                "  FOREIGN KEY(subscription_member_id) REFERENCES subscription_members(id) ON DELETE CASCADE" +
                ")"
            );

            // 15. Budget alerts table: tracks budget thresholds exceeded
            statement.executeUpdate(
                "CREATE TABLE IF NOT EXISTS budget_alerts (" +
                "  id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "  user_id INTEGER NOT NULL," +
                "  alert_type TEXT NOT NULL," +
                "  period_key TEXT NOT NULL," +
                "  threshold INTEGER NOT NULL," +
                "  created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP," +
                "  UNIQUE(user_id, alert_type, period_key, threshold)," +
                "  FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE" +
                ")"
            );

            // 16. Debts table: tracks money lent to or borrowed from peers
            statement.executeUpdate(
                "CREATE TABLE IF NOT EXISTS debts (" +
                "  id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "  user_id INTEGER NOT NULL," +
                "  person_name TEXT NOT NULL," +
                "  person_user_id INTEGER," +
                "  debt_type TEXT NOT NULL," +
                "  total_amount REAL NOT NULL," +
                "  remaining_amount REAL NOT NULL," +
                "  due_date TEXT," +
                "  description TEXT," +
                "  status TEXT NOT NULL DEFAULT 'OPEN'," +
                "  created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP," +
                "  FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE" +
                ")"
            );

            // 17. Debt payments table: records partial or full repayments
            statement.executeUpdate(
                "CREATE TABLE IF NOT EXISTS debt_payments (" +
                "  id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "  debt_id INTEGER NOT NULL," +
                "  amount REAL NOT NULL," +
                "  payment_date TEXT NOT NULL," +
                "  transaction_id INTEGER," +
                "  status TEXT NOT NULL DEFAULT 'CONFIRMED'," +
                "  created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP," +
                "  FOREIGN KEY(debt_id) REFERENCES debts(id) ON DELETE CASCADE" +
                ")"
            );

            // 18. Notifications table: in-app notifications for friend requests, splits, and reminders
            statement.executeUpdate(
                "CREATE TABLE IF NOT EXISTS notifications (" +
                "  id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "  user_id INTEGER NOT NULL," +
                "  message TEXT NOT NULL," +
                "  created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP," +
                "  is_read INTEGER NOT NULL DEFAULT 0," +
                "  FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE" +
                ")"
            );

            // 19. User settings table: saves user preferences (dark / light theme)
            statement.executeUpdate(
                "CREATE TABLE IF NOT EXISTS user_settings (" +
                "  user_id INTEGER PRIMARY KEY," +
                "  theme TEXT NOT NULL DEFAULT 'dark'," +
                "  FOREIGN KEY(user_id) REFERENCES users(id) ON DELETE CASCADE" +
                ")"
            );

            // 20. Friend requests & connections table: stores peer friendships and pending requests
            statement.executeUpdate(
                "CREATE TABLE IF NOT EXISTS friend_requests (" +
                "  id INTEGER PRIMARY KEY AUTOINCREMENT," +
                "  sender_id INTEGER NOT NULL," +
                "  receiver_id INTEGER NOT NULL," +
                "  status TEXT NOT NULL DEFAULT 'PENDING'," +
                "  created_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP," +
                "  updated_at TEXT NOT NULL DEFAULT CURRENT_TIMESTAMP," +
                "  FOREIGN KEY(sender_id) REFERENCES users(id) ON DELETE CASCADE," +
                "  FOREIGN KEY(receiver_id) REFERENCES users(id) ON DELETE CASCADE," +
                "  UNIQUE(sender_id, receiver_id)" +
                ")"
            );

            // Indexes for fast username lookups and friend connection checks
            statement.executeUpdate("CREATE INDEX IF NOT EXISTS idx_friend_requests_users ON friend_requests(sender_id, receiver_id, status)");

            // Migration helpers for ensuring columns exist across SQLite versions
            addColumn(connection, "users", "username", "TEXT");
            statement.executeUpdate("CREATE UNIQUE INDEX IF NOT EXISTS idx_users_username_nocase ON users(username COLLATE NOCASE) WHERE username IS NOT NULL AND username<>''");
            addColumn(connection, "split_friends", "friend_user_id", "INTEGER");
            addColumn(connection, "shared_expenses", "transaction_id", "INTEGER");
            addColumn(connection, "expense_splits", "member_user_id", "INTEGER");
            addColumn(connection, "expense_splits", "member_phone", "TEXT");
            addColumn(connection, "subscriptions", "plan_name", "TEXT NOT NULL DEFAULT ''");
            addColumn(connection, "subscriptions", "billing_frequency", "TEXT NOT NULL DEFAULT 'Monthly'");
            addColumn(connection, "subscriptions", "expense_transaction_id", "INTEGER");
        }
    }

    /**
     * Safely adds a column to an SQLite table only if it is not already present.
     */
    private static void addColumn(Connection connection, String table, String column, String type) throws SQLException {
        try (Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery("PRAGMA table_info(" + table + ")")) {
            while (rows.next()) {
                if (column.equalsIgnoreCase(rows.getString("name"))) {
                    return; // Column already exists
                }
            }
        }
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate("ALTER TABLE " + table + " ADD COLUMN " + column + " " + type);
        }
    }
}
