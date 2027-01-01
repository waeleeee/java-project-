<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ include file="/WEB-INF/views/_header.jspf" %>
<c:set var="tab" value="insights"/><%@ include file="/WEB-INF/views/knowledge/_tabs.jspf" %>
<section class="stats">
    <div class="stat"><div class="stat-value">${insights.validated}</div><div class="stat-label">${tr['Validated repairs']}</div></div>
    <div class="stat"><div class="stat-value">${insights.unconfirmed}</div><div class="stat-label">${tr['Unconfirmed repairs']}</div></div>
    <div class="stat"><div class="stat-value">${insights.disputed}</div><div class="stat-label">${tr['Disputed repairs']}</div></div>
    <div class="stat"><div class="stat-value">${insights.published}</div><div class="stat-label">${tr['Published solutions']}</div></div>
</section>
<section class="card">
    <div class="card-head"><h2>${tr['Faults that come back']}</h2></div>
    <p class="muted">${tr['Share of repairs followed by the same fault within 90 days. Repairs less than 90 days old are left out: they have not had time to fail.']}</p>
    <c:choose><c:when test="${empty insights.recurringFaults}"><div class="empty">${tr['No repair is old enough yet.']}</div></c:when>
    <c:otherwise><div class="table-wrap"><table class="table"><thead><tr><th>${tr['Cause']}</th><th>${tr['Equipment type']}</th><th>${tr['Came back']}</th><th>${tr['Rate']}</th></tr></thead><tbody>
        <c:forEach items="${insights.recurringFaults}" var="f"><tr><td><c:out value="${tr[f.cause]}"/></td><td><c:out value="${tr[f.equipmentType]}"/></td>
            <td>${tr.of('{0} of {1}', f.returned, f.repairs)}</td><td>${f.percent}${tr['%']}<c:if test="${f.repairs < 5}"> <small class="muted">${tr['few repairs']}</small></c:if></td></tr></c:forEach>
    </tbody></table></div></c:otherwise></c:choose>
</section>
<div class="grid-2">
<section class="card">
    <div class="card-head"><h2>${tr['Conflicting results']}</h2></div>
    <p class="muted">${tr['Solutions that often work and often fail. Something probably differs between these repairs.']}</p>
    <c:if test="${empty insights.conflicts}"><div class="empty">${tr['No conflicting solution.']}</div></c:if>
    <ul class="kv"><c:forEach items="${insights.conflicts}" var="k"><li><a href="${ctx}/knowledge/solution?id=${k.solution.id}"><c:out value="${tr[k.solution.title]}"/></a><span>${tr.of('{0} full · {1} failed', k.full, k.failed + k.returned)}</span></li></c:forEach></ul>
</section>
<section class="card">
    <div class="card-head"><h2>${tr['Knowledge held by one person']}</h2></div>
    <p class="muted">${tr['Every repair with these solutions was done by the same technician. Share the know-how before it is lost.']}</p>
    <c:if test="${empty insights.singleHolder}"><div class="empty">${tr['No solution depends on one technician.']}</div></c:if>
    <ul class="kv"><c:forEach items="${insights.singleHolder}" var="k"><li><a href="${ctx}/knowledge/solution?id=${k.solution.id}"><c:out value="${tr[k.solution.title]}"/></a><span>${tr.of('{0} repairs', k.repairs)}</span></li></c:forEach></ul>
</section>
</div>
<section class="card">
    <div class="card-head"><h2>${tr['Causes without a published solution']}</h2></div>
    <c:if test="${empty insights.uncovered}"><div class="empty">${tr['Every confirmed cause has a published solution.']}</div></c:if>
    <ul class="kv"><c:forEach items="${insights.uncovered}" var="u"><li><span><c:out value="${tr[u.cause]}"/> <span class="muted">· <c:out value="${tr[u.equipmentType]}"/></span></span><span>${tr.of('confirmed {0} times', u.repairs)}</span></li></c:forEach></ul>
</section>
<%@ include file="/WEB-INF/views/_footer.jspf" %>
