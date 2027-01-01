<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ include file="/WEB-INF/views/_header.jspf" %>
<c:set var="tab" value="library"/><%@ include file="/WEB-INF/views/knowledge/_tabs.jspf" %>
<div class="page-head">
    <form class="filters" method="get" action="${ctx}/knowledge">
        <input name="q" aria-label="Search" placeholder="Search solution, cause or steps" value="<c:out value='${q}'/>">
        <select name="equipmentTypeId" aria-label="Equipment type"><option value="">All equipment types</option>
            <c:forEach items="${equipmentTypes}" var="t"><option value="${t.id}" ${typeFilter == t.id ? 'selected' : ''}><c:out value="${t.name}"/></option></c:forEach>
        </select>
        <select name="status" aria-label="Status"><option value="">All statuses</option>
            <c:forEach items="${statuses}" var="s"><option value="${s}" ${statusFilter == s ? 'selected' : ''}>${s.label}</option></c:forEach>
        </select>
        <button class="btn btn-outline" type="submit">Filter</button>
    </form>
    <a class="btn btn-primary" href="${ctx}/knowledge/new"><svg class="icon icon-sm" aria-hidden="true"><use href="#i-plus"/></svg>New solution</a>
</div>
<section class="card">
<c:choose><c:when test="${empty items}"><div class="empty">No solution matches. Solutions are added here or while recording a repair.</div></c:when>
<c:otherwise>
<ul class="solution-list">
    <c:forEach items="${items}" var="rated">
        <li>
            <div>
                <a class="solution-title" href="${ctx}/knowledge/solution?id=${rated.solution.id}"><c:out value="${rated.solution.title}"/></a>
                <c:if test="${rated.solution.status != 'PUBLISHED'}"><span class="badge ks-${rated.solution.status}">${rated.solution.status.label}</span></c:if>
                <div class="muted"><c:out value="${rated.solution.equipmentType.name}"/> · for “<c:out value="${rated.solution.cause.name}"/>”</div>
            </div>
            <%@ include file="/WEB-INF/views/knowledge/_reliability.jspf" %>
        </li>
    </c:forEach>
</ul>
</c:otherwise></c:choose>
<%@ include file="/WEB-INF/views/_pagination.jspf" %>
</section>
<%@ include file="/WEB-INF/views/_footer.jspf" %>
