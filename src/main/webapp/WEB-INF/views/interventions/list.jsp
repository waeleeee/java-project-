<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ include file="/WEB-INF/views/_header.jspf" %>
<div class="page-head">
    <form class="filters" method="get" action="${ctx}/interventions">
        <select name="status"><option value="">All statuses</option>
            <c:forEach items="${statuses}" var="s"><option value="${s}" ${statusFilter == s ? 'selected' : ''}>${s}</option></c:forEach></select>
        <button class="btn btn-outline" type="submit">Filter</button>
    </form>
</div>
<section class="card">
<c:choose><c:when test="${empty items}"><div class="empty">No interventions found.</div></c:when>
<c:otherwise>
<div class="table-wrap"><table class="table">
    <thead><tr><th>#</th><th>Request</th><th>Equipment</th><th>Technician</th><th>Scheduled</th><th>Progress</th><th>Status</th></tr></thead>
    <tbody>
    <c:forEach items="${items}" var="i">
        <tr><td>${i.id}</td>
            <td><a href="${ctx}/interventions/view?id=${i.id}"><c:out value="${i.maintenanceRequest.title}"/></a></td>
            <td><c:out value="${i.maintenanceRequest.equipment.name}"/></td>
            <td><c:out value="${i.technician.fullName}"/></td><td>${i.scheduledDateText}</td>
            <td><div class="bar"><span style="width:${i.progressPercent}%"></span></div></td>
            <td><span class="badge st-${i.status}">${i.status}</span></td></tr>
    </c:forEach>
    </tbody>
</table></div>
</c:otherwise></c:choose>
<%@ include file="/WEB-INF/views/_pagination.jspf" %>
</section>
<%@ include file="/WEB-INF/views/_footer.jspf" %>
