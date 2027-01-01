<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ include file="/WEB-INF/views/_header.jspf" %>
<section class="card form-card">
<form method="post" action="${ctx}/equipment/${empty e ? 'create' : 'edit'}" enctype="multipart/form-data">
    <c:set var="selectedStatus" value="${empty e ? 'OPERATIONAL' : e.status}"/>
    <c:if test="${not empty formValues}"><c:set var="selectedStatus" value="${formValues.status}"/></c:if>
    <input type="hidden" name="_csrf" value="${csrf}">
    <c:if test="${not empty e}"><input type="hidden" name="id" value="${e.id}"></c:if>
    <div class="photo-field" id="photo">
        <img src="${ctx}${empty e ? '/assets/img/machines/machine.jpg' : e.picturePath}" alt="" data-photo-preview>
        <div><strong>${tr['Photo of the machine']}</strong><p class="muted">${tr['Technicians see it on every job. JPG or PNG, 10 MB at most. Without a photo, an illustration of this type of machine is shown.']}</p>
            <label class="drop"><svg class="icon" aria-hidden="true"><use href="#i-plus"/></svg><span>${e.photographed ? tr['Replace the photo'] : tr['Choose a photo']}</span><input type="file" name="photo" accept="image/jpeg,image/png" data-photo-input></label>
            <c:if test="${e.photographed}"><label class="check"><input type="checkbox" name="removePhoto" value="true"> ${tr['Remove the current photo']}</label></c:if></div>
    </div>
    <div class="form-grid">
        <div class="form-group"><label>${tr['Name']} *</label><input name="name" required maxlength="100" value="<c:out value='${not empty formValues ? formValues.name : e.name}'/>"></div>
        <div class="form-group"><label>${tr['Serial number']}</label><input name="serialNumber" maxlength="50" value="<c:out value='${not empty formValues ? formValues.serialNumber : e.serialNumber}'/>"></div>
        <div class="form-group"><label>${tr['Location']}</label><input name="location" maxlength="100" value="<c:out value='${not empty formValues ? formValues.location : e.location}'/>"></div>
        <div class="form-group"><label>${tr['Required technician specialty']}</label><input name="requiredSpecialty" maxlength="100" value="<c:out value='${not empty formValues ? formValues.requiredSpecialty : e.requiredSpecialty}'/>"></div>
        <div class="form-group"><label for="equipmentTypeId">${tr['Type']} <span class="muted">${tr['(shares repair knowledge between similar machines)']}</span></label>
            <select id="equipmentTypeId" name="equipmentTypeId"><option value="">${tr['No type']}</option><c:set var="selectedType" value="${not empty formValues ? formValues.equipmentTypeId : e.equipmentType.id}"/>
                <c:forEach items="${equipmentTypes}" var="t"><option value="${t.id}" ${selectedType == t.id.toString() ? 'selected' : ''}><c:out value="${tr[t.name]}"/></option></c:forEach></select></div>
        <div class="form-group"><label>${tr['Purchase date']}</label><input type="date" name="purchaseDate" value="${not empty formValues ? formValues.purchaseDate : e.purchaseDate}"></div>
        <div class="form-group"><label>${tr['Status']}</label>
            <select name="status"><c:forEach items="${equipmentStatuses}" var="s"><option value="${s}" ${selectedStatus == s ? 'selected' : ''}>${tr[s.label]}</option></c:forEach></select></div>
        <div class="form-group full"><label>${tr['Description']}</label><textarea name="description" rows="3" maxlength="500"><c:out value="${not empty formValues ? formValues.description : e.description}"/></textarea></div>
    </div>
    <div class="form-actions"><a class="btn btn-outline" href="${ctx}/equipment">${tr['Cancel']}</a><button class="btn btn-primary" type="submit">${tr['Save']}</button></div>
</form>
</section>
<%@ include file="/WEB-INF/views/_footer.jspf" %>
