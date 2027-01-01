<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ include file="/WEB-INF/views/_header.jspf" %>
<section class="card form-card">
<form method="post" action="${ctx}/equipment/${empty e ? 'create' : 'edit'}">
    <c:set var="selectedStatus" value="${empty e ? 'OPERATIONAL' : e.status}"/>
    <c:if test="${not empty formValues}"><c:set var="selectedStatus" value="${formValues.status}"/></c:if>
    <input type="hidden" name="_csrf" value="${csrf}">
    <c:if test="${not empty e}"><input type="hidden" name="id" value="${e.id}"></c:if>
    <div class="form-grid">
        <div class="form-group"><label>Name *</label><input name="name" required maxlength="100" value="<c:out value='${not empty formValues ? formValues.name : e.name}'/>"></div>
        <div class="form-group"><label>Serial number</label><input name="serialNumber" maxlength="50" value="<c:out value='${not empty formValues ? formValues.serialNumber : e.serialNumber}'/>"></div>
        <div class="form-group"><label>Location</label><input name="location" maxlength="100" value="<c:out value='${not empty formValues ? formValues.location : e.location}'/>"></div>
        <div class="form-group"><label>Required technician specialty</label><input name="requiredSpecialty" maxlength="100" value="<c:out value='${not empty formValues ? formValues.requiredSpecialty : e.requiredSpecialty}'/>"></div>
        <div class="form-group"><label for="equipmentTypeId">Type <span class="muted">(shares repair knowledge between similar machines)</span></label>
            <select id="equipmentTypeId" name="equipmentTypeId"><option value="">No type</option><c:set var="selectedType" value="${not empty formValues ? formValues.equipmentTypeId : e.equipmentType.id}"/>
                <c:forEach items="${equipmentTypes}" var="t"><option value="${t.id}" ${selectedType == t.id.toString() ? 'selected' : ''}><c:out value="${t.name}"/></option></c:forEach></select></div>
        <div class="form-group"><label>Purchase date</label><input type="date" name="purchaseDate" value="${not empty formValues ? formValues.purchaseDate : e.purchaseDate}"></div>
        <div class="form-group"><label>Status</label>
            <select name="status"><c:forEach items="${equipmentStatuses}" var="s"><option value="${s}" ${selectedStatus == s ? 'selected' : ''}>${s.label}</option></c:forEach></select></div>
        <div class="form-group full"><label>Description</label><textarea name="description" rows="3" maxlength="500"><c:out value="${not empty formValues ? formValues.description : e.description}"/></textarea></div>
    </div>
    <div class="form-actions"><a class="btn btn-outline" href="${ctx}/equipment">Cancel</a><button class="btn btn-primary" type="submit">Save</button></div>
</form>
</section>
<%@ include file="/WEB-INF/views/_footer.jspf" %>
