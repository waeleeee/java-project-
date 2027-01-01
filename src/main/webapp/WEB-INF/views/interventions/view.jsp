<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ include file="/WEB-INF/views/_header.jspf" %>
<c:set var="r" value="${i.maintenanceRequest}"/><c:set var="machine" value="${r.equipment}"/>
<c:set var="open" value="${i.status == 'ASSIGNED' || i.status == 'IN_PROGRESS'}"/>
<c:set var="working" value="${canAct && i.status == 'IN_PROGRESS'}"/>
<c:set var="typed" value="${not empty advice && not empty advice.view.type}"/>
<c:set var="stage" value="${i.status == 'ASSIGNED' ? 1 : i.status == 'IN_PROGRESS' ? 2 : 4}"/>
<a class="back-link" href="${ctx}/interventions"><svg class="icon icon-sm" aria-hidden="true"><use href="#i-left"/></svg>${tr['Interventions']}</a>

<section class="order">
    <figure class="order-picture">
        <img src="${ctx}${machine.picturePath}" alt="<c:out value='${machine.name}'/>">
        <c:if test="${!machine.photographed}"><figcaption>${tr['Illustration']}<c:if test="${roleName == 'ADMIN'}"> · <a href="${ctx}/equipment/edit?id=${machine.id}#photo">${tr['Add the real photo']}</a></c:if></figcaption></c:if>
    </figure>
    <div class="order-body">
        <div class="order-states">
            <span class="badge st-${i.status}">${tr[i.status.label]}</span><span class="badge pr-${i.priority}">${tr[i.priority.label]}</span>
            <c:if test="${r.preventive}"><span class="badge">${tr['Preventive']}</span></c:if>
            <c:if test="${i.late}"><span class="badge sla-overdue">${i.status == 'ASSIGNED' ? tr['Should have started'] : tr['Past its planned end']}</span></c:if>
        </div>
        <h2><c:out value="${tr.written(r.title)}"/></h2>
        <p class="order-problem pre"><c:out value="${r.preventive ? said[r.description] : tr.written(r.description)}"/></p>
        <dl class="plate">
            <div><dt>${tr['Machine']}</dt><dd><a href="${ctx}/equipment/view?id=${machine.id}"><c:out value="${machine.name}"/></a></dd></div>
            <div><dt>${tr['Location']}</dt><dd><c:out value="${machine.location}" default="—"/></dd></div>
            <div><dt>${tr['Serial number']}</dt><dd><c:out value="${machine.serialNumber}" default="—"/></dd></div>
            <div><dt>${tr['Condition']}</dt><dd>${tr[machine.status.label]}</dd></div>
        </dl>
        <ol class="steps" aria-label="${tr['Progress of this work']}">
            <li class="${stage > 1 ? 'done' : 'now'}">${tr['Planned']}<small><c:out value="${i.scheduledDay}" default="${tr['No date']}"/> · ${i.durationText}</small></li>
            <li class="${stage > 2 ? 'done' : stage == 2 ? 'now' : ''}">${tr['In progress']}<small>${empty i.startDate ? tr['Not started'] : i.startDay}<c:if test="${stage == 2}"> · ${i.progressPercent}${tr['%']}</c:if></small></li>
            <li class="${stage > 3 ? 'done' : ''}">${tr['Finished']}<small>${empty i.completionDate ? tr.of('Planned {0}', i.plannedEndDay) : i.completionDay}</small></li>
        </ol>
        <c:if test="${canAct}"><div class="order-actions">
            <c:if test="${i.status == 'ASSIGNED'}">
            <form method="post" action="${ctx}/interventions/update">
                <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${i.id}"><input type="hidden" name="action" value="start">
                <button class="btn btn-signal btn-lg" type="submit">${tr['Start work']}</button>
            </form></c:if>
            <c:if test="${working}"><a class="btn btn-signal btn-lg" href="#finish">${tr['Finish the repair']}</a><a class="btn btn-outline btn-lg" href="#photos">${tr['Add photos']}</a></c:if>
        </div></c:if>
    </div>
</section>

<div class="grid-2 grid-main">
<div>
<c:if test="${open && not empty advice}">
<section class="assistant" id="assistant">
    <div class="assistant-head"><svg class="mark" aria-hidden="true"><use href="#mark"/></svg><div><h2>${tr['Repair assistant']}</h2>
        <small><c:choose><c:when test="${!typed}">${tr['Waiting for the type of this machine']}</c:when><c:otherwise>${tr.of('Learns from your own repairs: {0} solved on this type of machine', advice.caseCount)}</c:otherwise></c:choose></small></div></div>
    <c:choose>
    <c:when test="${!typed}"><p>${tr['This machine has no type, so past repairs cannot be compared. Ask an administrator to set it on the equipment page.']}</p></c:when>
    <c:otherwise>
        <c:if test="${not empty advice.alert}"><p class="assistant-alert"><svg class="icon" aria-hidden="true"><use href="#i-alert"/></svg><c:out value="${advice.alert}"/></p></c:if>
        <div class="chat">
            <ol class="chat-lines" data-chat-lines role="log" aria-label="${tr['Conversation with the repair assistant']}" tabindex="0"><c:forEach items="${chat.lines}" var="line" varStatus="ls">
                <li class="${line.mine ? 'mine' : 'theirs'}"><span class="sr-only">${line.mine ? tr['You'] : tr['Assistant']}${tr[':']}</span><p><c:out value="${line.text}"/></p>
                    <c:if test="${not empty line.items}"><c:choose><c:when test="${line.numbered}"><ol><c:forEach items="${line.items}" var="x"><li><c:out value="${x}"/></li></c:forEach></ol></c:when>
                        <c:otherwise><ul><c:forEach items="${line.items}" var="x"><li><c:out value="${x}"/></li></c:forEach></ul></c:otherwise></c:choose></c:if></li>
                <c:if test="${ls.last}"><c:set var="asked" value="${not empty line.askedSymptomId && advice.view.canObserve}"/></c:if></c:forEach></ol>
            <form class="chat-quick" method="post" action="${ctx}/interventions/ask" data-chat>
                <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${i.id}">
                <c:if test="${asked}"><button class="btn btn-signal btn-sm" name="message" value="${tr['Yes']}" type="submit">${tr['Yes']}</button><button class="btn btn-signal btn-sm" name="message" value="${tr['No']}" type="submit">${tr['No']}</button><button class="btn btn-outline btn-sm" name="message" value="${tr['I don\'t know']}" type="submit">${tr['I don\'t know']}</button></c:if>
                <button class="btn btn-outline btn-sm" name="message" value="${tr['What should I do?']}" type="submit">${tr['What should I do?']}</button><button class="btn btn-outline btn-sm" name="message" value="${tr['Why?']}" type="submit">${tr['Why?']}</button><button class="btn btn-outline btn-sm" name="message" value="${tr['Did it happen before?']}" type="submit">${tr['Did it happen before?']}</button><button class="btn btn-outline btn-sm" name="message" value="${tr['It did not work']}" type="submit">${tr['It did not work']}</button>
            </form>
            <form class="chat-write" method="post" action="${ctx}/interventions/ask" data-chat>
                <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${i.id}">
                <label class="sr-only" for="message">${tr['Write to the assistant']}</label>
                <input id="message" name="message" maxlength="300" required autocomplete="off" placeholder="${tr['Describe what you see, or ask a question']}"><button class="btn btn-signal" type="submit">${tr['Send']}</button>
            </form>
        </div>
        <c:if test="${empty advice.options && not empty advice.confirmedCause}"><h3 class="assistant-cause"><c:out value="${tr[advice.confirmedCause.name]}"/></h3><p>${tr['You confirmed this cause. No similar repair is known yet.']}</p></c:if>
        <c:forEach items="${advice.options}" var="o" varStatus="st">
        <c:if test="${st.first}">
            <p class="assistant-kicker">${o.cause.id == advice.confirmedCause.id ? tr['Confirmed cause'] : o.confidence == 'Likely' ? tr['Most likely'] : tr['First idea']}</p>
            <h3 class="assistant-cause"><c:out value="${tr[o.cause.name]}"/></h3>
            <ul class="assistant-why"><c:forEach items="${o.reasons}" var="x"><li><c:out value="${x}"/></li></c:forEach><c:if test="${not empty o.warning}"><li><strong><c:out value="${o.warning}"/></strong></li></c:if></ul>
            <c:if test="${!advice.fromSymptoms}"><p class="assistant-note">${tr['This comes only from the words used to describe the problem. Answer the checks above to make it reliable.']}</p></c:if>
            <c:if test="${not empty o.fix}"><c:set var="rated" value="${o.fix}"/>
            <div class="assistant-fix">
                <div class="assistant-fix-head"><div><small>${tr['Repair to try']}</small><strong><a href="${ctx}/knowledge/solution?id=${o.fix.solution.id}"><c:out value="${tr[o.fix.solution.title]}"/></a></strong></div>
                    <c:if test="${working && empty advice.view.attempts}"><a class="btn btn-signal" href="#finish" data-use-solution="${o.fix.solution.id}">${tr['I did this repair']}</a></c:if></div>
                <ol class="assistant-steps" data-steps="${i.id}-${o.fix.solution.id}"><c:forEach items="${o.steps}" var="step"><li><label><input type="checkbox"><span><c:out value="${tr[step]}"/></span></label></li></c:forEach></ol>
                <%@ include file="/WEB-INF/views/knowledge/_reliability.jspf" %>
            </div></c:if>
            <c:if test="${empty o.fix}"><p>${tr['No published repair exists for this cause yet.']}</p></c:if>
        </c:if>
        </c:forEach>
        <c:if test="${fn:length(advice.options) > 1}"><details class="assistant-more"><summary>${tr['If it is something else']}</summary><ul>
            <c:forEach items="${advice.options}" var="o" begin="1"><li><strong><c:out value="${tr[o.cause.name]}"/></strong> <span class="badge band-${o.confidence}">${tr[o.confidence]}</span>
                <c:forEach items="${o.reasons}" var="x"><small><c:out value="${x}"/></small></c:forEach>
                <c:if test="${not empty o.warning}"><small><c:out value="${o.warning}"/></small></c:if>
                <c:if test="${not empty o.fix}"><small>${tr['Repair:']} <a href="${ctx}/knowledge/solution?id=${o.fix.solution.id}"><c:out value="${tr[o.fix.solution.title]}"/></a>${tr.of(', {0}% full success', o.fix.reliability.fullPercent)}
                    <c:if test="${working && empty advice.view.attempts}"> · <a href="#finish" data-use-solution="${o.fix.solution.id}">${tr['I did this repair']}</a></c:if></small></c:if></li></c:forEach></ul></details></c:if>
        <a class="assistant-link" href="${ctx}/diagnosis?id=${r.id}">${tr['Open the full diagnosis']}</a>
    </c:otherwise></c:choose>
</section>
</c:if>

<c:if test="${r.preventive}">
<section class="card">
    <div class="card-head"><h2>${tr['Preventive maintenance checklist']}</h2></div>
    <c:if test="${empty preventiveChecklist}"><div class="alert alert-error" role="alert">${tr['The preventive checklist is unavailable. Contact a manager before completing this intervention.']}</div></c:if>
    <c:if test="${not empty preventiveChecklist}">
        <ul class="checklist">
            <c:forEach items="${preventiveChecklist}" var="item">
                <li class="${item.completed ? 'completed' : ''}">
                    <span><c:out value="${tr.written(item.itemText)}"/></span>
                    <c:if test="${item.completed}">
                        <small class="muted">${tr.of('Completed {0} by', item.completedAtText)} <c:out value="${item.completedBy.fullName}"/></small>
                    </c:if>
                    <c:if test="${working}">
                        <form method="post" action="${ctx}/interventions/checklist">
                            <input type="hidden" name="_csrf" value="${csrf}">
                            <input type="hidden" name="id" value="${i.id}">
                            <input type="hidden" name="itemId" value="${item.id}">
                            <input type="hidden" name="completed" value="${!item.completed}">
                            <button class="btn btn-outline btn-sm" type="submit">${item.completed ? tr['Mark incomplete'] : tr['Complete item']}</button>
                        </form>
                    </c:if>
                </li>
            </c:forEach>
        </ul>
    </c:if>
</section>
</c:if>

<section class="card" id="photos">
    <div class="card-head"><h2>${tr['Photos of the work']}</h2><c:if test="${not empty photos}"><span class="muted">${fn:length(photos)}</span></c:if></div>
    <c:if test="${empty photos && !canAct}"><div class="empty">${tr['No photo was taken.']}</div></c:if>
    <c:if test="${not empty photos}"><ul class="photo-grid"><c:forEach items="${photos}" var="p"><li>
        <a href="${ctx}/interventions/photo?id=${p.id}" target="_blank" rel="noopener"><img src="${ctx}/interventions/photo?id=${p.id}&amp;size=small" loading="lazy" alt="${tr[p.stage.label]}${tr[':']} <c:out value='${p.caption}' default='${tr["photo of the work"]}'/>"></a>
        <div><span><strong>${tr[p.stage.label]}</strong> <c:out value="${p.caption}"/></span>
        <c:if test="${canAct}"><form method="post" action="${ctx}/interventions/photos/delete" data-confirm="${tr['Remove this photo?']}">
            <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="photoId" value="${p.id}"><button class="link-btn" type="submit">${tr['Remove']}</button></form></c:if></div></li></c:forEach></ul></c:if>
    <c:if test="${canAct}">
    <form class="photo-form" method="post" action="${ctx}/interventions/photos" enctype="multipart/form-data">
        <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${i.id}">
        <fieldset class="segments"><legend class="sr-only">${tr['When was it taken?']}</legend>
            <c:forEach items="${photoStages}" var="s"><label><input type="radio" name="stage" value="${s}" ${s == (i.status == 'ASSIGNED' ? 'BEFORE' : 'DURING') ? 'checked' : ''}><span>${tr[s.label]}</span></label></c:forEach></fieldset>
        <input name="caption" maxlength="200" aria-label="${tr['Caption']}" placeholder="${tr['What does it show? (optional)']}">
        <label class="drop"><svg class="icon" aria-hidden="true"><use href="#i-plus"/></svg><span>${tr['Take or choose photos']}</span><input type="file" name="photo" accept="image/jpeg,image/png" multiple required data-photo-input></label>
        <button class="btn btn-primary" type="submit">${tr['Add photos']}</button>
    </form></c:if>
</section>

<c:if test="${working}">
<section class="card" id="finish">
    <div class="card-head"><h2>${r.preventive ? tr['Finish the work'] : tr['How did you repair it?']}</h2></div>
    <c:choose>
    <c:when test="${r.preventive}">
        <form method="post" action="${ctx}/interventions/update" data-confirm="${tr['Mark this work as finished?']}">
            <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${i.id}"><input type="hidden" name="action" value="complete">
            <div class="form-group"><label for="workPerformed">${tr['What you did']} *</label><textarea id="workPerformed" name="workPerformed" rows="3" required maxlength="1000"><c:out value="${not empty formValues ? formValues.workPerformed : i.workPerformed}"/></textarea></div>
            <div class="form-actions"><button class="btn btn-signal btn-lg" type="submit">${tr['Finish the work']}</button></div>
        </form></c:when>
    <c:when test="${not empty advice.view.attempts}">
        <p class="muted">${tr['Your explanation is recorded. It is added to the knowledge base when you finish.']}</p>
        <c:forEach items="${advice.view.attempts}" var="row"><div class="hypothesis"><strong><c:out value="${tr[row.attempt.solution.title]}"/></strong> <span class="badge">${tr[row.attempt.immediateResult.label]}</span>
            <p class="muted"><c:out value="${tr[row.attempt.solution.cause.name]}"/>. <c:out value="${tr.written(row.attempt.checkPerformed)}"/></p></div></c:forEach>
        <form method="post" action="${ctx}/interventions/finish" data-confirm="${tr['Mark this repair as finished?']}">
            <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${i.id}">
            <div class="form-actions"><a class="btn btn-outline btn-lg" href="${ctx}/diagnosis?id=${r.id}">${tr['Change it']}</a><button class="btn btn-signal btn-lg" type="submit">${tr['Finish the repair']}</button></div>
        </form></c:when>
    <c:otherwise>
        <p class="muted">${tr.of('The repair can only be finished with this explanation. {0}', typed ? tr['It teaches the assistant and helps the next technician.'] : tr['It stays in the history of the machine.'])}</p>
        <form method="post" action="${ctx}/interventions/finish" data-confirm="${tr['Mark this repair as finished?']}">
            <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${i.id}">
            <c:if test="${typed}">
            <div class="form-group"><label for="solutionId">${tr['Repair you did']} *</label><select id="solutionId" name="solutionId" data-repair-choice><option value="">${tr['Something new, I explain it below']}</option>
                <c:forEach items="${advice.view.usableSolutions}" var="u"><option value="${u.id}" ${formValues.solutionId == u.id.toString() ? 'selected' : ''}><c:out value="${tr[u.title]}"/> (<c:out value="${tr[u.cause.name]}"/>)${u.status == 'DRAFT' ? tr[', not validated yet'] : ''}</option></c:forEach></select></div>
            </c:if>
            <div data-new-repair>
                <c:if test="${typed}">
                <div class="form-grid">
                    <div class="form-group"><label for="cause">${tr['What was wrong?']} *</label><input id="cause" name="cause" list="causes" maxlength="150" required placeholder="${tr['Worn outlet gasket']}" value="<c:out value='${formValues.cause}'/>">
                        <datalist id="causes"><c:forEach items="${causes}" var="x"><option value="<c:out value='${tr[x.name]}'/>"></option></c:forEach></datalist></div>
                    <div class="form-group"><label for="newTitle">${tr['Name of the repair']} *</label><input id="newTitle" name="newTitle" maxlength="200" required placeholder="${tr['Replace the outlet gasket']}" value="<c:out value='${formValues.newTitle}'/>"></div>
                </div></c:if>
                <div class="form-group"><label for="newSteps">${tr['How did you do it, step by step?']} *</label><textarea id="newSteps" name="newSteps" rows="5" required maxlength="${typed ? 10000 : 1000}" placeholder="${tr['One step per line']}"><c:out value="${formValues.newSteps}"/></textarea></div>
            </div>
            <c:if test="${typed}">
            <div class="form-grid">
                <div class="form-group"><label for="result">${tr['Result']} *</label><select id="result" name="result" required><option value="">${tr['Select…']}</option>
                    <c:forEach items="${results}" var="x"><option value="${x}" ${formValues.result == x.toString() ? 'selected' : ''}>${tr[x.label]}</option></c:forEach></select></div>
                <div class="form-group"><label for="checkPerformed">${tr['How did you check it?']} *</label><input id="checkPerformed" name="checkPerformed" required maxlength="500" placeholder="${tr['Held 7 bar for 30 minutes']}" value="<c:out value='${formValues.checkPerformed}'/>"></div>
            </div></c:if>
            <div class="form-actions"><button class="btn btn-signal btn-lg" type="submit">${tr['Finish the repair']}</button></div>
        </form>
    </c:otherwise></c:choose>
</section>
</c:if>

<c:if test="${!open || (not empty i.workPerformed && !working)}">
<section class="card">
    <div class="card-head"><h2>${tr['How it was repaired']}</h2></div>
    <c:if test="${not empty advice.view.attempts}"><c:forEach items="${advice.view.attempts}" var="row"><div class="hypothesis">
        <a href="${ctx}/knowledge/solution?id=${row.attempt.solution.id}"><strong><c:out value="${tr[row.attempt.solution.title]}"/></strong></a> <span class="badge">${tr[row.attempt.immediateResult.label]}</span>
        <p class="muted"><c:out value="${tr[row.attempt.solution.cause.name]}"/>. <c:out value="${tr.written(row.attempt.checkPerformed)}"/></p><small><strong><c:out value="${said[row.state]}"/></strong></small></div></c:forEach></c:if>
    <c:if test="${empty advice.view.attempts}"><p class="pre"><c:out value="${tr.written(i.workPerformed)}" default="${tr['No explanation was recorded.']}"/></p></c:if>
</section>
</c:if>

<section class="card">
    <div class="card-head"><h2>${tr['History of this work']}</h2></div>
    <c:choose><c:when test="${empty scheduleHistory}"><div class="empty">${tr['Nothing recorded yet.']}</div></c:when>
    <c:otherwise><ul class="timeline"><c:forEach items="${scheduleHistory}" var="entry">
        <li><strong><c:out value="${said[entry.action]}"/></strong> · ${entry.changedAtText}
            <p class="pre muted"><c:out value="${entry.action == 'Intervention completed' ? tr.written(entry.details) : said[entry.details]}"/></p></li>
    </c:forEach></ul></c:otherwise></c:choose>
</section>
</div>

<div>
<c:if test="${working}">
<section class="card">
    <div class="card-head"><h2>${tr['Progress']}</h2><output class="range-value" id="progressValue">${i.progressPercent}${tr['%']}</output></div>
    <form method="post" action="${ctx}/interventions/update">
        <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${i.id}">
        <input type="range" name="progress" min="0" max="99" value="${i.progressPercent}" aria-label="${tr['Progress']}" data-range-output="progressValue">
        <div class="form-group"><label for="notes">${tr['Note']}</label><textarea id="notes" name="notes" rows="2" placeholder="${tr['Waiting for a part, found something else…']}"><c:out value="${formValues.notes}"/></textarea></div>
        <button class="btn btn-outline btn-block" name="action" value="progress" type="submit">${tr['Save progress']}</button>
    </form>
</section>
</c:if>
<c:if test="${not empty i.notes}"><section class="card"><div class="card-head"><h2>${tr['Notes']}</h2></div><p class="pre"><c:out value="${tr.written(i.notes)}"/></p></section></c:if>
<c:if test="${not empty advice.memories}">
<section class="card">
    <div class="card-head"><h2>${tr['Similar repairs']}</h2></div>
    <ul class="memories"><c:forEach items="${advice.memories}" var="m"><li>
        <img class="thumb" src="${ctx}${m.request.equipment.thumbnailPath}" alt="" loading="lazy">
        <div><strong><c:out value="${tr.written(m.request.title)}"/></strong>
            <small>${m.sameMachine ? tr['This machine'] : ''}<c:if test="${!m.sameMachine}"><c:out value="${m.request.equipment.name}"/></c:if> · ${m.request.createdAt.toLocalDate()}</small>
            <span><c:out value="${m.causes}"/></span>
            <c:forEach items="${m.attempts}" var="row"><span><a href="${ctx}/knowledge/solution?id=${row.attempt.solution.id}"><c:out value="${tr[row.attempt.solution.title]}"/></a>${tr[':']} <c:out value="${said[row.state]}"/></span></c:forEach>
            <c:if test="${not empty m.photos}"><div class="memory-photos"><c:forEach items="${m.photos}" var="p"><a href="${ctx}/interventions/photo?id=${p.id}" target="_blank" rel="noopener"><img src="${ctx}/interventions/photo?id=${p.id}&amp;size=small" alt="${tr[p.stage.label]}${tr[':']} <c:out value='${p.caption}' default='${tr["photo of the repair"]}'/>" loading="lazy"></a></c:forEach></div></c:if>
        </div></li></c:forEach></ul>
</section>
</c:if>
<c:if test="${empty advice.memories && not empty earlierWork}">
<section class="card">
    <div class="card-head"><h2>${tr['Earlier on this machine']}</h2></div>
    <ul class="timeline"><c:forEach items="${earlierWork}" var="w"><li><strong><c:out value="${tr.written(w.maintenanceRequest.title)}"/></strong><small class="muted">${w.completionDateText}</small><p><c:out value="${tr.written(w.workPerformed)}"/></p></li></c:forEach></ul>
</section>
</c:if>
<section class="card">
    <div class="card-head"><h2>${tr['People']}</h2></div>
    <div class="person"><span class="avatar" aria-hidden="true">${fn:substring(i.technician.firstName, 0, 1)}${fn:substring(i.technician.lastName, 0, 1)}</span><div><strong><c:out value="${i.technician.fullName}"/></strong><small><c:out value="${tr[i.technician.specialty]}" default="${tr['Technician']}"/></small></div></div>
    <ul class="kv">
        <li><span class="muted">${tr['Assigned by']}</span><span><c:out value="${i.assignedBy.fullName}" default="—"/></span></li>
        <li><span class="muted">${tr['Reported by']}</span><span><c:out value="${r.requester.fullName}"/></span></li>
        <li><span class="muted">${tr['Request']}</span><c:choose><c:when test="${roleName != 'TECHNICIAN'}"><a href="${ctx}/requests/view?id=${r.id}">#${r.id}</a></c:when><c:otherwise><span>#${r.id}</span></c:otherwise></c:choose></li>
        <c:if test="${open && not empty r.slaDueAt}"><li><span class="muted">${tr['Deadline']}</span><span>${r.slaDueAtText}<c:if test="${r.slaOverdue}"> <span class="badge sla-overdue">${tr['Overdue']}</span></c:if></span></li></c:if>
    </ul>
    <c:if test="${canManageSchedule}">
    <details class="reschedule" ${not empty formValues ? 'open' : ''}><summary>${tr['Reassign or reschedule']}</summary>
    <form method="post" action="${ctx}/interventions/plan">
        <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${i.id}">
        <div class="form-group"><label for="technicianId">${tr['Technician']} *</label>
            <select id="technicianId" name="technicianId" required>
                <c:forEach items="${technicians}" var="t">
                    <option value="${t.id}" ${t.id == i.technician.id ? 'selected' : ''} ${t.available ? '' : 'disabled'}><c:out value="${t.fullName}"/> · <c:out value="${tr[t.specialty]}" default="—"/>${t.available ? '' : tr[' (unavailable)']}</option>
                </c:forEach>
            </select></div>
        <div class="form-group"><label for="scheduledDate">${tr['Planned start']} *</label>
            <input id="scheduledDate" type="datetime-local" name="scheduledDate" required value="<c:out value='${not empty formValues.scheduledDate ? formValues.scheduledDate : scheduleStart}'/>"></div>
        <div class="form-group"><label for="durationMinutes">${tr['Estimated duration (minutes)']} *</label>
            <input id="durationMinutes" type="number" name="durationMinutes" min="1" max="10080" required value="<c:out value='${not empty formValues.durationMinutes ? formValues.durationMinutes : i.estimatedDurationMinutes}'/>"></div>
        <div class="form-group"><label for="reason">${tr['Reason for this change']} *</label>
            <textarea id="reason" name="reason" required maxlength="1000" rows="2"><c:out value="${formValues.reason}"/></textarea></div>
        <button class="btn btn-primary btn-block" type="submit">${tr['Save schedule change']}</button>
    </form></details></c:if>
</section>
</div>
</div>
<%@ include file="/WEB-INF/views/_footer.jspf" %>
