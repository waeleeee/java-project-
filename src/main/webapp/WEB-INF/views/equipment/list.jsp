<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ include file="/WEB-INF/views/_header.jspf" %>
<div class="page-head">
    <form class="filters" method="get" action="${ctx}/equipment">
        <input name="q" type="search" aria-label="${tr['Search']}" placeholder="${tr['Search name, serial, location']}" value="<c:out value='${q}'/>">
        <select name="status" aria-label="${tr['Status']}"><option value="">${tr['All statuses']}</option>
            <c:forEach items="${equipmentStatuses}" var="s"><option value="${s}" ${statusFilter == s ? 'selected' : ''}>${tr[s.label]}</option></c:forEach>
        </select>
        <button class="btn btn-outline" type="submit">${tr['Filter']}</button>
    </form>
    <c:if test="${roleName == 'ADMIN'}"><a class="btn btn-primary" href="${ctx}/equipment/create"><svg class="icon icon-sm" aria-hidden="true"><use href="#i-plus"/></svg>${tr['Add equipment']}</a></c:if>
</div>
<c:if test="${empty items}"><section class="card"><div class="empty">${tr['No equipment found.']}</div></section></c:if>
<ul class="machines">
    <c:forEach items="${items}" var="e"><li class="machine">
        <a class="machine-link" href="${ctx}/equipment/view?id=${e.id}">
            <img src="${ctx}${e.picturePath}" alt="" loading="lazy">
            <strong><c:out value="${e.name}"/></strong>
            <span><c:out value="${e.location}" default="${tr['No location']}"/></span>
            <span><c:out value="${e.serialNumber}" default="${tr['No serial number']}"/></span></a>
        <div class="machine-foot"><span class="badge eq-${e.status}">${tr[e.status.label]}</span>
        <c:if test="${roleName == 'ADMIN'}"><span>
            <a class="link-btn" href="${ctx}/equipment/edit?id=${e.id}" aria-label="${tr['Edit']} <c:out value='${e.name}'/>">${tr['Edit']}</a>
            <form method="post" action="${ctx}/equipment/delete" data-confirm="${tr['Delete this equipment permanently?']}">
                <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${e.id}">
                <button class="link-btn" type="submit" aria-label="${tr['Delete']} <c:out value='${e.name}'/>">${tr['Delete']}</button></form></span></c:if></div>
    </li></c:forEach>
</ul>
<%@ include file="/WEB-INF/views/_pagination.jspf" %>
<%@ include file="/WEB-INF/views/_footer.jspf" %>
