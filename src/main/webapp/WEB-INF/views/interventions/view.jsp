<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ include file="/WEB-INF/views/_header.jspf" %>
<div class="grid-2">
<section class="card">
    <div class="card-head"><h2><c:out value="${i.maintenanceRequest.title}"/></h2><span class="badge st-${i.status}">${i.status}</span></div>
    <dl class="details">
        <dt>Request</dt><dd><c:if test="${roleName != 'TECHNICIAN'}"><a href="${ctx}/requests/view?id=${i.maintenanceRequest.id}">#${i.maintenanceRequest.id}</a></c:if>
            <c:if test="${roleName == 'TECHNICIAN'}">#${i.maintenanceRequest.id}</c:if></dd>
        <dt>Equipment</dt><dd><a href="${ctx}/equipment/view?id=${i.maintenanceRequest.equipment.id}"><c:out value="${i.maintenanceRequest.equipment.name}"/></a>
            (<c:out value="${i.maintenanceRequest.equipment.location}"/>)</dd>
        <dt>Problem</dt><dd class="pre"><c:out value="${i.maintenanceRequest.description}"/></dd>
        <dt>Priority</dt><dd><span class="badge pr-${i.priority}">${i.priority}</span></dd>
        <dt>Technician</dt><dd><c:out value="${i.technician.fullName}"/></dd>
        <dt>Assigned by</dt><dd><c:out value="${i.assignedBy.fullName}" default="—"/></dd>
        <dt>Scheduled</dt><dd>${i.scheduledDateText}</dd>
        <dt>Started</dt><dd>${empty i.startDate ? '—' : i.startDateText}</dd>
        <dt>Completed</dt><dd>${empty i.completionDate ? '—' : i.completionDateText}</dd>
        <dt>Progress</dt><dd><div class="bar"><span style="width:${i.progressPercent}%"></span></div> ${i.progressPercent}%</dd>
        <dt>Work performed</dt><dd class="pre"><c:out value="${i.workPerformed}" default="—"/></dd>
        <dt>Notes</dt><dd class="pre"><c:out value="${i.notes}" default="—"/></dd>
    </dl>
</section>
<c:if test="${canAct}">
<section class="card">
    <div class="card-head"><h2>Update intervention</h2></div>
    <c:if test="${i.status == 'ASSIGNED'}">
        <form method="post" action="${ctx}/interventions/update">
            <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${i.id}">
            <input type="hidden" name="action" value="start">
            <p class="muted">Starting the work marks the equipment as UNDER_MAINTENANCE.</p>
            <button class="btn btn-primary" type="submit">Start work</button>
        </form>
    </c:if>
    <c:if test="${i.status == 'IN_PROGRESS'}">
        <form method="post" action="${ctx}/interventions/update">
            <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${i.id}">
            <div class="form-group"><label>Progress (0-99%)</label><input type="number" name="progress" min="0" max="99" value="${not empty formValues ? formValues.progress : i.progressPercent}"></div>
            <div class="form-group"><label>Add a note</label><textarea name="notes" rows="2"><c:out value="${formValues.notes}"/></textarea></div>
            <div class="form-group"><label>Work performed (required to complete)</label><textarea name="workPerformed" rows="3"><c:out value="${not empty formValues ? formValues.workPerformed : i.workPerformed}"/></textarea></div>
            <div class="form-actions">
                <button class="btn btn-outline" name="action" value="progress" type="submit">Save progress</button>
                <button class="btn btn-primary" name="action" value="complete" type="submit" onclick="return confirm('Mark this intervention as completed?')">Complete</button>
            </div>
        </form>
    </c:if>
</section>
</c:if>
</div>
<a class="btn btn-outline" href="${ctx}/interventions">&larr; Back</a>
<%@ include file="/WEB-INF/views/_footer.jspf" %>
