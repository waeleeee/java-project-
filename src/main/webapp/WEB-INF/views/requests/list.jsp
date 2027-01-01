<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ include file="/WEB-INF/views/_header.jspf" %>
<div class="page-head">
    <form class="filters" method="get" action="${ctx}/requests">
        <input name="q" type="search" aria-label="Search" placeholder="Search title or equipment" value="<c:out value='${q}'/>">
        <select name="status" aria-label="Status"><option value="">All statuses</option>
            <c:forEach items="${statuses}" var="s"><option value="${s}" ${statusFilter == s ? 'selected' : ''}>${s.label}</option></c:forEach></select>
        <select name="priority" aria-label="Priority"><option value="">All priorities</option>
            <c:forEach items="${priorities}" var="p"><option value="${p}" ${priorityFilter == p ? 'selected' : ''}>${p.label}</option></c:forEach></select>
        <button class="btn btn-outline" type="submit">Filter</button>
    </form>
    <a class="btn btn-primary" href="${ctx}/requests/create"><svg class="icon icon-sm" aria-hidden="true"><use href="#i-plus"/></svg>New request</a>
</div>
<section class="card">
<c:choose><c:when test="${empty items}"><div class="empty">No maintenance requests found.</div></c:when>
<c:otherwise>
<div class="table-wrap"><table class="table">
    <thead><tr><th>#</th><th>Title</th><th>Equipment</th><th>Requester</th><th>Priority</th><th>Status</th><th>SLA due</th><th>Created</th></tr></thead>
    <tbody>
    <c:forEach items="${items}" var="r">
        <tr><td>${r.id}</td><td><a href="${ctx}/requests/view?id=${r.id}"><c:out value="${r.title}"/></a></td>
            <td><span class="machine-cell"><img class="thumb" src="${ctx}${r.equipment.thumbnailPath}" alt="" loading="lazy"><c:out value="${r.equipment.name}"/></span></td><td><c:out value="${r.requester.fullName}"/></td>
            <td><span class="badge pr-${r.priority}">${r.priority.label}</span></td>
            <td><span class="badge st-${r.status}">${r.status.label}</span></td>
            <td class="when">${r.slaDueAtText}<c:if test="${r.slaOverdue}"> <span class="badge sla-overdue">Overdue</span></c:if></td>
            <td class="when">${r.createdAtText}</td></tr>
    </c:forEach>
    </tbody>
</table></div>
</c:otherwise></c:choose>
<%@ include file="/WEB-INF/views/_pagination.jspf" %>
</section>
<%@ include file="/WEB-INF/views/_footer.jspf" %>
