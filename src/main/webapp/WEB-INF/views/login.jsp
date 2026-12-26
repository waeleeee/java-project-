<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Sign in · MAINTENIX</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/maintenix.css">
</head>
<body class="login-page">
<main class="login-shell">
    <section class="login-intro" aria-label="About MAINTENIX">
        <div class="brand"><span class="logo" aria-hidden="true">M</span><span>MAINTENIX</span></div>
        <div class="login-intro-copy">
            <span class="eyebrow">Maintenance operations</span>
            <h1>Keep every asset in working order.</h1>
            <p>Bring service requests, technician work, and equipment health together in one clear workspace.</p>
        </div>
        <div class="login-points" aria-label="Platform features">
            <span>Track requests</span>
            <span>Coordinate teams</span>
            <span>Protect uptime</span>
        </div>
    </section>
    <form class="login-card" method="post" action="${pageContext.request.contextPath}/login">
        <span class="eyebrow">Secure workspace</span>
        <h2>Welcome back</h2>
        <p>Sign in to continue to your maintenance dashboard.</p>
        <c:if test="${not empty error}"><div class="alert alert-error"><c:out value="${error}"/></div></c:if>
        <div class="form-group">
            <label for="username">Username</label>
            <input id="username" name="username" value="<c:out value='${username}'/>" required autofocus autocomplete="username">
        </div>
        <div class="form-group">
            <label for="password">Password</label>
            <input id="password" type="password" name="password" required autocomplete="current-password">
        </div>
        <button class="btn btn-primary btn-block" type="submit">Sign in <span aria-hidden="true">→</span></button>
    </form>
</main>
</body>
</html>
