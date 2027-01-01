<%@ page contentType="text/html;charset=UTF-8" language="java" isErrorPage="true" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<c:set var="ctx" value="${pageContext.request.contextPath}"/>
<c:set var="code" value="${requestScope['jakarta.servlet.error.status_code']}"/>
<!DOCTYPE html>
<html lang="${tr.getCode()}">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>${tr['Error · MAINTENIX']}</title>
    <link rel="icon" href="${ctx}/assets/img/mark.svg" type="image/svg+xml">
    <link rel="stylesheet" href="${ctx}/assets/css/maintenix.css?v=instrument-4">
</head>
<body>
<%@ include file="/WEB-INF/views/_icons.jspf" %>
<main class="error-shell">
<div class="login-card">
    <div class="brand"><svg class="mark" aria-hidden="true"><use href="#mark"/></svg><span>MAINTENIX</span></div>
    <c:if test="${not empty code}"><p class="error-code">${code}</p></c:if>
    <h2>${code == 403 ? tr['You do not have access to this page'] : code == 404 ? tr['This page does not exist'] : tr['Something went wrong']}</h2>
    <p class="muted"><c:out value="${said[requestScope['jakarta.servlet.error.message']]}"/></p>
    <a class="btn btn-block" href="${ctx}/dashboard">${tr['Back to dashboard']}</a>
</div>
</main>
</body>
</html>
