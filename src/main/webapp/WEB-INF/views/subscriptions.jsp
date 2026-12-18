<%@ page contentType="text/html;charset=UTF-8" %>
<%@ page import="com.finora.FinoraModels.*,java.util.*" %>
<%@ include file="includes/header.jspf" %>
<div class="page-heading">
    <div>
        <p class="eyebrow">SHARED SUBSCRIPTIONS</p>
        <h2>Subscription Splitter</h2>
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
            <h2>Create subscription</h2>
            <span class="muted">FINORA records your full owner payment, then tracks reimbursements by username.</span>
        </div>
        <img class="section-icon large" src="<%=request.getContextPath()%>/assets/icons/pixel-subscription.svg" alt="">
    </div>
    <form method="post" class="form-grid" id="subscriptionForm">
        <input type="hidden" name="action" value="save">

        <label>Platform
            <select name="platform" id="platform" required>
                <option value="">Select platform</option>
                <option>Netflix</option>
                <option>Amazon Prime Video</option>
                <option>JioHotstar</option>
                <option>Spotify</option>
                <option>YouTube Premium</option>
                <option>Apple Music</option>
                <option>SonyLIV</option>
                <option>ZEE5</option>
                <option>Other</option>
                <%
                    List<String> customPlatforms = (List<String>) request.getAttribute("customPlatforms");
                    if (customPlatforms != null) {
                        for (String item : customPlatforms) {
                %>
                    <option value="<%=com.finora.FinoraService.escapeHtml(item)%>"><%=com.finora.FinoraService.escapeHtml(item)%> (saved)</option>
                <%      }
                    } %>
                <option value="CUSTOM">+ Add Custom Platform</option>
            </select>
        </label>

        <label id="customPlatformRow" class="hidden">Custom platform name
            <input name="customPlatform" placeholder="Canva Pro, ChatGPT Plus...">
        </label>

        <label>Plan name<input name="planName" required placeholder="Premium / Family"></label>
        <label>Total subscription cost (₹)<input name="cost" id="subscriptionCost" type="number" min="0.01" step="0.01" required></label>

        <label>Billing frequency
            <select name="frequency">
                <option>Monthly</option>
                <option>Quarterly</option>
                <option>Yearly</option>
                <option>Other</option>
            </select>
        </label>

        <label>Next renewal date
            <input name="nextDate" type="date" value="<%=java.time.LocalDate.now().plusMonths(1)%>" required>
        </label>

        <label class="full">Split method
            <select name="participantMode" id="participantMode">
                <option value="friends">Select friends / enter usernames</option>
                <option value="count">Number of people (equal count)</option>
            </select>
        </label>

        <label id="countRow" class="full hidden">People including you
            <select name="peopleCount" id="peopleCount">
                <% for (int count = 1; count <= 20; count++) { %>
                    <option value="<%=count%>"><%=count%></option>
                <% } %>
            </select>
        </label>

        <div id="friendsRows" class="full">
            <div class="full friend-select-box">
                <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:8px">
                    <label style="margin:0;font-weight:bold;font-size:13px">Select Friends from Friend List</label>
                    <a href="<%=request.getContextPath()%>/app/friends" class="link-button" style="font-size:12px">+ Add new friend by @username</a>
                </div>
                <%
                    List<User> subFriendList = (List<User>) request.getAttribute("friends");
                    if (subFriendList == null || subFriendList.isEmpty()) {
                %>
                    <p class="muted" style="margin:4px 0 8px 0;font-size:12px">No friends in your list yet. <a href="<%=request.getContextPath()%>/app/friends">Send a friend request</a> by username to easily pick them with one click!</p>
                <% } else { %>
                    <div class="friend-pills">
                        <% for (User f : subFriendList) { %>
                            <label class="friend-pill">
                                <input type="checkbox" class="sub-friend-check" value="<%=com.finora.FinoraService.escapeHtml(f.getUsername())%>" data-name="<%=com.finora.FinoraService.escapeHtml(f.getFullName())%>">
                                <span><strong>@<%=com.finora.FinoraService.escapeHtml(f.getUsername())%></strong> <small>(<%=com.finora.FinoraService.escapeHtml(f.getFullName())%>)</small></span>
                            </label>
                        <% } %>
                    </div>
                    <small class="muted" style="display:block;margin-top:6px">Click any friend to add them by username. Phone numbers and accounts are linked automatically!</small>
                <% } %>
            </div>

            <div class="two-columns">
                <label>Friend usernames, comma separated (or select from list above)
                    <input name="memberUsernames" id="memberUsernames" placeholder="@aman123, @priya_1">
                    <small>Registered friends receive in-app notifications and can track/pay their share.</small>
                </label>
                <label>Guest / Name-only participants (optional)
                    <input name="memberNames" id="memberNames" placeholder="Roommate, Guest">
                    <small>For participants without a FINORA account.</small>
                </label>
            </div>
        </div>

        <div class="full share-result">
            <strong>Live estimate:</strong> <span id="sharePreview">Enter a price to calculate shares.</span>
        </div>

        <div class="full">
            <button class="button" type="reset">Reset</button>
            <button class="button primary" type="submit">Save Subscription</button>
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
                <h2>Subscription Tips</h2>
                <span class="muted">How sharing works</span>
            </div>
        </div>
        <p class="muted" style="font-size:13px;margin:0 0 8px 0">
            • Adding friends by <strong>@username</strong> automatically links their account without needing their phone number.<br>
            • Friends receive notification of their share and can click <strong>"I've Paid"</strong> in their dashboard.<br>
            • When they report payment, you can confirm it with one click to record your reimbursement.
        </p>
    </section>
</div>

<section class="panel">
    <div class="panel-heading">
        <h2>My subscriptions</h2>
        <span class="muted">Outstanding means amounts still not confirmed.</span>
    </div>
    <%
        List<Subscription> subscriptions = (List<Subscription>) request.getAttribute("subscriptions");
        if (subscriptions == null || subscriptions.isEmpty()) {
    %>
        <p class="empty">No subscriptions yet.</p>
    <% } else for (Subscription subscription : subscriptions) { %>
        <div class="subscription-row">
            <div>
                <strong><%=com.finora.FinoraService.escapeHtml(subscription.getPlatform())%> <%=com.finora.FinoraService.escapeHtml(subscription.getPlanName())%></strong>
                <small><%=com.finora.FinoraService.escapeHtml(subscription.getFrequency())%> · renews <%=com.finora.FinoraService.escapeHtml(subscription.getNextDate())%> · <%=subscription.getParticipantCount()%> people</small>
            </div>
            <div>
                <strong>₹<%=String.format("%.2f", subscription.getCost())%></strong>
                <small>Outstanding ₹<%=String.format("%.2f", subscription.getOutstanding())%></small>
            </div>
            <div>
                <a class="link-button" href="<%=request.getContextPath()%>/app/subscriptions?details=<%=subscription.getId()%>">View details</a>
                <form method="post" style="display:inline">
                    <input type="hidden" name="action" value="notify">
                    <input type="hidden" name="subscriptionId" value="<%=subscription.getId()%>">
                    <button class="link-button">Notify all</button>
                </form>
                <form method="post" style="display:inline" onsubmit="return confirm('Delete this subscription record? Finance transactions will remain.');">
                    <input type="hidden" name="action" value="delete">
                    <input type="hidden" name="subscriptionId" value="<%=subscription.getId()%>">
                    <button class="link-button danger-text">Delete</button>
                </form>
            </div>
        </div>
    <% } %>
</section>

<%
    Integer detailId = (Integer) request.getAttribute("detailSubscriptionId");
    if (detailId != null) {
%>
<section class="panel">
    <div class="panel-heading">
        <h2>Subscription details and payment history</h2>
        <a href="<%=request.getContextPath()%>/app/subscriptions">Close</a>
    </div>
    <%
        List<SubscriptionMember> detailMembers = (List<SubscriptionMember>) request.getAttribute("detailMembers");
        if (detailMembers != null) {
            for (SubscriptionMember member : detailMembers) {
    %>
        <div class="notification-row">
            <div>
                <strong><%=com.finora.FinoraService.escapeHtml(member.getName())%> · ₹<%=String.format("%.2f", member.getShare())%></strong>
                <small><%=member.isRegistered() ? "Registered FINORA user" : "Name-only participant"%> · <%=com.finora.FinoraService.escapeHtml(member.getStatus())%></small>
            </div>
            <div>
                <% if ("AWAITING".equals(member.getStatus())) { %>
                    <form method="post" style="display:inline">
                        <input type="hidden" name="action" value="confirm">
                        <input type="hidden" name="memberId" value="<%=member.getId()%>">
                        <button class="button small">Confirm received</button>
                    </form>
                    <form method="post" style="display:inline">
                        <input type="hidden" name="action" value="reject">
                        <input type="hidden" name="memberId" value="<%=member.getId()%>">
                        <button class="link-button danger-text">Reject</button>
                    </form>
                <% } else if ("PENDING".equals(member.getStatus()) && !member.isRegistered()) { %>
                    <form method="post">
                        <input type="hidden" name="action" value="markNamePaid">
                        <input type="hidden" name="memberId" value="<%=member.getId()%>">
                        <button class="button small">Mark received</button>
                    </form>
                <% } else if ("PENDING".equals(member.getStatus()) && member.isRegistered()) { %>
                    <form method="post">
                        <input type="hidden" name="action" value="notify">
                        <input type="hidden" name="subscriptionId" value="<%=detailId%>">
                        <input type="hidden" name="memberId" value="<%=member.getId()%>">
                        <button class="link-button">Remind</button>
                    </form>
                <% } %>
            </div>
        </div>
    <%      }
        } %>

    <h3>Payment history</h3>
    <%
        List<String[]> history = (List<String[]>) request.getAttribute("history");
        if (history == null || history.isEmpty()) {
    %>
        <p class="muted">No payment activity yet.</p>
    <% } else for (String[] item : history) { %>
        <p><strong><%=com.finora.FinoraService.escapeHtml(item[0])%></strong> · <%=com.finora.FinoraService.escapeHtml(item[1])%> · ₹<%=com.finora.FinoraService.escapeHtml(item[2])%> <small><%=com.finora.FinoraService.escapeHtml(item[3])%></small></p>
    <% } %>
</section>
<% } %>

<section class="panel">
    <div class="panel-heading">
        <h2>Payments I need to make</h2>
        <span class="muted">Report an external payment; the owner confirms it.</span>
    </div>
    <%
        List<SubscriptionMember> memberSubscriptions = (List<SubscriptionMember>) request.getAttribute("memberSubscriptions");
        if (memberSubscriptions == null || memberSubscriptions.isEmpty()) {
    %>
        <p class="muted">No subscription payments assigned to you.</p>
    <% } else for (SubscriptionMember member : memberSubscriptions) { %>
        <div class="notification-row">
            <div>
                <strong><%=com.finora.FinoraService.escapeHtml(member.getPlatform())%> <%=com.finora.FinoraService.escapeHtml(member.getPlanName())%> · ₹<%=String.format("%.2f", member.getShare())%></strong>
                <small>Owner: <%=com.finora.FinoraService.escapeHtml(member.getOwnerName())%> · <%=com.finora.FinoraService.escapeHtml(member.getStatus())%></small>
            </div>
            <% if ("PENDING".equals(member.getStatus())) { %>
                <form method="post">
                    <input type="hidden" name="action" value="claim">
                    <input type="hidden" name="memberId" value="<%=member.getId()%>">
                    <button class="button small">I've Paid</button>
                </form>
            <% } %>
        </div>
    <% } %>
</section>

<script>
(function(){
    var platform = document.getElementById('platform');
    var custom = document.getElementById('customPlatformRow');
    var mode = document.getElementById('participantMode');
    var countRow = document.getElementById('countRow');
    var friends = document.getElementById('friendsRows');
    var cost = document.getElementById('subscriptionCost');
    var count = document.getElementById('peopleCount');
    var preview = document.getElementById('sharePreview');
    var usernamesInput = document.getElementById('memberUsernames');
    var namesInput = document.getElementById('memberNames');
    var subFriendChecks = document.querySelectorAll('.sub-friend-check');

    function update() {
        if (custom) custom.classList.toggle('hidden', platform.value !== 'CUSTOM');
        if (countRow) countRow.classList.toggle('hidden', mode.value !== 'count');
        if (friends) friends.classList.toggle('hidden', mode.value !== 'friends');

        var total = parseFloat(cost.value) || 0;
        var people = 1;
        if (mode.value === 'count') {
            people = parseInt(count.value) || 1;
        } else {
            var uCount = usernamesInput && usernamesInput.value ? usernamesInput.value.split(',').filter(function(x){ return x.trim(); }).length : 0;
            var nCount = namesInput && namesInput.value ? namesInput.value.split(',').filter(function(x){ return x.trim(); }).length : 0;
            people = uCount + nCount + 1; // plus owner
        }
        preview.textContent = total > 0
            ? '₹' + (total / people).toFixed(2) + ' each for ' + people + ' participant(s) (including you).'
            : 'Enter a price to calculate shares.';
    }

    if (platform) platform.onchange = update;
    if (mode) mode.onchange = update;
    if (cost) cost.oninput = update;
    if (count) count.onchange = update;
    if (usernamesInput) usernamesInput.oninput = update;
    if (namesInput) namesInput.oninput = update;

    function syncSubChecks() {
        var selected = [];
        subFriendChecks.forEach(function(chk) {
            if (chk.checked) selected.push('@' + chk.value.replace('@',''));
        });
        var current = (usernamesInput.value || '').split(',').map(function(s){return s.trim();}).filter(Boolean);
        var friendUsernames = Array.from(subFriendChecks).map(function(c){return '@' + c.value.replace('@','').toLowerCase();});
        var extras = current.filter(function(u){ return !friendUsernames.includes(u.toLowerCase()); });
        usernamesInput.value = selected.concat(extras).join(', ');
        update();
    }

    subFriendChecks.forEach(function(chk) {
        chk.addEventListener('change', syncSubChecks);
    });

    update();
})();
</script>

<%@ include file="includes/footer.jspf" %>
