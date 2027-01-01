<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ include file="/WEB-INF/views/_header.jspf" %>
<div class="grid-2">
<section class="card">
    <div class="card-head"><h2><c:out value="${r.title}"/></h2><span class="badge st-${r.status}">${r.status}</span></div>
    <dl class="details">
        <dt>Equipment</dt><dd><c:if test="${roleName != 'EMPLOYEE'}"><a href="${ctx}/equipment/view?id=${r.equipment.id}"><c:out value="${r.equipment.name}"/></a></c:if>
            <c:if test="${roleName == 'EMPLOYEE'}"><c:out value="${r.equipment.name}"/></c:if></dd>
        <dt>Requester</dt><dd><c:out value="${r.requester.fullName}"/></dd>
        <c:if test="${not empty r.reviewReason}"><dt>Review reason</dt><dd class="pre"><c:out value="${r.reviewReason}"/></dd></c:if>
        <dt>Priority</dt><dd><span class="badge pr-${r.priority}">${r.priority}</span></dd>
        <dt>Created</dt><dd>${r.createdAtText}</dd>
        <c:if test="${r.preventive}">
            <dt>Maintenance type</dt><dd>Preventive · <c:out value="${r.preventivePlan.name}"/></dd>
            <dt>Preventive due</dt><dd>${r.preventiveDueDateText}</dd>
            <dt>Estimated duration</dt><dd>${r.preventiveDurationMinutes} minutes</dd>
        </c:if>
        <dt>SLA due</dt><dd>${r.slaDueAtText}
            <c:if test="${r.slaOverdue}"><span class="badge sla-overdue">OVERDUE</span></c:if></dd>
        <dt>Last update</dt><dd>${r.updatedAtText}</dd>
        <dt>Description</dt><dd class="pre"><c:out value="${r.description}"/></dd>
    </dl>
    <c:if test="${canCancel}">
        <form method="post" action="${ctx}/requests/cancel" data-confirm="Cancel this request?">
            <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${r.id}">
            <button class="btn btn-danger" type="submit">Cancel request</button></form>
    </c:if>
</section>
<section>
<c:if test="${canReview}">
<div class="card">
    <div class="card-head"><h2>Review request</h2></div>
    <form method="post" action="${ctx}/requests/review">
        <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${r.id}">
        <div class="form-group"><label>Priority</label>
            <select name="priority"><c:forEach items="${priorities}" var="p"><option value="${p}" ${(not empty formValues ? formValues.priority : r.priority) == p ? 'selected' : ''}>${p}</option></c:forEach></select></div>
        <div class="form-group"><label for="reason">Reason <span class="muted">(required to reject or put on hold; sent to the requester)</span></label>
            <textarea id="reason" name="reason" rows="2" maxlength="500"><c:out value="${formValues.reason}"/></textarea></div>
        <div class="form-actions">
            <button class="btn btn-outline" name="decision" value="hold" type="submit">Put on hold</button>
            <button class="btn btn-danger" name="decision" value="reject" type="submit" onclick="return confirm('Reject this request?')">Reject</button>
            <button class="btn btn-primary" name="decision" value="approve" type="submit">Approve</button>
        </div>
    </form>
</div>
</c:if>
<c:if test="${canAssign}">
<div class="card">
    <div class="card-head"><h2>Assign technician</h2></div>
    <c:if test="${empty workload}"><div class="empty">No technician accounts exist. Create one in Users.</div></c:if>
    <c:if test="${not empty workload}">
    <form method="post" action="${ctx}/requests/assign">
        <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${r.id}">
        <div class="form-group"><label>Technician *</label>
            <select name="technicianId" required><option value="">Select…</option>
                <c:forEach items="${workload}" var="w"><option value="${w.technician.id}"
                    ${(!w.technician.enabled || !w.technician.available) ? 'disabled' : ''}
                    ${(formValues.technicianId == w.technician.id.toString() || suggestedTechnicianId == w.technician.id.toString()) ? 'selected' : ''}>
                    <c:out value="${w.technician.fullName}"/> — <c:out value="${w.technician.specialty}"/> (${w.open} open${w.technician.available ? '' : ', unavailable'})</option></c:forEach>
            </select></div>
        <div class="form-group"><label>Scheduled date &amp; time *</label><input type="datetime-local" name="scheduledDate" required value="<c:out value='${not empty formValues.scheduledDate ? formValues.scheduledDate : (not empty suggestedScheduledDate ? suggestedScheduledDate : scheduledDateDefault)}'/>"></div>
        <div class="form-group"><label>Estimated duration (minutes) *</label>
            <input type="number" name="durationMinutes" min="1" max="10080" required
                   value="<c:out value='${not empty formValues.durationMinutes ? formValues.durationMinutes : (not empty suggestedDuration ? suggestedDuration : estimatedDurationDefault)}'/>"></div>
        <div class="form-actions"><button class="btn btn-primary" type="submit">Assign &amp; schedule</button></div>
    </form></c:if>
</div>
</c:if>
<div class="card">
    <div class="card-head"><h2>Interventions</h2></div>
    <c:if test="${empty interventions}"><div class="empty">No intervention yet.</div></c:if>
    <ul class="timeline">
    <c:forEach items="${interventions}" var="i">
        <li><span class="badge st-${i.status}">${i.status}</span> <c:out value="${i.technician.fullName}"/> · ${i.progressPercent}%
            <c:if test="${not empty i.scheduledDate}"><br><small class="muted">Scheduled ${i.scheduledDateText}</small></c:if>
            <c:if test="${roleName == 'ADMIN' || roleName == 'MANAGER' || i.technician.id == currentUserId}"><br><a href="${ctx}/interventions/view?id=${i.id}">Open intervention</a></c:if></li>
    </c:forEach>
    </ul>
</div>
</section>
</div>
<a class="btn btn-outline" href="${ctx}/requests">&larr; Back to requests</a>
<%@ include file="/WEB-INF/views/_footer.jspf" %>
