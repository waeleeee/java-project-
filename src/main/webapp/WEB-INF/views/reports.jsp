<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ include file="/WEB-INF/views/_header.jspf" %>
<c:set var="totS" value="0"/><c:forEach items="${byStatus}" var="e"><c:set var="totS" value="${totS + e.value}"/></c:forEach>
<c:set var="totP" value="0"/><c:forEach items="${byPriority}" var="e"><c:set var="totP" value="${totP + e.value}"/></c:forEach>
<div class="grid-2">
<section class="card"><div class="card-head"><h2>Requests by status</h2></div>
    <ul class="bars"><c:forEach items="${byStatus}" var="e">
        <li><span class="badge st-${e.key}">${e.key}</span><div class="bar"><span style="width:${totS == 0 ? 0 : e.value * 100 / totS}%"></span></div><strong>${e.value}</strong></li>
    </c:forEach></ul></section>
<section class="card"><div class="card-head"><h2>Requests by priority</h2></div>
    <ul class="bars"><c:forEach items="${byPriority}" var="e">
        <li><span class="badge pr-${e.key}">${e.key}</span><div class="bar"><span style="width:${totP == 0 ? 0 : e.value * 100 / totP}%"></span></div><strong>${e.value}</strong></li>
    </c:forEach></ul></section>
</div>
<section class="card"><div class="card-head"><h2>Technician workload</h2></div>
    <c:if test="${empty workload}"><div class="empty">No technicians.</div></c:if>
    <c:if test="${not empty workload}"><div class="table-wrap"><table class="table"><thead><tr><th>Technician</th><th>Open</th><th>Completed</th></tr></thead><tbody>
        <c:forEach items="${workload}" var="w"><tr><td><c:out value="${w.technician.fullName}"/></td><td>${w.open}</td><td>${w.completed}</td></tr></c:forEach>
    </tbody></table></div></c:if></section>
<section class="card"><div class="card-head"><h2>Completed interventions</h2></div>
    <c:if test="${empty completed}"><div class="empty">No completed interventions yet.</div></c:if>
    <c:if test="${not empty completed}"><div class="table-wrap"><table class="table"><thead><tr><th>Request</th><th>Equipment</th><th>Technician</th><th>Completed</th><th>Work performed</th></tr></thead><tbody>
        <c:forEach items="${completed}" var="i"><tr><td><a href="${ctx}/interventions/view?id=${i.id}"><c:out value="${i.maintenanceRequest.title}"/></a></td>
            <td><c:out value="${i.maintenanceRequest.equipment.name}"/></td><td><c:out value="${i.technician.fullName}"/></td>
            <td>${i.completionDateText}</td><td><c:out value="${i.workPerformed}"/></td></tr></c:forEach>
    </tbody></table></div></c:if></section>
<section class="card"><div class="card-head"><h2>Equipment maintenance history</h2></div>
    <form class="filters" method="get" action="${ctx}/reports">
        <select name="equipmentId" onchange="this.form.submit()"><option value="">Select equipment…</option>
            <c:forEach items="${equipmentList}" var="e"><option value="${e.id}" ${selectedEquipment.id == e.id ? 'selected' : ''}><c:out value="${e.name}"/></option></c:forEach></select>
        <noscript><button class="btn btn-outline" type="submit">Show</button></noscript>
    </form>
    <c:if test="${not empty selectedEquipment}">
        <c:if test="${empty history}"><div class="empty">No history for this equipment.</div></c:if>
        <ul class="timeline"><c:forEach items="${history}" var="h"><li><strong><c:out value="${h.action}"/></strong>
            <small class="muted">${h.changedAtText}</small><br><span class="muted"><c:out value="${h.details}"/></span></li></c:forEach></ul>
    </c:if></section>
<%@ include file="/WEB-INF/views/_footer.jspf" %>
