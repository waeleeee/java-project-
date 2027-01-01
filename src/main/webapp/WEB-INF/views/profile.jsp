<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ include file="/WEB-INF/views/_header.jspf" %>
<div class="grid-2">
<section class="card">
    <div class="card-head"><h2>${tr['Account']}</h2><span class="badge role-${account.role}">${tr[account.role.label]}</span></div>
    <dl class="details">
        <dt>${tr['Name']}</dt><dd><c:out value="${account.fullName}"/></dd>
        <dt>${tr['Username']}</dt><dd><c:out value="${account.username}"/></dd>
        <dt>${tr['Email']}</dt><dd><c:out value="${account.email}"/></dd>
        <c:if test="${account.role == 'TECHNICIAN'}"><dt>${tr['Specialty']}</dt><dd><c:out value="${tr[account.specialty]}" default="—"/></dd></c:if>
    </dl>
    <p class="muted">${tr['Ask an administrator to change these details.']}</p>
</section>
<section class="card">
    <div class="card-head"><h2>${tr['Change password']}</h2></div>
    <form method="post" action="${ctx}/profile">
        <input type="hidden" name="_csrf" value="${csrf}">
        <div class="form-group"><label for="currentPassword">${tr['Current password']} *</label>
            <input id="currentPassword" type="password" name="currentPassword" required autocomplete="current-password"></div>
        <div class="form-group"><label for="newPassword">${tr['New password']} *</label>
            <input id="newPassword" type="password" name="newPassword" required minlength="8" autocomplete="new-password">
            <small class="muted">${tr['At least 8 characters, with letters and digits.']}</small></div>
        <div class="form-group"><label for="confirmPassword">${tr['Confirm new password']} *</label>
            <input id="confirmPassword" type="password" name="confirmPassword" required minlength="8" autocomplete="new-password"></div>
        <div class="form-actions"><button class="btn btn-primary" type="submit">${tr['Change password']}</button></div>
    </form>
</section>
</div>
<%@ include file="/WEB-INF/views/_footer.jspf" %>
