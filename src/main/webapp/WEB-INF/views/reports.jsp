<%@ page contentType="text/html;charset=UTF-8" %>
<%@ page import="com.finora.FinoraModels.*,java.util.*" %>
<%@ include file="includes/header.jspf" %>

<%
    double income = (Double) request.getAttribute("income");
    double expense = (Double) request.getAttribute("expense");
    double net = income - expense;
    double savingsRate = income > 0 ? (net * 100.0 / income) : 0;
    double subExp = (Double) request.getAttribute("subscriptionExpense");
    double subReimb = (Double) request.getAttribute("subscriptionReimbursement");
    double subNet = subExp - subReimb;

    double currentExpense = (Double) request.getAttribute("insightCurrent");
    double previousExpense = (Double) request.getAttribute("insightPrevious");
    double momChange = (Double) request.getAttribute("insightChange");
    double avgDaily = (Double) request.getAttribute("insightAverage");
    String highestDay = (String) request.getAttribute("insightDay");
    Budget budget = (Budget) request.getAttribute("insightBudget");

    List<InsightCategory> categories = (List<InsightCategory>) request.getAttribute("insightCategories");
    double catTotal = currentExpense;
    String[] catColors = {"#B9A9ED", "#63B8B1", "#D67C7C", "#6F91B8", "#D7A84A", "#D8EF62", "#E89B6C"};
    StringBuilder catGradient = new StringBuilder();
    double gradCursor = 0;
    if (categories != null && catTotal > 0) {
        for (int i = 0; i < categories.size(); i++) {
            double p = (categories.get(i).getAmount() * 100.0) / catTotal;
            if (p > 0) {
                if (catGradient.length() > 0) catGradient.append(", ");
                catGradient.append(catColors[i % catColors.length]).append(" ")
                           .append(String.format(Locale.US, "%.2f", gradCursor)).append("% ")
                           .append(String.format(Locale.US, "%.2f", gradCursor + p)).append("%");
                gradCursor += p;
            }
        }
    }

    List<MonthlyHistoryItem> history = (List<MonthlyHistoryItem>) request.getAttribute("monthlyHistory");
    double maxMonthVal = 1.0;
    if (history != null) {
        for (MonthlyHistoryItem item : history) {
            if (item.getIncome() > maxMonthVal) maxMonthVal = item.getIncome();
            if (item.getExpense() > maxMonthVal) maxMonthVal = item.getExpense();
        }
    }

    List<WeeklySpendingItem> weekly = (List<WeeklySpendingItem>) request.getAttribute("weeklySpending");
    double maxWeekVal = 1.0;
    double highestWeekVal = -1;
    if (weekly != null) {
        for (WeeklySpendingItem item : weekly) {
            if (item.getAmount() > maxWeekVal) maxWeekVal = item.getAmount();
            if (item.getAmount() > highestWeekVal) highestWeekVal = item.getAmount();
        }
    }

    List<PaymentMethodItem> paymentMethods = (List<PaymentMethodItem>) request.getAttribute("paymentMethods");
    double pmTotal = 0;
    if (paymentMethods != null) {
        for (PaymentMethodItem pm : paymentMethods) pmTotal += pm.getAmount();
    }
%>

<div class="page-heading">
    <div>
        <p class="eyebrow">FINANCIAL INTELLIGENCE</p>
        <h2>Financial Reports &amp; Analytics</h2>
    </div>
</div>

<!-- KPI Metric Cards -->
<section class="summary-grid four-up">
    <div class="summary-card kpi-card kpi-mint">
        <img class="kpi-icon" src="<%=request.getContextPath()%>/assets/icons/pixel-notes.svg" alt="">
        <span>Monthly Income</span>
        <strong>₹ <%=String.format("%,.2f", income)%></strong>
        <small>Total credited this month</small>
    </div>
    <div class="summary-card kpi-card kpi-coral">
        <img class="kpi-icon" src="<%=request.getContextPath()%>/assets/icons/pixel-receipt.svg" alt="">
        <span>Monthly Expenses</span>
        <strong>₹ <%=String.format("%,.2f", expense)%></strong>
        <small><%=momChange >= 0 ? "+" : ""%><%=String.format("%.1f", momChange)%>% vs last month</small>
    </div>
    <div class="summary-card kpi-card <%=net >= 0 ? "kpi-aqua" : "kpi-peach"%>">
        <img class="kpi-icon" src="<%=request.getContextPath()%>/assets/icons/pixel-wallet.svg" alt="">
        <span>Net Cash Flow</span>
        <strong class="<%=net >= 0 ? "positive" : "negative"%>">₹ <%=String.format("%,.2f", net)%></strong>
        <small><span class="stat-pill <%=savingsRate >= 20 ? "positive" : "negative"%>"><%=String.format("%.1f", savingsRate)%>% savings rate</span></small>
    </div>
    <div class="summary-card kpi-card kpi-lavender">
        <img class="kpi-icon" src="<%=request.getContextPath()%>/assets/icons/pixel-chart.svg" alt="">
        <span>Average Daily Burn</span>
        <strong>₹ <%=String.format("%,.2f", avgDaily)%></strong>
        <small>Peak day: <%=com.finora.FinoraService.escapeHtml(highestDay)%></small>
    </div>
</section>

<!-- 6-Month Income vs Expense Trend Bar Chart -->
<section class="panel">
    <div class="panel-heading">
        <div>
            <h2>6-Month Cash Flow Trend</h2>
            <p class="muted">Monthly comparison of Income vs Expenses over the past half year.</p>
        </div>
        <div class="chart-legend-row" style="margin:0">
            <span><i style="background:#63B8B1"></i> Income</span>
            <span><i style="background:#D67C7C"></i> Expense</span>
        </div>
    </div>

    <% if (history == null || maxMonthVal <= 1.0) { %>
        <div class="chart-empty">
            <img src="<%=request.getContextPath()%>/assets/icons/pixel-chart.svg" alt="">
            <strong>No historical data yet</strong>
            <span>Add transactions to see your 6-month cash flow trajectory.</span>
        </div>
    <% } else { %>
        <div class="reports-barchart">
            <% for (MonthlyHistoryItem item : history) {
                int incHeight = (int) Math.round((item.getIncome() / maxMonthVal) * 100);
                int expHeight = (int) Math.round((item.getExpense() / maxMonthVal) * 100);
                if (item.getIncome() > 0 && incHeight < 6) incHeight = 6;
                if (item.getExpense() > 0 && expHeight < 6) expHeight = 6;
            %>
                <div class="reports-bargroup">
                    <div class="reports-bars-pair">
                        <div class="reports-bar income" style="height:<%=incHeight%>%" data-val="₹ <%=String.format("%.0f", item.getIncome())%>" title="Income: ₹<%=String.format("%.2f", item.getIncome())%>"></div>
                        <div class="reports-bar expense" style="height:<%=expHeight%>%" data-val="₹ <%=String.format("%.0f", item.getExpense())%>" title="Expense: ₹<%=String.format("%.2f", item.getExpense())%>"></div>
                    </div>
                    <span class="reports-bargroup-label"><%=item.getLabel()%></span>
                </div>
            <% } %>
        </div>
    <% } %>
</section>

<!-- Two Columns: Category Breakdown & Weekly Spending Distribution -->
<div class="two-columns">
    <!-- Category Breakdown with Donut & Bars -->
    <section class="panel">
        <div class="panel-heading">
            <div>
                <h2>Spending by Category</h2>
                <span class="muted">Where your money goes</span>
            </div>
            <img class="section-icon" src="<%=request.getContextPath()%>/assets/icons/pixel-chart.svg" alt="">
        </div>

        <% if (categories == null || categories.isEmpty() || catTotal <= 0) { %>
            <div class="chart-empty">
                <img src="<%=request.getContextPath()%>/assets/icons/pixel-chart.svg" alt="">
                <strong>No category data yet</strong>
                <span>Assign categories to your expenses to view distribution.</span>
            </div>
        <% } else { %>
            <div class="chart-flex" style="margin-bottom:18px">
                <div class="donut-chart" style="background:conic-gradient(<%=catGradient.toString()%>)">
                    <span>₹ <%=String.format("%.0f", catTotal)%></span>
                </div>
                <div class="chart-legend" style="width:100%">
                    <% for (int i = 0; i < Math.min(4, categories.size()); i++) {
                        InsightCategory cat = categories.get(i);
                        double pct = (cat.getAmount() * 100.0) / catTotal;
                    %>
                        <div>
                            <i style="background:<%=catColors[i % catColors.length]%>"></i>
                            <span><%=com.finora.FinoraService.escapeHtml(cat.getName())%> (<%=String.format("%.0f", pct)%>%)</span>
                            <strong>₹ <%=String.format("%.2f", cat.getAmount())%></strong>
                        </div>
                    <% } %>
                </div>
            </div>

            <!-- Detailed Horizontal Category Bars -->
            <div>
                <% for (int i = 0; i < categories.size(); i++) {
                    InsightCategory cat = categories.get(i);
                    double pct = (cat.getAmount() * 100.0) / catTotal;
                %>
                    <div class="progress-row">
                        <span><strong><%=com.finora.FinoraService.escapeHtml(cat.getName())%></strong></span>
                        <div class="progress-track">
                            <div class="progress-fill" style="width:<%=pct%>%;background:<%=catColors[i % catColors.length]%>"></div>
                        </div>
                        <strong>₹ <%=String.format("%.2f", cat.getAmount())%></strong>
                    </div>
                <% } %>
            </div>
        <% } %>
    </section>

    <!-- Weekly Spending Velocity Bar Chart -->
    <section class="panel">
        <div class="panel-heading">
            <div>
                <h2>Weekly Spending Velocity</h2>
                <span class="muted">Expenses grouped by week</span>
            </div>
            <img class="section-icon" src="<%=request.getContextPath()%>/assets/icons/pixel-coins.svg" alt="">
        </div>

        <% if (weekly == null || catTotal <= 0) { %>
            <div class="chart-empty">
                <img src="<%=request.getContextPath()%>/assets/icons/pixel-coins.svg" alt="">
                <strong>No weekly expense records</strong>
                <span>Expenses will appear grouped across the 5 weeks of the month.</span>
            </div>
        <% } else { %>
            <div class="weekly-chart">
                <% for (WeeklySpendingItem w : weekly) {
                    int wHeight = (int) Math.round((w.getAmount() / maxWeekVal) * 100);
                    if (w.getAmount() > 0 && wHeight < 6) wHeight = 6;
                    boolean isHighest = highestWeekVal > 0 && w.getAmount() == highestWeekVal;
                %>
                    <div class="weekly-col">
                        <div class="weekly-bar <%=isHighest ? "highest" : ""%>" style="height:<%=wHeight%>%" data-val="₹ <%=String.format("%.0f", w.getAmount())%>" title="<%=w.getWeekLabel()%>: ₹<%=String.format("%.2f", w.getAmount())%>"></div>
                        <span class="reports-bargroup-label" style="font-size:10px"><%=w.getWeekLabel().split(" ")[0]%></span>
                    </div>
                <% } %>
            </div>

            <div style="margin-top:16px">
                <% for (WeeklySpendingItem w : weekly) {
                    double wPct = catTotal > 0 ? (w.getAmount() * 100.0 / catTotal) : 0;
                %>
                    <div class="progress-row">
                        <span><%=w.getWeekLabel()%></span>
                        <div class="progress-track">
                            <div class="progress-fill" style="width:<%=wPct%>%;background:#B9A9ED"></div>
                        </div>
                        <strong>₹ <%=String.format("%.2f", w.getAmount())%></strong>
                    </div>
                <% } %>
            </div>
        <% } %>
    </section>
</div>

<!-- Two Columns: Payment Methods & Cash Flow / Budget Distribution -->
<div class="two-columns">
    <!-- Payment Methods Breakdown -->
    <section class="panel">
        <div class="panel-heading">
            <div>
                <h2>Payment Methods</h2>
                <span class="muted">Where transactions originate</span>
            </div>
            <img class="section-icon" src="<%=request.getContextPath()%>/assets/icons/pixel-wallet.svg" alt="">
        </div>

        <% if (paymentMethods == null || paymentMethods.isEmpty() || pmTotal <= 0) { %>
            <div class="chart-empty">
                <img src="<%=request.getContextPath()%>/assets/icons/pixel-wallet.svg" alt="">
                <strong>No payment method data</strong>
                <span>Specify payment methods (UPI, Card, Cash) when recording expenses.</span>
            </div>
        <% } else { %>
            <div>
                <%
                    String[] pmColors = {"#63B8B1", "#B9A9ED", "#D8EF62", "#D67C7C", "#6F91B8"};
                    for (int i = 0; i < paymentMethods.size(); i++) {
                        PaymentMethodItem pm = paymentMethods.get(i);
                        double pct = pmTotal > 0 ? (pm.getAmount() * 100.0 / pmTotal) : 0;
                %>
                    <div class="progress-row">
                        <span><strong><%=com.finora.FinoraService.escapeHtml(pm.getMethod())%></strong> <small class="muted">(<%=pm.getCount()%>)</small></span>
                        <div class="progress-track">
                            <div class="progress-fill" style="width:<%=pct%>%;background:<%=pmColors[i % pmColors.length]%>"></div>
                        </div>
                        <strong>₹ <%=String.format("%.2f", pm.getAmount())%></strong>
                    </div>
                <% } %>
            </div>
        <% } %>
    </section>

    <!-- Budget Allocation & Subscription Impact -->
    <section class="panel">
        <div class="panel-heading">
            <div>
                <h2>Budget &amp; Subscription Impact</h2>
                <span class="muted">Health checks for the current cycle</span>
            </div>
            <img class="section-icon" src="<%=request.getContextPath()%>/assets/icons/pixel-budget.svg" alt="">
        </div>

        <% if (budget != null && budget.getAmount() > 0) { %>
            <div style="margin-bottom:18px">
                <div style="display:flex;justify-content:space-between;margin-bottom:6px">
                    <span><strong>Monthly Budget Usage</strong></span>
                    <span><strong><%=budget.getPercent()%>%</strong> (₹<%=String.format("%.2f", budget.getSpent())%> / ₹<%=String.format("%.2f", budget.getAmount())%>)</span>
                </div>
                <div class="progress-track" style="height:12px">
                    <div class="progress-fill" style="width:<%=Math.min(100, budget.getPercent())%>%;background:<%=budget.getPercent() > 90 ? "var(--danger)" : "var(--accent)"%>"></div>
                </div>
                <small class="muted" style="display:block;margin-top:4px">Remaining safe to spend: ₹ <%=String.format("%.2f", budget.getRemaining())%></small>
            </div>
        <% } else { %>
            <p class="muted">No monthly budget set. <a href="<%=request.getContextPath()%>/app/budgets">Set a budget</a> to track allocation limits.</p>
        <% } %>

        <div style="border-top:1px solid var(--border);padding-top:14px;margin-top:14px">
            <div style="display:flex;justify-content:space-between;margin-bottom:4px">
                <span><strong>Subscription Net Cost</strong></span>
                <strong>₹ <%=String.format("%.2f", subNet)%></strong>
            </div>
            <small class="muted">₹ <%=String.format("%.2f", subExp)%> total paid · ₹ <%=String.format("%.2f", subReimb)%> reimbursed by friends</small>
        </div>
    </section>
</div>

<!-- Key Analytical Insights & Takeaways -->
<section class="panel analytics-panel">
    <div class="panel-heading">
        <div>
            <h2>Smart Spending Insights</h2>
            <span class="muted">Automated behavioral analysis for <%=java.time.YearMonth.now().format(java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy"))%></span>
        </div>
    </div>
    <div style="display:grid;grid-template-columns:repeat(auto-fit, minmax(240px, 1fr));gap:16px">
        <div class="insight-line">
            <span>Month-over-Month Velocity</span>
            <strong><%=momChange >= 0 ? "+" : ""%><%=String.format("%.1f", momChange)%>% change</strong>
            <small class="muted">This month ₹<%=String.format("%.2f", currentExpense)%> vs last month ₹<%=String.format("%.2f", previousExpense)%></small>
        </div>
        <div class="insight-line">
            <span>Daily Burn Rate</span>
            <strong>₹ <%=String.format("%.2f", avgDaily)%> / active day</strong>
            <small class="muted">Average spending on days with recorded transactions</small>
        </div>
        <div class="insight-line">
            <span>Peak Spending Spike</span>
            <strong><%=com.finora.FinoraService.escapeHtml(highestDay)%></strong>
            <small class="muted">Day of greatest single-day consumption</small>
        </div>
        <div class="insight-line">
            <span>Savings Habit Assessment</span>
            <strong><%=savingsRate >= 30 ? "Excellent (+30%)" : (savingsRate >= 15 ? "Healthy (15–30%)" : "Needs Attention (&lt;15%)")%></strong>
            <small class="muted">Target retaining at least 20% of monthly income</small>
        </div>
    </div>
</section>

<%@ include file="includes/footer.jspf" %>
