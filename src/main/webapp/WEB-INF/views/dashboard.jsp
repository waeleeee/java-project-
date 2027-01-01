<%@ page contentType="text/html;charset=UTF-8" language="java" import="java.time.LocalDate,java.time.LocalTime" %>
<%@ include file="/WEB-INF/views/_header.jspf" %>
<c:set var="hour" value="${LocalTime.now().hour}"/>
<section class="welcome">
    <div>
        <h2>${hour < 12 ? tr['Good morning'] : hour < 18 ? tr['Good afternoon'] : tr['Good evening']}, <c:out value="${fn:contains(fullName, ' ') ? fn:substringBefore(fullName, ' ') : fullName}"/>.</h2>
        <p>${tr.date(LocalDate.now(), 'EEEE d MMMM yyyy')}</p>
    </div>
    <a class="btn btn-signal" href="${ctx}/requests/create"><svg class="icon icon-sm" aria-hidden="true"><use href="#i-plus"/></svg>${tr['New request']}</a>
</section>
<div class="stats">
    <c:forEach items="${dashboard.cards}" var="c">
        <div class="stat ${c.key == 'Overdue SLA' && c.value > 0 ? 'is-late' : ''}"><div class="stat-value">${c.value}</div><div class="stat-label"><c:out value="${tr[c.key]}"/></div></div>
    </c:forEach>
</div>
<div class="grid-2 grid-main">
<div>
    <c:if test="${not empty dashboard.todos}">
    <section class="card">
        <div class="card-head"><h2>${tr['Needs your attention']}</h2></div>
        <ul class="todo-list"><c:forEach items="${dashboard.todos}" var="t"><li><a href="${ctx}${t.path}"><span><c:out value="${said[t.text]}"/></span><svg class="icon icon-sm" aria-hidden="true"><use href="#i-right"/></svg></a></li></c:forEach></ul>
    </section>
    </c:if>
    <section class="card">
        <div class="card-head"><h2>${tr['Recent requests']}</h2><a href="${ctx}/requests">${tr['View all']}</a></div>
        <c:choose>
            <c:when test="${empty dashboard.recentRequests}">
                <div class="empty">${tr['No requests yet.']}<c:if test="${roleName != 'TECHNICIAN'}"> <a href="${ctx}/requests/create">${tr['Create the first one']}</a>.</c:if></div>
            </c:when>
            <c:otherwise>
                <div class="table-wrap"><table class="table">
                    <thead><tr><th>${tr['Title']}</th><th>${tr['Equipment']}</th><th>${tr['Priority']}</th><th>${tr['Status']}</th></tr></thead>
                    <tbody>
                    <c:forEach items="${dashboard.recentRequests}" var="r">
                        <tr><td><a href="${ctx}/requests/view?id=${r.id}"><c:out value="${tr.written(r.title)}"/></a></td>
                            <td><span class="machine-cell"><img class="thumb" src="${ctx}${r.equipment.thumbnailPath}" alt="" loading="lazy"><c:out value="${r.equipment.name}"/></span></td>
                            <td><span class="badge pr-${r.priority}">${tr[r.priority.label]}</span></td>
                            <td><span class="badge st-${r.status}">${tr[r.status.label]}</span></td></tr>
                    </c:forEach>
                    </tbody>
                </table></div>
            </c:otherwise>
        </c:choose>
    </section>
</div>
<div>
    <c:if test="${not empty dashboard.equipmentOverview}">
        <c:set var="machines" value="0"/><c:set var="running" value="0"/>
        <c:forEach items="${dashboard.equipmentOverview}" var="e"><c:set var="machines" value="${machines + e.value}"/><c:if test="${e.key == 'OPERATIONAL'}"><c:set var="running" value="${e.value}"/></c:if></c:forEach>
        <section class="card">
            <div class="card-head"><h2>${tr['Machines']}</h2><a href="${ctx}/equipment">${tr['View all']}</a></div>
            <c:if test="${machines == 0}"><div class="empty">${tr['No equipment registered yet.']}</div></c:if>
            <c:if test="${machines > 0}">
            <div class="fleet-lead"><strong>${running}</strong> ${tr.of('of {0} operational', machines)}</div>
            <div class="fleet" aria-hidden="true"><c:forEach items="${dashboard.equipmentOverview}" var="e"><c:if test="${e.value > 0}"><span class="fleet-${e.key}" style="flex:${e.value}" title="${tr[e.key.label]}${tr[':']} ${e.value}"></span></c:if></c:forEach></div>
            <ul class="kv">
                <c:forEach items="${dashboard.equipmentOverview}" var="e">
                    <li><a href="${ctx}/equipment?status=${e.key}"><span class="badge eq-${e.key}">${tr[e.key.label]}</span></a><strong>${e.value}</strong></li>
                </c:forEach>
            </ul>
            </c:if>
        </section>
    </c:if>
    <c:set var="most" value="0"/>
    <c:forEach items="${dashboard.openRequests}" var="e"><c:if test="${e.value > most}"><c:set var="most" value="${e.value}"/></c:if></c:forEach>
    <c:if test="${most > 0}">
        <section class="card">
            <div class="card-head"><h2>${tr['Open requests by stage']}</h2></div>
            <ul class="bars">
                <c:forEach items="${dashboard.openRequests}" var="e">
                    <li><a href="${ctx}/requests?status=${e.key}">${tr[e.key.label]}</a><div class="bar" title="${tr[e.key.label]}${tr[':']} ${e.value}"><span style="width:${e.value * 100 / most}%"></span></div><strong>${e.value}</strong></li>
                </c:forEach>
            </ul>
        </section>
    </c:if>
    <c:if test="${not empty dashboard.equipmentOverview}">
        <section class="card">
            <div class="card-head"><h2>${tr['Recent activity']}</h2></div>
            <c:if test="${empty dashboard.recentActivity}"><div class="empty">${tr['No activity yet.']}</div></c:if>
            <ul class="timeline">
                <c:forEach items="${dashboard.recentActivity}" var="h">
                    <li><strong><c:out value="${said[h.action]}"/></strong> · <c:out value="${h.equipment.name}"/>
                        <small class="muted">${h.changedAtText}</small></li>
                </c:forEach>
            </ul>
        </section>
    </c:if>
</div>
</div>
<%@ include file="/WEB-INF/views/_footer.jspf" %>
