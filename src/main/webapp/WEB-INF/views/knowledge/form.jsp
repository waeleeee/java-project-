<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ include file="/WEB-INF/views/_header.jspf" %>
<c:set var="s" value="${detail.solution}"/>
<section class="card form-card">
<c:if test="${not empty detail && (detail.used || s.status == 'PUBLISHED')}"><p class="muted">${tr['Saving creates a new draft version. The current version stays published, with its results, until the new one is published.']}</p></c:if>
<form method="post" action="${ctx}/knowledge/${empty detail ? 'new' : 'edit'}">
    <input type="hidden" name="_csrf" value="${csrf}">
    <c:if test="${not empty detail}"><input type="hidden" name="id" value="${s.id}"></c:if>
    <div class="form-grid">
        <c:choose><c:when test="${empty detail}">
        <div class="form-group"><label for="equipmentTypeId">${tr['Equipment type']} *</label><select id="equipmentTypeId" name="equipmentTypeId" required><option value="">${tr['Select…']}</option>
            <c:forEach items="${equipmentTypes}" var="t"><option value="${t.id}" ${formValues.equipmentTypeId == t.id.toString() ? 'selected' : ''}><c:out value="${tr[t.name]}"/></option></c:forEach></select></div>
        <div class="form-group"><label for="causeId">${tr['Cause it treats']} *</label><select id="causeId" name="causeId" required><option value="">${tr['Select…']}</option>
            <c:forEach items="${causes}" var="cause"><option value="${cause.id}" ${formValues.causeId == cause.id.toString() ? 'selected' : ''}><c:out value="${tr[cause.name]}"/></option></c:forEach></select></div>
        </c:when><c:otherwise>
        <div class="form-group full"><span class="muted"><c:out value="${tr[s.equipmentType.name]}"/> · ${tr['for “']}<c:out value="${tr[s.cause.name]}"/>${tr['”']}</span></div>
        </c:otherwise></c:choose>
        <div class="form-group full"><label for="title">${tr['Title']} *</label><input id="title" name="title" required maxlength="200" placeholder="${tr['Replace the outlet gasket']}" value="<c:out value='${not empty formValues ? formValues.title : s.title}'/>"></div>
        <div class="form-group full"><label for="steps">${tr['Steps']} *</label><textarea id="steps" name="steps" rows="9" required maxlength="10000" placeholder="${tr['One step per line, including safety precautions and the final check']}"><c:out value="${not empty formValues ? formValues.steps : s.steps}"/></textarea></div>
    </div>
    <div class="form-actions"><a class="btn btn-outline" href="${ctx}/knowledge">${tr['Cancel']}</a><button class="btn btn-primary" type="submit">${tr['Save draft']}</button></div>
</form>
</section>
<%@ include file="/WEB-INF/views/_footer.jspf" %>
