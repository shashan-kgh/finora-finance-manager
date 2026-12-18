package com.finora;

import com.finora.FinoraModels.User;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.regex.Pattern;

/** Business logic and utilities service. */
public class FinoraService {

    /** Escapes text before displaying it in HTML or quoted HTML attributes. */
    public static String escapeHtml(Object value) {
        if (value == null) return "";
        return value.toString().replace("&", "&amp;")
                .replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&#39;");
    }

    // Database Access Object to interact with SQLite tables
    private final FinoraDAO dao;

    // Default constructor instantiates its DAO
    public FinoraService() {
        this(new FinoraDAO());
    }

    // Constructor with dependency injection (useful for testing)
    public FinoraService(FinoraDAO dao) {
        this.dao = dao;
    }

    // REGISTRATION & AUTHENTICATION BUSINESS LOGIC

    /**
     * Registers a new student account after validating all form inputs.
     * Throws an IllegalArgumentException with a clear error message if any input is invalid.
     */
    public User register(String name, String username, String dob, String email,
                         String phone, String password, String confirmPassword) throws Exception {

        // 1. Basic text checks
        if (!AppUtil.hasText(name) || !AppUtil.hasText(dob) || !AppUtil.isEmail(email) || !AppUtil.isPhone(phone)) {
            throw new IllegalArgumentException("Enter your name, date of birth, valid email, and 10 digit phone number.");
        }

        // 2. Username format validation (3 to 20 letters, numbers, or underscores)
        String cleanUsername = AppUtil.cleanUsername(username);
        if (cleanUsername == null || cleanUsername.length() < 3 || cleanUsername.length() > 20 || !cleanUsername.matches("[A-Za-z0-9_]+")) {
            throw new IllegalArgumentException("Choose a username with 3 to 20 letters, numbers, or underscores.");
        }

        // 3. Password length check
        if (password == null || password.length() < 6) {
            throw new IllegalArgumentException("Password must contain at least 6 characters.");
        }

        // 4. Password confirmation check
        if (!password.equals(confirmPassword)) {
            throw new IllegalArgumentException("Passwords do not match.");
        }

        // 5. Ensure phone number is not already registered
        if (dao.phoneExists(phone.trim())) {
            throw new IllegalArgumentException("That phone number is already registered.");
        }

        // 6. Ensure username is not already taken
        if (dao.usernameExists(cleanUsername)) {
            throw new IllegalArgumentException("That username is already taken. Try another.");
        }

        // 7. Save user to SQLite database with salted PBKDF2 hash
        return dao.addUser(name.trim(), cleanUsername, dob, email.trim(), phone.trim(), password);
    }

    /**
     * Authenticates a user given their User ID (Username) or Phone number and raw password.
     * Returns the User object if credentials are correct, or null if incorrect.
     */
    public User login(String identifier, String password) throws Exception {
        if (identifier == null || identifier.trim().isEmpty() || password == null) {
            return null;
        }
        return dao.login(identifier.trim(), password);
    }

    /**
     * Updates an existing user's @username.
     */
    public void updateUsername(int userId, String rawUsername) throws Exception {
        String clean = AppUtil.cleanUsername(rawUsername);
        if (clean == null || clean.length() < 3 || clean.length() > 20 || !clean.matches("[A-Za-z0-9_]+")) {
            throw new IllegalArgumentException("Choose a username with 3 to 20 letters, numbers, or underscores.");
        }
        User existing = dao.findUserByUsername(clean);
        if (existing != null && existing.getId() != userId) {
            throw new IllegalArgumentException("That username is already taken. Try another.");
        }
        dao.updateUsername(userId, clean);
    }

    // CASH FLOW & SPENDING TOTALS

    /**
     * Calculates total income credited in the current calendar month.
     */
    public double monthlyIncome(int userId) throws Exception {
        String currentMonth = YearMonth.now().toString(); // e.g. "2026-11"
        return dao.transactionTotal(userId, "INCOME", currentMonth);
    }

    /**
     * Calculates total non-debt expenses for the current calendar month.
     */
    public double monthlyExpenses(int userId) throws Exception {
        String currentMonth = YearMonth.now().toString();
        return dao.spendingTotal(userId, currentMonth);
    }

    /**
     * Calculates today's spending for comparison with the daily spending limit.
     */
    public double todaysExpenses(int userId) throws Exception {
        String today = LocalDate.now().toString(); // e.g. "2026-11-19"
        return dao.todayExpenses(userId, today);
    }

    // BILL SPLITTING CALCULATIONS

    /**
     * Splits a bill amount into equal shares among N participants.
     * Solves the integer paise division problem so the sum of shares exactly equals the bill total.
     * Example: ₹100 split among 3 people becomes [33.34, 33.33, 33.33].
     */
    public List<Double> equalShares(double totalAmount, int numberOfPeople) {
        if (!Double.isFinite(totalAmount) || totalAmount <= 0) {
            throw new IllegalArgumentException("Enter a positive total amount.");
        }
        if (numberOfPeople <= 0) {
            throw new IllegalArgumentException("Number of people must be greater than zero.");
        }

        // Convert total Rupees to integer Paise to prevent floating-point rounding errors
        long totalPaise = Math.round(totalAmount * 100);
        long baseSharePaise = totalPaise / numberOfPeople;
        long leftoverPaise = totalPaise % numberOfPeople;

        List<Double> shares = new ArrayList<>();
        for (int i = 0; i < numberOfPeople; i++) {
            // First 'leftoverPaise' people receive +1 paisa to perfectly balance the total
            long sharePaise = baseSharePaise + (i < leftoverPaise ? 1 : 0);
            shares.add(sharePaise / 100.0);
        }
        return shares;
    }

    /**
     * Parses and validates manual split shares entered by the user.
     * Ensures that individual shares match the total bill amount.
     */
    public List<Double> manualShares(int numberOfPeople, String sharesInputText, double expectedTotal) {
        String[] shareStrings = (sharesInputText == null ? "" : sharesInputText).split(",", -1);

        if (numberOfPeople != shareStrings.length) {
            throw new IllegalArgumentException("Enter a share amount for every participant.");
        }

        List<Double> shares = new ArrayList<>();
        long calculatedPaise = 0;

        for (String value : shareStrings) {
            double share = AppUtil.readPositiveAmount(value);
            if (share < 0) {
                throw new IllegalArgumentException("Each share amount must be a positive number.");
            }
            shares.add(share);
            calculatedPaise += Math.round(share * 100);
        }

        // Compare the total in paise.
        if (calculatedPaise != Math.round(expectedTotal * 100)) {
            throw new IllegalArgumentException(
                "The shares sum to ₹" + String.format("%.2f", calculatedPaise / 100.0) +
                ", which does not match the total ₹" + String.format("%.2f", expectedTotal) + "."
            );
        }
        return shares;
    }
}

/** Utility helpers. */
final class AppUtil {

    private static final Pattern PHONE_PATTERN = Pattern.compile("[0-9]{10}");
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");
    private static final int PASSWORD_ITERATIONS = 65_536;
    private static final int PASSWORD_KEY_LENGTH = 256;

    private AppUtil() { }

    /** Checks if a string has non-whitespace text */
    public static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }

    /** Validates that phone number contains exactly 10 digits */
    public static boolean isPhone(String value) {
        return value != null && PHONE_PATTERN.matcher(value.trim()).matches();
    }

    /** Validates standard email address format */
    public static boolean isEmail(String value) {
        return value != null && EMAIL_PATTERN.matcher(value.trim()).matches();
    }

    /** Cleans username by stripping leading @ and trimming whitespace */
    public static String cleanUsername(String raw) {
        if (raw == null) return null;
        String val = raw.trim();
        if (val.startsWith("@")) val = val.substring(1);
        return val.trim();
    }

    /** Parses a positive currency value, returning -1 if invalid or negative */
    public static double readPositiveAmount(String value) {
        if (value == null) return -1;
        try {
            double amount = Double.parseDouble(value.trim());
            if (!Double.isFinite(amount) || amount < 0.01 || Math.abs(amount * 100 - Math.rint(amount * 100)) > 0.000001) {
                return -1;
            }
            return amount;
        } catch (Exception exception) {
            return -1;
        }
    }

    /** Generates a cryptographically secure random salt for password hashing */
    public static String createSalt() {
        byte[] bytes = new byte[16];
        new SecureRandom().nextBytes(bytes);
        return Base64.getEncoder().encodeToString(bytes);
    }

    /**
     * Hashes passwords using industry-standard PBKDF2WithHmacSHA256 with 65,536 iterations.
     * Prevents rainbow-table and dictionary attacks.
     */
    public static String hashPassword(String password, String saltBase64) {
        try {
            byte[] salt = Base64.getDecoder().decode(saltBase64);
            PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, PASSWORD_ITERATIONS, PASSWORD_KEY_LENGTH);
            byte[] hash = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                    .generateSecret(spec).getEncoded();
            return Base64.getEncoder().encodeToString(hash);
        } catch (Exception exception) {
            throw new IllegalStateException("Password hashing failed", exception);
        }
    }

    /** Verifies a raw password against stored salt and PBKDF2 hash using constant-time comparison */
    public static boolean passwordMatches(String password, String salt, String expectedHash) {
        byte[] actual = hashPassword(password, salt).getBytes(StandardCharsets.UTF_8);
        byte[] expected = expectedHash.getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(actual, expected);
    }

    /** Hashes persistent Remember Me tokens using SHA-256 */
    public static String hashToken(String token) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(hash);
        } catch (Exception exception) {
            throw new IllegalStateException("Token hashing failed", exception);
        }
    }
}
