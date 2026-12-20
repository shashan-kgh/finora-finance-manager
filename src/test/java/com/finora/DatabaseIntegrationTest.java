package com.finora;

import com.finora.FinoraModels.Debt;
import com.finora.FinoraModels.SavingsGoal;
import com.finora.FinoraModels.SubscriptionMember;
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
import java.time.LocalDate;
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

    private int createTestSubscription() throws SQLException {
        return dao.saveSubscription(owner.getId(), "Demo Music", "Family", 150, "Monthly", "2026-02-01",
                List.of(owner.getFullName(), other.getFullName(), "Guest"),
                List.of(owner.getId(), other.getId(), 0), List.of(owner.getPhone(), other.getPhone(), ""),
                List.of(50.0, 50.0, 50.0));
    }

    @Test
    void subscriptionConfirmationRecordsBothPaymentsOnlyOnce() throws SQLException {
        int subscriptionId = createTestSubscription();
        List<SubscriptionMember> members = dao.getSubscriptionMembers(owner.getId(), subscriptionId);
        assertEquals(3, members.size());
        assertEquals("PAID", members.get(0).getStatus());
        SubscriptionMember participant = members.get(1);
        assertEquals("PENDING", participant.getStatus());
        assertEquals(100, dao.getOwnedSubscriptions(owner.getId()).get(0).getOutstanding(), 0.001);
        assertEquals(150, dao.transactionTotal(owner.getId(), "EXPENSE", null), 0.001);
        assertTrue(dao.getSubscriptionMembers(other.getId(), subscriptionId).isEmpty());

        assertFalse(dao.claimSubscriptionPayment(owner.getId(), participant.getId()));
        assertFalse(dao.decideSubscriptionPayment(owner.getId(), participant.getId(), true));
        assertTrue(dao.claimSubscriptionPayment(other.getId(), participant.getId()));
        assertEquals("AWAITING", dao.getMemberSubscriptions(other.getId()).get(0).getStatus());
        assertFalse(dao.claimSubscriptionPayment(other.getId(), participant.getId()));
        assertFalse(dao.decideSubscriptionPayment(other.getId(), participant.getId(), true));
        assertTrue(dao.decideSubscriptionPayment(owner.getId(), participant.getId(), true));
        assertFalse(dao.decideSubscriptionPayment(owner.getId(), participant.getId(), true));

        assertEquals("PAID", dao.getMemberSubscriptions(other.getId()).get(0).getStatus());
        assertEquals(50, dao.getOwnedSubscriptions(owner.getId()).get(0).getOutstanding(), 0.001);
        assertEquals(50, dao.categoryTotal(owner.getId(), "INCOME", "Subscription Reimbursement", null), 0.001);
        assertEquals(50, dao.categoryTotal(other.getId(), "EXPENSE", "Subscription", null), 0.001);
        assertEquals(2, dao.getTransactions(owner.getId(), 10).size());
        assertEquals(1, dao.getTransactions(other.getId(), 10).size());
        assertEquals(List.of("CONFIRMED", "CLAIMED"), dao.getSubscriptionHistory(owner.getId(), subscriptionId)
                .stream().map(entry -> entry[1]).toList());
    }

    @Test
    void rejectedSubscriptionClaimCanBeReportedAgain() throws SQLException {
        int subscriptionId = createTestSubscription();
        int memberId = dao.getMemberSubscriptions(other.getId()).get(0).getId();
        assertTrue(dao.claimSubscriptionPayment(other.getId(), memberId));
        assertTrue(dao.decideSubscriptionPayment(owner.getId(), memberId, false));
        assertEquals("PENDING", dao.getMemberSubscriptions(other.getId()).get(0).getStatus());
        assertEquals(100, dao.getOwnedSubscriptions(owner.getId()).get(0).getOutstanding(), 0.001);
        assertEquals(0, dao.transactionTotal(owner.getId(), "INCOME", null), 0.001);
        assertTrue(dao.getTransactions(other.getId(), 10).isEmpty());

        assertTrue(dao.claimSubscriptionPayment(other.getId(), memberId));
        assertTrue(dao.decideSubscriptionPayment(owner.getId(), memberId, true));
        assertEquals(List.of("CONFIRMED", "CLAIMED", "REJECTED", "CLAIMED"),
                dao.getSubscriptionHistory(owner.getId(), subscriptionId).stream().map(entry -> entry[1]).toList());
    }

    @Test
    void subscriptionRemindersAndGuestSettlementRespectMembership() throws SQLException {
        int subscriptionId = createTestSubscription();
        List<SubscriptionMember> members = dao.getSubscriptionMembers(owner.getId(), subscriptionId);
        int memberId = members.get(1).getId();
        int guestId = members.get(2).getId();

        assertArrayEquals(new int[] {1, 1, 1}, dao.sendSubscriptionReminders(owner.getId(), subscriptionId, 0));
        assertEquals(1, dao.unreadNotificationCount(other.getId()));
        assertArrayEquals(new int[] {0, 0, 0}, dao.sendSubscriptionReminders(other.getId(), subscriptionId, 0));
        assertFalse(dao.markNameOnlySubscriptionPaid(owner.getId(), memberId));
        assertFalse(dao.markNameOnlySubscriptionPaid(other.getId(), guestId));
        assertTrue(dao.markNameOnlySubscriptionPaid(owner.getId(), guestId));
        assertTrue(dao.decideSubscriptionPayment(owner.getId(), guestId, true));
        assertFalse(dao.markNameOnlySubscriptionPaid(owner.getId(), guestId));

        assertEquals("PAID", dao.getSubscriptionMembers(owner.getId(), subscriptionId).get(2).getStatus());
        assertEquals(50, dao.transactionTotal(owner.getId(), "INCOME", null), 0.001);
        assertTrue(dao.getTransactions(other.getId(), 10).isEmpty());
        assertEquals(50, dao.getOwnedSubscriptions(owner.getId()).get(0).getOutstanding(), 0.001);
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
    void borrowedDebtRepaymentRecordsExpenseAndNotifiesCounterparty() throws SQLException {
        String dueDate = LocalDate.now().minusDays(1).toString();
        int debtId = dao.createDebt(owner.getId(), other.getFullName(), "BORROWED", 125.75,
                "2026-01-10", dueDate, "Test borrowing", other.getId());
        assertTrue(dao.getDebts(owner.getId()).get(0).isOverdue());
        assertEquals(1, dao.unreadNotificationCount(other.getId()));
        assertEquals(125.75, dao.transactionTotal(owner.getId(), "INCOME", null), 0.001);

        assertTrue(dao.addDebtPayment(owner.getId(), debtId, 40.25, "2026-01-15"));
        Debt debt = dao.getDebts(owner.getId()).get(0);
        assertEquals(85.50, debt.getRemainingAmount(), 0.001);
        assertEquals("PARTIALLY_PAID", debt.getStatus());
        assertEquals(40.25, dao.transactionTotal(owner.getId(), "EXPENSE", null), 0.001);
        assertArrayEquals(new int[] {0, 12575, 0, 8550}, dao.debtSummary(owner.getId()));
        assertEquals(2, dao.unreadNotificationCount(other.getId()));
        assertTrue(dao.getDebts(other.getId()).isEmpty());

        String[] payment = dao.debtPayments(owner.getId(), debtId).get(0);
        assertEquals(40.25, Double.parseDouble(payment[0]), 0.001);
        assertEquals("2026-01-15", payment[1]);
        assertEquals("CONFIRMED", payment[2]);
        assertEquals("2026-01-15", dao.getTransactions(owner.getId(), 10).get(0).getDate());
        assertTrue(dao.debtPayments(other.getId(), debtId).isEmpty());

        assertTrue(dao.addDebtPayment(owner.getId(), debtId, 85.50, "2026-01-20"));
        Debt paid = dao.getDebts(owner.getId()).get(0);
        assertEquals("PAID", paid.getStatus());
        assertEquals(0, paid.getRemainingAmount(), 0.001);
        assertFalse(paid.isOverdue());
    }

    @Test
    void rejectedDebtRepaymentsLeaveHistoryAndBalanceUnchanged() throws SQLException {
        int debtId = dao.createDebt(owner.getId(), "Test Friend", "LENT", 25.50,
                "2026-01-10", null, "Test loan", null);
        assertFalse(dao.addDebtPayment(owner.getId(), debtId, 0, "2026-01-15"));
        assertFalse(dao.addDebtPayment(owner.getId(), debtId, -1, "2026-01-15"));
        assertFalse(dao.addDebtPayment(owner.getId(), debtId, 25.51, "2026-01-15"));
        assertFalse(dao.addDebtPayment(other.getId(), debtId, 1, "2026-01-15"));
        assertFalse(dao.addDebtPayment(owner.getId(), -1, 1, "2026-01-15"));

        Debt debt = dao.getDebts(owner.getId()).get(0);
        assertEquals("OPEN", debt.getStatus());
        assertEquals(25.50, debt.getRemainingAmount(), 0.001);
        assertTrue(dao.debtPayments(owner.getId(), debtId).isEmpty());
        assertEquals(1, dao.getTransactions(owner.getId(), 10).size());
        assertEquals(0, dao.transactionTotal(owner.getId(), "INCOME", null), 0.001);

        assertTrue(dao.addDebtPayment(owner.getId(), debtId, 25.50, "2026-01-15"));
        assertFalse(dao.addDebtPayment(owner.getId(), debtId, 1, "2026-01-16"));
        assertEquals(1, dao.debtPayments(owner.getId(), debtId).size());
        assertEquals(2, dao.getTransactions(owner.getId(), 10).size());
    }

    @Test
    void debtSummarySeparatesLentAndBorrowedAmountsInPaise() throws SQLException {
        int lent = dao.createDebt(owner.getId(), "Test Friend", "LENT", 100.25,
                "2026-01-10", null, "Test loan", null);
        int borrowed = dao.createDebt(owner.getId(), "Test Friend", "BORROWED", 60.75,
                "2026-01-10", null, "Test borrowing", null);
        assertTrue(dao.addDebtPayment(owner.getId(), lent, 25.25, "2026-01-15"));
        assertTrue(dao.addDebtPayment(owner.getId(), borrowed, 10.50, "2026-01-15"));

        assertArrayEquals(new int[] {10025, 6075, 7500, 5025}, dao.debtSummary(owner.getId()));
        assertArrayEquals(new int[] {0, 0, 0, 0}, dao.debtSummary(other.getId()));
        assertEquals(86.00, dao.transactionTotal(owner.getId(), "INCOME", null), 0.001);
        assertEquals(110.75, dao.transactionTotal(owner.getId(), "EXPENSE", null), 0.001);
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
