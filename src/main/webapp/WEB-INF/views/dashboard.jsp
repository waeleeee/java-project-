<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ include file="/WEB-INF/views/_header.jspf" %>
<section class="welcome">
    <div class="welcome-copy">
        <span class="eyebrow">Maintenance operations</span>
        <h2>Good to see you, <c:out value="${fullName}"/>.</h2>
        <p>Stay ahead of service requests, interventions, and equipment health.</p>
    </div>
    <a class="btn btn-primary" href="${ctx}/requests/create"><span aria-hidden="true">+</span> Create request</a>
</section>
<c:if test="${not empty dashboard.todos}">
<section class="card">
    <div class="card-head"><h2>Needs your attention</h2></div>
    <ul class="kv"><c:forEach items="${dashboard.todos}" var="t"><li><span><c:out value="${t.text}"/></span><a class="btn btn-outline btn-sm" href="${ctx}${t.path}">Open</a></li></c:forEach></ul>
</section>
</c:if>
<div class="stats">
    <c:forEach items="${dashboard.cards}" var="c">
        <div class="stat"><div class="stat-value">${c.value}</div><div class="stat-label"><c:out value="${c.key}"/></div></div>
    </c:forEach>
</div>
<div class="grid-2">
    <section class="card">
        <div class="card-head"><h2>Recent requests</h2><a href="${ctx}/requests">View all</a></div>
        <c:choose>
            <c:when test="${empty dashboard.recentRequests}">
                <div class="empty">No requests yet.<c:if test="${roleName != 'TECHNICIAN'}"> <a href="${ctx}/requests/create">Create the first one</a>.</c:if></div>
            </c:when>
            <c:otherwise>
                <div class="table-wrap"><table class="table">
                    <thead><tr><th>Title</th><th>Equipment</th><th>Priority</th><th>Status</th></tr></thead>
                    <tbody>
                    <c:forEach items="${dashboard.recentRequests}" var="r">
                        <tr><td><a href="${ctx}/requests/view?id=${r.id}"><c:out value="${r.title}"/></a></td>
                            <td><c:out value="${r.equipment.name}"/></td>
                            <td><span class="badge pr-${r.priority}">${r.priority}</span></td>
                            <td><span class="badge st-${r.status}">${r.status}</span></td></tr>
                    </c:forEach>
                    </tbody>
                </table></div>
            </c:otherwise>
        </c:choose>
    </section>
    <c:if test="${not empty dashboard.equipmentOverview}">
        <section class="card">
            <div class="card-head"><h2>Equipment overview</h2><a href="${ctx}/equipment">Manage</a></div>
            <ul class="kv">
                <c:forEach items="${dashboard.equipmentOverview}" var="e">
                    <li><span class="badge eq-${e.key}">${e.key}</span><strong>${e.value}</strong></li>
                </c:forEach>
            </ul>
            <div class="card-head"><h2>Recent activity</h2></div>
            <c:if test="${empty dashboard.recentActivity}"><div class="empty">No activity yet.</div></c:if>
            <ul class="timeline">
                <c:forEach items="${dashboard.recentActivity}" var="h">
                    <li><strong><c:out value="${h.action}"/></strong> · <c:out value="${h.equipment.name}"/>
                        <small class="muted">${h.changedAtText}</small></li>
                </c:forEach>
            </ul>
        </section>
    </c:if>
</div>
<%@ include file="/WEB-INF/views/_footer.jspf" %>
