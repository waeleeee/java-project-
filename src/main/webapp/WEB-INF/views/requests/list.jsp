<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ include file="/WEB-INF/views/_header.jspf" %>
<div class="page-head">
    <form class="filters" method="get" action="${ctx}/requests">
        <input name="q" type="search" aria-label="${tr['Search']}" placeholder="${tr['Search title or equipment']}" value="<c:out value='${q}'/>">
        <select name="status" aria-label="${tr['Status']}"><option value="">${tr['All statuses']}</option>
            <c:forEach items="${statuses}" var="s"><option value="${s}" ${statusFilter == s ? 'selected' : ''}>${tr[s.label]}</option></c:forEach></select>
        <select name="priority" aria-label="${tr['Priority']}"><option value="">${tr['All priorities']}</option>
            <c:forEach items="${priorities}" var="p"><option value="${p}" ${priorityFilter == p ? 'selected' : ''}>${tr[p.label]}</option></c:forEach></select>
        <button class="btn btn-outline" type="submit">${tr['Filter']}</button>
    </form>
    <a class="btn btn-primary" href="${ctx}/requests/create"><svg class="icon icon-sm" aria-hidden="true"><use href="#i-plus"/></svg>${tr['New request']}</a>
</div>
<section class="card">
<c:choose><c:when test="${empty items}"><div class="empty">${tr['No maintenance requests found.']}</div></c:when>
<c:otherwise>
<div class="table-wrap"><table class="table">
    <thead><tr><th>#</th><th>${tr['Title']}</th><th>${tr['Equipment']}</th><th>${tr['Requester']}</th><th>${tr['Priority']}</th><th>${tr['Status']}</th><th>${tr['SLA due']}</th><th>${tr['Created']}</th></tr></thead>
    <tbody>
    <c:forEach items="${items}" var="r">
        <tr><td>${r.id}</td><td><a href="${ctx}/requests/view?id=${r.id}"><c:out value="${tr.written(r.title)}"/></a></td>
            <td><span class="machine-cell"><img class="thumb" src="${ctx}${r.equipment.thumbnailPath}" alt="" loading="lazy"><c:out value="${r.equipment.name}"/></span></td><td><c:out value="${r.requester.fullName}"/></td>
            <td><span class="badge pr-${r.priority}">${tr[r.priority.label]}</span></td>
            <td><span class="badge st-${r.status}">${tr[r.status.label]}</span></td>
            <td class="when">${r.slaDueAtText}<c:if test="${r.slaOverdue}"> <span class="badge sla-overdue">${tr['Overdue']}</span></c:if></td>
            <td class="when">${r.createdAtText}</td></tr>
    </c:forEach>
    </tbody>
</table></div>
</c:otherwise></c:choose>
<%@ include file="/WEB-INF/views/_pagination.jspf" %>
</section>
<%@ include file="/WEB-INF/views/_footer.jspf" %>
