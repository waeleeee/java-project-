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
<c:if test="${empty items}"><section class="card"><div class="empty">No equipment found.</div></section></c:if>
<ul class="machines">
    <c:forEach items="${items}" var="e"><li class="machine">
        <a class="machine-link" href="${ctx}/equipment/view?id=${e.id}">
            <img src="${ctx}${e.picturePath}" alt="" loading="lazy">
            <strong><c:out value="${e.name}"/></strong>
            <span><c:out value="${e.location}" default="No location"/></span>
            <span><c:out value="${e.serialNumber}" default="No serial number"/></span></a>
        <div class="machine-foot"><span class="badge eq-${e.status}">${e.status.label}</span>
        <c:if test="${roleName == 'ADMIN'}"><span>
            <a class="link-btn" href="${ctx}/equipment/edit?id=${e.id}" aria-label="Edit <c:out value='${e.name}'/>">Edit</a>
            <form method="post" action="${ctx}/equipment/delete" data-confirm="Delete this equipment permanently?">
                <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${e.id}">
                <button class="link-btn" type="submit" aria-label="Delete <c:out value='${e.name}'/>">Delete</button></form></span></c:if></div>
    </li></c:forEach>
</ul>
<%@ include file="/WEB-INF/views/_pagination.jspf" %>
<%@ include file="/WEB-INF/views/_footer.jspf" %>
