package com.finora;

import java.time.LocalDate;

/** Data models. */
public final class FinoraModels {

    // Private constructor prevents this utility container class from being instantiated directly.
    private FinoraModels() { }

    // 1. USER MODEL: Represents a registered user account in FINORA
    public static class User {
        private int id;              // Unique primary key ID in SQLite database
        private String fullName;     // User's full name (e.g., "Aman Sharma")
        private String dob;          // Date of birth in YYYY-MM-DD format
        private String email;        // Email address
        private String phone;        // 10-digit phone number (used for login)
        private String username;     // Unique @username (used for friend requests & splits)

        // Constructor without username (defaults username to null)
        public User(int id, String fullName, String dob, String email, String phone) {
            this(id, fullName, dob, email, phone, null);
        }

        // Full constructor with username
        public User(int id, String fullName, String dob, String email, String phone, String username) {
            this.id = id;
            this.fullName = fullName;
            this.dob = dob;
            this.email = email;
            this.phone = phone;
            this.username = username;
        }

        // Getters to retrieve user properties
        public int getId() { return id; }
        public String getFullName() { return fullName; }
        public String getDob() { return dob; }
        public String getEmail() { return email; }
        public String getPhone() { return phone; }
        public String getUsername() { return username; }
    }

    // 2. TRANSACTION MODEL: Represents a single financial income or expense entry
    public static class Transaction {
        private int id;                // Unique transaction ID
        private String type;           // "INCOME" or "EXPENSE"
        private String title;          // Short description (e.g., "Grocery Store", "Freelance Pay")
        private double amount;         // Transaction value in Rupees (₹)
        private String category;       // Category (e.g., "Food", "Entertainment", "Travel")
        private String date;           // Date in YYYY-MM-DD format
        private String paymentMethod;  // Mode of payment (e.g., "UPI", "Debit Card", "Cash")
        private String description;    // Additional notes/details

        public Transaction(int id, String type, String title, double amount, String category,
                           String date, String paymentMethod, String description) {
            this.id = id;
            this.type = type;
            this.title = title;
            this.amount = amount;
            this.category = category;
            this.date = date;
            this.paymentMethod = paymentMethod;
            this.description = description;
        }

        public int getId() { return id; }
        public String getType() { return type; }
        public String getTitle() { return title; }
        public double getAmount() { return amount; }
        public String getCategory() { return category; }
        public String getDate() { return date; }
        public String getPaymentMethod() { return paymentMethod; }
        public String getDescription() { return description; }
    }

    // 3. BUDGET MODEL: Represents monthly spending limit and calculates usage
    public static class Budget {
        private String month;    // Month key in YYYY-MM format (e.g., "2026-11")
        private double amount;   // Total monthly budget ceiling limit
        private double spent;    // Total amount spent so far in this month

        public Budget(String month, double amount, double spent) {
            this.month = month;
            this.amount = amount;
            this.spent = spent;
        }

        public String getMonth() { return month; }
        public double getAmount() { return amount; }
        public double getSpent() { return spent; }

        // Calculates remaining money safe to spend
        public double getRemaining() {
            return amount - spent;
        }

        // Calculates percentage of budget consumed (capped at 100 for clean progress bars)
        public int getPercent() {
            if (amount <= 0) return 0;
            return (int) Math.min(100, Math.round((spent * 100.0) / amount));
        }
    }

    // 4. SAVINGS GOAL MODEL: Represents a target savings milestone
    public static class SavingsGoal {
        private int id;              // Unique goal ID
        private String name;         // Goal name (e.g., "New Laptop", "Emergency Fund")
        private double targetAmount; // Target goal amount in ₹
        private double savedAmount;  // Amount deposited/saved so far
        private String targetDate;   // Desired completion date (YYYY-MM-DD)

        public SavingsGoal(int id, String name, double targetAmount, double savedAmount, String targetDate) {
            this.id = id;
            this.name = name;
            this.targetAmount = targetAmount;
            this.savedAmount = savedAmount;
            this.targetDate = targetDate;
        }

        public int getId() { return id; }
        public String getName() { return name; }
        public double getTargetAmount() { return targetAmount; }
        public double getSavedAmount() { return savedAmount; }
        public String getTargetDate() { return targetDate; }

        // Calculates savings completion percentage
        public int getPercent() {
            if (targetAmount <= 0) return 0;
            return (int) Math.min(100, Math.round((savedAmount * 100.0) / targetAmount));
        }
    }

    // 5. DEBT MODEL: Represents money lent to or borrowed from other people
    public static class Debt {
        private int id;                  // Unique debt record ID
        private String personName;       // Name of the friend/peer involved
        private String debtType;         // "LENT" (they owe you) or "BORROWED" (you owe them)
        private double totalAmount;      // Original total debt amount
        private double remainingAmount;  // Outstanding balance still unpaid
        private String dueDate;          // Optional repayment due date (YYYY-MM-DD)
        private String description;      // Reason/notes for the debt
        private String status;           // "OPEN", "PARTIALLY_PAID", or "PAID"

        public Debt(int id, String personName, String debtType, double totalAmount,
                    double remainingAmount, String dueDate, String description, String status) {
            this.id = id;
            this.personName = personName;
            this.debtType = debtType;
            this.totalAmount = totalAmount;
            this.remainingAmount = remainingAmount;
            this.dueDate = dueDate;
            this.description = description;
            this.status = status;
        }

        public int getId() { return id; }
        public String getPersonName() { return personName; }
        public String getDebtType() { return debtType; }
        public double getTotalAmount() { return totalAmount; }
        public double getRemainingAmount() { return remainingAmount; }
        public String getDueDate() { return dueDate; }
        public String getDescription() { return description; }
        public String getStatus() { return status; }

        // Checks if payment is overdue past today's date
        public boolean isOverdue() {
            if (dueDate == null || dueDate.isEmpty() || remainingAmount <= 0) {
                return false;
            }
            return dueDate.compareTo(LocalDate.now().toString()) < 0;
        }
    }

    // 6. SUBSCRIPTION MODEL: Represents a shared recurring plan (e.g. Netflix)
    public static class Subscription {
        private int id;                  // Subscription ID
        private String platform;         // Platform name (e.g. "Netflix", "Spotify")
        private String planName;         // Plan name (e.g. "Family Premium 4K")
        private double cost;             // Total recurring price
        private String frequency;        // "Monthly", "Quarterly", "Yearly"
        private String nextDate;         // Next renewal date
        private double outstanding;      // Total amount still not collected from members
        private int participantCount;    // Total number of people sharing the plan

        public Subscription(int id, String platform, String planName, double cost,
                            String frequency, String nextDate, double outstanding, int participantCount) {
            this.id = id;
            this.platform = platform;
            this.planName = planName;
            this.cost = cost;
            this.frequency = frequency;
            this.nextDate = nextDate;
            this.outstanding = outstanding;
            this.participantCount = participantCount;
        }

        public int getId() { return id; }
        public String getPlatform() { return platform; }
        public String getPlanName() { return planName; }
        public double getCost() { return cost; }
        public String getFrequency() { return frequency; }
        public String getNextDate() { return nextDate; }
        public double getOutstanding() { return outstanding; }
        public int getParticipantCount() { return participantCount; }
        public double getNetCost() { return cost - (cost - outstanding); }
    }

    // 7. SUBSCRIPTION MEMBER MODEL: Represents an individual participant's share
    public static class SubscriptionMember {
        private int id;                  // Member split row ID
        private int subscriptionId;      // Parent subscription ID
        private String name;             // Member's name
        private int userId;              // Registered user ID (0 if guest/name-only)
        private double share;            // Rupee share owed
        private String status;           // "PENDING", "AWAITING" (reported paid), "CONFIRMED"
        private String platform;         // Platform name
        private String planName;         // Plan name
        private String ownerName;        // Subscription owner's name

        public SubscriptionMember(int id, int subscriptionId, String name, int userId,
                                  double share, String status, String platform, String planName, String ownerName) {
            this.id = id;
            this.subscriptionId = subscriptionId;
            this.name = name;
            this.userId = userId;
            this.share = share;
            this.status = status;
            this.platform = platform;
            this.planName = planName;
            this.ownerName = ownerName;
        }

        public int getId() { return id; }
        public int getSubscriptionId() { return subscriptionId; }
        public String getName() { return name; }
        public int getUserId() { return userId; }
        public double getShare() { return share; }
        public String getStatus() { return status; }
        public String getPlatform() { return platform; }
        public String getPlanName() { return planName; }
        public String getOwnerName() { return ownerName; }
        public boolean isRegistered() { return userId > 0; }
    }

    // 8. INSIGHT CATEGORY MODEL: Holds spending totals grouped by category
    public static class InsightCategory {
        private String name;     // Category name (e.g. "Food", "Entertainment")
        private double amount;   // Total spent in this category

        public InsightCategory(String name, double amount) {
            this.name = name;
            this.amount = amount;
        }

        public String getName() { return name; }
        public double getAmount() { return amount; }
    }

    // 9. MONTHLY HISTORY ITEM MODEL: Holds monthly income vs expense for 6-month chart
    public static class MonthlyHistoryItem {
        private String monthKey; // e.g. "2026-11"
        private String label;    // Short display label (e.g. "Nov")
        private double income;   // Total income for that month
        private double expense;  // Total expense for that month

        public MonthlyHistoryItem(String monthKey, String label, double income, double expense) {
            this.monthKey = monthKey;
            this.label = label;
            this.income = income;
            this.expense = expense;
        }

        public String getMonthKey() { return monthKey; }
        public String getLabel() { return label; }
        public double getIncome() { return income; }
        public double getExpense() { return expense; }
        public double getNet() { return income - expense; }
    }

    // 10. WEEKLY SPENDING ITEM MODEL: Holds weekly spending for current month
    public static class WeeklySpendingItem {
        private String weekLabel; // e.g. "Week 1 (1–7)"
        private double amount;    // Rupee amount spent in that week

        public WeeklySpendingItem(String weekLabel, double amount) {
            this.weekLabel = weekLabel;
            this.amount = amount;
        }

        public String getWeekLabel() { return weekLabel; }
        public double getAmount() { return amount; }
    }

    // 11. PAYMENT METHOD ITEM MODEL: Holds spending grouped by payment method
    public static class PaymentMethodItem {
        private String method;    // e.g. "UPI", "Credit Card", "Cash"
        private double amount;    // Total money spent via this method
        private int count;        // Number of transactions recorded

        public PaymentMethodItem(String method, double amount, int count) {
            this.method = method;
            this.amount = amount;
            this.count = count;
        }

        public String getMethod() { return method; }
        public double getAmount() { return amount; }
        public int getCount() { return count; }
    }
}
