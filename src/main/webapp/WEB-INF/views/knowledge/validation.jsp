<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ include file="/WEB-INF/views/_header.jspf" %>
<c:set var="tab" value="validation"/><%@ include file="/WEB-INF/views/knowledge/_tabs.jspf" %>
<section class="card">
    <div class="card-head"><h2>Reported returns</h2><span class="badge">${queue.disputes.size()}</span></div>
    <p class="muted">A repair is not counted while its return is disputed. Decide whether the same fault came back.</p>
    <c:if test="${empty queue.disputes}"><div class="empty">No returned problem is waiting for a ruling.</div></c:if>
    <c:forEach items="${queue.disputes}" var="d">
    <article class="queue-item">
        <div>
            <h3><c:out value="${d.repairAttempt.solution.title}"/></h3>
            <dl class="details">
                <dt>Machine</dt><dd><c:out value="${d.repairAttempt.intervention.maintenanceRequest.equipment.name}"/></dd>
                <dt>Cause treated</dt><dd><c:out value="${d.repairAttempt.solution.cause.name}"/></dd>
                <dt>Repaired</dt><dd>${d.repairAttempt.intervention.completionDateText} — ${d.repairAttempt.immediateResult.label}: <c:out value="${d.repairAttempt.checkPerformed}"/></dd>
                <dt>Returned on</dt><dd>${d.occurredOnText}, ${d.withinObservation ? 'during' : 'after'} the observation period (ends ${d.repairAttempt.observationEndsOnText})</dd>
                <dt>Report</dt><dd class="pre"><c:out value="${d.newRequest.description}"/></dd>
            </dl>
            <c:if test="${!d.withinObservation}"><p class="muted">The repair lasted through its observation period, so its result will not change. Your ruling feeds the recurrence statistics.</p></c:if>
        </div>
        <form method="post" action="${ctx}/knowledge/rule">
            <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${d.id}">
            <div class="form-group"><label for="reason-${d.id}">What did you observe? *</label><textarea id="reason-${d.id}" name="reason" rows="3" required maxlength="1000"></textarea></div>
            <div class="form-actions">
                <button class="btn btn-outline" name="assessment" value="UNCLEAR" type="submit">Cannot tell</button>
                <button class="btn btn-outline" name="assessment" value="DIFFERENT_FAULT" type="submit">Different fault</button>
                <button class="btn btn-danger" name="assessment" value="SAME_FAULT" type="submit">Same fault</button>
            </div>
        </form>
    </article>
    </c:forEach>
</section>
<section class="card">
    <div class="card-head"><h2>Unconfirmed repairs</h2><span class="badge">${queue.unconfirmed.size()}</span></div>
    <p class="muted">The observation period is over but nobody confirmed the result. No answer is not a success: record a real check, or leave it unconfirmed.</p>
    <c:if test="${empty queue.unconfirmed}"><div class="empty">Every finished repair has a result.</div></c:if>
    <c:forEach items="${queue.unconfirmed}" var="a">
    <article class="queue-item">
        <div>
            <h3><c:out value="${a.solution.title}"/></h3>
            <dl class="details">
                <dt>Machine</dt><dd><c:out value="${a.intervention.maintenanceRequest.equipment.name}"/></dd>
                <dt>Technician's check</dt><dd><c:out value="${a.checkPerformed}"/></dd>
                <dt>Observed until</dt><dd>${a.observationEndsOnText}</dd>
                <dt>Requester asked</dt><dd>${empty a.followUpSentAt ? 'Not yet' : a.followUpSentAtText}</dd>
            </dl>
        </div>
        <form method="post" action="${ctx}/knowledge/check">
            <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${a.id}">
            <div class="form-group"><label for="details-${a.id}">Check showing that the repair still holds *</label><textarea id="details-${a.id}" name="details" rows="3" required maxlength="1000" placeholder="What was measured, and the result"></textarea></div>
            <div class="form-actions"><button class="btn btn-primary" type="submit">Record check</button></div>
        </form>
    </article>
    </c:forEach>
</section>
<%@ include file="/WEB-INF/views/_footer.jspf" %>
