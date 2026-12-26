<%@ page contentType="text/html;charset=UTF-8" language="java" isErrorPage="true" %>
<%@ taglib prefix="c" uri="jakarta.tags.core" %>
<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <title>Error · MAINTENIX</title>
    <link rel="stylesheet" href="${pageContext.request.contextPath}/assets/css/maintenix.css">
</head>
<body class="login-page">
<div class="login-card">
    <div class="brand"><span class="logo">M</span> MAINTENIX</div>
    <h2>${requestScope['jakarta.servlet.error.status_code'] == 403 ? 'Access denied'
          : requestScope['jakarta.servlet.error.status_code'] == 404 ? 'Not found' : 'Something went wrong'}</h2>
    <p class="muted"><c:out value="${requestScope['jakarta.servlet.error.message']}"/></p>
    <a class="btn btn-primary btn-block" href="${pageContext.request.contextPath}/dashboard">Back to dashboard</a>
</div>
</body>
</html>
