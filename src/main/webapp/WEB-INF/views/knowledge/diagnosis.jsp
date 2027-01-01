<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ include file="/WEB-INF/views/_header.jspf" %>
<c:set var="r" value="${view.request}"/>
<a class="back-link" href="${ctx}/requests/view?id=${r.id}"><svg class="icon icon-sm" aria-hidden="true"><use href="#i-left"/></svg>${tr.of('Request #{0}', r.id)}</a>
<section class="card">
    <div class="card-head"><h2><c:out value="${tr.written(r.title)}"/></h2><span class="badge st-${r.status}">${tr[r.status.label]}</span></div>
    <c:set var="machine" value="${r.equipment}"/><%@ include file="/WEB-INF/views/_machine.jspf" %>
    <p class="pre"><c:out value="${tr.written(r.description)}"/></p>
    <c:if test="${empty view.type}"><div class="alert alert-error">${tr['This equipment has no type, so nothing can be learned or suggested. Ask an administrator to set its type.']}</div></c:if>
    <c:if test="${view.canObserve && !view.canRecord}"><div class="alert alert-success">${tr['You can record symptoms now. Start the intervention to confirm causes and record repairs.']}</div></c:if>
</section>
<div class="grid-2">
<div>
<section class="card">
    <div class="card-head"><h2>${tr['1. Symptoms']}</h2></div>
    <c:choose><c:when test="${view.canObserve}">
    <p class="muted">${tr['“Not checked” is different from “absent”: only mark what you verified.']}</p>
    <form method="post" action="${ctx}/diagnosis/symptoms">
        <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${r.id}">
        <c:forEach items="${view.symptoms}" var="row"><c:if test="${row.usual}"><%@ include file="/WEB-INF/views/knowledge/_symptom.jspf" %></c:if></c:forEach>
        <c:if test="${view.otherSymptoms}"><details class="why"><summary>${tr['Other symptoms']}</summary>
            <c:forEach items="${view.symptoms}" var="row"><c:if test="${!row.usual}"><%@ include file="/WEB-INF/views/knowledge/_symptom.jspf" %></c:if></c:forEach></details></c:if>
        <div class="form-actions"><button class="btn btn-primary" type="submit">${tr['Save symptoms']}</button></div>
    </form>
    </c:when><c:otherwise>
        <c:if test="${!view.anythingObserved}"><div class="empty">${tr['No symptom recorded.']}</div></c:if>
        <ul class="kv"><c:forEach items="${view.symptoms}" var="row"><c:if test="${row.state != 'unchecked'}"><li><span><c:out value="${tr[row.symptom.name]}"/></span><span class="badge sy-${row.state}">${row.state == 'present' ? tr['Present'] : tr['Absent']}</span></li></c:if></c:forEach></ul>
    </c:otherwise></c:choose>
</section>
<section class="card">
    <div class="card-head"><h2>${tr['2. Causes']}</h2></div>
    <c:if test="${empty view.hypotheses}"><div class="empty">${tr['No cause recorded yet.']}</div></c:if>
    <c:forEach items="${view.hypotheses}" var="h"><div class="hypothesis">
        <div><strong><c:out value="${tr[h.cause.name]}"/></strong> <span class="badge hy-${h.status}">${tr[h.status.label]}</span><c:if test="${h.primaryCause}"> <span class="badge">${tr['Main cause']}</span></c:if></div>
        <c:if test="${not empty h.checkPerformed}"><p class="muted"><c:out value="${tr.written(h.checkPerformed)}"/></p></c:if>
        <c:if test="${view.canRecord}"><details ${h.status == 'SUSPECTED' ? 'open' : ''}><summary>${h.status == 'SUSPECTED' ? tr['Check this cause'] : tr['Change it']}</summary>
        <form method="post" action="${ctx}/diagnosis/conclude">
            <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${r.id}"><input type="hidden" name="hypothesisId" value="${h.id}">
            <div class="form-group"><label for="check-${h.id}">${tr['Check you performed']} *</label><input id="check-${h.id}" name="checkPerformed" required maxlength="500" placeholder="${tr['What you tested and what it showed']}"></div>
            <label class="check"><input type="checkbox" name="primary" value="1" ${h.primaryCause ? 'checked' : ''}> ${tr['Main cause']}</label>
            <div class="form-actions"><button class="btn btn-outline btn-sm" name="conclusion" value="RULED_OUT" type="submit">${tr['Rule out']}</button>
                <button class="btn btn-primary btn-sm" name="conclusion" value="CONFIRMED" type="submit">${tr['Confirm']}</button></div>
        </form></details></c:if>
    </div></c:forEach>
    <c:if test="${view.canRecord}"><form class="inline-form" method="post" action="${ctx}/diagnosis/cause">
        <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${r.id}">
        <select name="causeId" aria-label="${tr['Cause']}"><option value="">${tr['Choose a cause…']}</option><c:forEach items="${causes}" var="cause"><option value="${cause.id}"><c:out value="${tr[cause.name]}"/></option></c:forEach></select>
        <input name="newCause" aria-label="${tr['New cause']}" maxlength="150" placeholder="${tr['or type a new one']}">
        <button class="btn btn-outline btn-sm" type="submit">${tr['Add cause']}</button></form></c:if>
</section>
<section class="card">
    <div class="card-head"><h2>${tr['3. Repairs tried']}</h2></div>
    <c:if test="${empty view.attempts}"><div class="empty">${tr['No repair recorded yet.']}</div></c:if>
    <c:forEach items="${view.attempts}" var="row"><div class="hypothesis">
        <div><a href="${ctx}/knowledge/solution?id=${row.attempt.solution.id}"><strong><c:out value="${tr[row.attempt.solution.title]}"/></strong></a> <span class="badge">${tr[row.attempt.immediateResult.label]}</span></div>
        <p class="muted"><c:out value="${tr.written(row.attempt.checkPerformed)}"/></p>
        <small><strong><c:out value="${said[row.state]}"/></strong></small>
        <c:if test="${view.canRecord && empty row.attempt.observationEndsOn}"><form method="post" action="${ctx}/diagnosis/remove-attempt" data-confirm="${tr['Remove this repair?']}">
            <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${r.id}"><input type="hidden" name="attemptId" value="${row.attempt.id}">
            <button class="btn btn-outline btn-sm" type="submit">${tr['Remove']}</button></form></c:if>
    </div></c:forEach>
    <c:if test="${view.canRecord}">
    <form method="post" action="${ctx}/diagnosis/attempt">
        <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${r.id}">
        <h3 class="group-title">${tr['Record a repair']}</h3>
        <div class="form-group"><label for="solutionId">${tr['Solution used']}</label><select id="solutionId" name="solutionId"><option value="">${tr['New solution (describe it below)']}</option>
            <c:forEach items="${view.usableSolutions}" var="u"><option value="${u.id}" ${formValues.solutionId == u.id.toString() ? 'selected' : ''}><c:out value="${tr[u.title]}"/> — <c:out value="${tr[u.cause.name]}"/>${u.status == 'DRAFT' ? tr[' (draft)'] : ''}</option></c:forEach></select></div>
        <details ${empty view.usableSolutions || not empty formValues.newTitle ? 'open' : ''}><summary>${tr['Describe a new solution']}</summary>
            <div class="form-group"><label for="attemptCause">${tr['Cause it treats']}</label><select id="attemptCause" name="causeId"><option value="">${tr['Select…']}</option>
                <c:forEach items="${causes}" var="cause"><option value="${cause.id}" ${formValues.causeId == cause.id.toString() ? 'selected' : ''}><c:out value="${tr[cause.name]}"/></option></c:forEach></select></div>
            <div class="form-group"><label for="newTitle">${tr['Title']}</label><input id="newTitle" name="newTitle" maxlength="200" value="<c:out value='${formValues.newTitle}'/>"></div>
            <div class="form-group"><label for="newSteps">${tr['Steps']}</label><textarea id="newSteps" name="newSteps" rows="4" maxlength="10000"><c:out value="${formValues.newSteps}"/></textarea></div>
        </details>
        <div class="form-group"><label for="result">${tr['Immediate result']} *</label><select id="result" name="result" required><option value="">${tr['Select…']}</option>
            <c:forEach items="${results}" var="x"><option value="${x}" ${formValues.result == x.toString() ? 'selected' : ''}>${tr[x.label]}</option></c:forEach></select></div>
        <div class="form-group"><label for="attemptCheck">${tr['How did you check it?']} *</label><input id="attemptCheck" name="checkPerformed" required maxlength="500" placeholder="${tr['Pressure held at 7 bar for 30 minutes']}"></div>
        <div class="form-actions"><button class="btn btn-primary" type="submit">${tr['Record repair']}</button></div>
    </form></c:if>
</section>
</div>
<div>
<section class="card">
    <div class="card-head"><h2>${tr['Suggested causes']}</h2></div>
    <c:choose>
    <c:when test="${empty view.type}"><div class="empty">${tr['Not available without an equipment type.']}</div></c:when>
    <c:when test="${!view.enoughCases}"><div class="empty">${tr.of('Only {0} comparable solved {1}; at least {2} are needed to rank causes. Use the similar cases below.', view.caseCount, view.caseCount == 1 ? tr['case'] : tr['cases'], view.minimumCases)}</div></c:when>
    <c:when test="${!view.anythingObserved}"><div class="empty">${tr['Record the symptoms to see possible causes.']}</div></c:when>
    <c:otherwise>
        <p class="muted">${tr.of('Learned from {0} solved cases. Several causes can be true at once, so these are not shares of 100%.', view.caseCount)}<c:if test="${view.earlyEstimate}"> ${tr['With fewer than 50 cases, the ranking is a hint: always confirm by a check.']}</c:if></p>
        <c:if test="${not empty view.nextCheck}"><div class="alert alert-success"><strong>${tr['Next useful check.']}</strong> <c:out value="${view.nextCheck}"/></div></c:if>
        <ol class="suggestions"><c:forEach items="${view.suggestions}" var="g"><li>
            <div><strong><c:out value="${tr[g.cause.name]}"/></strong> <span class="badge band-${g.score.band}">${tr[g.score.band]}</span></div>
            <small class="muted">${tr.of('Confirmed in {0} of {1} past cases', g.score.casesWithCause, g.score.cases)}</small>
            <c:forEach items="${g.solutions}" var="rated" end="0"><div class="suggested-fix">${tr['Best supported fix:']} <a href="${ctx}/knowledge/solution?id=${rated.solution.id}"><c:out value="${tr[rated.solution.title]}"/></a>
                <%@ include file="/WEB-INF/views/knowledge/_reliability.jspf" %></div></c:forEach>
            <details class="why"><summary>${tr['Why?']}</summary>
                <c:if test="${not empty g.reasonsFor}"><p><strong>${tr['For:']}</strong> <c:forEach items="${g.reasonsFor}" var="x" varStatus="st"><c:out value="${x}"/>${st.last ? '' : ', '}</c:forEach></p></c:if>
                <c:if test="${not empty g.reasonsAgainst}"><p><strong>${tr['Against:']}</strong> <c:forEach items="${g.reasonsAgainst}" var="x" varStatus="st"><c:out value="${x}"/>${st.last ? '' : ', '}</c:forEach></p></c:if>
                <p>${tr.of('Model score {0}%. It compares past cases with and without this cause; it is an estimate, not a measured frequency.', g.score.percent)}</p>
            </details></li></c:forEach></ol>
    </c:otherwise></c:choose>
</section>
</div>
</div>
<section class="card">
    <div class="card-head"><h2>${tr['Similar past cases']}</h2></div>
    <c:if test="${empty view.similarCases}"><div class="empty">${view.anythingObserved ? tr['No similar solved case on this type of equipment.'] : tr['Record the symptoms to find similar cases.']}</div></c:if>
    <c:if test="${not empty view.similarCases}"><div class="table-wrap"><table class="table"><thead><tr><th>${tr['Case']}</th><th>${tr['Shared symptoms']}</th><th>${tr['Confirmed cause']}</th><th>${tr['Repairs and results']}</th></tr></thead><tbody>
        <c:forEach items="${view.similarCases}" var="sc"><tr>
            <td><strong><c:out value="${tr.written(sc.request.title)}"/></strong><br><small class="muted"><c:out value="${sc.request.equipment.name}"/>${sc.sameMachine ? tr[' (same machine)'] : ''} · ${sc.request.createdAtText}</small></td>
            <td>${sc.similarityPercent}${tr['%']}</td><td><c:out value="${sc.causes}"/></td>
            <td><c:forEach items="${sc.attempts}" var="row"><div><a href="${ctx}/knowledge/solution?id=${row.attempt.solution.id}"><c:out value="${tr[row.attempt.solution.title]}"/></a>${tr[':']} <c:out value="${said[row.state]}"/></div></c:forEach></td></tr></c:forEach>
    </tbody></table></div></c:if>
</section>
<%@ include file="/WEB-INF/views/_footer.jspf" %>
