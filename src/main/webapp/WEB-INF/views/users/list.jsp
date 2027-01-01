<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ include file="/WEB-INF/views/_header.jspf" %>
<div class="page-head">
    <form class="filters" method="get" action="${ctx}/users">
        <input name="q" type="search" aria-label="Search" placeholder="Search name, username, email" value="<c:out value='${q}'/>">
        <select name="role" aria-label="Role"><option value="">All roles</option>
            <c:forEach items="${roles}" var="r"><option value="${r}" ${roleFilter == r ? 'selected' : ''}>${r.label}</option></c:forEach>
        </select>
        <button class="btn btn-outline" type="submit">Filter</button>
    </form>
    <a class="btn btn-primary" href="${ctx}/users/create"><svg class="icon icon-sm" aria-hidden="true"><use href="#i-plus"/></svg>New user</a>
</div>
<section class="card">
<c:choose><c:when test="${empty items}"><div class="empty">No users match your search.</div></c:when>
<c:otherwise>
<div class="table-wrap"><table class="table">
    <thead><tr><th>Name</th><th>Username</th><th>Email</th><th>Role</th><th>Status</th><th></th></tr></thead>
    <tbody>
    <c:forEach items="${items}" var="u">
        <tr><td><c:out value="${u.fullName}"/></td><td><c:out value="${u.username}"/></td><td><c:out value="${u.email}"/></td>
            <td><span class="badge role-${u.role}">${u.role.label}</span></td>
            <td><span class="badge ${u.enabled ? 'st-COMPLETED' : 'st-CANCELLED'}">${u.enabled ? 'Active' : 'Inactive'}</span></td>
            <td class="actions">
                <a class="btn btn-outline btn-sm" href="${ctx}/users/edit?id=${u.id}">Edit</a>
                <c:if test="${u.id != userId}">
                <form method="post" action="${ctx}/users/toggle" data-confirm="${u.enabled ? 'Deactivate' : 'Activate'} this user?">
                    <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${u.id}">
                    <input type="hidden" name="enable" value="${!u.enabled}">
                    <button class="btn btn-sm ${u.enabled ? 'btn-danger' : 'btn-outline'}" type="submit">${u.enabled ? 'Deactivate' : 'Activate'}</button>
                </form></c:if>
            </td></tr>
    </c:forEach>
    </tbody>
</table></div>
</c:otherwise></c:choose>
<%@ include file="/WEB-INF/views/_pagination.jspf" %>
</section>
<%@ include file="/WEB-INF/views/_footer.jspf" %>
