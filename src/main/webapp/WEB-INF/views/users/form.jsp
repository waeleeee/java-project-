<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ include file="/WEB-INF/views/_header.jspf" %>
<section class="card form-card">
<form method="post" action="${ctx}/users/${empty u ? 'create' : 'edit'}">
    <c:set var="selectedRole" value="${empty u ? 'EMPLOYEE' : u.role}"/>
    <c:if test="${not empty formValues}"><c:set var="selectedRole" value="${formValues.role}"/></c:if>
    <input type="hidden" name="_csrf" value="${csrf}">
    <c:if test="${not empty u}"><input type="hidden" name="id" value="${u.id}"></c:if>
    <div class="form-grid">
        <div class="form-group"><label>${tr['First name']} *</label><input name="firstName" required maxlength="50" value="<c:out value='${not empty formValues ? formValues.firstName : u.firstName}'/>"></div>
        <div class="form-group"><label>${tr['Last name']} *</label><input name="lastName" required maxlength="50" value="<c:out value='${not empty formValues ? formValues.lastName : u.lastName}'/>"></div>
        <div class="form-group"><label>${tr['Username']} *</label><input name="username" required minlength="3" maxlength="50" value="<c:out value='${not empty formValues ? formValues.username : u.username}'/>"></div>
        <div class="form-group"><label>${tr['Email']} *</label><input type="email" name="email" required maxlength="100" value="<c:out value='${not empty formValues ? formValues.email : u.email}'/>"></div>
        <div class="form-group"><label>${tr.of('Password {0}', empty u ? '*' : tr['(leave empty to keep)'])}</label>
            <input type="password" name="password" minlength="8" autocomplete="new-password" ${empty u ? 'required' : ''}></div>
        <div class="form-group"><label>${tr['Role']} *</label>
            <select name="role" required>
                <c:forEach items="${roles}" var="r"><option value="${r}" ${selectedRole == r ? 'selected' : ''}>${tr[r.label]}</option></c:forEach>
            </select></div>
        <div class="form-group"><label>${tr['Specialty (technicians)']}</label><input name="specialty" maxlength="100" value="<c:out value='${not empty formValues ? formValues.specialty : u.specialty}'/>"></div>
        <div class="form-group"><label>${tr['Availability (technicians)']}</label>
            <label class="check"><input type="checkbox" name="available" ${(not empty formValues ? formValues.available == 'on' : empty u || u.available) ? 'checked' : ''}> ${tr['Available for assignments']}</label></div>
    </div>
    <div class="form-actions"><a class="btn btn-outline" href="${ctx}/users">${tr['Cancel']}</a><button class="btn btn-primary" type="submit">${tr['Save']}</button></div>
</form>
</section>
<%@ include file="/WEB-INF/views/_footer.jspf" %>
