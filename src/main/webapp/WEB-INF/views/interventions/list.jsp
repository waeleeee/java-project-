<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ include file="/WEB-INF/views/_header.jspf" %>
<div class="page-head">
    <form class="filters" method="get" action="${ctx}/interventions">
        <select name="status" aria-label="${tr['Status']}"><option value="">${tr['All statuses']}</option>
            <c:forEach items="${statuses}" var="s"><option value="${s}" ${statusFilter == s ? 'selected' : ''}>${tr[s.label]}</option></c:forEach></select>
        <button class="btn btn-outline" type="submit">${tr['Filter']}</button>
    </form>
</div>
<section class="card">
<c:choose><c:when test="${empty items}"><div class="empty">${tr['No interventions found.']}</div></c:when>
<c:otherwise>
<div class="table-wrap"><table class="table">
    <thead><tr><th>#</th><th>${tr['Request']}</th><th>${tr['Equipment']}</th><th>${tr['Technician']}</th><th>${tr['Scheduled']}</th><th>${tr['Progress']}</th><th>${tr['Status']}</th></tr></thead>
    <tbody>
    <c:forEach items="${items}" var="i">
        <tr><td>${i.id}</td>
            <td><a href="${ctx}/interventions/view?id=${i.id}"><c:out value="${tr.written(i.maintenanceRequest.title)}"/></a></td>
            <td><span class="machine-cell"><img class="thumb" src="${ctx}${i.maintenanceRequest.equipment.thumbnailPath}" alt="" loading="lazy"><c:out value="${i.maintenanceRequest.equipment.name}"/></span></td>
            <td><c:out value="${i.technician.fullName}"/></td><td class="when">${i.scheduledDateText}</td>
            <td><div class="with-value"><div class="bar"><span style="width:${i.progressPercent}%"></span></div>${i.progressPercent}${tr['%']}</div></td>
            <td><span class="badge st-${i.status}">${tr[i.status.label]}</span></td></tr>
    </c:forEach>
    </tbody>
</table></div>
</c:otherwise></c:choose>
<%@ include file="/WEB-INF/views/_pagination.jspf" %>
</section>
<%@ include file="/WEB-INF/views/_footer.jspf" %>
