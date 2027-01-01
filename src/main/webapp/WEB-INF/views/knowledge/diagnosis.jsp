<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ include file="/WEB-INF/views/_header.jspf" %>
<c:set var="r" value="${view.request}"/>
<section class="card">
    <div class="card-head"><h2><c:out value="${r.title}"/></h2><span class="badge st-${r.status}">${r.status}</span></div>
    <p class="muted"><c:out value="${r.equipment.name}"/><c:if test="${not empty view.type}"> · <c:out value="${view.type.name}"/></c:if></p>
    <p class="pre"><c:out value="${r.description}"/></p>
    <c:if test="${empty view.type}"><div class="alert alert-error">This equipment has no type, so nothing can be learned or suggested. Ask an administrator to set its type.</div></c:if>
    <c:if test="${view.canObserve && !view.canRecord}"><div class="alert alert-success">You can record symptoms now. Start the intervention to confirm causes and record repairs.</div></c:if>
</section>
<div class="grid-2">
<section class="card">
    <div class="card-head"><h2>1. Symptoms</h2></div>
    <c:choose><c:when test="${view.canObserve}">
    <p class="muted">“Not checked” is different from “absent”: only mark what you verified.</p>
    <form method="post" action="${ctx}/diagnosis/symptoms">
        <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${r.id}">
        <c:set var="group" value=""/>
        <c:forEach items="${view.symptoms}" var="row">
            <c:if test="${row.symptom.phenomenon != group}"><c:set var="group" value="${row.symptom.phenomenon}"/><h3 class="group-title"><c:out value="${group}"/></h3></c:if>
            <fieldset class="tri-state"><legend><c:out value="${row.symptom.name}"/></legend>
                <label><input type="radio" name="symptom_${row.symptom.id}" value="present" ${row.state == 'present' ? 'checked' : ''}><span>Present</span></label>
                <label><input type="radio" name="symptom_${row.symptom.id}" value="absent" ${row.state == 'absent' ? 'checked' : ''}><span>Absent</span></label>
                <label><input type="radio" name="symptom_${row.symptom.id}" value="unchecked" ${row.state == 'unchecked' ? 'checked' : ''}><span>Not checked</span></label>
            </fieldset>
        </c:forEach>
        <div class="form-actions"><button class="btn btn-primary" type="submit">Save symptoms</button></div>
    </form>
    </c:when><c:otherwise>
        <c:if test="${!view.anythingObserved}"><div class="empty">No symptom recorded.</div></c:if>
        <ul class="kv"><c:forEach items="${view.symptoms}" var="row"><c:if test="${row.state != 'unchecked'}"><li><span><c:out value="${row.symptom.name}"/></span><span class="badge sy-${row.state}">${row.state}</span></li></c:if></c:forEach></ul>
    </c:otherwise></c:choose>
</section>
<section class="card">
    <div class="card-head"><h2>Suggested causes</h2></div>
    <c:choose>
    <c:when test="${empty view.type}"><div class="empty">Not available without an equipment type.</div></c:when>
    <c:when test="${!view.enoughCases}"><div class="empty">Only ${view.caseCount} comparable solved ${view.caseCount == 1 ? 'case' : 'cases'}; at least ${view.minimumCases} are needed to rank causes. Use the similar cases below.</div></c:when>
    <c:when test="${!view.anythingObserved}"><div class="empty">Record the symptoms to see possible causes.</div></c:when>
    <c:otherwise>
        <p class="muted">Learned from ${view.caseCount} solved cases. Several causes can be true at once, so these are not shares of 100%.</p>
        <c:if test="${not empty view.nextCheck}"><div class="alert alert-success"><strong>Next useful check.</strong> <c:out value="${view.nextCheck}"/></div></c:if>
        <ol class="suggestions"><c:forEach items="${view.suggestions}" var="g"><li>
            <div><strong><c:out value="${g.cause.name}"/></strong> <span class="badge band-${g.score.band}">${g.score.band}</span></div>
            <small class="muted">Confirmed in ${g.score.casesWithCause} of ${g.score.cases} past cases</small>
            <c:forEach items="${g.solutions}" var="rated" end="0"><div class="suggested-fix">Best supported fix: <a href="${ctx}/knowledge/solution?id=${rated.solution.id}"><c:out value="${rated.solution.title}"/></a>
                <%@ include file="/WEB-INF/views/knowledge/_reliability.jspf" %></div></c:forEach>
            <details class="why"><summary>Why?</summary>
                <c:if test="${not empty g.reasonsFor}"><p><strong>For:</strong> <c:forEach items="${g.reasonsFor}" var="x" varStatus="st"><c:out value="${x}"/>${st.last ? '' : ', '}</c:forEach></p></c:if>
                <c:if test="${not empty g.reasonsAgainst}"><p><strong>Against:</strong> <c:forEach items="${g.reasonsAgainst}" var="x" varStatus="st"><c:out value="${x}"/>${st.last ? '' : ', '}</c:forEach></p></c:if>
                <p>Model score ${g.score.percent}%. It compares past cases with and without this cause; it is an estimate, not a measured frequency.</p>
            </details></li></c:forEach></ol>
    </c:otherwise></c:choose>
</section>
</div>
<div class="grid-2">
<section class="card">
    <div class="card-head"><h2>2. Causes</h2></div>
    <c:if test="${empty view.hypotheses}"><div class="empty">No cause recorded yet.</div></c:if>
    <c:forEach items="${view.hypotheses}" var="h"><div class="hypothesis">
        <div><strong><c:out value="${h.cause.name}"/></strong> <span class="badge hy-${h.status}">${h.status.label}</span><c:if test="${h.primaryCause}"> <span class="badge">Main cause</span></c:if></div>
        <c:if test="${not empty h.checkPerformed}"><p class="muted"><c:out value="${h.checkPerformed}"/></p></c:if>
        <c:if test="${view.canRecord}"><details ${h.status == 'SUSPECTED' ? 'open' : ''}><summary>${h.status == 'SUSPECTED' ? 'Check this cause' : 'Change'}</summary>
        <form method="post" action="${ctx}/diagnosis/conclude">
            <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${r.id}"><input type="hidden" name="hypothesisId" value="${h.id}">
            <div class="form-group"><label for="check-${h.id}">Check you performed *</label><input id="check-${h.id}" name="checkPerformed" required maxlength="500" placeholder="What you tested and what it showed"></div>
            <label class="check"><input type="checkbox" name="primary" value="1" ${h.primaryCause ? 'checked' : ''}> Main cause</label>
            <div class="form-actions"><button class="btn btn-outline btn-sm" name="conclusion" value="RULED_OUT" type="submit">Rule out</button>
                <button class="btn btn-primary btn-sm" name="conclusion" value="CONFIRMED" type="submit">Confirm</button></div>
        </form></details></c:if>
    </div></c:forEach>
    <c:if test="${view.canRecord}"><form class="inline-form" method="post" action="${ctx}/diagnosis/cause">
        <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${r.id}">
        <select name="causeId" aria-label="Cause"><option value="">Choose a cause…</option><c:forEach items="${causes}" var="cause"><option value="${cause.id}"><c:out value="${cause.name}"/></option></c:forEach></select>
        <input name="newCause" aria-label="New cause" maxlength="150" placeholder="or type a new one">
        <button class="btn btn-outline btn-sm" type="submit">Add cause</button></form></c:if>
</section>
<section class="card">
    <div class="card-head"><h2>3. Repairs tried</h2></div>
    <c:if test="${empty view.attempts}"><div class="empty">No repair recorded yet.</div></c:if>
    <c:forEach items="${view.attempts}" var="row"><div class="hypothesis">
        <div><a href="${ctx}/knowledge/solution?id=${row.attempt.solution.id}"><strong><c:out value="${row.attempt.solution.title}"/></strong></a> <span class="badge">${row.attempt.immediateResult.label}</span></div>
        <p class="muted"><c:out value="${row.attempt.checkPerformed}"/></p>
        <small><strong><c:out value="${row.state}"/></strong></small>
        <c:if test="${view.canRecord && empty row.attempt.observationEndsOn}"><form method="post" action="${ctx}/diagnosis/remove-attempt" data-confirm="Remove this repair?">
            <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${r.id}"><input type="hidden" name="attemptId" value="${row.attempt.id}">
            <button class="btn btn-outline btn-sm" type="submit">Remove</button></form></c:if>
    </div></c:forEach>
    <c:if test="${view.canRecord}">
    <form method="post" action="${ctx}/diagnosis/attempt">
        <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${r.id}">
        <h3 class="group-title">Record a repair</h3>
        <div class="form-group"><label for="solutionId">Solution used</label><select id="solutionId" name="solutionId"><option value="">New solution (describe it below)</option>
            <c:forEach items="${view.usableSolutions}" var="u"><option value="${u.id}" ${formValues.solutionId == u.id.toString() ? 'selected' : ''}><c:out value="${u.title}"/> — <c:out value="${u.cause.name}"/>${u.status == 'DRAFT' ? ' (draft)' : ''}</option></c:forEach></select></div>
        <details ${empty view.usableSolutions || not empty formValues.newTitle ? 'open' : ''}><summary>Describe a new solution</summary>
            <div class="form-group"><label for="attemptCause">Cause it treats</label><select id="attemptCause" name="causeId"><option value="">Select…</option>
                <c:forEach items="${causes}" var="cause"><option value="${cause.id}" ${formValues.causeId == cause.id.toString() ? 'selected' : ''}><c:out value="${cause.name}"/></option></c:forEach></select></div>
            <div class="form-group"><label for="newTitle">Title</label><input id="newTitle" name="newTitle" maxlength="200" value="<c:out value='${formValues.newTitle}'/>"></div>
            <div class="form-group"><label for="newSteps">Steps</label><textarea id="newSteps" name="newSteps" rows="4" maxlength="10000"><c:out value="${formValues.newSteps}"/></textarea></div>
        </details>
        <div class="form-group"><label for="result">Immediate result *</label><select id="result" name="result" required><option value="">Select…</option>
            <c:forEach items="${results}" var="x"><option value="${x}" ${formValues.result == x.toString() ? 'selected' : ''}>${x.label}</option></c:forEach></select></div>
        <div class="form-group"><label for="attemptCheck">How did you check it? *</label><input id="attemptCheck" name="checkPerformed" required maxlength="500" placeholder="Pressure held at 7 bar for 30 minutes"></div>
        <div class="form-actions"><button class="btn btn-primary" type="submit">Record repair</button></div>
    </form></c:if>
</section>
</div>
<section class="card">
    <div class="card-head"><h2>Similar past cases</h2></div>
    <c:if test="${empty view.similarCases}"><div class="empty">${view.anythingObserved ? 'No similar solved case on this type of equipment.' : 'Record the symptoms to find similar cases.'}</div></c:if>
    <c:if test="${not empty view.similarCases}"><div class="table-wrap"><table class="table"><thead><tr><th>Case</th><th>Shared symptoms</th><th>Confirmed cause</th><th>Repairs and results</th></tr></thead><tbody>
        <c:forEach items="${view.similarCases}" var="sc"><tr>
            <td><strong><c:out value="${sc.request.title}"/></strong><br><small class="muted"><c:out value="${sc.request.equipment.name}"/>${sc.sameMachine ? ' (same machine)' : ''} · ${sc.request.createdAtText}</small></td>
            <td>${sc.similarityPercent}%</td><td><c:out value="${sc.causes}"/></td>
            <td><c:forEach items="${sc.attempts}" var="row"><div><a href="${ctx}/knowledge/solution?id=${row.attempt.solution.id}"><c:out value="${row.attempt.solution.title}"/></a>: <c:out value="${row.state}"/></div></c:forEach></td></tr></c:forEach>
    </tbody></table></div></c:if>
</section>
<%@ include file="/WEB-INF/views/_footer.jspf" %>
