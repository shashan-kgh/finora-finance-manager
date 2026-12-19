package com.finora;

import com.finora.FinoraModels.Debt;
import com.finora.FinoraModels.SavingsGoal;
import com.finora.FinoraModels.Transaction;
import com.finora.FinoraModels.User;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.*;

class DatabaseIntegrationTest {
    @TempDir
    static Path tempDirectory;

    private static String previousDatabasePath;
    private static int accountNumber;
    private final FinoraDAO dao = new FinoraDAO();
    private User owner;
    private User other;

    @BeforeAll
    static void initializeTemporaryDatabase() throws Exception {
        Path testDatabase = tempDirectory.resolve("finora-test.db");
        previousDatabasePath = System.getProperty("finora.db.path");
        System.setProperty("finora.db.path", testDatabase.toString());

        // Verify the actual connection before allowing any test to write records.
        try (Connection connection = FinoraDatabase.open();
             Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery("PRAGMA database_list")) {
            assertTrue(rows.next());
            assertEquals(testDatabase.toRealPath(), Path.of(rows.getString("file")).toRealPath());
        }
    }

    @AfterAll
    static void restoreDatabaseProperty() {
        if (previousDatabasePath == null) {
            System.clearProperty("finora.db.path");
        } else {
            System.setProperty("finora.db.path", previousDatabasePath);
        }
    }

    @BeforeEach
    void createAccounts() throws SQLException {
        owner = createTestUser();
        other = createTestUser();
    }

    private User createTestUser() throws SQLException {
        int number = ++accountNumber;
        String username = "testuser" + number;
        String phone = String.format(Locale.ROOT, "%010d", number);
        return dao.addUser("Test User " + number, username, "2000-01-01",
                username + "@example.invalid", phone, "test-password");
    }

    @Test
    void loginAndRememberTokenUseStoredAccount() throws SQLException {
        assertEquals(owner.getId(), dao.login(owner.getUsername().toUpperCase(Locale.ROOT), "test-password").getId());
        assertEquals(owner.getId(), dao.login(owner.getPhone(), "test-password").getId());
        assertNull(dao.login(owner.getUsername(), "wrong-password"));

        String token = dao.createRememberToken(owner.getId());
        assertEquals(owner.getId(), dao.findRememberedUser(token).getId());
        dao.removeRememberToken(token);
        assertNull(dao.findRememberedUser(token));
    }

    @Test
    void transactionCrudRemainsIsolatedByUser() throws SQLException {
        dao.addTransaction(owner.getId(), "expense", "Lunch", 75, "Food", "2026-01-10", "Cash", "Test meal");
        dao.addTransaction(other.getId(), "income", "Allowance", 500, "Other", "2026-01-10", "UPI", null);
        Transaction saved = dao.getTransactions(owner.getId(), 10).get(0);
        assertEquals("Lunch", saved.getTitle());
        assertEquals(75, dao.transactionTotal(owner.getId(), "EXPENSE", "2026-01"), 0.001);
        assertNull(dao.getTransaction(other.getId(), saved.getId()));

        dao.updateTransaction(other.getId(), saved.getId(), "expense", "Unauthorized", 100, "Food", "2026-01-10", "Cash", null);
        dao.deleteTransaction(other.getId(), saved.getId());
        assertEquals("Lunch", dao.getTransaction(owner.getId(), saved.getId()).getTitle());

        dao.updateTransaction(owner.getId(), saved.getId(), "expense", "Lunch updated", 80, "Food", "2026-01-10", "Cash", "Updated");
        assertEquals(80, dao.getTransaction(owner.getId(), saved.getId()).getAmount(), 0.001);
        dao.deleteTransaction(owner.getId(), saved.getId());
        assertTrue(dao.getTransactions(owner.getId(), 10).isEmpty());
        assertEquals(1, dao.getTransactions(other.getId(), 10).size());
    }

    @Test
    void transactionSearchFiltersBeforeLimitAndKeepsUsersSeparate() throws SQLException {
        dao.addTransaction(owner.getId(), "expense", "Campus books", 100, "Education", "2026-01-01", "UPI", "Receipt %_1");
        dao.addTransaction(owner.getId(), "income", "Book refund", 50, "Education", "2026-01-03", "Cash", null);
        dao.addTransaction(owner.getId(), "expense", "Lunch", 75, "Food", "2026-01-04", "Cash", "Campus cafe");
        dao.addTransaction(other.getId(), "expense", "Other books", 150, "Private category", "2026-01-05", "UPI", null);

        List<Transaction> matches = dao.getTransactions(owner.getId(), 10, "BOOK", "", "");
        assertEquals(List.of("Book refund", "Campus books"), matches.stream().map(Transaction::getTitle).toList());
        assertEquals("Campus books", dao.getTransactions(owner.getId(), 1, "book", "EXPENSE", "Education").get(0).getTitle());
        assertEquals("Lunch", dao.getTransactions(owner.getId(), 1, "campus cafe", "", "Food").get(0).getTitle());
        assertEquals("Campus books", dao.getTransactions(owner.getId(), 1, "%_", "", "").get(0).getTitle());
        assertTrue(dao.getTransactions(owner.getId(), 10, "other books", "", "").isEmpty());
        assertTrue(dao.getTransactions(owner.getId(), 10, "' OR 1=1 --", "", "").isEmpty());
    }

    @Test
    void transactionCategoriesIncludeStoredAndLegacyValues() throws SQLException {
        dao.addTransaction(owner.getId(), "income", "Allowance", 500, null, "2026-01-10", "Cash", null);
        dao.addTransaction(owner.getId(), "expense", "Plan", 100, "Subscription", "2026-01-11", "Other", null);
        dao.addTransaction(other.getId(), "expense", "Private", 20, "Private category", "2026-01-12", "UPI", null);

        assertEquals(List.of("Income", "Subscription"), dao.getTransactionCategories(owner.getId()));
        assertEquals("Allowance", dao.getTransactions(owner.getId(), 10, "", "", "Income").get(0).getTitle());
        assertEquals("Plan", dao.getTransactions(owner.getId(), 10, "", "EXPENSE", "Subscription").get(0).getTitle());
    }

    @Test
    void budgetAndSavingsUpdatesPersist() throws SQLException {
        dao.saveBudget(owner.getId(), "2026-01", 1000);
        dao.saveBudget(owner.getId(), "2026-01", 1500);
        assertEquals(1200, dao.getBudget(owner.getId(), "2026-01", 300).getRemaining(), 0.001);
        dao.saveDailyLimit(owner.getId(), 200);
        assertEquals(200, dao.getDailyLimit(owner.getId()), 0.001);
        assertEquals(0, dao.getDailyLimit(other.getId()), 0.001);

        dao.addGoal(owner.getId(), "Laptop", 1000, 100, "2026-06-01");
        SavingsGoal goal = dao.getGoals(owner.getId()).get(0);
        dao.addGoalMoney(owner.getId(), goal.getId(), 200);
        assertEquals(30, dao.getGoals(owner.getId()).get(0).getPercent());
        dao.deleteGoal(owner.getId(), goal.getId());
        assertTrue(dao.getGoals(owner.getId()).isEmpty());
    }

    @Test
    void debtRepaymentUpdatesBalanceAndLedger() throws SQLException {
        int debtId = dao.createDebt(owner.getId(), "Test Friend", "LENT", 100,
                "2026-01-10", "2026-02-01", "Test debt", null);
        assertTrue(dao.addDebtPayment(owner.getId(), debtId, 35, "2026-01-15"));
        Debt debt = dao.getDebts(owner.getId()).get(0);
        assertEquals(65, debt.getRemainingAmount(), 0.001);
        assertEquals("PARTIALLY_PAID", debt.getStatus());

        assertFalse(dao.addDebtPayment(other.getId(), debtId, 1, "2026-01-15"));
        assertFalse(dao.addDebtPayment(owner.getId(), debtId, 66, "2026-01-15"));
        assertTrue(dao.addDebtPayment(owner.getId(), debtId, 65, "2026-01-20"));
        assertEquals("PAID", dao.getDebts(owner.getId()).get(0).getStatus());
        assertEquals(2, dao.debtPayments(owner.getId(), debtId).size());
        assertEquals(100, dao.transactionTotal(owner.getId(), "EXPENSE", null), 0.001);
        assertEquals(100, dao.transactionTotal(owner.getId(), "INCOME", null), 0.001);
    }

    @Test
    void databaseEnforcesForeignKeys() throws SQLException {
        assertThrows(SQLException.class, () -> dao.addTransaction(-1, "expense", "Invalid owner", 10,
                "Food", "2026-01-10", "Cash", null));
        try (Connection connection = FinoraDatabase.open();
             Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery("PRAGMA foreign_key_check")) {
            assertFalse(rows.next());
        }
    }
}
