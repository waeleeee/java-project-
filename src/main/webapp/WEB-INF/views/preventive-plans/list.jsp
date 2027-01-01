<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ include file="/WEB-INF/views/_header.jspf" %>
<section class="card">
    <div class="card-head">
        <h2>Preventive maintenance plans</h2>
        <a class="btn btn-primary" href="${ctx}/preventive-plans/create"><svg class="icon icon-sm" aria-hidden="true"><use href="#i-plus"/></svg>New plan</a>
    </div>
    <p class="muted">Due plans create one request per scheduled run. Any additional missed dates are kept in equipment history.</p>
    <c:if test="${empty plans}"><div class="empty">No preventive maintenance plans yet.</div></c:if>
    <c:if test="${not empty plans}">
        <div class="table-wrap"><table class="table">
            <thead><tr><th>Plan</th><th>Equipment</th><th>Frequency</th><th>Duration</th><th>Next due</th><th>Checklist</th><th>Status</th><th></th></tr></thead>
            <tbody><c:forEach items="${plans}" var="row"><tr>
                <td><strong><c:out value="${row.plan.name}"/></strong><br><small class="muted">Created by <c:out value="${row.plan.createdBy.fullName}"/></small></td>
                <td><a href="${ctx}/equipment/view?id=${row.plan.equipment.id}"><c:out value="${row.plan.equipment.name}"/></a><br><small class="muted"><c:out value="${row.plan.equipment.location}"/></small></td>
                <td>Every ${row.plan.frequencyDays} days</td>
                <td>${row.plan.estimatedDurationMinutes} min</td>
                <td class="when">${row.plan.nextDueDateText}</td>
                <td><details><summary>${fn:length(row.checklist)} ${fn:length(row.checklist) == 1 ? 'task' : 'tasks'}</summary><ol><c:forEach items="${row.checklist}" var="item"><li><c:out value="${item.itemText}"/></li></c:forEach></ol></details></td>
                <td><span class="badge ${row.plan.active ? 'st-COMPLETED' : 'st-CANCELLED'}">${row.plan.active ? 'Active' : 'Inactive'}</span></td>
                <td class="actions">
                    <a class="btn btn-outline btn-sm" href="${ctx}/preventive-plans/edit?id=${row.plan.id}">Edit</a>
                    <form method="post" action="${ctx}/preventive-plans/active">
                        <input type="hidden" name="_csrf" value="${csrf}">
                        <input type="hidden" name="id" value="${row.plan.id}">
                        <input type="hidden" name="active" value="${!row.plan.active}">
                        <button class="btn btn-outline btn-sm" type="submit">${row.plan.active ? 'Deactivate' : 'Activate'}</button>
                    </form>
                </td>
            </tr></c:forEach></tbody>
        </table></div>
    </c:if>
</section>
<%@ include file="/WEB-INF/views/_footer.jspf" %>
