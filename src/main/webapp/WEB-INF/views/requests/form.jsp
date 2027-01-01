<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ include file="/WEB-INF/views/_header.jspf" %>
<section class="card form-card">
<c:if test="${empty equipmentList}"><div class="alert alert-error">${tr['No equipment is registered yet. Ask an administrator to add equipment first.']}</div></c:if>
<form method="post" action="${ctx}/requests/create">
    <input type="hidden" name="_csrf" value="${csrf}">
    <img class="request-picture" id="requestPicture" alt="" hidden>
    <div class="form-grid">
        <div class="form-group"><label>${tr['Equipment']} *</label>
            <select name="equipmentId" required data-picture-choice="requestPicture"><option value="">${tr['Select equipment…']}</option>
                <c:forEach items="${equipmentList}" var="e"><option value="${e.id}" data-picture="${ctx}${e.picturePath}" ${(not empty formValues ? formValues.equipmentId : selectedEquipment) == e.id.toString() ? 'selected' : ''}><c:out value="${e.name}"/> — <c:out value="${e.location}"/></option></c:forEach>
            </select></div>
        <div class="form-group"><label>${tr['Priority']}</label>
            <select name="priority"><c:forEach items="${priorities}" var="p"><option value="${p}" ${(not empty formValues ? formValues.priority : selectedPriority) == p ? 'selected' : ''}>${tr[p.label]}</option></c:forEach></select></div>
        <div class="form-group full"><label>${tr['Title']} *</label><input name="title" required minlength="3" maxlength="200" placeholder="${tr['Short summary of the problem']}" value="<c:out value='${formValues.title}'/>"></div>
        <div class="form-group full"><label>${tr['Description']} *</label><textarea name="description" rows="5" required minlength="10" placeholder="${tr['What happened? When did it start? Any error or noise?']}"><c:out value="${formValues.description}"/></textarea></div>
        <c:if test="${not empty symptoms}"><div class="form-group full"><details><summary>${tr['What did you notice?']} <span class="muted">${tr['(optional, helps the technician)']}</span></summary>
            <div class="symptom-picks"><c:forEach items="${symptoms}" var="s"><label class="check"><input type="checkbox" name="symptomId" value="${s.id}"> <c:out value="${tr[s.name]}"/></label></c:forEach></div></details></div></c:if>
    </div>
    <div class="form-actions"><a class="btn btn-outline" href="${ctx}/requests">${tr['Cancel']}</a><button class="btn btn-primary" type="submit">${tr['Submit request']}</button></div>
</form>
</section>
<%@ include file="/WEB-INF/views/_footer.jspf" %>
