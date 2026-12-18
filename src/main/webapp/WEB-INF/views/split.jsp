<%@ page contentType="text/html;charset=UTF-8" %>
<%@ page import="com.finora.FinoraModels.User,java.util.*" %>
<%@ include file="includes/header.jspf" %>
<div class="page-heading">
    <div>
        <p class="eyebrow">SHARED COSTS</p>
        <h2>Split expenses</h2>
    </div>
</div>

<% if (request.getAttribute("error") != null) { %>
    <div class="error"><%=com.finora.FinoraService.escapeHtml(request.getAttribute("error"))%></div>
<% } %>
<% if (request.getAttribute("message") != null) { %>
    <div class="success"><%=com.finora.FinoraService.escapeHtml(request.getAttribute("message"))%></div>
<% } %>

<section class="panel">
    <div class="panel-heading">
        <div>
            <h2>Split a bill</h2>
            <p class="muted">Select friends directly from your Friend List by username. No phone numbers required!</p>
        </div>
        <img class="section-icon large" src="<%=request.getContextPath()%>/assets/icons/pixel-split.svg" alt="">
    </div>
    <form method="post" class="form-grid">
        <input type="hidden" name="action" value="saveSplit">

        <div class="full friend-select-box">
            <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px">
                <label style="margin:0;font-weight:bold;font-size:13px">Select Friends from Friend List</label>
                <a href="<%=request.getContextPath()%>/app/friends" class="link-button" style="font-size:12px">+ Add new friend by @username</a>
            </div>
            <%
                List<User> friendList = (List<User>) request.getAttribute("friends");
                String prefillWith = request.getParameter("with");
                if (friendList == null || friendList.isEmpty()) {
            %>
                <p class="muted" style="margin:4px 0 8px 0;font-size:12px">You have no friends in your list yet. <a href="<%=request.getContextPath()%>/app/friends">Send a friend request</a> by username to pick them with one click!</p>
            <% } else { %>
                <div class="friend-pills">
                    <% for (User f : friendList) {
                        boolean isPrefilled = prefillWith != null && prefillWith.equalsIgnoreCase(f.getUsername());
                    %>
                        <label class="friend-pill">
                            <input type="checkbox" class="split-friend-check" value="<%=com.finora.FinoraService.escapeHtml(f.getUsername())%>" data-name="<%=com.finora.FinoraService.escapeHtml(f.getFullName())%>" <%=isPrefilled ? "checked" : ""%>>
                            <span><strong>@<%=com.finora.FinoraService.escapeHtml(f.getUsername())%></strong> <small>(<%=com.finora.FinoraService.escapeHtml(f.getFullName())%>)</small></span>
                        </label>
                    <% } %>
                </div>
                <small class="muted" style="display:block;margin-top:6px">Click any friend to add them to the bill by username automatically.</small>
            <% } %>
        </div>

        <label class="full">Saved friend group (optional)
            <select id="friendGroup">
                <option value="">Choose a group or select from friend list</option>
                <%
                    List<String[]> groupOptions = (List<String[]>) request.getAttribute("groupOptions");
                    if (groupOptions != null) {
                        for (String[] group : groupOptions) {
                %>
                    <option value="<%=com.finora.FinoraService.escapeHtml(group[0])%>" data-usernames="<%=com.finora.FinoraService.escapeHtml(group[2])%>"><%=com.finora.FinoraService.escapeHtml(group[1])%></option>
                <%      }
                    } %>
            </select>
        </label>

        <label class="full">Saved expense (optional)
            <select name="transactionId">
                <option value="">Enter a new expense</option>
                <%
                    List<com.finora.FinoraModels.Transaction> expenses = (List<com.finora.FinoraModels.Transaction>) request.getAttribute("expenses");
                    if (expenses != null) {
                        for (com.finora.FinoraModels.Transaction expense : expenses) {
                %>
                    <option value="<%=expense.getId()%>" data-amount="<%=expense.getAmount()%>"><%=com.finora.FinoraService.escapeHtml(expense.getTitle())%> - ₹<%=String.format("%.2f", expense.getAmount())%></option>
                <%      }
                    } %>
            </select>
        </label>

        <label>Group name<input name="groupName" required placeholder="Flatmates / Dinner party"></label>
        <label>Expense title<input name="title" required placeholder="Dinner / Groceries"></label>
        <label>Total amount (₹)<input id="splitAmount" name="amount" type="number" step="0.01" min="0.01" required></label>
        <label>Paid by<input name="paidBy" required placeholder="Your name" value="<%=com.finora.FinoraService.escapeHtml(pageUser.getFullName())%>"></label>
        <label>Date<input name="date" type="date" value="<%=java.time.LocalDate.now()%>" required></label>
        <label>Split type
            <select name="splitType" id="splitType">
                <option value="equal">Equal</option>
                <option value="manual">Manual amounts</option>
            </select>
        </label>

        <label class="full">Friend usernames (selected above or enter manually)
            <input id="peopleUsernames" name="peopleUsernames" placeholder="@aman123, @priya_1" value="<%=com.finora.FinoraService.escapeHtml(prefillWith != null ? "@" + prefillWith : "")%>">
            <small>Registered friends receive an in-app notification by account ID. No phone numbers needed!</small>
        </label>

        <label class="full">Guest / Name-only participants (optional, comma-separated)
            <input name="peopleNames" placeholder="Guest, Roommate">
            <small>For participants without a FINORA account.</small>
        </label>

        <label class="check full">
            <input type="checkbox" name="includeMe" value="yes" checked> Include me in the split
        </label>

        <label class="full hidden" id="manualSharesRow">Share amounts in order above, then my share last (₹)
            <input name="shares" placeholder="100, 100, 100">
        </label>

        <div class="full">
            <button class="button primary" type="submit">Save split and notify</button>
        </div>
    </form>
</section>

<div class="two-columns">
    <section class="panel">
        <div class="panel-heading">
            <div>
                <h2>Quick Add Friend</h2>
                <span class="muted">Send request by username</span>
            </div>
            <img class="section-icon" src="<%=request.getContextPath()%>/assets/icons/pixel-coins.svg" alt="">
        </div>
        <form method="post" class="form-grid">
            <input type="hidden" name="action" value="sendFriendRequest">
            <label class="full">FINORA @Username
                <input name="friendUsername" required placeholder="e.g. aman_123 or @aman_123">
            </label>
            <div class="full">
                <button class="button primary small" type="submit">Send Friend Request</button>
                <a href="<%=request.getContextPath()%>/app/friends" class="link-button" style="margin-left:10px;font-size:12px">View all friends</a>
            </div>
        </form>
    </section>

    <section class="panel">
        <div class="panel-heading">
            <div>
                <h2>Create Friend Group</h2>
                <span class="muted">Save a group of FINORA accounts</span>
            </div>
        </div>
        <form method="post" class="form-grid">
            <input type="hidden" name="action" value="group">
            <label>Group name<input name="groupName" required placeholder="Project team"></label>
            <label>Friend usernames<input name="friendUsernames" required placeholder="@aman123, @priya_1"></label>
            <div class="full">
                <button class="button primary small" type="submit">Save Group</button>
            </div>
        </form>
    </section>
</div>

<section class="panel">
    <div class="panel-heading">
        <h2>Saved Group Members</h2>
        <span class="muted">Group member accounts saved in your SQLite database.</span>
    </div>
    <div class="friend-list">
        <%
            List<String[]> savedFriendAccounts = (List<String[]>) request.getAttribute("savedFriendAccounts");
            if (savedFriendAccounts == null || savedFriendAccounts.isEmpty()) {
        %>
            <p class="muted">No group members saved yet.</p>
        <% } else for (String[] friend : savedFriendAccounts) { %>
            <div class="notification-row">
                <div>
                    <strong>@<%=com.finora.FinoraService.escapeHtml(friend[4])%></strong>
                    <small><%=com.finora.FinoraService.escapeHtml(friend[3])%> · Group: <%=com.finora.FinoraService.escapeHtml(friend[1])%></small>
                </div>
                <form method="post">
                    <input type="hidden" name="action" value="removeFriend">
                    <input type="hidden" name="groupId" value="<%=com.finora.FinoraService.escapeHtml(friend[0])%>">
                    <input type="hidden" name="friendUserId" value="<%=com.finora.FinoraService.escapeHtml(friend[2])%>">
                    <button class="link-button danger-text">Remove from group</button>
                </form>
            </div>
        <% } %>
    </div>
</section>

<div class="two-columns">
    <section class="panel">
        <h2>Payments to make</h2>
        <%
            List<String[]> pending = (List<String[]>) request.getAttribute("pendingShares");
            if (pending == null || pending.isEmpty()) {
        %>
            <p class="muted">No pending payments.</p>
        <% } else for (String[] item : pending) { %>
            <div class="notification-row">
                <div>
                    <strong><%=com.finora.FinoraService.escapeHtml(item[1])%> · ₹<%=String.format("%.2f", Double.parseDouble(item[2]))%></strong>
                    <small>Pay <%=com.finora.FinoraService.escapeHtml(item[3])%> · <%=com.finora.FinoraService.escapeHtml(item[4])%></small>
                </div>
                <form method="post">
                    <input type="hidden" name="action" value="markPaid">
                    <input type="hidden" name="shareId" value="<%=com.finora.FinoraService.escapeHtml(item[0])%>">
                    <button class="button small">Mark paid</button>
                </form>
            </div>
        <% } %>
    </section>

    <section class="panel">
        <h2>Payments received</h2>
        <%
            List<String[]> received = (List<String[]>) request.getAttribute("receivedSplits");
            if (received == null || received.isEmpty()) {
        %>
            <p class="muted">No shared bills yet.</p>
        <% } else for (String[] item : received) { %>
            <div class="notification-row">
                <div>
                    <strong><%=com.finora.FinoraService.escapeHtml(item[0])%></strong>
                    <small><%=com.finora.FinoraService.escapeHtml(item[3])%> of <%=com.finora.FinoraService.escapeHtml(item[1])%> people paid</small>
                </div>
                <span>₹<%=String.format("%.2f", Double.parseDouble(item[4]))%> / ₹<%=String.format("%.2f", Double.parseDouble(item[2]))%></span>
            </div>
        <% } %>
    </section>
</div>

<section class="panel">
    <h2>Groups saved</h2>
    <div class="simple-tags">
        <%
            List<String> groups = (List<String>) request.getAttribute("groups");
            if (groups == null || groups.isEmpty()) {
        %>
            <span class="muted">No groups yet.</span>
        <% } else for (String group : groups) { %>
            <span><%=com.finora.FinoraService.escapeHtml(group)%></span>
        <% } %>
    </div>
</section>

<script>
(function(){
    var splitType = document.getElementById('splitType');
    var manualRow = document.getElementById('manualSharesRow');
    if (splitType && manualRow) {
        splitType.onchange = function() {
            manualRow.classList.toggle('hidden', splitType.value !== 'manual');
        };
    }
    var friendGroup = document.getElementById('friendGroup');
    var usernamesInput = document.getElementById('peopleUsernames');
    var friendChecks = document.querySelectorAll('.split-friend-check');

    function syncFromChecks() {
        var selected = [];
        friendChecks.forEach(function(chk) {
            if (chk.checked) selected.push('@' + chk.value.replace('@',''));
        });
        var current = (usernamesInput.value || '').split(',').map(function(s){return s.trim();}).filter(Boolean);
        var friendUsernames = Array.from(friendChecks).map(function(c){return '@' + c.value.replace('@','').toLowerCase();});
        var extras = current.filter(function(u){ return !friendUsernames.includes(u.toLowerCase()); });
        usernamesInput.value = selected.concat(extras).join(', ');
    }

    friendChecks.forEach(function(chk) {
        chk.addEventListener('change', syncFromChecks);
    });

    if (friendGroup) {
        friendGroup.onchange = function() {
            var opt = friendGroup.options[friendGroup.selectedIndex];
            var val = opt ? opt.dataset.usernames : '';
            var groupUsers = (val || '').split(',').filter(Boolean).map(function(s){return s.trim().replace('@','').toLowerCase();});
            friendChecks.forEach(function(chk) {
                chk.checked = groupUsers.includes(chk.value.replace('@','').toLowerCase());
            });
            usernamesInput.value = (val || '').split(',').filter(Boolean).map(function(u){ return u.startsWith('@')?u:('@'+u); }).join(', ');
        };
    }
})();
</script>

<%@ include file="includes/footer.jspf" %>
