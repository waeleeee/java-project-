<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ include file="/WEB-INF/views/_header.jspf" %>
<div class="page-head">
    <form class="filters" method="get" action="${ctx}/equipment">
        <input name="q" type="search" aria-label="Search" placeholder="Search name, serial, location" value="<c:out value='${q}'/>">
        <select name="status" aria-label="Status"><option value="">All statuses</option>
            <c:forEach items="${equipmentStatuses}" var="s"><option value="${s}" ${statusFilter == s ? 'selected' : ''}>${s.label}</option></c:forEach>
        </select>
        <button class="btn btn-outline" type="submit">Filter</button>
    </form>
    <c:if test="${roleName == 'ADMIN'}"><a class="btn btn-primary" href="${ctx}/equipment/create"><svg class="icon icon-sm" aria-hidden="true"><use href="#i-plus"/></svg>Add equipment</a></c:if>
</div>
<section class="card">
<c:choose><c:when test="${empty items}"><div class="empty">No equipment found.</div></c:when>
<c:otherwise>
<div class="table-wrap"><table class="table">
    <thead><tr><th>Name</th><th>Serial</th><th>Location</th><th>Status</th><th></th></tr></thead>
    <tbody>
    <c:forEach items="${items}" var="e">
        <tr><td><a href="${ctx}/equipment/view?id=${e.id}"><c:out value="${e.name}"/></a></td>
            <td><c:out value="${e.serialNumber}"/></td><td><c:out value="${e.location}"/></td>
            <td><span class="badge eq-${e.status}">${e.status.label}</span></td>
            <td class="actions">
                <a class="btn btn-outline btn-sm" href="${ctx}/equipment/view?id=${e.id}">Details</a>
                <c:if test="${roleName == 'ADMIN'}">
                    <a class="btn btn-outline btn-sm" href="${ctx}/equipment/edit?id=${e.id}">Edit</a>
                    <form method="post" action="${ctx}/equipment/delete" data-confirm="Delete this equipment permanently?">
                        <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${e.id}">
                        <button class="btn btn-danger btn-sm" type="submit">Delete</button></form>
                </c:if></td></tr>
    </c:forEach>
    </tbody>
</table></div>
</c:otherwise></c:choose>
<%@ include file="/WEB-INF/views/_pagination.jspf" %>
</section>
<%@ include file="/WEB-INF/views/_footer.jspf" %>
