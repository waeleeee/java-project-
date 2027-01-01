<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ include file="/WEB-INF/views/_header.jspf" %>
<c:set var="r" value="${i.maintenanceRequest}"/><c:set var="machine" value="${r.equipment}"/>
<c:set var="open" value="${i.status == 'ASSIGNED' || i.status == 'IN_PROGRESS'}"/>
<c:set var="working" value="${canAct && i.status == 'IN_PROGRESS'}"/>
<c:set var="typed" value="${not empty advice && not empty advice.view.type}"/>
<c:set var="stage" value="${i.status == 'ASSIGNED' ? 1 : i.status == 'IN_PROGRESS' ? 2 : 4}"/>
<a class="back-link" href="${ctx}/interventions"><svg class="icon icon-sm" aria-hidden="true"><use href="#i-left"/></svg>Interventions</a>

<section class="order">
    <figure class="order-picture">
        <img src="${ctx}${machine.picturePath}" alt="<c:out value='${machine.name}'/>">
        <c:if test="${!machine.photographed}"><figcaption>Illustration<c:if test="${roleName == 'ADMIN'}"> · <a href="${ctx}/equipment/edit?id=${machine.id}#photo">Add the real photo</a></c:if></figcaption></c:if>
    </figure>
    <div class="order-body">
        <div class="order-states">
            <span class="badge st-${i.status}">${i.status.label}</span><span class="badge pr-${i.priority}">${i.priority.label}</span>
            <c:if test="${r.preventive}"><span class="badge">Preventive</span></c:if>
            <c:if test="${i.late}"><span class="badge sla-overdue">${i.status == 'ASSIGNED' ? 'Should have started' : 'Past its planned end'}</span></c:if>
        </div>
        <h2><c:out value="${r.title}"/></h2>
        <p class="order-problem pre"><c:out value="${r.description}"/></p>
        <dl class="plate">
            <div><dt>Machine</dt><dd><a href="${ctx}/equipment/view?id=${machine.id}"><c:out value="${machine.name}"/></a></dd></div>
            <div><dt>Location</dt><dd><c:out value="${machine.location}" default="—"/></dd></div>
            <div><dt>Serial number</dt><dd><c:out value="${machine.serialNumber}" default="—"/></dd></div>
            <div><dt>Condition</dt><dd>${machine.status.label}</dd></div>
        </dl>
        <ol class="steps" aria-label="Progress of this work">
            <li class="${stage > 1 ? 'done' : 'now'}">Planned<small><c:out value="${i.scheduledDay}" default="No date"/> · ${i.durationText}</small></li>
            <li class="${stage > 2 ? 'done' : stage == 2 ? 'now' : ''}">In progress<small>${empty i.startDate ? 'Not started' : i.startDay}<c:if test="${stage == 2}"> · ${i.progressPercent}%</c:if></small></li>
            <li class="${stage > 3 ? 'done' : ''}">Finished<small>${empty i.completionDate ? 'Planned '.concat(i.plannedEndDay) : i.completionDay}</small></li>
        </ol>
        <c:if test="${canAct}"><div class="order-actions">
            <c:if test="${i.status == 'ASSIGNED'}">
            <form method="post" action="${ctx}/interventions/update">
                <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${i.id}"><input type="hidden" name="action" value="start">
                <button class="btn btn-signal btn-lg" type="submit">Start work</button>
            </form></c:if>
            <c:if test="${working}"><a class="btn btn-signal btn-lg" href="#finish">Finish the repair</a><a class="btn btn-outline btn-lg" href="#photos">Add photos</a></c:if>
        </div></c:if>
    </div>
</section>

<div class="grid-2 grid-main">
<div>
<c:if test="${open && not empty advice}">
<section class="assistant" id="assistant">
    <div class="assistant-head"><svg class="mark" aria-hidden="true"><use href="#mark"/></svg><div><h2>Repair assistant</h2>
        <small><c:choose><c:when test="${!typed}">Waiting for the type of this machine</c:when><c:otherwise>Learns from your own repairs: ${advice.caseCount} solved on this type of machine</c:otherwise></c:choose></small></div></div>
    <c:choose>
    <c:when test="${!typed}"><p>This machine has no type, so past repairs cannot be compared. Ask an administrator to set it on the equipment page.</p></c:when>
    <c:otherwise>
        <c:if test="${not empty advice.alert}"><p class="assistant-alert"><svg class="icon" aria-hidden="true"><use href="#i-alert"/></svg><c:out value="${advice.alert}"/></p></c:if>
        <div class="chat">
            <ol class="chat-lines" data-chat-lines role="log" aria-label="Conversation with the repair assistant" tabindex="0"><c:forEach items="${chat.lines}" var="line" varStatus="ls">
                <li class="${line.mine ? 'mine' : 'theirs'}"><span class="sr-only">${line.mine ? 'You' : 'Assistant'}:</span><p><c:out value="${line.text}"/></p>
                    <c:if test="${not empty line.items}"><c:choose><c:when test="${line.numbered}"><ol><c:forEach items="${line.items}" var="x"><li><c:out value="${x}"/></li></c:forEach></ol></c:when>
                        <c:otherwise><ul><c:forEach items="${line.items}" var="x"><li><c:out value="${x}"/></li></c:forEach></ul></c:otherwise></c:choose></c:if></li>
                <c:if test="${ls.last}"><c:set var="asked" value="${not empty line.askedSymptomId && advice.view.canObserve}"/></c:if></c:forEach></ol>
            <form class="chat-quick" method="post" action="${ctx}/interventions/ask" data-chat>
                <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${i.id}">
                <c:if test="${asked}"><button class="btn btn-signal btn-sm" name="message" value="Yes" type="submit">Yes</button><button class="btn btn-signal btn-sm" name="message" value="No" type="submit">No</button><button class="btn btn-outline btn-sm" name="message" value="I don't know" type="submit">I don't know</button></c:if>
                <button class="btn btn-outline btn-sm" name="message" value="What should I do?" type="submit">What should I do?</button><button class="btn btn-outline btn-sm" name="message" value="Why?" type="submit">Why?</button><button class="btn btn-outline btn-sm" name="message" value="Did it happen before?" type="submit">Did it happen before?</button><button class="btn btn-outline btn-sm" name="message" value="It did not work" type="submit">It did not work</button>
            </form>
            <form class="chat-write" method="post" action="${ctx}/interventions/ask" data-chat>
                <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${i.id}">
                <label class="sr-only" for="message">Write to the assistant</label>
                <input id="message" name="message" maxlength="300" required autocomplete="off" placeholder="Describe what you see, or ask a question"><button class="btn btn-signal" type="submit">Send</button>
            </form>
        </div>
        <c:if test="${empty advice.options && not empty advice.confirmedCause}"><h3 class="assistant-cause"><c:out value="${advice.confirmedCause.name}"/></h3><p>You confirmed this cause. No similar repair is known yet.</p></c:if>
        <c:forEach items="${advice.options}" var="o" varStatus="st">
        <c:if test="${st.first}">
            <p class="assistant-kicker">${o.cause.id == advice.confirmedCause.id ? 'Confirmed cause' : o.confidence == 'Likely' ? 'Most likely' : 'First idea'}</p>
            <h3 class="assistant-cause"><c:out value="${o.cause.name}"/></h3>
            <ul class="assistant-why"><c:forEach items="${o.reasons}" var="x"><li><c:out value="${x}"/></li></c:forEach><c:if test="${not empty o.warning}"><li><strong><c:out value="${o.warning}"/></strong></li></c:if></ul>
            <c:if test="${!advice.fromSymptoms}"><p class="assistant-note">This comes only from the words used to describe the problem. Answer the checks above to make it reliable.</p></c:if>
            <c:if test="${not empty o.fix}"><c:set var="rated" value="${o.fix}"/>
            <div class="assistant-fix">
                <div class="assistant-fix-head"><div><small>Repair to try</small><strong><a href="${ctx}/knowledge/solution?id=${o.fix.solution.id}"><c:out value="${o.fix.solution.title}"/></a></strong></div>
                    <c:if test="${working && empty advice.view.attempts}"><a class="btn btn-signal" href="#finish" data-use-solution="${o.fix.solution.id}">I did this repair</a></c:if></div>
                <ol class="assistant-steps" data-steps="${i.id}-${o.fix.solution.id}"><c:forEach items="${o.steps}" var="step"><li><label><input type="checkbox"><span><c:out value="${step}"/></span></label></li></c:forEach></ol>
                <%@ include file="/WEB-INF/views/knowledge/_reliability.jspf" %>
            </div></c:if>
            <c:if test="${empty o.fix}"><p>No published repair exists for this cause yet.</p></c:if>
        </c:if>
        </c:forEach>
        <c:if test="${fn:length(advice.options) > 1}"><details class="assistant-more"><summary>If it is something else</summary><ul>
            <c:forEach items="${advice.options}" var="o" begin="1"><li><strong><c:out value="${o.cause.name}"/></strong> <span class="badge band-${o.confidence}">${o.confidence}</span>
                <c:forEach items="${o.reasons}" var="x"><small><c:out value="${x}"/></small></c:forEach>
                <c:if test="${not empty o.warning}"><small><c:out value="${o.warning}"/></small></c:if>
                <c:if test="${not empty o.fix}"><small>Repair: <a href="${ctx}/knowledge/solution?id=${o.fix.solution.id}"><c:out value="${o.fix.solution.title}"/></a>, ${o.fix.reliability.fullPercent}% full success
                    <c:if test="${working && empty advice.view.attempts}"> · <a href="#finish" data-use-solution="${o.fix.solution.id}">I did this repair</a></c:if></small></c:if></li></c:forEach></ul></details></c:if>
        <a class="assistant-link" href="${ctx}/diagnosis?id=${r.id}">Open the full diagnosis</a>
    </c:otherwise></c:choose>
</section>
</c:if>

<c:if test="${r.preventive}">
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
                    <c:if test="${working}">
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

<section class="card" id="photos">
    <div class="card-head"><h2>Photos of the work</h2><c:if test="${not empty photos}"><span class="muted">${fn:length(photos)}</span></c:if></div>
    <c:if test="${empty photos && !canAct}"><div class="empty">No photo was taken.</div></c:if>
    <c:if test="${not empty photos}"><ul class="photo-grid"><c:forEach items="${photos}" var="p"><li>
        <a href="${ctx}/interventions/photo?id=${p.id}" target="_blank" rel="noopener"><img src="${ctx}/interventions/photo?id=${p.id}&amp;size=small" loading="lazy" alt="${p.stage.label}: <c:out value='${p.caption}' default='photo of the work'/>"></a>
        <div><span><strong>${p.stage.label}</strong> <c:out value="${p.caption}"/></span>
        <c:if test="${canAct}"><form method="post" action="${ctx}/interventions/photos/delete" data-confirm="Remove this photo?">
            <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="photoId" value="${p.id}"><button class="link-btn" type="submit">Remove</button></form></c:if></div></li></c:forEach></ul></c:if>
    <c:if test="${canAct}">
    <form class="photo-form" method="post" action="${ctx}/interventions/photos" enctype="multipart/form-data">
        <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${i.id}">
        <fieldset class="segments"><legend class="sr-only">When was it taken?</legend>
            <c:forEach items="${photoStages}" var="s"><label><input type="radio" name="stage" value="${s}" ${s == (i.status == 'ASSIGNED' ? 'BEFORE' : 'DURING') ? 'checked' : ''}><span>${s.label}</span></label></c:forEach></fieldset>
        <input name="caption" maxlength="200" aria-label="Caption" placeholder="What does it show? (optional)">
        <label class="drop"><svg class="icon" aria-hidden="true"><use href="#i-plus"/></svg><span>Take or choose photos</span><input type="file" name="photo" accept="image/jpeg,image/png" multiple required data-photo-input></label>
        <button class="btn btn-primary" type="submit">Add photos</button>
    </form></c:if>
</section>

<c:if test="${working}">
<section class="card" id="finish">
    <div class="card-head"><h2>${r.preventive ? 'Finish the work' : 'How did you repair it?'}</h2></div>
    <c:choose>
    <c:when test="${r.preventive}">
        <form method="post" action="${ctx}/interventions/update" data-confirm="Mark this work as finished?">
            <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${i.id}"><input type="hidden" name="action" value="complete">
            <div class="form-group"><label for="workPerformed">What you did *</label><textarea id="workPerformed" name="workPerformed" rows="3" required maxlength="1000"><c:out value="${not empty formValues ? formValues.workPerformed : i.workPerformed}"/></textarea></div>
            <div class="form-actions"><button class="btn btn-signal btn-lg" type="submit">Finish the work</button></div>
        </form></c:when>
    <c:when test="${not empty advice.view.attempts}">
        <p class="muted">Your explanation is recorded. It is added to the knowledge base when you finish.</p>
        <c:forEach items="${advice.view.attempts}" var="row"><div class="hypothesis"><strong><c:out value="${row.attempt.solution.title}"/></strong> <span class="badge">${row.attempt.immediateResult.label}</span>
            <p class="muted"><c:out value="${row.attempt.solution.cause.name}"/>. <c:out value="${row.attempt.checkPerformed}"/></p></div></c:forEach>
        <form method="post" action="${ctx}/interventions/finish" data-confirm="Mark this repair as finished?">
            <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${i.id}">
            <div class="form-actions"><a class="btn btn-outline btn-lg" href="${ctx}/diagnosis?id=${r.id}">Change it</a><button class="btn btn-signal btn-lg" type="submit">Finish the repair</button></div>
        </form></c:when>
    <c:otherwise>
        <p class="muted">The repair can only be finished with this explanation. ${typed ? 'It teaches the assistant and helps the next technician.' : 'It stays in the history of the machine.'}</p>
        <form method="post" action="${ctx}/interventions/finish" data-confirm="Mark this repair as finished?">
            <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${i.id}">
            <c:if test="${typed}">
            <div class="form-group"><label for="solutionId">Repair you did *</label><select id="solutionId" name="solutionId" data-repair-choice><option value="">Something new, I explain it below</option>
                <c:forEach items="${advice.view.usableSolutions}" var="u"><option value="${u.id}" ${formValues.solutionId == u.id.toString() ? 'selected' : ''}><c:out value="${u.title}"/> (<c:out value="${u.cause.name}"/>)${u.status == 'DRAFT' ? ', not validated yet' : ''}</option></c:forEach></select></div>
            </c:if>
            <div data-new-repair>
                <c:if test="${typed}">
                <div class="form-grid">
                    <div class="form-group"><label for="cause">What was wrong? *</label><input id="cause" name="cause" list="causes" maxlength="150" required placeholder="Worn outlet gasket" value="<c:out value='${formValues.cause}'/>">
                        <datalist id="causes"><c:forEach items="${causes}" var="x"><option value="<c:out value='${x.name}'/>"></option></c:forEach></datalist></div>
                    <div class="form-group"><label for="newTitle">Name of the repair *</label><input id="newTitle" name="newTitle" maxlength="200" required placeholder="Replace the outlet gasket" value="<c:out value='${formValues.newTitle}'/>"></div>
                </div></c:if>
                <div class="form-group"><label for="newSteps">How did you do it, step by step? *</label><textarea id="newSteps" name="newSteps" rows="5" required maxlength="${typed ? 10000 : 1000}" placeholder="One step per line"><c:out value="${formValues.newSteps}"/></textarea></div>
            </div>
            <c:if test="${typed}">
            <div class="form-grid">
                <div class="form-group"><label for="result">Result *</label><select id="result" name="result" required><option value="">Select…</option>
                    <c:forEach items="${results}" var="x"><option value="${x}" ${formValues.result == x.toString() ? 'selected' : ''}>${x.label}</option></c:forEach></select></div>
                <div class="form-group"><label for="checkPerformed">How did you check it? *</label><input id="checkPerformed" name="checkPerformed" required maxlength="500" placeholder="Held 7 bar for 30 minutes" value="<c:out value='${formValues.checkPerformed}'/>"></div>
            </div></c:if>
            <div class="form-actions"><button class="btn btn-signal btn-lg" type="submit">Finish the repair</button></div>
        </form>
    </c:otherwise></c:choose>
</section>
</c:if>

<c:if test="${!open || (not empty i.workPerformed && !working)}">
<section class="card">
    <div class="card-head"><h2>How it was repaired</h2></div>
    <c:if test="${not empty advice.view.attempts}"><c:forEach items="${advice.view.attempts}" var="row"><div class="hypothesis">
        <a href="${ctx}/knowledge/solution?id=${row.attempt.solution.id}"><strong><c:out value="${row.attempt.solution.title}"/></strong></a> <span class="badge">${row.attempt.immediateResult.label}</span>
        <p class="muted"><c:out value="${row.attempt.solution.cause.name}"/>. <c:out value="${row.attempt.checkPerformed}"/></p><small><strong><c:out value="${row.state}"/></strong></small></div></c:forEach></c:if>
    <c:if test="${empty advice.view.attempts}"><p class="pre"><c:out value="${i.workPerformed}" default="No explanation was recorded."/></p></c:if>
</section>
</c:if>

<section class="card">
    <div class="card-head"><h2>History of this work</h2></div>
    <c:choose><c:when test="${empty scheduleHistory}"><div class="empty">Nothing recorded yet.</div></c:when>
    <c:otherwise><ul class="timeline"><c:forEach items="${scheduleHistory}" var="entry">
        <li><strong><c:out value="${entry.action}"/></strong> · ${entry.changedAtText}
            <p class="pre muted"><c:out value="${entry.details}"/></p></li>
    </c:forEach></ul></c:otherwise></c:choose>
</section>
</div>

<div>
<c:if test="${working}">
<section class="card">
    <div class="card-head"><h2>Progress</h2><output class="range-value" id="progressValue">${i.progressPercent}%</output></div>
    <form method="post" action="${ctx}/interventions/update">
        <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${i.id}">
        <input type="range" name="progress" min="0" max="99" value="${i.progressPercent}" aria-label="Progress" data-range-output="progressValue">
        <div class="form-group"><label for="notes">Note</label><textarea id="notes" name="notes" rows="2" placeholder="Waiting for a part, found something else…"><c:out value="${formValues.notes}"/></textarea></div>
        <button class="btn btn-outline btn-block" name="action" value="progress" type="submit">Save progress</button>
    </form>
</section>
</c:if>
<c:if test="${not empty i.notes}"><section class="card"><div class="card-head"><h2>Notes</h2></div><p class="pre"><c:out value="${i.notes}"/></p></section></c:if>
<c:if test="${not empty advice.memories}">
<section class="card">
    <div class="card-head"><h2>Similar repairs</h2></div>
    <ul class="memories"><c:forEach items="${advice.memories}" var="m"><li>
        <img class="thumb" src="${ctx}${m.request.equipment.thumbnailPath}" alt="" loading="lazy">
        <div><strong><c:out value="${m.request.title}"/></strong>
            <small>${m.sameMachine ? 'This machine' : ''}<c:if test="${!m.sameMachine}"><c:out value="${m.request.equipment.name}"/></c:if> · ${m.request.createdAt.toLocalDate()}</small>
            <span><c:out value="${m.causes}"/></span>
            <c:forEach items="${m.attempts}" var="row"><span><a href="${ctx}/knowledge/solution?id=${row.attempt.solution.id}"><c:out value="${row.attempt.solution.title}"/></a>: <c:out value="${row.state}"/></span></c:forEach>
            <c:if test="${not empty m.photos}"><div class="memory-photos"><c:forEach items="${m.photos}" var="p"><a href="${ctx}/interventions/photo?id=${p.id}" target="_blank" rel="noopener"><img src="${ctx}/interventions/photo?id=${p.id}&amp;size=small" alt="${p.stage.label}: <c:out value='${p.caption}' default='photo of the repair'/>" loading="lazy"></a></c:forEach></div></c:if>
        </div></li></c:forEach></ul>
</section>
</c:if>
<c:if test="${empty advice.memories && not empty earlierWork}">
<section class="card">
    <div class="card-head"><h2>Earlier on this machine</h2></div>
    <ul class="timeline"><c:forEach items="${earlierWork}" var="w"><li><strong><c:out value="${w.maintenanceRequest.title}"/></strong><small class="muted">${w.completionDateText}</small><p><c:out value="${w.workPerformed}"/></p></li></c:forEach></ul>
</section>
</c:if>
<section class="card">
    <div class="card-head"><h2>People</h2></div>
    <div class="person"><span class="avatar" aria-hidden="true">${fn:substring(i.technician.firstName, 0, 1)}${fn:substring(i.technician.lastName, 0, 1)}</span><div><strong><c:out value="${i.technician.fullName}"/></strong><small><c:out value="${i.technician.specialty}" default="Technician"/></small></div></div>
    <ul class="kv">
        <li><span class="muted">Assigned by</span><span><c:out value="${i.assignedBy.fullName}" default="—"/></span></li>
        <li><span class="muted">Reported by</span><span><c:out value="${r.requester.fullName}"/></span></li>
        <li><span class="muted">Request</span><c:choose><c:when test="${roleName != 'TECHNICIAN'}"><a href="${ctx}/requests/view?id=${r.id}">#${r.id}</a></c:when><c:otherwise><span>#${r.id}</span></c:otherwise></c:choose></li>
        <c:if test="${open && not empty r.slaDueAt}"><li><span class="muted">Deadline</span><span>${r.slaDueAtText}<c:if test="${r.slaOverdue}"> <span class="badge sla-overdue">Overdue</span></c:if></span></li></c:if>
    </ul>
    <c:if test="${canManageSchedule}">
    <details class="reschedule" ${not empty formValues ? 'open' : ''}><summary>Reassign or reschedule</summary>
    <form method="post" action="${ctx}/interventions/plan">
        <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${i.id}">
        <div class="form-group"><label for="technicianId">Technician *</label>
            <select id="technicianId" name="technicianId" required>
                <c:forEach items="${technicians}" var="t">
                    <option value="${t.id}" ${t.id == i.technician.id ? 'selected' : ''} ${t.available ? '' : 'disabled'}><c:out value="${t.fullName}"/> · <c:out value="${t.specialty}" default="—"/>${t.available ? '' : ' (unavailable)'}</option>
                </c:forEach>
            </select></div>
        <div class="form-group"><label for="scheduledDate">Planned start *</label>
            <input id="scheduledDate" type="datetime-local" name="scheduledDate" required value="<c:out value='${not empty formValues.scheduledDate ? formValues.scheduledDate : scheduleStart}'/>"></div>
        <div class="form-group"><label for="durationMinutes">Estimated duration (minutes) *</label>
            <input id="durationMinutes" type="number" name="durationMinutes" min="1" max="10080" required value="<c:out value='${not empty formValues.durationMinutes ? formValues.durationMinutes : i.estimatedDurationMinutes}'/>"></div>
        <div class="form-group"><label for="reason">Reason for this change *</label>
            <textarea id="reason" name="reason" required maxlength="1000" rows="2"><c:out value="${formValues.reason}"/></textarea></div>
        <button class="btn btn-primary btn-block" type="submit">Save schedule change</button>
    </form></details></c:if>
</section>
</div>
</div>
<%@ include file="/WEB-INF/views/_footer.jspf" %>
