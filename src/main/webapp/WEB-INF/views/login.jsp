<%@ page contentType="text/html;charset=UTF-8" %>
<!DOCTYPE html>
<html><head><meta name="viewport" content="width=device-width, initial-scale=1"><title>FINORA - Sign in</title><link rel="icon" type="image/png" href="<%=request.getContextPath()%>/assets/icons/finora-logo.png"><link rel="stylesheet" href="<%=request.getContextPath()%>/assets/css/finora.css?v=20261119c"></head>
<body class="auth-page"><main class="auth-card">
    <div class="auth-brand"><img class="auth-illustration" src="<%=request.getContextPath()%>/assets/icons/finora-logo.png" alt="FINORA"><span>FINORA</span></div><p class="eyebrow">STUDENT PERSONAL FINANCE</p><h1>Welcome to FINORA</h1>
    <p class="muted">A simple place to understand where your money goes.</p>
    <% if(request.getParameter("registered")!=null){ %><div class="success">Account created. You can sign in now.</div><% } %>
    <% if(request.getAttribute("error")!=null){ %><div class="error"><%=com.finora.FinoraService.escapeHtml(request.getAttribute("error"))%></div><% } %>
    <form method="post" action="<%=request.getContextPath()%>/login" class="form-stack">
        <label>User ID (Username) or Phone<input name="loginIdentifier" required placeholder="e.g. student123 or phone number" autocomplete="username"></label>
        <label>Password<input name="password" type="password" required placeholder="Your password"></label>
        <label class="check"><input type="checkbox" name="remember"> Remember me</label>
        <button class="button primary" type="submit">Sign in</button>
    </form>
    <p class="center muted">New to FINORA? <a href="<%=request.getContextPath()%>/register">Create an account</a></p>
</main></body></html>
