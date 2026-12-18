<%@ page contentType="text/html;charset=UTF-8" %>
<%@ page import="java.util.*" %>
<%@ include file="includes/header.jspf" %>
<div class="page-heading"><div><p class="eyebrow">YOUR UPDATES</p><h2>Notifications</h2></div></div>

<% if (request.getAttribute("error") != null) { %>
    <div class="error"><%=com.finora.FinoraService.escapeHtml(request.getAttribute("error"))%></div>
<% } %>
<% if (request.getAttribute("message") != null) { %>
    <div class="success"><%=com.finora.FinoraService.escapeHtml(request.getAttribute("message"))%></div>
<% } %>

<%
    List<String[]> pendingRequests = (List<String[]>) request.getAttribute("pendingRequests");
    if (pendingRequests != null && !pendingRequests.isEmpty()) {
%>
<section class="panel">
    <div class="panel-heading">
        <div>
            <h2>Pending Friend Requests (<%=pendingRequests.size()%>)</h2>
            <p class="muted">You have received friend requests. Choose to accept or reject.</p>
        </div>
        <a href="<%=request.getContextPath()%>/app/friends" class="link-button">Manage Friends</a>
    </div>
    <div class="friend-requests-list">
        <% for (String[] req : pendingRequests) { %>
            <div class="notification-row unread">
                <div>
                    <strong>@<%=com.finora.FinoraService.escapeHtml(req[3])%></strong> (<%=com.finora.FinoraService.escapeHtml(req[2])%>)
                    <small>Sent you a friend request on <%=com.finora.FinoraService.escapeHtml(req[5])%></small>
                </div>
                <div style="display:flex;gap:8px;align-items:center;">
                    <form method="post" action="<%=request.getContextPath()%>/app/friends" style="display:inline">
                        <input type="hidden" name="action" value="accept">
                        <input type="hidden" name="requestId" value="<%=com.finora.FinoraService.escapeHtml(req[0])%>">
                        <input type="hidden" name="returnTo" value="notifications">
                        <button class="button small primary" type="submit">Accept</button>
                    </form>
                    <form method="post" action="<%=request.getContextPath()%>/app/friends" style="display:inline">
                        <input type="hidden" name="action" value="reject">
                        <input type="hidden" name="requestId" value="<%=com.finora.FinoraService.escapeHtml(req[0])%>">
                        <input type="hidden" name="returnTo" value="notifications">
                        <button class="button small danger-text" type="submit">Reject</button>
                    </form>
                </div>
            </div>
        <% } %>
    </div>
</section>
<% } %>

<section class="panel">
    <div class="panel-heading">
        <h2>Activity &amp; Alerts</h2>
    </div>
    <%
        List<String[]> messages = (List<String[]>) request.getAttribute("notifications");
        if (messages == null || messages.isEmpty()) {
    %>
        <p class="muted">You're all caught up.</p>
    <% } else {
        for (String[] item : messages) { %>
            <div class="notification-row <%=item[3].equals("0") ? "unread" : ""%>">
                <div>
                    <strong><%=com.finora.FinoraService.escapeHtml(item[1])%></strong>
                    <small><%=com.finora.FinoraService.escapeHtml(item[2])%></small>
                </div>
                <div>
                    <% if (item[3].equals("0")) { %>
                        <a class="button small" href="<%=request.getContextPath()%>/app/notifications?read=<%=com.finora.FinoraService.escapeHtml(item[0])%>">Mark read</a>
                    <% } %>
                </div>
            </div>
    <%  }
       } %>
</section>
<%@ include file="includes/footer.jspf" %>
