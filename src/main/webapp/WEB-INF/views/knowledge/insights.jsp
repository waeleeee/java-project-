<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ include file="/WEB-INF/views/_header.jspf" %>
<c:set var="tab" value="insights"/><%@ include file="/WEB-INF/views/knowledge/_tabs.jspf" %>
<section class="stats">
    <div class="stat"><div class="stat-value">${insights.validated}</div><div class="stat-label">Validated repairs</div></div>
    <div class="stat"><div class="stat-value">${insights.unconfirmed}</div><div class="stat-label">Unconfirmed repairs</div></div>
    <div class="stat"><div class="stat-value">${insights.disputed}</div><div class="stat-label">Disputed repairs</div></div>
    <div class="stat"><div class="stat-value">${insights.published}</div><div class="stat-label">Published solutions</div></div>
</section>
<section class="card">
    <div class="card-head"><h2>Faults that come back</h2></div>
    <p class="muted">Share of repairs followed by the same fault within 90 days. Repairs less than 90 days old are left out: they have not had time to fail.</p>
    <c:choose><c:when test="${empty insights.recurringFaults}"><div class="empty">No repair is old enough yet.</div></c:when>
    <c:otherwise><div class="table-wrap"><table class="table"><thead><tr><th>Cause</th><th>Equipment type</th><th>Came back</th><th>Rate</th></tr></thead><tbody>
        <c:forEach items="${insights.recurringFaults}" var="f"><tr><td><c:out value="${f.cause}"/></td><td><c:out value="${f.equipmentType}"/></td>
            <td>${f.returned} of ${f.repairs}</td><td>${f.percent}%<c:if test="${f.repairs < 5}"> <small class="muted">few repairs</small></c:if></td></tr></c:forEach>
    </tbody></table></div></c:otherwise></c:choose>
</section>
<div class="grid-2">
<section class="card">
    <div class="card-head"><h2>Conflicting results</h2></div>
    <p class="muted">Solutions that often work and often fail. Something probably differs between these repairs.</p>
    <c:if test="${empty insights.conflicts}"><div class="empty">No conflicting solution.</div></c:if>
    <ul class="kv"><c:forEach items="${insights.conflicts}" var="k"><li><a href="${ctx}/knowledge/solution?id=${k.solution.id}"><c:out value="${k.solution.title}"/></a><span>${k.full} full · ${k.failed + k.returned} failed</span></li></c:forEach></ul>
</section>
<section class="card">
    <div class="card-head"><h2>Knowledge held by one person</h2></div>
    <p class="muted">Every repair with these solutions was done by the same technician. Share the know-how before it is lost.</p>
    <c:if test="${empty insights.singleHolder}"><div class="empty">No solution depends on one technician.</div></c:if>
    <ul class="kv"><c:forEach items="${insights.singleHolder}" var="k"><li><a href="${ctx}/knowledge/solution?id=${k.solution.id}"><c:out value="${k.solution.title}"/></a><span>${k.repairs} repairs</span></li></c:forEach></ul>
</section>
</div>
<section class="card">
    <div class="card-head"><h2>Causes without a published solution</h2></div>
    <c:if test="${empty insights.uncovered}"><div class="empty">Every confirmed cause has a published solution.</div></c:if>
    <ul class="kv"><c:forEach items="${insights.uncovered}" var="u"><li><span><c:out value="${u.cause}"/> <span class="muted">· <c:out value="${u.equipmentType}"/></span></span><span>confirmed ${u.repairs} times</span></li></c:forEach></ul>
</section>
<%@ include file="/WEB-INF/views/_footer.jspf" %>
