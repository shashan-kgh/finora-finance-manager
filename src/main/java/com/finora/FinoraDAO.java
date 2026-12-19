package com.finora;

import com.finora.FinoraModels.Budget;
import com.finora.FinoraModels.SavingsGoal;
import com.finora.FinoraModels.Transaction;
import com.finora.FinoraModels.User;
import com.finora.FinoraModels.Subscription;
import com.finora.FinoraModels.SubscriptionMember;
import com.finora.FinoraModels.Debt;
import com.finora.FinoraModels.InsightCategory;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** All SQL is kept here. Every query uses PreparedStatement and a user ID when needed. */
public class FinoraDAO {
    // ----- Users and safe login tokens -----
    public boolean phoneExists(String phone) throws SQLException {
        try (Connection connection = FinoraDatabase.open();
             PreparedStatement statement = connection.prepareStatement("SELECT 1 FROM users WHERE phone=?")) {
            statement.setString(1, phone);
            return statement.executeQuery().next();
        }
    }

    public boolean usernameExists(String username) throws SQLException {
        try (Connection connection = FinoraDatabase.open();
             PreparedStatement statement = connection.prepareStatement("SELECT 1 FROM users WHERE username IS NOT NULL AND username<>'' AND username=? COLLATE NOCASE")) {
            statement.setString(1, username);
            return statement.executeQuery().next();
        }
    }

    public User addUser(String name, String username, String dob, String email, String phone, String password) throws SQLException {
        String salt = AppUtil.createSalt();
        String hash = AppUtil.hashPassword(password, salt);
        String sql = "INSERT INTO users(full_name,username,dob,email,phone,password_hash,password_salt) VALUES(?,?,?,?,?,?,?)";
        try (Connection connection = FinoraDatabase.open();
             PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setString(1, name);
            statement.setString(2, username);
            statement.setString(3, dob);
            statement.setString(4, email);
            statement.setString(5, phone);
            statement.setString(6, hash);
            statement.setString(7, salt);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                keys.next();
                return new User(keys.getInt(1), name, dob, email, phone, username);
            }
        }
    }

    public User findUserByPhone(String phone) throws SQLException {
        try (Connection connection = FinoraDatabase.open();
             PreparedStatement statement = connection.prepareStatement("SELECT * FROM users WHERE phone=?")) {
            statement.setString(1, phone);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? readUser(rows) : null;
            }
        }
    }

    public User findUserByUsername(String username) throws SQLException {
        if (username == null || username.trim().isEmpty()) return null;
        String value = username.trim();
        if (value.startsWith("@")) value = value.substring(1);
        try (Connection connection = FinoraDatabase.open();
             PreparedStatement statement = connection.prepareStatement("SELECT * FROM users WHERE username=? COLLATE NOCASE")) {
            statement.setString(1, value);
            try (ResultSet rows = statement.executeQuery()) { return rows.next() ? readUser(rows) : null; }
        }
    }

    public User findUserById(int userId) throws SQLException {
        try (Connection connection = FinoraDatabase.open();
             PreparedStatement statement = connection.prepareStatement("SELECT * FROM users WHERE id=?")) {
            statement.setInt(1, userId);
            try (ResultSet rows = statement.executeQuery()) { return rows.next() ? readUser(rows) : null; }
        }
    }

    public void updateUsername(int userId, String username) throws SQLException {
        try (Connection connection = FinoraDatabase.open();
             PreparedStatement statement = connection.prepareStatement("UPDATE users SET username=? WHERE id=?")) {
            statement.setString(1, username); statement.setInt(2, userId); statement.executeUpdate();
        }
    }

    /**
     * Authenticates a user by matching their User ID / Username OR Phone number and password.
     */
    public User login(String identifier, String password) throws SQLException {
        if (identifier == null || identifier.trim().isEmpty() || password == null) return null;
        String val = identifier.trim();
        if (val.startsWith("@")) val = val.substring(1);

        String sql = "SELECT * FROM users WHERE phone=? OR (username IS NOT NULL AND username=? COLLATE NOCASE)";
        try (Connection connection = FinoraDatabase.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, val);
            statement.setString(2, val);
            try (ResultSet rows = statement.executeQuery()) {
                if (!rows.next()) return null;
                if (!AppUtil.passwordMatches(password, rows.getString("password_salt"), rows.getString("password_hash"))) return null;
                return readUser(rows);
            }
        }
    }

    public String createRememberToken(int userId) throws SQLException {
        String token = UUID.randomUUID().toString() + UUID.randomUUID();
        long expiry = System.currentTimeMillis() + 30L * 24 * 60 * 60 * 1000;
        try (Connection connection = FinoraDatabase.open();
             PreparedStatement statement = connection.prepareStatement("INSERT INTO remember_tokens(user_id,token_hash,expires_at) VALUES(?,?,?)")) {
            statement.setInt(1, userId);
            statement.setString(2, AppUtil.hashToken(token));
            statement.setLong(3, expiry);
            statement.executeUpdate();
        }
        return token;
    }

    public User findRememberedUser(String token) throws SQLException {
        String sql = "SELECT u.* FROM users u JOIN remember_tokens t ON t.user_id=u.id WHERE t.token_hash=? AND t.expires_at>?";
        try (Connection connection = FinoraDatabase.open(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, AppUtil.hashToken(token));
            statement.setLong(2, System.currentTimeMillis());
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? readUser(rows) : null;
            }
        }
    }

    public void removeRememberToken(String token) throws SQLException {
        try (Connection connection = FinoraDatabase.open();
             PreparedStatement statement = connection.prepareStatement("DELETE FROM remember_tokens WHERE token_hash=?")) {
            statement.setString(1, AppUtil.hashToken(token));
            statement.executeUpdate();
        }
    }

    // ----- Transactions and dashboard totals -----
    public void addTransaction(int userId, String type, String title, double amount, String category,
                               String date, String paymentMethod, String description) throws SQLException {
        String normalizedType = "income".equalsIgnoreCase(type) ? "INCOME" : "EXPENSE";
        String sql = "INSERT INTO transactions(user_id,type,title,amount,category,transaction_date,payment_method,description) VALUES(?,?,?,?,?,?,?,?)";
        try (Connection connection = FinoraDatabase.open(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId); statement.setString(2, normalizedType); statement.setString(3, title);
            statement.setDouble(4, amount); statement.setString(5, category); statement.setString(6, date);
            statement.setString(7, paymentMethod); statement.setString(8, description);
            statement.executeUpdate();
        }
    }

    public List<Transaction> getTransactions(int userId, int limit) throws SQLException {
        return getTransactions(userId, limit, "", "", "");
    }

    public List<Transaction> getTransactions(int userId, int limit, String search, String type, String category) throws SQLException {
        List<Transaction> items = new ArrayList<>();
        String sql = """
                SELECT * FROM transactions
                WHERE user_id = ?
                  AND (? = '' OR type = ?)
                  AND (? = '' OR COALESCE(NULLIF(category, ''), 'Income') = ?)
                  AND (? = '' OR instr(lower(title || ' ' || COALESCE(description, '') || ' '
                      || COALESCE(NULLIF(category, ''), 'Income') || ' ' || COALESCE(payment_method, '')), lower(?)) > 0)
                ORDER BY transaction_date DESC, id DESC
                LIMIT ?
                """;
        try (Connection connection = FinoraDatabase.open(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId);
            statement.setString(2, type);
            statement.setString(3, type);
            statement.setString(4, category);
            statement.setString(5, category);
            statement.setString(6, search);
            statement.setString(7, search);
            statement.setInt(8, limit);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) items.add(readTransaction(rows));
            }
        }
        return items;
    }

    public List<String> getTransactionCategories(int userId) throws SQLException {
        List<String> categories = new ArrayList<>();
        String sql = """
                SELECT DISTINCT COALESCE(NULLIF(category, ''), 'Income') AS category
                FROM transactions WHERE user_id = ? ORDER BY category COLLATE NOCASE, category
                """;
        try (Connection connection = FinoraDatabase.open(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) categories.add(rows.getString("category"));
            }
        }
        return categories;
    }

    public List<Transaction> getExpenses(int userId) throws SQLException {
        List<Transaction> items = new ArrayList<>();
        String sql = "SELECT * FROM transactions WHERE user_id=? AND type='EXPENSE' ORDER BY transaction_date DESC,id DESC";
        try (Connection connection = FinoraDatabase.open(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) items.add(readTransaction(rows));
            }
        }
        return items;
    }

    public Transaction getTransaction(int userId, int transactionId) throws SQLException {
        try (Connection connection = FinoraDatabase.open();
             PreparedStatement statement = connection.prepareStatement("SELECT * FROM transactions WHERE id=? AND user_id=?")) {
            statement.setInt(1, transactionId); statement.setInt(2, userId);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? readTransaction(rows) : null;
            }
        }
    }

    public void updateTransaction(int userId, int id, String type, String title, double amount, String category,
                                  String date, String method, String description) throws SQLException {
        String normalizedType = "income".equalsIgnoreCase(type) ? "INCOME" : "EXPENSE";
        String sql = "UPDATE transactions SET type=?,title=?,amount=?,category=?,transaction_date=?,payment_method=?,description=? WHERE id=? AND user_id=?";
        try (Connection connection = FinoraDatabase.open(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, normalizedType); statement.setString(2, title); statement.setDouble(3, amount);
            statement.setString(4, category); statement.setString(5, date); statement.setString(6, method);
            statement.setString(7, description); statement.setInt(8, id); statement.setInt(9, userId);
            statement.executeUpdate();
        }
    }

    public void deleteTransaction(int userId, int id) throws SQLException {
        try (Connection connection = FinoraDatabase.open();
             PreparedStatement statement = connection.prepareStatement("DELETE FROM transactions WHERE id=? AND user_id=?")) {
            statement.setInt(1, id); statement.setInt(2, userId); statement.executeUpdate();
        }
    }

    public double transactionTotal(int userId, String type, String month) throws SQLException {
        String sql = (month == null || month.isBlank())
                ? "SELECT COALESCE(SUM(amount),0) FROM transactions WHERE user_id=? AND type=?"
                : "SELECT COALESCE(SUM(amount),0) FROM transactions WHERE user_id=? AND type=? AND transaction_date LIKE ?";
        try (Connection connection = FinoraDatabase.open(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId);
            statement.setString(2, type);
            if (month != null && !month.isBlank()) {
                statement.setString(3, month + "%");
            }
            try (ResultSet rows = statement.executeQuery()) {
                rows.next();
                return rows.getDouble(1);
            }
        }
    }

    public double categoryTotal(int userId, String type, String category, String month) throws SQLException {
        String sql = (month == null || month.isBlank())
                ? "SELECT COALESCE(SUM(amount),0) FROM transactions WHERE user_id=? AND type=? AND category=?"
                : "SELECT COALESCE(SUM(amount),0) FROM transactions WHERE user_id=? AND type=? AND category=? AND transaction_date LIKE ?";
        try (Connection connection = FinoraDatabase.open(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId);
            statement.setString(2, type);
            statement.setString(3, category);
            if (month != null && !month.isBlank()) {
                statement.setString(4, month + "%");
            }
            try (ResultSet rows = statement.executeQuery()) {
                rows.next();
                return rows.getDouble(1);
            }
        }
    }

    public double todayExpenses(int userId, String today) throws SQLException {
        try (Connection connection = FinoraDatabase.open();
             PreparedStatement statement = connection.prepareStatement("SELECT COALESCE(SUM(amount),0) FROM transactions WHERE user_id=? AND type='EXPENSE' AND transaction_date=?")) {
            statement.setInt(1, userId); statement.setString(2, today);
            try (ResultSet rows = statement.executeQuery()) { rows.next(); return rows.getDouble(1); }
        }
    }

    public double receivedSplitMoney(int userId, String month) throws SQLException {
        String sql = (month == null || month.isBlank())
                ? "SELECT COALESCE(SUM(s.share_amount),0) FROM expense_splits s JOIN shared_expenses e ON e.id=s.shared_expense_id JOIN split_groups g ON g.id=e.group_id WHERE g.user_id=? AND s.member_user_id<>g.user_id AND s.settled=1"
                : "SELECT COALESCE(SUM(s.share_amount),0) FROM expense_splits s JOIN shared_expenses e ON e.id=s.shared_expense_id JOIN split_groups g ON g.id=e.group_id WHERE g.user_id=? AND s.member_user_id<>g.user_id AND s.settled=1 AND e.expense_date LIKE ?";
        try (Connection connection = FinoraDatabase.open(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId);
            if (month != null && !month.isBlank()) {
                statement.setString(2, month + "%");
            }
            try (ResultSet rows = statement.executeQuery()) {
                rows.next();
                return rows.getDouble(1);
            }
        }
    }

    // ----- Budgets, goals, settings, and notifications -----
    public void saveBudget(int userId, String month, double amount) throws SQLException {
        String sql = "INSERT INTO budgets(user_id,month,amount) VALUES(?,?,?) ON CONFLICT(user_id,month) DO UPDATE SET amount=excluded.amount";
        try (Connection connection = FinoraDatabase.open(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId); statement.setString(2, month); statement.setDouble(3, amount); statement.executeUpdate();
        }
    }

    public Budget getBudget(int userId, String month, double spent) throws SQLException {
        try (Connection connection = FinoraDatabase.open();
             PreparedStatement statement = connection.prepareStatement("SELECT amount FROM budgets WHERE user_id=? AND month=?")) {
            statement.setInt(1, userId); statement.setString(2, month);
            try (ResultSet rows = statement.executeQuery()) {
                return new Budget(month, rows.next() ? rows.getDouble(1) : 0, spent);
            }
        }
    }

    public void saveDailyLimit(int userId, double amount) throws SQLException {
        String sql = "INSERT INTO daily_limits(user_id,amount) VALUES(?,?) ON CONFLICT(user_id) DO UPDATE SET amount=excluded.amount";
        try (Connection connection = FinoraDatabase.open(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId); statement.setDouble(2, amount); statement.executeUpdate();
        }
    }

    public double getDailyLimit(int userId) throws SQLException {
        try (Connection connection = FinoraDatabase.open();
             PreparedStatement statement = connection.prepareStatement("SELECT amount FROM daily_limits WHERE user_id=?")) {
            statement.setInt(1, userId);
            try (ResultSet rows = statement.executeQuery()) { return rows.next() ? rows.getDouble(1) : 0; }
        }
    }

    public void addGoal(int userId, String name, double target, double saved, String date) throws SQLException {
        String sql = "INSERT INTO savings_goals(user_id,name,target_amount,saved_amount,target_date) VALUES(?,?,?,?,?)";
        try (Connection connection = FinoraDatabase.open(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId); statement.setString(2, name); statement.setDouble(3, target);
            statement.setDouble(4, saved); statement.setString(5, date); statement.executeUpdate();
        }
    }

    public List<SavingsGoal> getGoals(int userId) throws SQLException {
        List<SavingsGoal> goals = new ArrayList<>();
        try (Connection connection = FinoraDatabase.open();
             PreparedStatement statement = connection.prepareStatement("SELECT * FROM savings_goals WHERE user_id=? ORDER BY id DESC")) {
            statement.setInt(1, userId);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) goals.add(new SavingsGoal(rows.getInt("id"), rows.getString("name"), rows.getDouble("target_amount"), rows.getDouble("saved_amount"), rows.getString("target_date")));
            }
        }
        return goals;
    }

    public void addGoalMoney(int userId, int goalId, double money) throws SQLException {
        try (Connection connection = FinoraDatabase.open();
             PreparedStatement statement = connection.prepareStatement("UPDATE savings_goals SET saved_amount=saved_amount+? WHERE id=? AND user_id=?")) {
            statement.setDouble(1, money); statement.setInt(2, goalId); statement.setInt(3, userId); statement.executeUpdate();
        }
    }

    public void deleteGoal(int userId, int goalId) throws SQLException {
        try (Connection connection = FinoraDatabase.open();
             PreparedStatement statement = connection.prepareStatement("DELETE FROM savings_goals WHERE id=? AND user_id=?")) {
            statement.setInt(1, goalId); statement.setInt(2, userId); statement.executeUpdate();
        }
    }

    public String getTheme(int userId) throws SQLException {
        try (Connection connection = FinoraDatabase.open();
             PreparedStatement statement = connection.prepareStatement("SELECT theme FROM user_settings WHERE user_id=?")) {
            statement.setInt(1, userId);
            try (ResultSet rows = statement.executeQuery()) { return rows.next() ? rows.getString(1) : "light"; }
        }
    }

    public void saveTheme(int userId, String theme) throws SQLException {
        if (!"light".equals(theme)) theme = "dark";
        String sql = "INSERT INTO user_settings(user_id,theme) VALUES(?,?) ON CONFLICT(user_id) DO UPDATE SET theme=excluded.theme";
        try (Connection connection = FinoraDatabase.open(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId); statement.setString(2, theme); statement.executeUpdate();
        }
    }

    public void addNotification(int userId, String message) throws SQLException {
        try (Connection connection = FinoraDatabase.open();
             PreparedStatement statement = connection.prepareStatement("INSERT INTO notifications(user_id,message) VALUES(?,?)")) {
            statement.setInt(1, userId); statement.setString(2, message); statement.executeUpdate();
        }
    }

    public List<String[]> getNotifications(int userId) throws SQLException {
        List<String[]> items = new ArrayList<>();
        try (Connection connection = FinoraDatabase.open();
             PreparedStatement statement = connection.prepareStatement("SELECT id,message,created_at,is_read FROM notifications WHERE user_id=? ORDER BY id DESC")) {
            statement.setInt(1, userId);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) items.add(new String[] {rows.getString(1), rows.getString(2), rows.getString(3), rows.getString(4)});
            }
        }
        return items;
    }

    public int unreadNotificationCount(int userId) throws SQLException {
        try (Connection connection = FinoraDatabase.open();
             PreparedStatement statement = connection.prepareStatement("SELECT COUNT(*) FROM notifications WHERE user_id=? AND is_read=0")) {
            statement.setInt(1, userId);
            try (ResultSet rows = statement.executeQuery()) { rows.next(); return rows.getInt(1); }
        }
    }

    public void markNotificationRead(int userId, int notificationId) throws SQLException {
        try (Connection connection = FinoraDatabase.open();
             PreparedStatement statement = connection.prepareStatement("UPDATE notifications SET is_read=1 WHERE user_id=? AND id=?")) {
            statement.setInt(1, userId); statement.setInt(2, notificationId); statement.executeUpdate();
        }
    }

    // ----- Split expenses -----
    public int createGroup(int userId, String name) throws SQLException {
        try (Connection connection = FinoraDatabase.open();
             PreparedStatement statement = connection.prepareStatement("INSERT INTO split_groups(user_id,name) VALUES(?,?)", Statement.RETURN_GENERATED_KEYS)) {
            statement.setInt(1, userId); statement.setString(2, name); statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) { keys.next(); return keys.getInt(1); }
        }
    }

    public void addFriend(int userId, int groupId, int friendUserId, String name) throws SQLException {
        String sql = "INSERT INTO split_friends(group_id,name,friend_user_id) SELECT ?,?,? WHERE EXISTS(SELECT 1 FROM split_groups WHERE id=? AND user_id=?)";
        try (Connection connection = FinoraDatabase.open(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, groupId); statement.setString(2, name); statement.setInt(3, friendUserId); statement.setInt(4, groupId); statement.setInt(5, userId); statement.executeUpdate();
        } catch (SQLException exception) {
            if (exception.getMessage() != null && exception.getMessage().toLowerCase().contains("unique")) throw new IllegalArgumentException("That friend is already in this group.", exception);
            throw exception;
        }
    }

    public List<String[]> getGroupOptions(int userId) throws SQLException {
        List<String[]> groups = new ArrayList<>();
        String sql = "SELECT g.id,g.name,COALESCE(GROUP_CONCAT(u.username), '') FROM split_groups g LEFT JOIN split_friends f ON f.group_id=g.id LEFT JOIN users u ON u.id=f.friend_user_id WHERE g.user_id=? GROUP BY g.id ORDER BY g.name";
        try (Connection connection = FinoraDatabase.open(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId); try (ResultSet rows = statement.executeQuery()) { while (rows.next()) groups.add(new String[] {rows.getString(1), rows.getString(2), rows.getString(3)}); }
        }
        return groups;
    }

    public List<String[]> getSavedFriendAccounts(int userId) throws SQLException {
        List<String[]> friends = new ArrayList<>();
        String sql = "SELECT g.id,g.name,f.friend_user_id,u.full_name,u.username FROM split_friends f JOIN split_groups g ON g.id=f.group_id JOIN users u ON u.id=f.friend_user_id WHERE g.user_id=? ORDER BY g.name,u.username";
        try (Connection connection = FinoraDatabase.open(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId); try (ResultSet rows = statement.executeQuery()) { while (rows.next()) friends.add(new String[] {rows.getString(1), rows.getString(2), rows.getString(3), rows.getString(4), rows.getString(5)}); }
        }
        return friends;
    }

    public void removeFriendFromGroup(int userId, int groupId, int friendUserId) throws SQLException {
        String sql = "DELETE FROM split_friends WHERE group_id=? AND friend_user_id=? AND EXISTS(SELECT 1 FROM split_groups WHERE id=? AND user_id=?)";
        try (Connection connection = FinoraDatabase.open(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, groupId); statement.setInt(2, friendUserId); statement.setInt(3, groupId); statement.setInt(4, userId); statement.executeUpdate();
        }
    }

    public List<String> getGroupNames(int userId) throws SQLException {
        List<String> names = new ArrayList<>();
        try (Connection connection = FinoraDatabase.open();
             PreparedStatement statement = connection.prepareStatement("SELECT name FROM split_groups WHERE user_id=? ORDER BY name")) {
            statement.setInt(1, userId);
            try (ResultSet rows = statement.executeQuery()) { while (rows.next()) names.add(rows.getString(1)); }
        }
        return names;
    }

    // ----- Friend Requests & Friendships -----
    public String sendFriendRequest(int senderId, String targetUsername) throws SQLException {
        if (targetUsername == null || targetUsername.trim().isEmpty()) {
            throw new IllegalArgumentException("Enter a FINORA username.");
        }
        User target = findUserByUsername(targetUsername);
        if (target == null) {
            String clean = targetUsername.trim().replace("@", "");
            throw new IllegalArgumentException("Username @" + clean + " does not exist.");
        }
        if (target.getId() == senderId) {
            throw new IllegalArgumentException("You cannot send a friend request to yourself.");
        }

        try (Connection connection = FinoraDatabase.open()) {
            String checkSql = "SELECT id, sender_id, receiver_id, status FROM friend_requests WHERE (sender_id=? AND receiver_id=?) OR (sender_id=? AND receiver_id=?)";
            try (PreparedStatement checkStmt = connection.prepareStatement(checkSql)) {
                checkStmt.setInt(1, senderId);
                checkStmt.setInt(2, target.getId());
                checkStmt.setInt(3, target.getId());
                checkStmt.setInt(4, senderId);
                try (ResultSet rs = checkStmt.executeQuery()) {
                    if (rs.next()) {
                        int reqId = rs.getInt("id");
                        int existingSender = rs.getInt("sender_id");
                        String status = rs.getString("status");

                        if ("ACCEPTED".equalsIgnoreCase(status)) {
                            throw new IllegalArgumentException("You are already friends with @" + target.getUsername() + ".");
                        } else if ("PENDING".equalsIgnoreCase(status)) {
                            if (existingSender == senderId) {
                                throw new IllegalArgumentException("A friend request to @" + target.getUsername() + " is already pending.");
                            } else {
                                acceptFriendRequest(reqId, senderId);
                                return "You and @" + target.getUsername() + " are now friends!";
                            }
                        } else {
                            String updateSql = "UPDATE friend_requests SET sender_id=?, receiver_id=?, status='PENDING', updated_at=CURRENT_TIMESTAMP WHERE id=?";
                            try (PreparedStatement updateStmt = connection.prepareStatement(updateSql)) {
                                updateStmt.setInt(1, senderId);
                                updateStmt.setInt(2, target.getId());
                                updateStmt.setInt(3, reqId);
                                updateStmt.executeUpdate();
                            }
                            User sender = findUserById(senderId);
                            addNotification(target.getId(), "Friend request: @" + (sender != null ? sender.getUsername() : "someone") + " sent you a friend request.");
                            return "Friend request sent to @" + target.getUsername() + "!";
                        }
                    }
                }
            }

            String insertSql = "INSERT INTO friend_requests(sender_id, receiver_id, status) VALUES(?,?, 'PENDING')";
            try (PreparedStatement insertStmt = connection.prepareStatement(insertSql)) {
                insertStmt.setInt(1, senderId);
                insertStmt.setInt(2, target.getId());
                insertStmt.executeUpdate();
            }

            User sender = findUserById(senderId);
            addNotification(target.getId(), "Friend request: @" + (sender != null ? sender.getUsername() : "someone") + " sent you a friend request.");
            return "Friend request sent to @" + target.getUsername() + "!";
        }
    }

    public List<User> getFriends(int userId) throws SQLException {
        List<User> list = new ArrayList<>();
        String sql = "SELECT u.id, u.full_name, u.dob, u.email, u.phone, u.username " +
                     "FROM users u " +
                     "JOIN friend_requests fr ON ((fr.sender_id=? AND fr.receiver_id=u.id) OR (fr.receiver_id=? AND fr.sender_id=u.id)) " +
                     "WHERE fr.status='ACCEPTED' " +
                     "ORDER BY u.full_name COLLATE NOCASE";
        try (Connection connection = FinoraDatabase.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId);
            statement.setInt(2, userId);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    list.add(readUser(rows));
                }
            }
        }
        return list;
    }

    public List<String[]> getPendingReceivedFriendRequests(int userId) throws SQLException {
        List<String[]> list = new ArrayList<>();
        String sql = "SELECT fr.id, u.id, u.full_name, u.username, u.phone, fr.created_at " +
                     "FROM friend_requests fr " +
                     "JOIN users u ON u.id = fr.sender_id " +
                     "WHERE fr.receiver_id=? AND fr.status='PENDING' " +
                     "ORDER BY fr.id DESC";
        try (Connection connection = FinoraDatabase.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    list.add(new String[] {
                        String.valueOf(rows.getInt(1)),
                        String.valueOf(rows.getInt(2)),
                        rows.getString(3),
                        rows.getString(4),
                        rows.getString(5),
                        rows.getString(6)
                    });
                }
            }
        }
        return list;
    }

    public List<String[]> getPendingSentFriendRequests(int userId) throws SQLException {
        List<String[]> list = new ArrayList<>();
        String sql = "SELECT fr.id, u.id, u.full_name, u.username, u.phone, fr.created_at " +
                     "FROM friend_requests fr " +
                     "JOIN users u ON u.id = fr.receiver_id " +
                     "WHERE fr.sender_id=? AND fr.status='PENDING' " +
                     "ORDER BY fr.id DESC";
        try (Connection connection = FinoraDatabase.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    list.add(new String[] {
                        String.valueOf(rows.getInt(1)),
                        String.valueOf(rows.getInt(2)),
                        rows.getString(3),
                        rows.getString(4),
                        rows.getString(5),
                        rows.getString(6)
                    });
                }
            }
        }
        return list;
    }

    public int pendingFriendRequestCount(int userId) throws SQLException {
        String sql = "SELECT COUNT(*) FROM friend_requests WHERE receiver_id=? AND status='PENDING'";
        try (Connection connection = FinoraDatabase.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId);
            try (ResultSet rows = statement.executeQuery()) {
                rows.next();
                return rows.getInt(1);
            }
        }
    }

    public boolean acceptFriendRequest(int requestId, int receiverId) throws SQLException {
        int senderId = 0;
        try (Connection connection = FinoraDatabase.open()) {
            String findSql = "SELECT sender_id FROM friend_requests WHERE id=? AND receiver_id=? AND status='PENDING'";
            try (PreparedStatement findStmt = connection.prepareStatement(findSql)) {
                findStmt.setInt(1, requestId);
                findStmt.setInt(2, receiverId);
                try (ResultSet rs = findStmt.executeQuery()) {
                    if (rs.next()) {
                        senderId = rs.getInt(1);
                    } else {
                        return false;
                    }
                }
            }

            String updateSql = "UPDATE friend_requests SET status='ACCEPTED', updated_at=CURRENT_TIMESTAMP WHERE id=?";
            try (PreparedStatement updateStmt = connection.prepareStatement(updateSql)) {
                updateStmt.setInt(1, requestId);
                updateStmt.executeUpdate();
            }
        }

        User receiver = findUserById(receiverId);
        if (senderId > 0 && receiver != null) {
            addNotification(senderId, "@" + receiver.getUsername() + " (" + receiver.getFullName() + ") accepted your friend request!");
        }
        markFriendRequestNotificationRead(receiverId);
        return true;
    }

    public boolean rejectFriendRequest(int requestId, int receiverId) throws SQLException {
        try (Connection connection = FinoraDatabase.open()) {
            String updateSql = "UPDATE friend_requests SET status='REJECTED', updated_at=CURRENT_TIMESTAMP WHERE id=? AND receiver_id=? AND status='PENDING'";
            try (PreparedStatement updateStmt = connection.prepareStatement(updateSql)) {
                updateStmt.setInt(1, requestId);
                updateStmt.setInt(2, receiverId);
                int count = updateStmt.executeUpdate();
                if (count > 0) {
                    markFriendRequestNotificationRead(receiverId);
                    return true;
                }
            }
        }
        return false;
    }

    public boolean cancelSentFriendRequest(int requestId, int senderId) throws SQLException {
        try (Connection connection = FinoraDatabase.open();
             PreparedStatement statement = connection.prepareStatement("DELETE FROM friend_requests WHERE id=? AND sender_id=? AND status='PENDING'")) {
            statement.setInt(1, requestId);
            statement.setInt(2, senderId);
            return statement.executeUpdate() > 0;
        }
    }

    public boolean removeFriend(int userId, int friendId) throws SQLException {
        try (Connection connection = FinoraDatabase.open();
             PreparedStatement statement = connection.prepareStatement("DELETE FROM friend_requests WHERE ((sender_id=? AND receiver_id=?) OR (sender_id=? AND receiver_id=?)) AND status='ACCEPTED'")) {
            statement.setInt(1, userId);
            statement.setInt(2, friendId);
            statement.setInt(3, friendId);
            statement.setInt(4, userId);
            return statement.executeUpdate() > 0;
        }
    }

    public void markFriendRequestNotificationRead(int userId) throws SQLException {
        try (Connection connection = FinoraDatabase.open();
             PreparedStatement statement = connection.prepareStatement("UPDATE notifications SET is_read=1 WHERE user_id=? AND message LIKE '%friend request%'")) {
            statement.setInt(1, userId);
            statement.executeUpdate();
        }
    }

    public void saveSplit(int userId, String title, double total, String paidBy, String date,
                          List<String> people, List<Double> shares, List<Integer> memberIds,
                          List<String> phones, String groupName, int transactionId) throws SQLException {
        try (Connection connection = FinoraDatabase.open()) {
            connection.setAutoCommit(false);
            try {
                int groupId;
                try (PreparedStatement group = connection.prepareStatement("INSERT INTO split_groups(user_id,name) VALUES(?,?)", Statement.RETURN_GENERATED_KEYS)) {
                    group.setInt(1, userId); group.setString(2, groupName); group.executeUpdate();
                    try (ResultSet keys = group.getGeneratedKeys()) { keys.next(); groupId = keys.getInt(1); }
                }
                int expenseId;
                String expenseSql = "INSERT INTO shared_expenses(group_id,title,total_amount,paid_by,expense_date,transaction_id) VALUES(?,?,?,?,?,?)";
                try (PreparedStatement expense = connection.prepareStatement(expenseSql, Statement.RETURN_GENERATED_KEYS)) {
                    expense.setInt(1, groupId); expense.setString(2, title); expense.setDouble(3, total);
                    expense.setString(4, paidBy); expense.setString(5, date);
                    if (transactionId == 0) expense.setNull(6, Types.INTEGER); else expense.setInt(6, transactionId);
                    expense.executeUpdate();
                    try (ResultSet keys = expense.getGeneratedKeys()) { keys.next(); expenseId = keys.getInt(1); }
                }
                String splitSql = "INSERT INTO expense_splits(shared_expense_id,friend_name,share_amount,member_user_id,member_phone,settled) VALUES(?,?,?,?,?,?)";
                try (PreparedStatement split = connection.prepareStatement(splitSql)) {
                    for (int i = 0; i < people.size(); i++) {
                        split.setInt(1, expenseId); split.setString(2, people.get(i)); split.setDouble(3, shares.get(i));
                        if (memberIds.get(i) > 0) split.setInt(4, memberIds.get(i)); else split.setNull(4, Types.INTEGER);
                        if (phones.get(i) == null || phones.get(i).isBlank()) split.setNull(5, Types.VARCHAR); else split.setString(5, phones.get(i));
                        split.setInt(6, memberIds.get(i) == userId ? 1 : 0); split.addBatch();
                    }
                    split.executeBatch();
                }
                connection.commit();
            } catch (Exception exception) {
                connection.rollback();
                if (exception instanceof SQLException) throw (SQLException) exception;
                throw new SQLException("Could not save split expense", exception);
            }
        }
    }

    public List<String[]> getPendingShares(int userId) throws SQLException {
        List<String[]> items = new ArrayList<>();
        String sql = "SELECT s.id,e.title,s.share_amount,e.paid_by,e.expense_date FROM expense_splits s JOIN shared_expenses e ON e.id=s.shared_expense_id WHERE s.member_user_id=? AND s.settled=0 ORDER BY e.expense_date DESC";
        try (Connection connection = FinoraDatabase.open(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId);
            try (ResultSet rows = statement.executeQuery()) { while (rows.next()) items.add(new String[] {rows.getString(1), rows.getString(2), rows.getString(3), rows.getString(4), rows.getString(5)}); }
        }
        return items;
    }

    public List<String[]> getReceivedSplits(int userId) throws SQLException {
        List<String[]> items = new ArrayList<>();
        String sql = "SELECT e.title,COUNT(s.id),SUM(s.share_amount),SUM(CASE WHEN s.settled=1 THEN 1 ELSE 0 END),SUM(CASE WHEN s.settled=1 AND s.member_user_id<>g.user_id THEN s.share_amount ELSE 0 END) FROM shared_expenses e JOIN split_groups g ON g.id=e.group_id JOIN expense_splits s ON s.shared_expense_id=e.id WHERE g.user_id=? GROUP BY e.id ORDER BY e.expense_date DESC";
        try (Connection connection = FinoraDatabase.open(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId);
            try (ResultSet rows = statement.executeQuery()) { while (rows.next()) items.add(new String[] {rows.getString(1), rows.getString(2), rows.getString(3), rows.getString(4), rows.getString(5)}); }
        }
        return items;
    }

    /** Marks one member's share paid and records the matching expense in one database transaction. */
    public boolean markSharePaid(int memberId, int shareId) throws SQLException {
        try (Connection connection = FinoraDatabase.open()) {
            connection.setAutoCommit(false);
            try {
                double amount; String title; String date;
                String check = "SELECT s.share_amount,e.title,e.expense_date FROM expense_splits s JOIN shared_expenses e ON e.id=s.shared_expense_id WHERE s.id=? AND s.member_user_id=? AND s.settled=0";
                try (PreparedStatement statement = connection.prepareStatement(check)) {
                    statement.setInt(1, shareId); statement.setInt(2, memberId);
                    try (ResultSet rows = statement.executeQuery()) {
                        if (!rows.next()) { connection.rollback(); return false; }
                        amount = rows.getDouble(1); title = rows.getString(2); date = rows.getString(3);
                    }
                }
                try (PreparedStatement statement = connection.prepareStatement("UPDATE expense_splits SET settled=1 WHERE id=? AND member_user_id=? AND settled=0")) {
                    statement.setInt(1, shareId); statement.setInt(2, memberId);
                    if (statement.executeUpdate() != 1) { connection.rollback(); return false; }
                }
                try (PreparedStatement statement = connection.prepareStatement("INSERT INTO transactions(user_id,type,title,amount,category,transaction_date,payment_method,description) VALUES(?,'EXPENSE',?,?,'Shared expense',?,'Other','Paid shared expense')")) {
                    statement.setInt(1, memberId); statement.setString(2, title); statement.setDouble(3, amount); statement.setString(4, date); statement.executeUpdate();
                }
                connection.commit();
                return true;
            } catch (Exception exception) {
                connection.rollback();
                if (exception instanceof SQLException) throw (SQLException) exception;
                throw new SQLException("Could not mark this share paid", exception);
            }
        }
    }

    public int getPayerId(int shareId) throws SQLException {
        String sql = "SELECT g.user_id FROM expense_splits s JOIN shared_expenses e ON e.id=s.shared_expense_id JOIN split_groups g ON g.id=e.group_id WHERE s.id=?";
        try (Connection connection = FinoraDatabase.open(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, shareId);
            try (ResultSet rows = statement.executeQuery()) { return rows.next() ? rows.getInt(1) : 0; }
        }
    }

    // ----- Subscription splitter -----
    public void saveCustomPlatform(int userId, String name) throws SQLException {
        if (!AppUtil.hasText(name)) return;
        String sql = "INSERT INTO custom_platforms(user_id,name) VALUES(?,?) ON CONFLICT(user_id,name) DO NOTHING";
        try (Connection connection = FinoraDatabase.open(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId); statement.setString(2, name.trim()); statement.executeUpdate();
        }
    }

    public List<String> getCustomPlatforms(int userId) throws SQLException {
        List<String> names = new ArrayList<>();
        try (Connection connection = FinoraDatabase.open(); PreparedStatement statement = connection.prepareStatement("SELECT name FROM custom_platforms WHERE user_id=? ORDER BY name")) {
            statement.setInt(1, userId);
            try (ResultSet rows = statement.executeQuery()) { while (rows.next()) names.add(rows.getString(1)); }
        }
        return names;
    }

    /** Saves the owner's full subscription expense and every participant in one transaction. */
    public int saveSubscription(int ownerId, String platform, String plan, double cost, String frequency, String nextDate,
                                List<String> names, List<Integer> memberIds, List<String> phones, List<Double> shares) throws SQLException {
        try (Connection connection = FinoraDatabase.open()) {
            connection.setAutoCommit(false);
            try {
                int expenseId;
                String title = platform + (AppUtil.hasText(plan) ? " " + plan : "") + " subscription";
                try (PreparedStatement expense = connection.prepareStatement("INSERT INTO transactions(user_id,type,title,amount,category,transaction_date,payment_method,description) VALUES(?,'EXPENSE',?,?,'Subscription',?,'Other','Subscription owner payment')", Statement.RETURN_GENERATED_KEYS)) {
                    expense.setInt(1, ownerId); expense.setString(2, title); expense.setDouble(3, cost); expense.setString(4, java.time.LocalDate.now().toString()); expense.executeUpdate();
                    try (ResultSet keys = expense.getGeneratedKeys()) { keys.next(); expenseId = keys.getInt(1); }
                }
                int subscriptionId;
                String sql = "INSERT INTO subscriptions(user_id,name,monthly_cost,next_date,participants,plan_name,billing_frequency,expense_transaction_id) VALUES(?,?,?,?,?,?,?,?)";
                try (PreparedStatement subscription = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                    subscription.setInt(1, ownerId); subscription.setString(2, platform); subscription.setDouble(3, cost); subscription.setString(4, nextDate);
                    subscription.setString(5, String.valueOf(names.size())); subscription.setString(6, plan); subscription.setString(7, frequency); subscription.setInt(8, expenseId); subscription.executeUpdate();
                    try (ResultSet keys = subscription.getGeneratedKeys()) { keys.next(); subscriptionId = keys.getInt(1); }
                }
                String memberSql = "INSERT INTO subscription_members(subscription_id,member_name,member_user_id,member_phone,share_amount,payment_status) VALUES(?,?,?,?,?,?)";
                try (PreparedStatement member = connection.prepareStatement(memberSql)) {
                    for (int i = 0; i < names.size(); i++) {
                        member.setInt(1, subscriptionId); member.setString(2, names.get(i));
                        if (memberIds.get(i) > 0) member.setInt(3, memberIds.get(i)); else member.setNull(3, Types.INTEGER);
                        member.setString(4, phones.get(i)); member.setDouble(5, shares.get(i));
                        member.setString(6, memberIds.get(i) == ownerId ? "PAID" : "PENDING"); member.addBatch();
                    }
                    member.executeBatch();
                }
                connection.commit();
                return subscriptionId;
            } catch (Exception exception) {
                connection.rollback();
                if (exception instanceof SQLException) throw (SQLException) exception;
                throw new SQLException("Could not save subscription", exception);
            }
        }
    }

    public List<Subscription> getOwnedSubscriptions(int ownerId) throws SQLException {
        List<Subscription> items = new ArrayList<>();
        String sql = "SELECT s.id,s.name,s.plan_name,s.monthly_cost,s.billing_frequency,s.next_date,COALESCE(SUM(CASE WHEN m.payment_status<>'PAID' THEN m.share_amount ELSE 0 END),0),COUNT(m.id) FROM subscriptions s LEFT JOIN subscription_members m ON m.subscription_id=s.id WHERE s.user_id=? GROUP BY s.id ORDER BY s.id DESC";
        try (Connection connection = FinoraDatabase.open(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, ownerId);
            try (ResultSet rows = statement.executeQuery()) { while (rows.next()) items.add(new Subscription(rows.getInt(1), rows.getString(2), rows.getString(3), rows.getDouble(4), rows.getString(5), rows.getString(6), rows.getDouble(7), rows.getInt(8))); }
        }
        return items;
    }

    public List<SubscriptionMember> getSubscriptionMembers(int ownerId, int subscriptionId) throws SQLException {
        List<SubscriptionMember> items = new ArrayList<>();
        String sql = "SELECT m.id,m.subscription_id,m.member_name,COALESCE(m.member_user_id,0),m.share_amount,m.payment_status,s.name,s.plan_name,u.full_name FROM subscription_members m JOIN subscriptions s ON s.id=m.subscription_id JOIN users u ON u.id=s.user_id WHERE s.user_id=? AND s.id=? ORDER BY m.id";
        try (Connection connection = FinoraDatabase.open(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, ownerId); statement.setInt(2, subscriptionId);
            try (ResultSet rows = statement.executeQuery()) { while (rows.next()) items.add(readSubscriptionMember(rows)); }
        }
        return items;
    }

    public List<SubscriptionMember> getMemberSubscriptions(int userId) throws SQLException {
        List<SubscriptionMember> items = new ArrayList<>();
        String sql = "SELECT m.id,m.subscription_id,m.member_name,COALESCE(m.member_user_id,0),m.share_amount,m.payment_status,s.name,s.plan_name,u.full_name FROM subscription_members m JOIN subscriptions s ON s.id=m.subscription_id JOIN users u ON u.id=s.user_id WHERE m.member_user_id=? AND s.user_id<>? ORDER BY s.id DESC";
        try (Connection connection = FinoraDatabase.open(); PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId); statement.setInt(2, userId);
            try (ResultSet rows = statement.executeQuery()) { while (rows.next()) items.add(readSubscriptionMember(rows)); }
        }
        return items;
    }

    public int[] sendSubscriptionReminders(int ownerId, int subscriptionId, int onlyMemberId) throws SQLException {
        int sent = 0, skipped = 0, paid = 0;
        String sql = "SELECT m.id,m.member_user_id,m.share_amount,m.payment_status,s.name,s.plan_name FROM subscription_members m JOIN subscriptions s ON s.id=m.subscription_id WHERE s.user_id=? AND s.id=?";
        try (Connection connection = FinoraDatabase.open(); PreparedStatement select = connection.prepareStatement(sql)) {
            select.setInt(1, ownerId); select.setInt(2, subscriptionId);
            try (ResultSet rows = select.executeQuery()) {
                while (rows.next()) {
                    int memberId = rows.getInt(1); int memberUserId = rows.getInt(2); String status = rows.getString(4);
                    if (onlyMemberId > 0 && memberId != onlyMemberId) continue;
                    if ("PAID".equals(status)) { paid++; continue; }
                    if (memberUserId == 0 || "AWAITING".equals(status)) { skipped++; continue; }
                    String message = "Subscription Payment Reminder: You have a pending payment of ₹" + String.format("%.2f", rows.getDouble(3)) + " for " + rows.getString(5) + " " + rows.getString(6) + ". Please send your share to the subscription owner.";
                    try (PreparedStatement add = connection.prepareStatement("INSERT INTO notifications(user_id,message) VALUES(?,?)")) {
                        add.setInt(1, memberUserId); add.setString(2, message); add.executeUpdate();
                    }
                    try (PreparedStatement update = connection.prepareStatement("UPDATE subscription_members SET notified_at=CURRENT_TIMESTAMP WHERE id=?")) { update.setInt(1, memberId); update.executeUpdate(); }
                    sent++;
                }
            }
        }
        return new int[] {sent, skipped, paid};
    }

    public boolean claimSubscriptionPayment(int userId, int memberId) throws SQLException {
        String find = "SELECT m.share_amount,s.name,s.plan_name,s.user_id FROM subscription_members m JOIN subscriptions s ON s.id=m.subscription_id WHERE m.id=? AND m.member_user_id=? AND m.payment_status='PENDING'";
        try (Connection connection = FinoraDatabase.open()) {
            connection.setAutoCommit(false);
            try (PreparedStatement select = connection.prepareStatement(find)) {
                select.setInt(1, memberId); select.setInt(2, userId);
                try (ResultSet rows = select.executeQuery()) {
                    if (!rows.next()) { connection.rollback(); return false; }
                    double amount = rows.getDouble(1); String name = rows.getString(2); String plan = rows.getString(3); int ownerId = rows.getInt(4);
                    try (PreparedStatement update = connection.prepareStatement("UPDATE subscription_members SET payment_status='AWAITING',claimed_at=CURRENT_TIMESTAMP WHERE id=? AND payment_status='PENDING'")) { update.setInt(1, memberId); if (update.executeUpdate() != 1) { connection.rollback(); return false; } }
                    try (PreparedStatement history = connection.prepareStatement("INSERT INTO subscription_payment_history(subscription_member_id,action,amount,note) VALUES(?,'CLAIMED',?,'Participant reported external payment')")) { history.setInt(1, memberId); history.setDouble(2, amount); history.executeUpdate(); }
                    try (PreparedStatement notice = connection.prepareStatement("INSERT INTO notifications(user_id,message) VALUES(?,?)")) { notice.setInt(1, ownerId); notice.setString(2, "A participant reported paying ₹" + String.format("%.2f", amount) + " for " + name + " " + plan + ". Please confirm receipt in Subscription Splitter."); notice.executeUpdate(); }
                    connection.commit(); return true;
                }
            } catch (Exception exception) { connection.rollback(); if (exception instanceof SQLException) throw (SQLException) exception; throw new SQLException(exception); }
        }
    }

    public boolean decideSubscriptionPayment(int ownerId, int memberId, boolean confirm) throws SQLException {
        String sql = "SELECT m.subscription_id,m.member_name,COALESCE(m.member_user_id,0),m.share_amount,s.name,s.plan_name FROM subscription_members m JOIN subscriptions s ON s.id=m.subscription_id WHERE m.id=? AND s.user_id=? AND m.payment_status='AWAITING'";
        try (Connection connection = FinoraDatabase.open()) {
            connection.setAutoCommit(false);
            try (PreparedStatement select = connection.prepareStatement(sql)) {
                select.setInt(1, memberId); select.setInt(2, ownerId);
                try (ResultSet rows = select.executeQuery()) {
                    if (!rows.next()) { connection.rollback(); return false; }
                    int userId = rows.getInt(3); double amount = rows.getDouble(4); String title = rows.getString(5) + " " + rows.getString(6);
                    if (!confirm) {
                        try (PreparedStatement update = connection.prepareStatement("UPDATE subscription_members SET payment_status='PENDING' WHERE id=?")) { update.setInt(1, memberId); update.executeUpdate(); }
                        if (userId > 0) try (PreparedStatement notice = connection.prepareStatement("INSERT INTO notifications(user_id,message) VALUES(?,?)")) { notice.setInt(1, userId); notice.setString(2, "Your payment claim for " + title + " was rejected. You may report payment again."); notice.executeUpdate(); }
                        try (PreparedStatement history = connection.prepareStatement("INSERT INTO subscription_payment_history(subscription_member_id,action,amount,note) VALUES(?,'REJECTED',?,'Owner rejected payment claim')")) { history.setInt(1, memberId); history.setDouble(2, amount); history.executeUpdate(); }
                    } else {
                        int ownerTransaction = insertTransaction(connection, ownerId, "INCOME", title + " reimbursement", amount, "Subscription Reimbursement", "Subscription reimbursement received");
                        int memberTransaction = 0;
                        if (userId > 0) memberTransaction = insertTransaction(connection, userId, "EXPENSE", title + " subscription", amount, "Subscription", "Subscription share confirmed by owner");
                        try (PreparedStatement update = connection.prepareStatement("UPDATE subscription_members SET payment_status='PAID',confirmed_at=CURRENT_TIMESTAMP,owner_transaction_id=?,member_transaction_id=? WHERE id=? AND payment_status='AWAITING'")) { update.setInt(1, ownerTransaction); if (memberTransaction > 0) update.setInt(2, memberTransaction); else update.setNull(2, Types.INTEGER); update.setInt(3, memberId); if (update.executeUpdate() != 1) { connection.rollback(); return false; } }
                        try (PreparedStatement history = connection.prepareStatement("INSERT INTO subscription_payment_history(subscription_member_id,action,amount,note) VALUES(?,'CONFIRMED',?,'Owner confirmed receipt')")) { history.setInt(1, memberId); history.setDouble(2, amount); history.executeUpdate(); }
                        if (userId > 0) try (PreparedStatement notice = connection.prepareStatement("INSERT INTO notifications(user_id,message) VALUES(?,?)")) { notice.setInt(1, userId); notice.setString(2, "Your ₹" + String.format("%.2f", amount) + " payment for " + title + " was confirmed."); notice.executeUpdate(); }
                    }
                    connection.commit(); return true;
                }
            } catch (Exception exception) { connection.rollback(); if (exception instanceof SQLException) throw (SQLException) exception; throw new SQLException(exception); }
        }
    }

    public boolean markNameOnlySubscriptionPaid(int ownerId, int memberId) throws SQLException {
        String sql = "UPDATE subscription_members SET payment_status='AWAITING' WHERE id=? AND member_user_id IS NULL AND payment_status='PENDING' AND EXISTS(SELECT 1 FROM subscriptions s WHERE s.id=subscription_members.subscription_id AND s.user_id=?)";
        try (Connection connection = FinoraDatabase.open(); PreparedStatement statement = connection.prepareStatement(sql)) { statement.setInt(1, memberId); statement.setInt(2, ownerId); return statement.executeUpdate() == 1; }
    }

    public void deleteSubscription(int ownerId, int subscriptionId) throws SQLException {
        try (Connection connection = FinoraDatabase.open(); PreparedStatement statement = connection.prepareStatement("DELETE FROM subscriptions WHERE id=? AND user_id=?")) { statement.setInt(1, subscriptionId); statement.setInt(2, ownerId); statement.executeUpdate(); }
    }

    public List<String[]> getSubscriptionHistory(int ownerId, int subscriptionId) throws SQLException {
        List<String[]> items = new ArrayList<>();
        String sql = "SELECT m.member_name,h.action,h.amount,h.action_date FROM subscription_payment_history h JOIN subscription_members m ON m.id=h.subscription_member_id JOIN subscriptions s ON s.id=m.subscription_id WHERE s.user_id=? AND s.id=? ORDER BY h.id DESC";
        try (Connection connection = FinoraDatabase.open(); PreparedStatement statement = connection.prepareStatement(sql)) { statement.setInt(1, ownerId); statement.setInt(2, subscriptionId); try (ResultSet rows = statement.executeQuery()) { while (rows.next()) items.add(new String[] {rows.getString(1),rows.getString(2),rows.getString(3),rows.getString(4)}); } }
        return items;
    }

    // ----- Budget alerts and spending insights -----
    public void checkBudgetAlerts(int userId) throws SQLException {
        String month = java.time.YearMonth.now().toString();
        double monthlySpent = spendingTotal(userId, month);
        checkOneBudgetAlert(userId, "MONTHLY", month, getBudget(userId, month, monthlySpent).getAmount(), monthlySpent);
        String day = java.time.LocalDate.now().toString();
        checkOneBudgetAlert(userId, "DAILY", day, getDailyLimit(userId), spendingTotalForDay(userId, day));
    }

    private void checkOneBudgetAlert(int userId, String type, String period, double limit, double spent) throws SQLException {
        if (limit <= 0) return;
        int[] thresholds = {50, 75, 90, 100};
        for (int i = 0; i < thresholds.length; i++) {
            int threshold = thresholds[i];
            if (spent * 100 < limit * threshold) continue;
            String exists = "SELECT 1 FROM budget_alerts WHERE user_id=? AND alert_type=? AND period_key=? AND threshold=?";
            try (Connection connection = FinoraDatabase.open(); PreparedStatement find = connection.prepareStatement(exists)) {
                find.setInt(1,userId); find.setString(2,type); find.setString(3,period); find.setInt(4,threshold);
                if (find.executeQuery().next()) continue;
                try (PreparedStatement add = connection.prepareStatement("INSERT INTO budget_alerts(user_id,alert_type,period_key,threshold) VALUES(?,?,?,?)")) { add.setInt(1,userId); add.setString(2,type); add.setString(3,period); add.setInt(4,threshold); add.executeUpdate(); }
                String wording = threshold == 100 ? "reached or exceeded" : "used " + threshold + "% of";
                try (PreparedStatement notice = connection.prepareStatement("INSERT INTO notifications(user_id,message) VALUES(?,?)")) { notice.setInt(1,userId); notice.setString(2,"Smart budget alert: You have " + wording + " your " + ("DAILY".equals(type) ? "daily spending limit" : "monthly budget") + ". Spent ₹" + String.format("%.2f",spent) + " of ₹" + String.format("%.2f",limit) + "."); notice.executeUpdate(); }
            }
        }
    }

    /**
     * Calculates total spending for a user in a given month (YYYY-MM).
     * Excludes debt transfers so personal expenditure stats remain accurate.
     */
    public double spendingTotal(int userId, String month) throws SQLException {
        return categorySpending(userId, month, null);
    }

    /**
     * Calculates total spending in a specific category for a given month.
     * If category is null, calculates total across all non-debt categories.
     */
    private double categorySpending(int userId, String month, String category) throws SQLException {
        String sql = "SELECT COALESCE(SUM(amount), 0) FROM transactions WHERE user_id=? AND type='EXPENSE' AND transaction_date LIKE ? AND category NOT LIKE 'Debt%'";
        if (category != null) {
            sql = "SELECT COALESCE(SUM(amount), 0) FROM transactions WHERE user_id=? AND type='EXPENSE' AND transaction_date LIKE ? AND category=?";
        }
        try (Connection connection = FinoraDatabase.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId);
            statement.setString(2, month + "%");
            if (category != null) {
                statement.setString(3, category);
            }
            try (ResultSet rows = statement.executeQuery()) {
                rows.next();
                return rows.getDouble(1);
            }
        }
    }

    /**
     * Helper to sum all expense transactions for a single day (YYYY-MM-DD).
     */
    private double spendingTotalForDay(int userId, String day) throws SQLException {
        String sql = "SELECT COALESCE(SUM(amount), 0) FROM transactions WHERE user_id=? AND type='EXPENSE' AND transaction_date=? AND category NOT LIKE 'Debt%'";
        try (Connection connection = FinoraDatabase.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId);
            statement.setString(2, day);
            try (ResultSet rows = statement.executeQuery()) {
                rows.next();
                return rows.getDouble(1);
            }
        }
    }

    /**
     * Gets total spending recorded during the previous calendar month.
     */
    public double lastMonthSpending(int userId) throws SQLException {
        return spendingTotal(userId, java.time.YearMonth.now().minusMonths(1).toString());
    }

    /**
     * Groups spending by category in descending order of amount spent.
     */
    public List<InsightCategory> spendingCategories(int userId, String month) throws SQLException {
        List<InsightCategory> list = new ArrayList<>();
        String sql = "SELECT COALESCE(category, 'Other'), SUM(amount) FROM transactions " +
                     "WHERE user_id=? AND type='EXPENSE' AND transaction_date LIKE ? AND category NOT LIKE 'Debt%' " +
                     "GROUP BY category ORDER BY SUM(amount) DESC";
        try (Connection connection = FinoraDatabase.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId);
            statement.setString(2, month + "%");
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    list.add(new InsightCategory(rows.getString(1), rows.getDouble(2)));
                }
            }
        }
        return list;
    }

    /**
     * Computes the average daily spending on active spending days.
     */
    public double averageDailySpending(int userId, String month) throws SQLException {
        double total = spendingTotal(userId, month);
        int days = 0;
        String sql = "SELECT COUNT(DISTINCT transaction_date) FROM transactions " +
                     "WHERE user_id=? AND type='EXPENSE' AND transaction_date LIKE ? AND category NOT LIKE 'Debt%'";
        try (Connection c = FinoraDatabase.open();
             PreparedStatement p = c.prepareStatement(sql)) {
            p.setInt(1, userId);
            p.setString(2, month + "%");
            try (ResultSet r = p.executeQuery()) {
                r.next();
                days = r.getInt(1);
            }
        }
        return days == 0 ? 0 : total / days;
    }

    /**
     * Finds the single calendar date where the user had the highest expense.
     */
    public String highestSpendingDay(int userId, String month) throws SQLException {
        String sql = "SELECT transaction_date, SUM(amount) FROM transactions " +
                     "WHERE user_id=? AND type='EXPENSE' AND transaction_date LIKE ? AND category NOT LIKE 'Debt%' " +
                     "GROUP BY transaction_date ORDER BY SUM(amount) DESC LIMIT 1";
        try (Connection c = FinoraDatabase.open();
             PreparedStatement p = c.prepareStatement(sql)) {
            p.setInt(1, userId);
            p.setString(2, month + "%");
            try (ResultSet r = p.executeQuery()) {
                return r.next() ? r.getString(1) : "None";
            }
        }
    }

    public List<FinoraModels.MonthlyHistoryItem> getMonthlyHistory(int userId, int monthsCount) throws SQLException {
        List<FinoraModels.MonthlyHistoryItem> list = new ArrayList<>();
        java.time.YearMonth current = java.time.YearMonth.now();
        List<java.time.YearMonth> months = new ArrayList<>();
        for (int i = monthsCount - 1; i >= 0; i--) {
            months.add(current.minusMonths(i));
        }

        Map<String, double[]> data = new HashMap<>();
        String sql = "SELECT strftime('%Y-%m', transaction_date) AS m, " +
                     "SUM(CASE WHEN type='INCOME' THEN amount ELSE 0 END), " +
                     "SUM(CASE WHEN type='EXPENSE' AND category NOT LIKE 'Debt%' THEN amount ELSE 0 END) " +
                     "FROM transactions WHERE user_id=? GROUP BY m";
        try (Connection connection = FinoraDatabase.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId);
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    String m = rows.getString(1);
                    if (m != null) data.put(m, new double[] {rows.getDouble(2), rows.getDouble(3)});
                }
            }
        }

        java.time.format.DateTimeFormatter labelFmt = java.time.format.DateTimeFormatter.ofPattern("MMM");
        for (java.time.YearMonth ym : months) {
            String key = ym.toString();
            String label = ym.format(labelFmt);
            double[] vals = data.getOrDefault(key, new double[] {0.0, 0.0});
            list.add(new FinoraModels.MonthlyHistoryItem(key, label, vals[0], vals[1]));
        }
        return list;
    }

    public List<FinoraModels.WeeklySpendingItem> getWeeklySpending(int userId, String month) throws SQLException {
        List<FinoraModels.WeeklySpendingItem> list = new ArrayList<>();
        String[] labels = {"Week 1 (1–7)", "Week 2 (8–14)", "Week 3 (15–21)", "Week 4 (22–28)", "Week 5 (29–31)"};
        int[][] ranges = {{1, 7}, {8, 14}, {15, 21}, {22, 28}, {29, 31}};

        Map<Integer, Double> dayTotals = new HashMap<>();
        String sql = "SELECT CAST(strftime('%d', transaction_date) AS INTEGER) AS day, SUM(amount) " +
                     "FROM transactions WHERE user_id=? AND type='EXPENSE' AND transaction_date LIKE ? AND category NOT LIKE 'Debt%' " +
                     "GROUP BY day";
        try (Connection connection = FinoraDatabase.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId);
            statement.setString(2, month + "%");
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    dayTotals.put(rows.getInt(1), rows.getDouble(2));
                }
            }
        }

        for (int i = 0; i < ranges.length; i++) {
            double sum = 0;
            for (int d = ranges[i][0]; d <= ranges[i][1]; d++) {
                sum += dayTotals.getOrDefault(d, 0.0);
            }
            list.add(new FinoraModels.WeeklySpendingItem(labels[i], sum));
        }
        return list;
    }

    public List<FinoraModels.PaymentMethodItem> getPaymentMethodBreakdown(int userId, String month) throws SQLException {
        List<FinoraModels.PaymentMethodItem> list = new ArrayList<>();
        String sql = "SELECT COALESCE(payment_method, 'Other') AS pm, SUM(amount), COUNT(*) " +
                     "FROM transactions WHERE user_id=? AND type='EXPENSE' AND transaction_date LIKE ? AND category NOT LIKE 'Debt%' " +
                     "GROUP BY pm ORDER BY SUM(amount) DESC";
        try (Connection connection = FinoraDatabase.open();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, userId);
            statement.setString(2, month + "%");
            try (ResultSet rows = statement.executeQuery()) {
                while (rows.next()) {
                    list.add(new FinoraModels.PaymentMethodItem(rows.getString(1), rows.getDouble(2), rows.getInt(3)));
                }
            }
        }
        return list;
    }

    // DEBT & LOAN MANAGEMENT (I Owe / They Owe)

    /**
     * Creates a new debt record (either LENT or BORROWED) and records the corresponding cash transaction.
     * Uses a database transaction (c.setAutoCommit(false)) to ensure data integrity.
     */
    public int createDebt(int userId, String person, String type, double amount, String date, String due, String description, Integer personUserId) throws SQLException {
        try (Connection c = FinoraDatabase.open()) {
            c.setAutoCommit(false);
            try {
                // Record cash transaction: LENT is an initial expense (cash leaves), BORROWED is an income (cash enters)
                String txType = "LENT".equals(type) ? "EXPENSE" : "INCOME";
                String txTitle = ("LENT".equals(type) ? "Money lent to " : "Money borrowed from ") + person;
                insertTransaction(c, userId, txType, txTitle, amount, "Debt - " + type, "Debt movement", date);

                // Insert into debts table
                String sql = "INSERT INTO debts(user_id, person_name, person_user_id, debt_type, total_amount, remaining_amount, due_date, description) " +
                             "VALUES(?, ?, ?, ?, ?, ?, ?, ?)";
                int id;
                try (PreparedStatement p = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                    p.setInt(1, userId);
                    p.setString(2, person);
                    if (personUserId == null) {
                        p.setNull(3, Types.INTEGER);
                    } else {
                        p.setInt(3, personUserId);
                    }
                    p.setString(4, type);
                    p.setDouble(5, amount);
                    p.setDouble(6, amount);
                    p.setString(7, due);
                    p.setString(8, description);
                    p.executeUpdate();

                    try (ResultSet k = p.getGeneratedKeys()) {
                        k.next();
                        id = k.getInt(1);
                    }
                }

                c.commit();

                // If linked to a registered FINORA user, notify them
                if (personUserId != null) {
                    addNotification(personUserId, "A debt of ₹" + String.format("%.2f", amount) + " was recorded with you as the person involved.");
                }

                return id;
            } catch (Exception e) {
                c.rollback();
                if (e instanceof SQLException) throw (SQLException) e;
                throw new SQLException(e);
            }
        }
    }

    /**
     * Retrieves all debts (both lent and borrowed) for a user.
     */
    public List<Debt> getDebts(int userId) throws SQLException {
        List<Debt> list = new ArrayList<>();
        String sql = "SELECT id, person_name, debt_type, total_amount, remaining_amount, due_date, description, status " +
                     "FROM debts WHERE user_id=? ORDER BY id DESC";
        try (Connection c = FinoraDatabase.open();
             PreparedStatement p = c.prepareStatement(sql)) {
            p.setInt(1, userId);
            try (ResultSet r = p.executeQuery()) {
                while (r.next()) {
                    list.add(new Debt(
                        r.getInt(1),
                        r.getString(2),
                        r.getString(3),
                        r.getDouble(4),
                        r.getDouble(5),
                        r.getString(6),
                        r.getString(7),
                        r.getString(8)
                    ));
                }
            }
        }
        return list;
    }

    /**
     * Records an installment payment towards a debt.
     * Updates remaining amount, updates status to PAID or PARTIALLY_PAID, and logs a balancing cash transaction.
     */
    public boolean addDebtPayment(int userId, int debtId, double amount, String date) throws SQLException {
        try (Connection c = FinoraDatabase.open()) {
            c.setAutoCommit(false);
            try {
                double remaining;
                String type;
                int personUser;
                String person;

                // 1. Fetch current debt details
                try (PreparedStatement p = c.prepareStatement(
                        "SELECT remaining_amount, debt_type, COALESCE(person_user_id, 0), person_name FROM debts WHERE id=? AND user_id=?")) {
                    p.setInt(1, debtId);
                    p.setInt(2, userId);
                    try (ResultSet r = p.executeQuery()) {
                        if (!r.next()) {
                            c.rollback();
                            return false;
                        }
                        remaining = r.getDouble(1);
                        type = r.getString(2);
                        personUser = r.getInt(3);
                        person = r.getString(4);
                    }
                }

                if (amount <= 0 || amount > remaining + 0.001) {
                    c.rollback();
                    return false;
                }

                // 2. Add balancing transaction (repayment on LENT is INCOME; repayment on BORROWED is EXPENSE)
                String txType = "LENT".equals(type) ? "INCOME" : "EXPENSE";
                String txTitle = ("LENT".equals(type) ? "Debt repayment from " : "Debt repayment to ") + person;
                int tx = insertTransaction(c, userId, txType, txTitle, amount, "Debt Repayment", "Debt repayment", date);

                // 3. Insert repayment record
                try (PreparedStatement p = c.prepareStatement(
                        "INSERT INTO debt_payments(debt_id, amount, payment_date, transaction_id) VALUES(?, ?, ?, ?)")) {
                    p.setInt(1, debtId);
                    p.setDouble(2, amount);
                    p.setString(3, date);
                    p.setInt(4, tx);
                    p.executeUpdate();
                }

                // 4. Update debt remaining amount and status
                double left = remaining - amount;
                try (PreparedStatement p = c.prepareStatement(
                        "UPDATE debts SET remaining_amount=?, status=? WHERE id=? AND user_id=?")) {
                    p.setDouble(1, Math.max(0, left));
                    p.setString(2, left <= 0.001 ? "PAID" : "PARTIALLY_PAID");
                    p.setInt(3, debtId);
                    p.setInt(4, userId);
                    p.executeUpdate();
                }

                c.commit();

                if (personUser > 0) {
                    addNotification(personUser, "A ₹" + String.format("%.2f", amount) + " repayment was recorded for your debt with FINORA.");
                }

                return true;
            } catch (Exception e) {
                c.rollback();
                if (e instanceof SQLException) throw (SQLException) e;
                throw new SQLException(e);
            }
        }
    }

    /**
     * Calculates debt summary totals in paise:
     * [0] Total Lent, [1] Total Borrowed, [2] Remaining Lent, [3] Remaining Borrowed
     */
    public int[] debtSummary(int userId) throws SQLException {
        int[] result = new int[4];
        String sql = "SELECT " +
                     "COALESCE(SUM(CASE WHEN debt_type='LENT' THEN total_amount ELSE 0 END), 0), " +
                     "COALESCE(SUM(CASE WHEN debt_type='BORROWED' THEN total_amount ELSE 0 END), 0), " +
                     "COALESCE(SUM(CASE WHEN debt_type='LENT' THEN remaining_amount ELSE 0 END), 0), " +
                     "COALESCE(SUM(CASE WHEN debt_type='BORROWED' THEN remaining_amount ELSE 0 END), 0) " +
                     "FROM debts WHERE user_id=?";
        try (Connection c = FinoraDatabase.open();
             PreparedStatement p = c.prepareStatement(sql)) {
            p.setInt(1, userId);
            try (ResultSet r = p.executeQuery()) {
                r.next();
                result[0] = (int) Math.round(r.getDouble(1) * 100);
                result[1] = (int) Math.round(r.getDouble(2) * 100);
                result[2] = (int) Math.round(r.getDouble(3) * 100);
                result[3] = (int) Math.round(r.getDouble(4) * 100);
            }
        }
        return result;
    }

    /**
     * Retrieves the history of repayments made towards a specific debt.
     */
    public List<String[]> debtPayments(int userId, int debtId) throws SQLException {
        List<String[]> list = new ArrayList<>();
        String sql = "SELECT p.amount, p.payment_date, p.status " +
                     "FROM debt_payments p JOIN debts d ON d.id=p.debt_id " +
                     "WHERE d.user_id=? AND d.id=? ORDER BY p.id DESC";
        try (Connection c = FinoraDatabase.open();
             PreparedStatement p = c.prepareStatement(sql)) {
            p.setInt(1, userId);
            p.setInt(2, debtId);
            try (ResultSet r = p.executeQuery()) {
                while (r.next()) {
                    list.add(new String[]{r.getString(1), r.getString(2), r.getString(3)});
                }
            }
        }
        return list;
    }

    /**
     * Helper to insert a transaction into the transactions table during complex multi-step operations.
     */
    private int insertTransaction(Connection connection, int userId, String type, String title, double amount, String category, String description) throws SQLException {
        return insertTransaction(connection, userId, type, title, amount, category, description, java.time.LocalDate.now().toString());
    }

    private int insertTransaction(Connection connection, int userId, String type, String title, double amount, String category, String description, String date) throws SQLException {
        String sql = "INSERT INTO transactions(user_id, type, title, amount, category, transaction_date, payment_method, description) " +
                     "VALUES(?, ?, ?, ?, ?, ?, 'Other', ?)";
        try (PreparedStatement statement = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            statement.setInt(1, userId);
            statement.setString(2, type);
            statement.setString(3, title);
            statement.setDouble(4, amount);
            statement.setString(5, category);
            statement.setString(6, AppUtil.hasText(date) ? date : java.time.LocalDate.now().toString());
            statement.setString(7, description);
            statement.executeUpdate();
            try (ResultSet keys = statement.getGeneratedKeys()) {
                keys.next();
                return keys.getInt(1);
            }
        }
    }

    private SubscriptionMember readSubscriptionMember(ResultSet rows) throws SQLException {
        return new SubscriptionMember(rows.getInt(1), rows.getInt(2), rows.getString(3), rows.getInt(4), rows.getDouble(5), rows.getString(6), rows.getString(7), rows.getString(8), rows.getString(9));
    }

    private User readUser(ResultSet rows) throws SQLException {
        return new User(rows.getInt("id"), rows.getString("full_name"), rows.getString("dob"), rows.getString("email"), rows.getString("phone"), rows.getString("username"));
    }

    private Transaction readTransaction(ResultSet rows) throws SQLException {
        return new Transaction(rows.getInt("id"), rows.getString("type"), rows.getString("title"), rows.getDouble("amount"), rows.getString("category"), rows.getString("transaction_date"), rows.getString("payment_method"), rows.getString("description"));
    }
}
