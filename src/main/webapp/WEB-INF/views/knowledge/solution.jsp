<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ include file="/WEB-INF/views/_header.jspf" %>
<c:set var="tab" value="library"/><%@ include file="/WEB-INF/views/knowledge/_tabs.jspf" %>
<c:set var="s" value="${detail.solution}"/><c:set var="rated" value="${detail.rated}"/>
<a class="back-link" href="${ctx}/knowledge"><svg class="icon icon-sm" aria-hidden="true"><use href="#i-left"/></svg>Solutions</a>
<div class="grid-2 grid-even">
<div>
<section class="card">
    <div class="card-head"><h2><c:out value="${s.title}"/></h2><span class="badge ks-${s.status}">${s.status.label}</span></div>
    <dl class="details">
        <dt>Equipment type</dt><dd><c:out value="${s.equipmentType.name}"/></dd>
        <dt>Cause treated</dt><dd><c:out value="${s.cause.name}"/></dd>
        <dt>Steps</dt><dd class="pre"><c:out value="${s.steps}"/></dd>
        <dt>Written by</dt><dd><c:out value="${s.createdBy.fullName}"/></dd>
        <c:if test="${not empty s.replaces}"><dt>Earlier version</dt><dd><a href="${ctx}/knowledge/solution?id=${s.replaces.id}">Solution #${s.replaces.id}</a></dd></c:if>
    </dl>
    <c:if test="${detail.used && detail.canEdit}"><p class="muted">This solution has been used, so its text is frozen. Editing creates a new version and keeps this one's results.</p></c:if>
    <div class="form-actions">
        <c:if test="${detail.canEdit}"><a class="btn btn-outline" href="${ctx}/knowledge/edit?id=${s.id}">${detail.used || s.status == 'PUBLISHED' ? 'New version' : 'Edit'}</a></c:if>
        <c:if test="${detail.canJudge && s.status != 'RETIRED'}">
            <form method="post" action="${ctx}/knowledge/retire" data-confirm="Retire this solution? It will no longer be suggested.">
                <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${s.id}">
                <button class="btn btn-outline" type="submit">Retire</button></form>
        </c:if>
        <c:if test="${detail.canJudge && s.status == 'DRAFT'}">
            <form method="post" action="${ctx}/knowledge/publish">
                <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${s.id}">
                <button class="btn btn-primary" type="submit">Publish</button></form>
        </c:if>
    </div>
</section>
<section class="card">
    <div class="card-head"><h2>Results behind the estimate</h2></div>
    <c:choose><c:when test="${empty detail.evidence}"><div class="empty">This solution has not been tried yet.</div></c:when>
    <c:otherwise><div class="table-wrap"><table class="table">
        <thead><tr><th>Machine</th><th>Result</th><th>Basis</th><th>Check</th></tr></thead><tbody>
        <c:forEach items="${detail.evidence}" var="ev"><tr>
            <td><c:out value="${ev.attempt.intervention.maintenanceRequest.equipment.name}"/><br><small class="muted">${empty ev.attempt.observationEndsOn ? '' : ev.attempt.intervention.completionDateText}</small></td>
            <td><c:out value="${ev.state}"/><c:if test="${ev.combined}"><br><small class="muted">Combined with another fix</small></c:if></td>
            <td>${empty ev.decision ? '—' : ev.decision.basis.label}</td>
            <td><c:out value="${empty ev.decision.reason ? ev.attempt.checkPerformed : ev.decision.reason}"/></td></tr></c:forEach>
        </tbody></table></div></c:otherwise></c:choose>
</section>
</div>
<div>
<section class="card">
    <div class="card-head"><h2>How reliable is it?</h2></div>
    <%@ include file="/WEB-INF/views/knowledge/_reliability.jspf" %>
    <ul class="bars outcome-bars">
        <li><span>Full success</span><div class="bar bar-full"><span style="width:${rated.reliability.fullPercent}%"></span></div><strong>${rated.reliability.fullPercent}%</strong></li>
        <li><span>Partial success</span><div class="bar bar-partial"><span style="width:${rated.reliability.partialPercent}%"></span></div><strong>${rated.reliability.partialPercent}%</strong></li>
        <li><span>Failed or returned</span><div class="bar bar-failed"><span style="width:${rated.reliability.failedPercent}%"></span></div><strong>${rated.reliability.failedPercent}%</strong></li>
    </ul>
    <c:if test="${rated.reliability.conflicting}"><div class="alert alert-error">Successes and failures are both frequent. Look for what differs between these repairs before relying on this solution.</div></c:if>
    <details class="why"><summary>How is this calculated?</summary>
        <p>Every solution starts as if 2 repairs had already happened, split by a starting value of ${rated.reliability.startPercent}% full success
            (${rated.reviews == 0 ? 'neutral, no expert opinion yet' : 'set by the expert opinions below'}). Validated results are then added:
            (${rated.full} + 2 × ${rated.reliability.startPercent}%) ÷ (${rated.repairs} + 2).</p>
        <p>The range is a 95% credible interval: the fewer the results, the wider it is. Opinions only move the starting value, so their influence fades as results arrive.
            Repairs on the same machine are not fully independent, so check the number of machines too.</p>
    </details>
    <c:if test="${detail.unconfirmed > 0 || rated.inconclusive > 0}"><p class="muted">Not counted: ${detail.unconfirmed} unconfirmed and ${rated.inconclusive} inconclusive.</p></c:if>
</section>
<section class="card">
    <div class="card-head"><h2>Expert opinions</h2></div>
    <p class="muted">Opinions are kept apart from results and never counted as repairs.</p>
    <c:if test="${empty detail.reviews}"><div class="empty">No opinion yet.</div></c:if>
    <ul class="timeline"><c:forEach items="${detail.reviews}" var="v">
        <li><span class="badge rv-${v.stance}">${v.stance.label}</span> <c:out value="${v.reviewer.fullName}"/><p class="pre"><c:out value="${v.reason}"/></p></li></c:forEach></ul>
    <c:if test="${detail.canReview}">
    <form method="post" action="${ctx}/knowledge/review">
        <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${s.id}">
        <div class="form-group"><label for="stance">Your opinion *</label><select id="stance" name="stance" required><option value="">Select…</option>
            <c:forEach items="${stances}" var="st"><option value="${st}">${st.label}</option></c:forEach></select></div>
        <div class="form-group"><label for="reviewReason">Why? *</label><textarea id="reviewReason" name="reason" rows="2" required maxlength="1000"></textarea></div>
        <div class="form-actions"><button class="btn btn-primary" type="submit">Save opinion</button></div>
    </form></c:if>
</section>
</div>
</div>
<%@ include file="/WEB-INF/views/_footer.jspf" %>
