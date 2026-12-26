<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ include file="/WEB-INF/views/_header.jspf" %>
<c:set var="p" value="${planData.plan}"/>
<section class="card">
    <div class="card-head"><h2>Plan details</h2></div>
    <form method="post" action="${ctx}/preventive-plans/save">
        <input type="hidden" name="_csrf" value="${csrf}">
        <c:if test="${not empty p}"><input type="hidden" name="id" value="${p.id}"></c:if>
        <div class="form-grid">
            <div class="form-group full"><label for="name">Plan name *</label>
                <input id="name" name="name" maxlength="180" required value="<c:out value='${not empty formValues.name ? formValues.name : p.name}'/>"></div>
            <div class="form-group"><label for="equipmentId">Equipment *</label>
                <select id="equipmentId" name="equipmentId" required>
                    <option value="">Select equipment</option>
                    <c:forEach items="${equipmentList}" var="e">
                        <option value="${e.id}" ${e.id == p.equipment.id ? 'selected' : ''}><c:out value="${e.name}"/> · <c:out value="${e.location}"/></option>
                    </c:forEach>
                </select>
            </div>
            <div class="form-group"><label for="frequencyDays">Frequency (days) *</label>
                <input id="frequencyDays" type="number" name="frequencyDays" min="1" max="3650" required
                       value="<c:out value='${not empty formValues.frequencyDays ? formValues.frequencyDays : p.frequencyDays}'/>"></div>
            <div class="form-group"><label for="durationMinutes">Estimated duration (minutes) *</label>
                <input id="durationMinutes" type="number" name="durationMinutes" min="1" max="10080" required
                       value="<c:out value='${not empty formValues.durationMinutes ? formValues.durationMinutes : p.estimatedDurationMinutes}'/>"></div>
            <div class="form-group"><label for="nextDueDate">Next due date *</label>
                <input id="nextDueDate" type="date" name="nextDueDate" required
                       value="<c:out value='${not empty formValues.nextDueDate ? formValues.nextDueDate : p.nextDueDateText}'/>"
                       data-default-date="${defaultDueDate}"></div>
            <div class="form-group"><label for="active">Status</label>
                <select id="active" name="active">
                    <option value="true" ${empty p || p.active ? 'selected' : ''}>Active</option>
                    <option value="false" ${not empty p && not p.active ? 'selected' : ''}>Inactive</option>
                </select></div>
            <div class="form-group full"><label for="checklist">Checklist (one item per line) *</label>
                <textarea id="checklist" name="checklist" rows="8" required maxlength="25099" aria-describedby="checklist-help"><c:out value="${not empty formValues.checklist ? formValues.checklist : checklistText}"/></textarea>
                <small id="checklist-help" class="muted">Add 1-50 inspection tasks. Existing requests keep their original checklist snapshot.</small>
            </div>
        </div>
        <div class="form-actions">
            <button class="btn btn-primary" type="submit">Save plan</button>
            <a class="btn btn-outline" href="${ctx}/preventive-plans">Cancel</a>
        </div>
    </form>
</section>
<%@ include file="/WEB-INF/views/_footer.jspf" %>
