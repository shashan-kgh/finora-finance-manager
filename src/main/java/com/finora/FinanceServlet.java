package com.finora;

import com.finora.FinoraModels.User;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;

/** Personal finance controller. */
@WebServlet({
    "/app/home",
    "/app/transactions",
    "/app/budgets",
    "/app/savings",
    "/app/debts",
    "/app/reports",
    "/app/notifications",
    "/app/settings",
    "/app/coming-soon"
})
public class FinanceServlet extends HttpServlet {

    private final FinoraDAO dao = new FinoraDAO();
    private final FinoraService service = new FinoraService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        try {
            User user = currentUser(request);
            String route = request.getServletPath();

            if ("/app/home".equals(route)) {
                showHome(request, response, user);
            } else if ("/app/transactions".equals(route)) {
                showTransactions(request, response, user);
            } else if ("/app/budgets".equals(route)) {
                showBudgets(request, response, user);
            } else if ("/app/savings".equals(route)) {
                showSavings(request, response, user);
            } else if ("/app/debts".equals(route)) {
                showDebts(request, response, user);
            } else if ("/app/reports".equals(route)) {
                showReports(request, response, user);
            } else if ("/app/notifications".equals(route)) {
                showNotifications(request, response, user);
            } else if ("/app/settings".equals(route)) {
                showSettings(request, response, user);
            } else {
                response.sendRedirect(request.getContextPath() + "/app/subscriptions");
            }
        } catch (Exception exception) {
            throw new ServletException("The page could not load: " + exception.getMessage(), exception);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {

        String route = request.getServletPath();

        if ("/app/transactions".equals(route)) {
            saveTransaction(request, response);
        } else if ("/app/budgets".equals(route)) {
            saveBudget(request, response);
        } else if ("/app/savings".equals(route)) {
            saveGoal(request, response);
        } else if ("/app/debts".equals(route)) {
            saveDebt(request, response);
        } else if ("/app/settings".equals(route)) {
            if ("switchTheme".equals(request.getParameter("action"))) {
                switchTheme(request, response);
            } else {
                saveSettings(request, response);
            }
        } else {
            response.sendError(HttpServletResponse.SC_METHOD_NOT_ALLOWED);
        }
    }

    // PAGE RENDERERS (GET Handlers)

    /** Displays the main overview dashboard with KPI metrics and recent activity */
    private void showHome(HttpServletRequest request, HttpServletResponse response, User user) throws Exception {
        dao.checkBudgetAlerts(user.getId());
        String currentMonth = YearMonth.now().toString();
        double income = service.monthlyIncome(user.getId());
        double expense = service.monthlyExpenses(user.getId());
        double totalIncome = dao.transactionTotal(user.getId(), "INCOME", null);
        double totalExpense = dao.transactionTotal(user.getId(), "EXPENSE", null);
        double splitReceived = dao.receivedSplitMoney(user.getId(), currentMonth);
        double balance = totalIncome + dao.receivedSplitMoney(user.getId(), null) - totalExpense;

        request.setAttribute("balance", balance);
        request.setAttribute("income", income);
        request.setAttribute("expense", expense);
        request.setAttribute("splitReceived", splitReceived);
        request.setAttribute("budget", dao.getBudget(user.getId(), currentMonth, expense));
        request.setAttribute("today", service.todaysExpenses(user.getId()));
        request.setAttribute("dailyLimit", dao.getDailyLimit(user.getId()));
        request.setAttribute("savingsGoals", dao.getGoals(user.getId()));
        request.setAttribute("debtSummary", dao.debtSummary(user.getId()));
        request.setAttribute("transactions", dao.getTransactions(user.getId(), 5));

        setInsights(request, user);
        forward(request, response, "/WEB-INF/views/dashboard.jsp", user);
    }

    /** Displays the transaction history table and Add/Edit form */
    private void showTransactions(HttpServletRequest request, HttpServletResponse response, User user) throws Exception {
        String search = request.getParameter("q");
        search = search == null ? "" : search.trim();
        String type = request.getParameter("filterType");
        if (!"INCOME".equals(type) && !"EXPENSE".equals(type)) type = "";
        String category = request.getParameter("filterCategory");
        if (category == null) category = "";

        List<String> categories = dao.getTransactionCategories(user.getId());
        if (!category.isEmpty() && !categories.contains(category)) categories.add(category);

        request.setAttribute("transactions", dao.getTransactions(user.getId(), 100, search, type, category));
        request.setAttribute("transactionCategories", categories);
        request.setAttribute("searchQuery", search);
        request.setAttribute("filterType", type);
        request.setAttribute("filterCategory", category);
        request.setAttribute("filterQuery", transactionFilterQuery(request));
        setInsights(request, user);

        String editId = request.getParameter("edit");
        if (editId != null && !editId.isBlank()) {
            request.setAttribute("editTransaction", dao.getTransaction(user.getId(), Integer.parseInt(editId)));
        }
        forward(request, response, "/WEB-INF/views/transactions.jsp", user);
    }

    /** Displays monthly budget and daily spending limit manager */
    private void showBudgets(HttpServletRequest request, HttpServletResponse response, User user) throws Exception {
        dao.checkBudgetAlerts(user.getId());
        String month = YearMonth.now().toString();
        double spent = dao.spendingTotal(user.getId(), month);

        request.setAttribute("budget", dao.getBudget(user.getId(), month, spent));
        request.setAttribute("dailyLimit", dao.getDailyLimit(user.getId()));
        request.setAttribute("today", service.todaysExpenses(user.getId()));
        forward(request, response, "/WEB-INF/views/budgets.jsp", user);
    }

    /** Displays savings goals cards and progress bars */
    private void showSavings(HttpServletRequest request, HttpServletResponse response, User user) throws Exception {
        request.setAttribute("goals", dao.getGoals(user.getId()));
        forward(request, response, "/WEB-INF/views/savings.jsp", user);
    }

    /** Displays peer debt management page */
    private void showDebts(HttpServletRequest request, HttpServletResponse response, User user) throws Exception {
        request.setAttribute("theme", dao.getTheme(user.getId()));
        request.setAttribute("debts", dao.getDebts(user.getId()));
        request.setAttribute("message", request.getSession().getAttribute("debtMessage"));
        request.getSession().removeAttribute("debtMessage");

        int[] summary = dao.debtSummary(user.getId());
        request.setAttribute("lent", summary[0] / 100.0);
        request.setAttribute("borrowed", summary[1] / 100.0);
        request.setAttribute("lentOutstanding", summary[2] / 100.0);
        request.setAttribute("borrowedOutstanding", summary[3] / 100.0);

        String details = request.getParameter("details");
        if (details != null && !details.isBlank()) {
            request.setAttribute("payments", dao.debtPayments(user.getId(), Integer.parseInt(details)));
        }
        forward(request, response, "/WEB-INF/views/debts.jsp", user);
    }

    /** Displays financial reports, 6-month bar chart, category donut, and weekly velocity */
    private void showReports(HttpServletRequest request, HttpServletResponse response, User user) throws Exception {
        String month = YearMonth.now().toString();
        dao.checkBudgetAlerts(user.getId());

        request.setAttribute("income", service.monthlyIncome(user.getId()));
        request.setAttribute("expense", service.monthlyExpenses(user.getId()));
        request.setAttribute("subscriptionExpense", dao.categoryTotal(user.getId(), "EXPENSE", "Subscription", month));
        request.setAttribute("subscriptionReimbursement", dao.categoryTotal(user.getId(), "INCOME", "Subscription Reimbursement", month));
        request.setAttribute("monthlyHistory", dao.getMonthlyHistory(user.getId(), 6));
        request.setAttribute("weeklySpending", dao.getWeeklySpending(user.getId(), month));
        request.setAttribute("paymentMethods", dao.getPaymentMethodBreakdown(user.getId(), month));

        setInsights(request, user);
        forward(request, response, "/WEB-INF/views/reports.jsp", user);
    }

    /** Displays in-app notification list and incoming friend requests */
    private void showNotifications(HttpServletRequest request, HttpServletResponse response, User user) throws Exception {
        String readId = request.getParameter("read");
        if (readId != null && !readId.isBlank()) {
            dao.markNotificationRead(user.getId(), Integer.parseInt(readId));
        }
        if (request.getParameter("msg") != null) request.setAttribute("message", request.getParameter("msg"));
        if (request.getParameter("err") != null) request.setAttribute("error", request.getParameter("err"));

        request.setAttribute("pendingRequests", dao.getPendingReceivedFriendRequests(user.getId()));
        request.setAttribute("notifications", dao.getNotifications(user.getId()));
        forward(request, response, "/WEB-INF/views/notifications.jsp", user);
    }

    /** Displays user profile and theme preferences */
    private void showSettings(HttpServletRequest request, HttpServletResponse response, User user) throws Exception {
        request.setAttribute("profile", user);
        if (request.getParameter("error") != null) {
            request.setAttribute("error", request.getParameter("error"));
        }
        forward(request, response, "/WEB-INF/views/settings.jsp", user);
    }

    // FORM ACTION PROCESSORS (POST Handlers)

    /** Adds, edits, or deletes an income/expense transaction */
    private void saveTransaction(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        try {
            User user = currentUser(request);
            String action = request.getParameter("action");
            int id = request.getParameter("id") == null ? 0 : Integer.parseInt(request.getParameter("id"));

            if ("delete".equals(action)) {
                dao.deleteTransaction(user.getId(), id);
            } else {
                double amount = AppUtil.readPositiveAmount(request.getParameter("amount"));
                if (amount < 0 || !AppUtil.hasText(request.getParameter("title"))) {
                    throw new IllegalArgumentException("Enter a title and a positive amount.");
                }
                String date = request.getParameter("date");
                if (!AppUtil.hasText(date)) date = LocalDate.now().toString();

                if ("update".equals(action) || "edit".equals(action)) {
                    dao.updateTransaction(user.getId(), id, request.getParameter("type"), request.getParameter("title"),
                            amount, request.getParameter("category"), date, request.getParameter("paymentMethod"),
                            request.getParameter("description"));
                } else {
                    dao.addTransaction(user.getId(), request.getParameter("type"), request.getParameter("title"),
                            amount, request.getParameter("category"), date, request.getParameter("paymentMethod"),
                            request.getParameter("description"));
                }
            }
            response.sendRedirect(request.getContextPath() + "/app/transactions" + transactionFilterQuery(request));
        } catch (Exception exception) {
            request.setAttribute("error", exception.getMessage());
            doGet(request, response);
        }
    }

    /** Saves monthly budget amount or daily limit */
    private void saveBudget(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        try {
            User user = currentUser(request);
            double amount = AppUtil.readPositiveAmount(request.getParameter("amount"));
            if (amount < 0) throw new IllegalArgumentException("Enter a positive budget amount.");

            if ("daily".equals(request.getParameter("type"))) {
                dao.saveDailyLimit(user.getId(), amount);
            } else {
                dao.saveBudget(user.getId(), YearMonth.now().toString(), amount);
            }
            response.sendRedirect(request.getContextPath() + "/app/budgets");
        } catch (Exception exception) {
            request.setAttribute("error", exception.getMessage());
            doGet(request, response);
        }
    }

    /** Creates a new savings goal, adds money to an existing goal, or deletes one */
    private void saveGoal(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        try {
            User user = currentUser(request);
            String action = request.getParameter("action");
            int id = request.getParameter("id") == null ? 0 : Integer.parseInt(request.getParameter("id"));

            if ("delete".equals(action)) {
                dao.deleteGoal(user.getId(), id);
            } else if ("addMoney".equals(action)) {
                double money = AppUtil.readPositiveAmount(request.getParameter("money"));
                if (money < 0) throw new IllegalArgumentException("Enter a positive amount.");
                dao.addGoalMoney(user.getId(), id, money);
            } else {
                double target = AppUtil.readPositiveAmount(request.getParameter("targetAmount"));
                double saved = parseStartingSavings(request.getParameter("savedAmount"));
                if (target < 0 || saved < 0 || !AppUtil.hasText(request.getParameter("name"))) {
                    throw new IllegalArgumentException("Enter valid goal details.");
                }
                dao.addGoal(user.getId(), request.getParameter("name"), target, saved, request.getParameter("targetDate"));
            }
            response.sendRedirect(request.getContextPath() + "/app/savings");
        } catch (Exception exception) {
            request.setAttribute("error", exception.getMessage());
            doGet(request, response);
        }
    }

    /** Creates a new debt record or logs a partial/full repayment */
    private void saveDebt(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        try {
            User user = currentUser(request);
            String action = request.getParameter("action");

            if ("create".equals(action)) {
                double amount = AppUtil.readPositiveAmount(request.getParameter("amount"));
                if (amount < 0 || !AppUtil.hasText(request.getParameter("personName"))) {
                    throw new IllegalArgumentException("Enter a person name and positive amount.");
                }
                String type = "BORROWED".equals(request.getParameter("debtType")) ? "BORROWED" : "LENT";
                Integer personId = null;
                String phone = request.getParameter("personPhone");
                if (AppUtil.hasText(phone)) {
                    if (!AppUtil.isPhone(phone)) throw new IllegalArgumentException("Friend phone must contain 10 digits.");
                    User friend = dao.findUserByPhone(phone);
                    if (friend != null) personId = friend.getId();
                }
                dao.createDebt(user.getId(), request.getParameter("personName").trim(), type,
                        amount, request.getParameter("date"), request.getParameter("dueDate"),
                        request.getParameter("description"), personId);
                request.getSession().setAttribute("debtMessage", "Debt saved and linked to your transactions.");

            } else if ("repay".equals(action)) {
                double amount = AppUtil.readPositiveAmount(request.getParameter("amount"));
                int debtId = Integer.parseInt(request.getParameter("debtId"));
                if (amount < 0 || !dao.addDebtPayment(user.getId(), debtId, amount, request.getParameter("paymentDate"))) {
                    throw new IllegalArgumentException("Repayment is greater than the outstanding balance or debt was not found.");
                }
                request.getSession().setAttribute("debtMessage", "Repayment saved and remaining balance updated.");

            } else if ("remind".equals(action)) {
                request.getSession().setAttribute("debtMessage", "Reminders are available through account notifications.");
            }

            response.sendRedirect(request.getContextPath() + "/app/debts");
        } catch (Exception exception) {
            request.setAttribute("error", exception.getMessage());
            doGet(request, response);
        }
    }

    /** Save the theme in place, or redirect back for a regular form submission. */
    private void switchTheme(HttpServletRequest request, HttpServletResponse response)
            throws ServletException, IOException {
        try {
            dao.saveTheme(currentUser(request).getId(), request.getParameter("theme"));
        } catch (SQLException exception) {
            throw new ServletException("Could not save theme preference", exception);
        }
        if ("XMLHttpRequest".equals(request.getHeader("X-Requested-With"))) {
            response.setStatus(HttpServletResponse.SC_NO_CONTENT);
            return;
        }
        response.sendRedirect(request.getContextPath() + themeReturnPage(request.getParameter("returnTo")));
    }

    private String themeReturnPage(String returnTo) {
        if (returnTo != null) {
            try {
                URI target = URI.create(returnTo);
                String path = target.getRawPath();
                if (!target.isAbsolute() && target.getRawAuthority() == null && target.getRawFragment() == null
                        && path != null && path.matches("/app/[a-z-]+")) {
                    return target.toASCIIString();
                }
            } catch (IllegalArgumentException ignored) { }
        }
        return "/app/home";
    }

    /** Updates username and theme preference (dark / light) */
    private void saveSettings(HttpServletRequest request, HttpServletResponse response) throws IOException {
        try {
            User user = currentUser(request);
            String username = request.getParameter("username");

            if (username != null && !username.trim().isEmpty()) {
                service.updateUsername(user.getId(), username);
            } else if (user.getUsername() == null || user.getUsername().isBlank()) {
                throw new IllegalArgumentException("Choose a username before saving settings.");
            }

            dao.saveTheme(user.getId(), request.getParameter("theme"));
            request.getSession().setAttribute("user", dao.findUserById(user.getId()));
            response.sendRedirect(request.getContextPath() + "/app/settings?saved=1");
        } catch (Exception exception) {
            response.sendRedirect(request.getContextPath() + "/app/settings?error="
                    + java.net.URLEncoder.encode(exception.getMessage(), java.nio.charset.StandardCharsets.UTF_8));
        }
    }

    // HELPER METHODS

    /** Keep the active transaction filters when editing or deleting a record. */
    private String transactionFilterQuery(HttpServletRequest request) {
        StringBuilder query = new StringBuilder();
        for (String name : new String[] {"q", "filterType", "filterCategory"}) {
            String value = request.getParameter(name);
            if (AppUtil.hasText(value)) {
                query.append(query.length() == 0 ? "?" : "&");
                query.append(name).append("=").append(URLEncoder.encode(value, StandardCharsets.UTF_8));
            }
        }
        return query.toString();
    }

    private double parseStartingSavings(String value) {
        try {
            double amount = Double.parseDouble(value);
            return amount >= 0 && !Double.isNaN(amount) && !Double.isInfinite(amount) ? amount : -1;
        } catch (Exception exception) {
            return -1;
        }
    }

    /** Computes behavioral spending analytics for current vs previous month */
    private void setInsights(HttpServletRequest request, User user) throws Exception {
        String month = YearMonth.now().toString();
        double current = dao.spendingTotal(user.getId(), month);
        double previous = dao.lastMonthSpending(user.getId());
        double incomeCurrent = dao.transactionTotal(user.getId(), "INCOME", month);
        double incomePrevious = dao.transactionTotal(user.getId(), "INCOME", YearMonth.now().minusMonths(1).toString());

        request.setAttribute("insightCurrent", current);
        request.setAttribute("insightPrevious", previous);
        request.setAttribute("insightIncomeCurrent", incomeCurrent);
        request.setAttribute("insightIncomePrevious", incomePrevious);
        request.setAttribute("insightChange", previous == 0 ? (current == 0 ? 0 : 100) : ((current - previous) * 100 / previous));
        request.setAttribute("insightCategories", dao.spendingCategories(user.getId(), month));
        request.setAttribute("insightAverage", dao.averageDailySpending(user.getId(), month));
        request.setAttribute("insightDay", dao.highestSpendingDay(user.getId(), month));
        request.setAttribute("insightBudget", dao.getBudget(user.getId(), month, current));
    }

    /** Forwards to a JSP view while attaching the current theme */
    private void forward(HttpServletRequest request, HttpServletResponse response, String page, User user) throws Exception {
        request.setAttribute("theme", dao.getTheme(user.getId()));
        request.getRequestDispatcher(page).forward(request, response);
    }

    private User currentUser(HttpServletRequest request) {
        return (User) request.getSession().getAttribute("user");
    }
}
