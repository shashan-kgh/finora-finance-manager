<%@ page contentType="text/html;charset=UTF-8" %>
<%@ page import="com.finora.FinoraModels.User,java.util.*" %>
<%@ include file="includes/header.jspf" %>

<div class="page-heading">
    <div>
        <p class="eyebrow">SOCIAL &amp; CONNECTIONS</p>
        <h2>Friends &amp; Connections</h2>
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
            <h2>Add a Friend by Username</h2>
            <p class="muted">Send a friend request using their FINORA @username. Once accepted, you can easily split expenses and subscriptions together without entering phone numbers every time.</p>
        </div>
        <img class="section-icon large" src="<%=request.getContextPath()%>/assets/icons/pixel-wallet.svg" alt="">
    </div>
    <form method="post" action="<%=request.getContextPath()%>/app/friends" class="form-grid">
        <input type="hidden" name="action" value="sendRequest">
        <label class="full">
            FINORA Username
            <input name="username" required placeholder="e.g. aman_123 or @aman_123" autocomplete="off">
            <small>Enter the exact username of the FINORA member.</small>
        </label>
        <div class="full">
            <button class="button primary" type="submit">Send Friend Request</button>
        </div>
    </form>
</section>

<%
    List<String[]> pendingReceived = (List<String[]>) request.getAttribute("pendingReceived");
    if (pendingReceived != null && !pendingReceived.isEmpty()) {
%>
<section class="panel">
    <div class="panel-heading">
        <div>
            <h2>Pending Friend Requests (<%=pendingReceived.size()%>)</h2>
            <p class="muted">These FINORA users sent you a friend request. Accept to add them to your friends list.</p>
        </div>
    </div>
    <div class="friend-requests-list">
        <% for (String[] req : pendingReceived) { %>
            <div class="notification-row">
                <div>
                    <strong>@<%=com.finora.FinoraService.escapeHtml(req[3])%></strong> (<%=com.finora.FinoraService.escapeHtml(req[2])%>)
                    <small>Sent request on <%=com.finora.FinoraService.escapeHtml(req[5])%></small>
                </div>
                <div style="display:flex;gap:8px;align-items:center;">
                    <form method="post" action="<%=request.getContextPath()%>/app/friends" style="display:inline">
                        <input type="hidden" name="action" value="accept">
                        <input type="hidden" name="requestId" value="<%=com.finora.FinoraService.escapeHtml(req[0])%>">
                        <button class="button small primary" type="submit">Accept</button>
                    </form>
                    <form method="post" action="<%=request.getContextPath()%>/app/friends" style="display:inline">
                        <input type="hidden" name="action" value="reject">
                        <input type="hidden" name="requestId" value="<%=com.finora.FinoraService.escapeHtml(req[0])%>">
                        <button class="button small danger-text" type="submit">Reject</button>
                    </form>
                </div>
            </div>
        <% } %>
    </div>
</section>
<% } %>

<%
    List<String[]> pendingSent = (List<String[]>) request.getAttribute("pendingSent");
    if (pendingSent != null && !pendingSent.isEmpty()) {
%>
<section class="panel">
    <div class="panel-heading">
        <div>
            <h2>Sent Requests (<%=pendingSent.size()%>)</h2>
            <p class="muted">Awaiting confirmation from the recipient.</p>
        </div>
    </div>
    <div class="friend-requests-list">
        <% for (String[] req : pendingSent) { %>
            <div class="notification-row">
                <div>
                    <strong>@<%=com.finora.FinoraService.escapeHtml(req[3])%></strong> (<%=com.finora.FinoraService.escapeHtml(req[2])%>)
                    <small>Sent on <%=com.finora.FinoraService.escapeHtml(req[5])%> · Waiting for their response</small>
                </div>
                <form method="post" action="<%=request.getContextPath()%>/app/friends" style="display:inline">
                    <input type="hidden" name="action" value="cancel">
                    <input type="hidden" name="requestId" value="<%=com.finora.FinoraService.escapeHtml(req[0])%>">
                    <button class="link-button danger-text" type="submit">Cancel</button>
                </form>
            </div>
        <% } %>
    </div>
</section>
<% } %>

<section class="panel">
    <div class="panel-heading">
        <div>
            <h2>My Friends List</h2>
            <p class="muted">Friends you can quickly select when splitting expenses or subscriptions.</p>
        </div>
    </div>
    <%
        List<User> friends = (List<User>) request.getAttribute("friends");
        if (friends == null || friends.isEmpty()) {
    %>
        <p class="muted">No friends connected yet. Send a friend request above to connect with friends!</p>
    <% } else { %>
        <div class="friend-card-grid">
            <% for (User friend : friends) { %>
                <div class="friend-card">
                    <div class="friend-card-header">
                        <div class="friend-avatar"><%=com.finora.FinoraService.escapeHtml(friend.getFullName().substring(0, 1).toUpperCase())%></div>
                        <div>
                            <strong><%=com.finora.FinoraService.escapeHtml(friend.getFullName())%></strong>
                            <span class="muted" style="display:block;font-size:12px">@<%=com.finora.FinoraService.escapeHtml(friend.getUsername())%></span>
                        </div>
                    </div>
                    <div style="font-size:12px;color:var(--muted)">
                        <span>Phone: <%=com.finora.FinoraService.escapeHtml(friend.getPhone())%></span><br>
                        <span>Email: <%=com.finora.FinoraService.escapeHtml(friend.getEmail())%></span>
                    </div>
                    <div class="friend-card-actions">
                        <a href="<%=request.getContextPath()%>/app/split?with=<%=com.finora.FinoraService.escapeHtml(friend.getUsername())%>" class="button small">Split Bill</a>
                        <a href="<%=request.getContextPath()%>/app/subscriptions" class="button small">Split Sub</a>
                        <form method="post" action="<%=request.getContextPath()%>/app/friends" style="display:inline;margin-left:auto" onsubmit="return confirm('Remove @<%=com.finora.FinoraService.escapeHtml(friend.getUsername())%> from your friends list?');">
                            <input type="hidden" name="action" value="remove">
                            <input type="hidden" name="friendId" value="<%=friend.getId()%>">
                            <button class="link-button danger-text" type="submit" style="font-size:12px">Remove</button>
                        </form>
                    </div>
                </div>
            <% } %>
        </div>
    <% } %>
</section>

<%@ include file="includes/footer.jspf" %>
