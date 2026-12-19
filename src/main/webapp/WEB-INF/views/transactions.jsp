<%@ page contentType="text/html;charset=UTF-8" %>
<%@ page import="com.finora.FinoraModels.*,java.util.*" %>
<%@ include file="includes/header.jspf" %>
<%
    Transaction edit = (Transaction) request.getAttribute("editTransaction");
    String searchQuery = (String) request.getAttribute("searchQuery");
    String filterType = (String) request.getAttribute("filterType");
    String filterCategory = (String) request.getAttribute("filterCategory");
    String filterQuery = (String) request.getAttribute("filterQuery");
    String editFilters = filterQuery.isEmpty() ? "" : "&" + filterQuery.substring(1);
    List<String> transactionCategories = (List<String>) request.getAttribute("transactionCategories");
%>
<div class="page-heading"><div><p class="eyebrow">MONEY MOVEMENT</p><h2>Transactions</h2></div><a class="button primary" href="#add">+ Add transaction</a></div>
<%if(request.getAttribute("error")!=null){%><div class="error"><%=com.finora.FinoraService.escapeHtml(request.getAttribute("error"))%></div><%}%>
<%double txIncome=(Double)request.getAttribute("insightIncomeCurrent"), txExpense=(Double)request.getAttribute("insightCurrent"), txPrevious=(Double)request.getAttribute("insightPrevious"); List<InsightCategory> txCategories=(List<InsightCategory>)request.getAttribute("insightCategories"); double txMax=Math.max(1,Math.max(txExpense,txPrevious));%>
<section class="chart-grid transaction-analytics"><section class="panel chart-panel"><div class="panel-heading"><div><p class="eyebrow pixel-label">CASH FLOW</p><h2>Income vs expense</h2></div><img class="section-icon" src="<%=request.getContextPath()%>/assets/icons/pixel-chart.svg" alt=""></div><div class="mini-bars"><div><span style="height:<%=Math.max(6,txIncome*100/Math.max(1,txIncome+txExpense))%>%"></span><strong>₹<%=String.format("%.0f",txIncome)%></strong><small>Income</small></div><div><span class="coral-bar" style="height:<%=Math.max(6,txExpense*100/Math.max(1,txIncome+txExpense))%>%"></span><strong>₹<%=String.format("%.0f",txExpense)%></strong><small>Expense</small></div></div></section><section class="panel chart-panel"><div class="panel-heading"><div><p class="eyebrow pixel-label">TREND</p><h2>Monthly comparison</h2></div><span class="muted"><%=String.format("%.1f",(Double)request.getAttribute("insightChange"))%>% change</span></div><div class="comparison-chart compact"><div class="comparison-column"><strong>₹<%=String.format("%.0f",txExpense)%></strong><div class="comparison-bar current" style="height:<%=Math.max(6,txExpense*100/txMax)%>%"></div><span>This month</span></div><div class="comparison-column"><strong>₹<%=String.format("%.0f",txPrevious)%></strong><div class="comparison-bar previous" style="height:<%=Math.max(6,txPrevious*100/txMax)%>%"></div><span>Last month</span></div></div></section><section class="panel chart-panel"><div class="panel-heading"><div><p class="eyebrow pixel-label">CATEGORIES</p><h2>Expense distribution</h2></div><img class="section-icon" src="<%=request.getContextPath()%>/assets/icons/pixel-receipt.svg" alt=""></div><%if(txCategories.isEmpty()){%><div class="chart-empty"><strong>No categories yet</strong><span>Add expense records to build this view.</span></div><%}else{%><div class="category-bars"><%for(int i=0;i<txCategories.size();i++){InsightCategory category=txCategories.get(i);%><div><span><%=com.finora.FinoraService.escapeHtml(category.getName())%></span><div><i class="category-fill c<%=i%>" style="width:<%=txExpense<=0?0:Math.min(100,category.getAmount()*100/txExpense)%>%"></i></div><strong>₹<%=String.format("%.2f",category.getAmount())%></strong></div><%}%></div><%}%></section></section>
<section class="panel" id="add"><div class="panel-heading"><h2><%=edit==null?"Add income or expense":"Edit transaction"%></h2><span class="muted">All fields are saved permanently</span></div>
<form method="post" class="form-grid" action="<%=request.getContextPath()%>/app/transactions<%=com.finora.FinoraService.escapeHtml(filterQuery)%>">
<input type="hidden" name="action" value="<%=edit==null?"add":"update"%>"><%if(edit!=null){%><input type="hidden" name="id" value="<%=edit.getId()%>"><%}%>
<label>Type<select name="type"><option value="expense" <%=edit!=null&&"EXPENSE".equals(edit.getType())?"selected":""%>>Expense</option><option value="income" <%=edit!=null&&"INCOME".equals(edit.getType())?"selected":""%>>Income</option></select></label>
<label>Title<input name="title" value="<%=com.finora.FinoraService.escapeHtml(edit==null?"":edit.getTitle())%>" required placeholder="Lunch, pocket money..."></label>
<label>Amount (₹)<input name="amount" value="<%=edit==null?"":edit.getAmount()%>" type="number" min="0.01" step="0.01" required></label>
<label>Date<input name="date" type="date" value="<%=com.finora.FinoraService.escapeHtml(edit==null?java.time.LocalDate.now().toString():edit.getDate())%>"></label>
<label>Category<select name="category"><%String[] categories={"Food","Transport","Hostel and Rent","Education","Mobile Recharge","Shopping","Entertainment","Medical","Other"};for(String category:categories){%><option <%=edit!=null&&category.equals(edit.getCategory())?"selected":""%>><%=category%></option><%}%></select></label>
<label>Payment method<select name="paymentMethod"><%String[] methods={"UPI","Cash","Debit Card","Credit Card","Bank Transfer"};for(String method:methods){%><option <%=edit!=null&&method.equals(edit.getPaymentMethod())?"selected":""%>><%=method%></option><%}%></select></label>
<label class="full">Description<textarea name="description" rows="2"><%=com.finora.FinoraService.escapeHtml(edit==null||edit.getDescription()==null?"":edit.getDescription())%></textarea></label><div class="full"><button class="button primary"><%=edit==null?"Save transaction":"Update transaction"%></button><%if(edit!=null){%> <a class="button" href="<%=request.getContextPath()%>/app/transactions<%=com.finora.FinoraService.escapeHtml(filterQuery)%>#records">Cancel</a><%}%></div></form></section>
<section class="panel" id="records">
    <div class="panel-heading"><h2>Saved records</h2><span class="muted">Newest first</span></div>
    <form method="get" class="form-grid" action="<%=request.getContextPath()%>/app/transactions#records">
        <label>Search transactions
            <input name="q" value="<%=com.finora.FinoraService.escapeHtml(searchQuery)%>" placeholder="Title, description, category or payment method">
        </label>
        <label>Type
            <select name="filterType">
                <option value="">All types</option>
                <option value="INCOME" <%= "INCOME".equals(filterType) ? "selected" : "" %>>Income</option>
                <option value="EXPENSE" <%= "EXPENSE".equals(filterType) ? "selected" : "" %>>Expense</option>
            </select>
        </label>
        <label>Category
            <select name="filterCategory">
                <option value="">All categories</option>
                <% for (String category : transactionCategories) { %>
                    <option value="<%=com.finora.FinoraService.escapeHtml(category)%>" <%=category.equals(filterCategory) ? "selected" : ""%>><%=com.finora.FinoraService.escapeHtml(category)%></option>
                <% } %>
            </select>
        </label>
        <div class="full">
            <button type="submit" class="button primary small">Apply filters</button>
            <a class="button small" href="<%=request.getContextPath()%>/app/transactions#records">Clear</a>
        </div>
    </form>
    <table><thead><tr><th>Title</th><th>Category</th><th>Date</th><th class="right">Amount</th><th></th></tr></thead><tbody>
<%List<Transaction> list=(List<Transaction>)request.getAttribute("transactions");if(list.isEmpty()){%><tr><td colspan="5" class="empty"><%=filterQuery.isEmpty() ? "No records yet." : "No matching transactions."%></td></tr><%}else for(Transaction t:list){%><tr><td><strong><%=com.finora.FinoraService.escapeHtml(t.getTitle())%></strong><small><%=com.finora.FinoraService.escapeHtml(t.getPaymentMethod()==null?"":t.getPaymentMethod())%></small></td><td><%=com.finora.FinoraService.escapeHtml(t.getCategory()==null||t.getCategory().isEmpty()?"Income":t.getCategory())%></td><td><%=com.finora.FinoraService.escapeHtml(t.getDate())%></td><td class="right <%=t.getType().equals("INCOME")?"positive":"negative"%>"><%=t.getType().equals("INCOME")?"+":"-"%> ₹ <%=String.format("%,.2f",t.getAmount())%></td><td class="right"><a class="link-button" href="<%=request.getContextPath()%>/app/transactions?edit=<%=t.getId()%><%=com.finora.FinoraService.escapeHtml(editFilters)%>#add">Edit</a> <form method="post" style="display:inline" action="<%=request.getContextPath()%>/app/transactions<%=com.finora.FinoraService.escapeHtml(filterQuery)%>"><input type="hidden" name="action" value="delete"><input type="hidden" name="id" value="<%=t.getId()%>"><button class="link-button danger-text">Delete</button></form></td></tr><%}%></tbody></table></section><%@ include file="includes/footer.jspf" %>
