<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<!DOCTYPE html>
<html lang="${tr.getCode()}">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <meta name="theme-color" content="#ff5a1f">
    <title>${tr['Sign in · MAINTENIX']}</title>
    <link rel="icon" href="${ctx}/assets/img/mark.svg" type="image/svg+xml">
    <link rel="stylesheet" href="${ctx}/assets/css/maintenix.css?v=instrument-4">
</head>
<body class="login-page">
<%@ include file="/WEB-INF/views/_icons.jspf" %>
<main class="login-shell">
    <section class="poster" aria-label="${tr['About MAINTENIX']}">
        <%@ include file="/WEB-INF/views/_gears.jspf" %>
        <div class="brand"><svg class="mark" aria-hidden="true"><use href="#mark"/></svg><span>MAINTENIX</span></div>
        <h1>${tr['Keep every machine running.']}</h1>
        <p>${tr['Requests, repairs and what each repair taught you, in one place.']}</p>
    </section>
    <div class="login-side">
    <nav class="lang" aria-label="${tr['Language']}"><a href="${ctx}/language?to=en" lang="en" hreflang="en" title="English" ${tr.getCode() == 'en' ? 'aria-current="true"' : ''}>EN</a><a href="${ctx}/language?to=fr" lang="fr" hreflang="fr" title="Français" ${tr.getCode() == 'fr' ? 'aria-current="true"' : ''}>FR</a></nav>
    <form class="login-card" method="post" action="${ctx}/login">
        <h2>${tr['Sign in']}</h2>
        <p>${tr['Use the account your administrator gave you.']}</p>
        <c:if test="${not empty error}"><div class="alert alert-error" role="alert"><c:out value="${tr[error]}"/></div></c:if>
        <div class="form-group">
            <label for="username">${tr['Username']}</label>
            <input id="username" name="username" value="<c:out value='${username}'/>" required autofocus autocomplete="username">
        </div>
        <div class="form-group">
            <label for="password">${tr['Password']}</label>
            <input id="password" type="password" name="password" required autocomplete="current-password">
        </div>
        <button class="btn btn-block" type="submit">${tr['Sign in']}</button>
    </form>
    </div>
</main>
</body>
</html>
