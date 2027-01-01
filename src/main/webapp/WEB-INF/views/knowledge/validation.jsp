<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ include file="/WEB-INF/views/_header.jspf" %>
<c:set var="tab" value="validation"/><%@ include file="/WEB-INF/views/knowledge/_tabs.jspf" %>
<section class="card">
    <div class="card-head"><h2>${tr['Reported returns']}</h2><span class="badge">${queue.disputes.size()}</span></div>
    <p class="muted">${tr['A repair is not counted while its return is disputed. Decide whether the same fault came back.']}</p>
    <c:if test="${empty queue.disputes}"><div class="empty">${tr['No returned problem is waiting for a ruling.']}</div></c:if>
    <c:forEach items="${queue.disputes}" var="d">
    <article class="queue-item">
        <div>
            <h3><c:out value="${tr[d.repairAttempt.solution.title]}"/></h3>
            <dl class="details">
                <dt>${tr['Machine']}</dt><dd><c:out value="${d.repairAttempt.intervention.maintenanceRequest.equipment.name}"/></dd>
                <dt>${tr['Cause treated']}</dt><dd><c:out value="${tr[d.repairAttempt.solution.cause.name]}"/></dd>
                <dt>${tr['Repaired']}</dt><dd>${d.repairAttempt.intervention.completionDateText} — ${tr[d.repairAttempt.immediateResult.label]} · <c:out value="${tr.written(d.repairAttempt.checkPerformed)}"/></dd>
                <dt>${tr['Returned on']}</dt><dd>${tr.of('{0}, {1} the observation period (ends {2})', d.occurredOnText, d.withinObservation ? tr['during'] : tr['after'], d.repairAttempt.observationEndsOnText)}</dd>
                <dt>${tr['Report']}</dt><dd class="pre"><c:out value="${tr.written(d.newRequest.description)}"/></dd>
            </dl>
            <c:if test="${!d.withinObservation}"><p class="muted">${tr['The repair lasted through its observation period, so its result will not change. Your ruling feeds the recurrence statistics.']}</p></c:if>
        </div>
        <form method="post" action="${ctx}/knowledge/rule">
            <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${d.id}">
            <div class="form-group"><label for="reason-${d.id}">${tr['What did you observe?']} *</label><textarea id="reason-${d.id}" name="reason" rows="3" required maxlength="1000"></textarea></div>
            <div class="form-actions">
                <button class="btn btn-outline" name="assessment" value="UNCLEAR" type="submit">${tr['Cannot tell']}</button>
                <button class="btn btn-outline" name="assessment" value="DIFFERENT_FAULT" type="submit">${tr['Different fault']}</button>
                <button class="btn btn-danger" name="assessment" value="SAME_FAULT" type="submit">${tr['Same fault']}</button>
            </div>
        </form>
    </article>
    </c:forEach>
</section>
<section class="card">
    <div class="card-head"><h2>${tr['Unconfirmed repairs']}</h2><span class="badge">${queue.unconfirmed.size()}</span></div>
    <p class="muted">${tr['The observation period is over but nobody confirmed the result. No answer is not a success: record a real check, or leave it unconfirmed.']}</p>
    <c:if test="${empty queue.unconfirmed}"><div class="empty">${tr['Every finished repair has a result.']}</div></c:if>
    <c:forEach items="${queue.unconfirmed}" var="a">
    <article class="queue-item">
        <div>
            <h3><c:out value="${tr[a.solution.title]}"/></h3>
            <dl class="details">
                <dt>${tr['Machine']}</dt><dd><c:out value="${a.intervention.maintenanceRequest.equipment.name}"/></dd>
                <dt>${tr['Technician\'s check']}</dt><dd><c:out value="${tr.written(a.checkPerformed)}"/></dd>
                <dt>${tr['Observed until']}</dt><dd>${a.observationEndsOnText}</dd>
                <dt>${tr['Requester asked']}</dt><dd>${empty a.followUpSentAt ? tr['Not yet'] : a.followUpSentAtText}</dd>
            </dl>
        </div>
        <form method="post" action="${ctx}/knowledge/check">
            <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${a.id}">
            <div class="form-group"><label for="details-${a.id}">${tr['Check showing that the repair still holds']} *</label><textarea id="details-${a.id}" name="details" rows="3" required maxlength="1000" placeholder="${tr['What was measured, and the result']}"></textarea></div>
            <div class="form-actions"><button class="btn btn-primary" type="submit">${tr['Record check']}</button></div>
        </form>
    </article>
    </c:forEach>
</section>
<%@ include file="/WEB-INF/views/_footer.jspf" %>
