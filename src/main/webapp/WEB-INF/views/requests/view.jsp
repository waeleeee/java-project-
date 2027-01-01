<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ include file="/WEB-INF/views/_header.jspf" %>
<a class="back-link" href="${ctx}/requests"><svg class="icon icon-sm" aria-hidden="true"><use href="#i-left"/></svg>${roleName == 'EMPLOYEE' ? 'My requests' : 'Requests'}</a>
<c:if test="${r.status != 'REJECTED' && r.status != 'CANCELLED'}">
<c:set var="stage" value="${r.status == 'COMPLETED' ? 5 : r.status == 'IN_PROGRESS' ? 4 : r.status == 'ASSIGNED' ? 3 : r.status == 'APPROVED' ? 2 : 1}"/>
<ol class="steps" aria-label="Progress of this request">
    <c:forTokens items="${r.status == 'PENDING' ? 'On hold' : 'New'},Approved,Assigned,In progress,Completed" delims="," var="step" varStatus="st">
        <li class="${st.count < stage ? 'done' : st.count == stage ? 'now' : ''}" ${st.count == stage ? 'aria-current="step"' : ''}>${step}</li>
    </c:forTokens>
</ol>
</c:if>
<div class="grid-2 grid-main">
<section class="card">
    <div class="card-head"><h2><c:out value="${r.title}"/></h2><span class="badge st-${r.status}">${r.status.label}</span></div>
    <dl class="details">
        <dt>Equipment</dt><dd><c:if test="${roleName != 'EMPLOYEE'}"><a href="${ctx}/equipment/view?id=${r.equipment.id}"><c:out value="${r.equipment.name}"/></a></c:if>
            <c:if test="${roleName == 'EMPLOYEE'}"><c:out value="${r.equipment.name}"/></c:if></dd>
        <dt>Requester</dt><dd><c:out value="${r.requester.fullName}"/></dd>
        <c:if test="${not empty r.reviewReason}"><dt>Review reason</dt><dd class="pre"><c:out value="${r.reviewReason}"/></dd></c:if>
        <dt>Priority</dt><dd><span class="badge pr-${r.priority}">${r.priority.label}</span></dd>
        <dt>Created</dt><dd>${r.createdAtText}</dd>
        <c:if test="${r.preventive}">
            <dt>Maintenance type</dt><dd>Preventive · <c:out value="${r.preventivePlan.name}"/></dd>
            <dt>Preventive due</dt><dd>${r.preventiveDueDateText}</dd>
            <dt>Estimated duration</dt><dd>${r.preventiveDurationMinutes} minutes</dd>
        </c:if>
        <c:forEach items="${returnedFrom}" var="rec" end="0"><dt>Reported as return of</dt><dd><a href="${ctx}/requests/view?id=${rec.repairAttempt.intervention.maintenanceRequest.id}">Request #${rec.repairAttempt.intervention.maintenanceRequest.id}</a> · ${rec.assessment.label}</dd></c:forEach>
        <dt>SLA due</dt><dd>${r.slaDueAtText}
            <c:if test="${r.slaOverdue}"><span class="badge sla-overdue">Overdue</span></c:if></dd>
        <dt>Last update</dt><dd>${r.updatedAtText}</dd>
        <dt>Description</dt><dd class="pre"><c:out value="${r.description}"/></dd>
    </dl>
    <div class="actions">
    <c:if test="${canDiagnose}"><a class="btn btn-outline" href="${ctx}/diagnosis?id=${r.id}">Diagnosis and repairs</a></c:if>
    <c:if test="${canCancel}">
        <form method="post" action="${ctx}/requests/cancel" data-confirm="Cancel this request?">
            <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${r.id}">
            <button class="btn btn-danger" type="submit">Cancel request</button></form>
    </c:if>
    </div>
</section>
<section>
<c:if test="${followUp.pendingReturn}"><div class="card"><div class="card-head"><h2>Problem reported as returned</h2></div>
    <p class="muted">A manager or an expert is checking whether the same fault came back.
    <c:forEach items="${followUp.recurrences}" var="rec" end="0"><a href="${ctx}/requests/view?id=${rec.newRequest.id}">Open request #${rec.newRequest.id}</a></c:forEach></p></div></c:if>
<c:if test="${followUp.canConfirm || followUp.canReportReturn}">
<div class="card">
    <div class="card-head"><h2>Did the repair last?</h2></div>
    <c:if test="${followUp.awaiting && !followUp.canConfirm}"><p class="muted">The repair is under observation until ${followUp.observationEndsOn}. After that, the requester can confirm that it lasted.</p></c:if>
    <c:if test="${followUp.canConfirm}">
    <form method="post" action="${ctx}/requests/confirm">
        <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${r.id}">
        <div class="form-group"><label for="confirmDetails">Comment (optional)</label><input id="confirmDetails" name="details" maxlength="1000"></div>
        <button class="btn btn-primary" type="submit">Yes, it is still fixed</button>
    </form></c:if>
    <c:if test="${followUp.canReportReturn}"><details class="report-return" ${not empty formValues ? 'open' : ''}><summary>The problem came back</summary>
    <form method="post" action="${ctx}/requests/returned">
        <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${r.id}">
        <div class="form-group"><label for="occurredOn">When did it come back? *</label><input id="occurredOn" type="date" name="occurredOn" max="${today}" required value="<c:out value='${not empty formValues.occurredOn ? formValues.occurredOn : today}'/>"></div>
        <div class="form-group"><label for="returnDetails">What happened? *</label><textarea id="returnDetails" name="details" rows="3" required minlength="10" maxlength="1500"><c:out value="${formValues.details}"/></textarea></div>
        <button class="btn btn-outline" type="submit">Report and open a new request</button>
    </form></details></c:if>
</div>
</c:if>
<c:if test="${canReview}">
<div class="card">
    <div class="card-head"><h2>Review request</h2></div>
    <form method="post" action="${ctx}/requests/review">
        <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${r.id}">
        <div class="form-group"><label>Priority</label>
            <select name="priority"><c:forEach items="${priorities}" var="p"><option value="${p}" ${(not empty formValues ? formValues.priority : r.priority) == p ? 'selected' : ''}>${p.label}</option></c:forEach></select></div>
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
        <li><span class="badge st-${i.status}">${i.status.label}</span> <c:out value="${i.technician.fullName}"/> · ${i.progressPercent}%
            <c:if test="${not empty i.scheduledDate}"><br><small class="muted">Scheduled ${i.scheduledDateText}</small></c:if>
            <c:if test="${roleName == 'ADMIN' || roleName == 'MANAGER' || i.technician.id == currentUserId}"><br><a href="${ctx}/interventions/view?id=${i.id}">Open intervention</a></c:if></li>
    </c:forEach>
    </ul>
</div>
</section>
</div>
<%@ include file="/WEB-INF/views/_footer.jspf" %>
