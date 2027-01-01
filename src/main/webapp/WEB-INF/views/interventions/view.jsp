<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ include file="/WEB-INF/views/_header.jspf" %>
<a class="back-link" href="${ctx}/interventions"><svg class="icon icon-sm" aria-hidden="true"><use href="#i-left"/></svg>Interventions</a>
<div class="grid-2">
<section class="card">
    <div class="card-head"><h2><c:out value="${i.maintenanceRequest.title}"/></h2><span class="badge st-${i.status}">${i.status.label}</span></div>
    <dl class="details">
        <dt>Request</dt><dd><c:if test="${roleName != 'TECHNICIAN'}"><a href="${ctx}/requests/view?id=${i.maintenanceRequest.id}">#${i.maintenanceRequest.id}</a></c:if>
            <c:if test="${roleName == 'TECHNICIAN'}">#${i.maintenanceRequest.id}</c:if></dd>
        <dt>Equipment</dt><dd><a href="${ctx}/equipment/view?id=${i.maintenanceRequest.equipment.id}"><c:out value="${i.maintenanceRequest.equipment.name}"/></a>
            (<c:out value="${i.maintenanceRequest.equipment.location}"/>)</dd>
        <dt>Problem</dt><dd class="pre"><c:out value="${i.maintenanceRequest.description}"/></dd>
        <dt>Priority</dt><dd><span class="badge pr-${i.priority}">${i.priority.label}</span></dd>
        <c:if test="${i.maintenanceRequest.preventive}">
            <dt>Maintenance type</dt><dd>Preventive · due ${i.maintenanceRequest.preventiveDueDateText}
                · estimated ${i.maintenanceRequest.preventiveDurationMinutes} minutes</dd>
        </c:if>
        <dt>Technician</dt><dd><c:out value="${i.technician.fullName}"/></dd>
        <dt>Assigned by</dt><dd><c:out value="${i.assignedBy.fullName}" default="—"/></dd>
        <dt>Scheduled</dt><dd>${i.scheduledDateText}</dd>
        <dt>Estimated duration</dt><dd>${i.estimatedDurationMinutes} minutes</dd>
        <dt>Planned end</dt><dd>${i.plannedEndDateText}</dd>
        <dt>Started</dt><dd>${empty i.startDate ? '—' : i.startDateText}</dd>
        <dt>Completed</dt><dd>${empty i.completionDate ? '—' : i.completionDateText}</dd>
        <dt>Progress</dt><dd class="with-value"><div class="bar"><span style="width:${i.progressPercent}%"></span></div>${i.progressPercent}%</dd>
        <dt>Work performed</dt><dd class="pre"><c:out value="${i.workPerformed}" default="—"/></dd>
        <dt>Notes</dt><dd class="pre"><c:out value="${i.notes}" default="—"/></dd>
    </dl>
    <c:if test="${canDiagnose}"><a class="btn ${canAct ? 'btn-primary' : 'btn-outline'}" href="${ctx}/diagnosis?id=${i.maintenanceRequest.id}">Diagnosis and repairs</a>
        <c:if test="${canAct && i.status == 'IN_PROGRESS' && repairCount == 0}"><p class="muted">No repair is recorded yet. Record what you tried before completing the work, so the next technician can learn from it.</p></c:if></c:if>
</section>
<c:if test="${i.maintenanceRequest.preventive}">
<section class="card">
    <div class="card-head"><h2>Preventive maintenance checklist</h2></div>
    <c:if test="${empty preventiveChecklist}"><div class="alert alert-error" role="alert">The preventive checklist is unavailable. Contact a manager before completing this intervention.</div></c:if>
    <c:if test="${not empty preventiveChecklist}">
        <ul class="checklist">
            <c:forEach items="${preventiveChecklist}" var="item">
                <li class="${item.completed ? 'completed' : ''}">
                    <span><c:out value="${item.itemText}"/></span>
                    <c:if test="${item.completed}">
                        <small class="muted">Completed ${item.completedAtText} by <c:out value="${item.completedBy.fullName}"/></small>
                    </c:if>
                    <c:if test="${roleName == 'TECHNICIAN' && i.status == 'IN_PROGRESS'}">
                        <form method="post" action="${ctx}/interventions/checklist">
                            <input type="hidden" name="_csrf" value="${csrf}">
                            <input type="hidden" name="id" value="${i.id}">
                            <input type="hidden" name="itemId" value="${item.id}">
                            <input type="hidden" name="completed" value="${!item.completed}">
                            <button class="btn btn-outline btn-sm" type="submit">${item.completed ? 'Mark incomplete' : 'Complete item'}</button>
                        </form>
                    </c:if>
                </li>
            </c:forEach>
        </ul>
    </c:if>
</section>
</c:if>
<c:if test="${canManageSchedule}">
<section class="card">
    <div class="card-head"><h2>Reassign or reschedule</h2></div>
    <p class="muted">A reason is required. Existing work and notes remain visible in the intervention history.</p>
    <form method="post" action="${ctx}/interventions/plan">
        <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${i.id}">
        <div class="form-grid">
            <div class="form-group"><label for="technicianId">Technician *</label>
                <select id="technicianId" name="technicianId" required>
                    <c:forEach items="${technicians}" var="t">
                        <option value="${t.id}" ${t.id == i.technician.id ? 'selected' : ''}
                                ${t.available ? '' : 'disabled'}><c:out value="${t.fullName}"/> ·
                                <c:out value="${t.specialty}" default="—"/>${t.available ? '' : ' (unavailable)'}</option>
                    </c:forEach>
                </select>
            </div>
            <div class="form-group"><label for="scheduledDate">Planned start *</label>
                <input id="scheduledDate" type="datetime-local" name="scheduledDate" required
                       value="<c:out value='${not empty formValues.scheduledDate ? formValues.scheduledDate : scheduleStart}'/>">
            </div>
            <div class="form-group"><label for="durationMinutes">Estimated duration (minutes) *</label>
                <input id="durationMinutes" type="number" name="durationMinutes" min="1" max="10080" required
                       value="<c:out value='${not empty formValues.durationMinutes ? formValues.durationMinutes : i.estimatedDurationMinutes}'/>">
            </div>
            <div class="form-group full"><label for="reason">Reason for this change *</label>
                <textarea id="reason" name="reason" required maxlength="1000"><c:out value="${formValues.reason}"/></textarea>
            </div>
        </div>
        <div class="form-actions"><button class="btn btn-primary" type="submit">Save schedule change</button></div>
    </form>
</section>
</c:if>
<c:if test="${canAct}">
<section class="card">
    <div class="card-head"><h2>Update intervention</h2></div>
    <c:if test="${i.status == 'ASSIGNED'}">
        <form method="post" action="${ctx}/interventions/update">
            <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${i.id}">
            <input type="hidden" name="action" value="start">
            <p class="muted">Starting the work marks the equipment as under maintenance, unless it is already out of service.</p>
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
<section class="card">
    <div class="card-head"><h2>Intervention history</h2></div>
    <c:choose><c:when test="${empty scheduleHistory}"><div class="empty">No history is available for this intervention.</div></c:when>
    <c:otherwise><ul class="timeline"><c:forEach items="${scheduleHistory}" var="entry">
        <li><strong><c:out value="${entry.action}"/></strong> · ${entry.changedAtText}
            <p class="pre"><c:out value="${entry.details}"/></p></li>
    </c:forEach></ul></c:otherwise></c:choose>
</section>
<%@ include file="/WEB-INF/views/_footer.jspf" %>
