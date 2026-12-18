<%@ page contentType="text/html;charset=UTF-8" %>
<!DOCTYPE html>
<html><head><meta name="viewport" content="width=device-width, initial-scale=1"><title>FINORA - Create account</title><link rel="icon" type="image/png" href="<%=request.getContextPath()%>/assets/icons/finora-logo.png"><link rel="stylesheet" href="<%=request.getContextPath()%>/assets/css/finora.css?v=20261119c"></head>
<body class="auth-page"><main class="auth-card wide">
    <div class="auth-brand"><img class="auth-illustration" src="<%=request.getContextPath()%>/assets/icons/finora-logo.png" alt="FINORA"><span>FINORA</span></div><p class="eyebrow">START WITH FINORA</p><h1>Create your account</h1>
    <p class="muted">Your personal finance records will be saved securely in SQLite.</p>
    <% if(request.getAttribute("error")!=null){ %><div class="error"><%=com.finora.FinoraService.escapeHtml(request.getAttribute("error"))%></div><% } %>
    <form method="post" action="<%=request.getContextPath()%>/register" class="form-grid">
        <label>Full name<input name="name" required></label>
        <label>Username<input name="username" required minlength="3" maxlength="20" pattern="[A-Za-z0-9_]{3,20}" placeholder="aman_123"><small>3–20 letters, numbers or underscores</small></label>
        <label>Date of birth<input name="dob" type="date" required></label>
        <label>Email address<input name="email" type="email" required></label>
        <label>Phone number<input name="phone" inputmode="numeric" maxlength="10" pattern="[0-9]{10}" required></label>
        <label>Password<input name="password" type="password" minlength="6" required></label>
        <label>Confirm password<input name="confirmPassword" type="password" minlength="6" required></label>
        <div class="full"><button class="button primary" type="submit">Create account</button></div>
    </form>
    <p class="center muted">Already registered? <a href="<%=request.getContextPath()%>/login">Sign in</a></p>
</main></body></html>
