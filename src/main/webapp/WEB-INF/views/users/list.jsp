<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ include file="/WEB-INF/views/_header.jspf" %>
<div class="page-head">
    <form class="filters" method="get" action="${ctx}/users">
        <input name="q" type="search" aria-label="${tr['Search']}" placeholder="${tr['Search name, username, email']}" value="<c:out value='${q}'/>">
        <select name="role" aria-label="${tr['Role']}"><option value="">${tr['All roles']}</option>
            <c:forEach items="${roles}" var="r"><option value="${r}" ${roleFilter == r ? 'selected' : ''}>${tr[r.label]}</option></c:forEach>
        </select>
        <button class="btn btn-outline" type="submit">${tr['Filter']}</button>
    </form>
    <a class="btn btn-primary" href="${ctx}/users/create"><svg class="icon icon-sm" aria-hidden="true"><use href="#i-plus"/></svg>${tr['New user']}</a>
</div>
<section class="card">
<c:choose><c:when test="${empty items}"><div class="empty">${tr['No users match your search.']}</div></c:when>
<c:otherwise>
<div class="table-wrap"><table class="table">
    <thead><tr><th>${tr['Name']}</th><th>${tr['Username']}</th><th>${tr['Email']}</th><th>${tr['Role']}</th><th>${tr['Status']}</th><th></th></tr></thead>
    <tbody>
    <c:forEach items="${items}" var="u">
        <tr><td><c:out value="${u.fullName}"/></td><td><c:out value="${u.username}"/></td><td><c:out value="${u.email}"/></td>
            <td><span class="badge role-${u.role}">${tr[u.role.label]}</span></td>
            <td><span class="badge ${u.enabled ? 'st-COMPLETED' : 'st-CANCELLED'}">${u.enabled ? tr['Active'] : tr['Inactive']}</span></td>
            <td class="actions">
                <a class="btn btn-outline btn-sm" href="${ctx}/users/edit?id=${u.id}">${tr['Edit']}</a>
                <c:if test="${u.id != userId}">
                <form method="post" action="${ctx}/users/toggle" data-confirm="${tr.of('{0} this user?', u.enabled ? tr['Deactivate'] : tr['Activate'])}">
                    <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${u.id}">
                    <input type="hidden" name="enable" value="${!u.enabled}">
                    <button class="btn btn-sm ${u.enabled ? 'btn-danger' : 'btn-outline'}" type="submit">${u.enabled ? tr['Deactivate'] : tr['Activate']}</button>
                </form></c:if>
            </td></tr>
    </c:forEach>
    </tbody>
</table></div>
</c:otherwise></c:choose>
<%@ include file="/WEB-INF/views/_pagination.jspf" %>
</section>
<%@ include file="/WEB-INF/views/_footer.jspf" %>
