<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ include file="/WEB-INF/views/_header.jspf" %>
<section class="card">
    <div class="card-head">
        <h2>${tr['Preventive maintenance plans']}</h2>
        <a class="btn btn-primary" href="${ctx}/preventive-plans/create"><svg class="icon icon-sm" aria-hidden="true"><use href="#i-plus"/></svg>${tr['New plan']}</a>
    </div>
    <p class="muted">${tr['Due plans create one request per scheduled run. Any additional missed dates are kept in equipment history.']}</p>
    <c:if test="${empty plans}"><div class="empty">${tr['No preventive maintenance plans yet.']}</div></c:if>
    <c:if test="${not empty plans}">
        <div class="table-wrap"><table class="table">
            <thead><tr><th>${tr['Plan']}</th><th>${tr['Equipment']}</th><th>${tr['Frequency']}</th><th>${tr['Duration']}</th><th>${tr['Next due']}</th><th>${tr['Checklist']}</th><th>${tr['Status']}</th><th></th></tr></thead>
            <tbody><c:forEach items="${plans}" var="row"><tr>
                <td><strong><c:out value="${tr.written(row.plan.name)}"/></strong><br><small class="muted">${tr['Created by']} <c:out value="${row.plan.createdBy.fullName}"/></small></td>
                <td><a href="${ctx}/equipment/view?id=${row.plan.equipment.id}"><c:out value="${row.plan.equipment.name}"/></a><br><small class="muted"><c:out value="${row.plan.equipment.location}"/></small></td>
                <td>${tr.of('Every {0} days', row.plan.frequencyDays)}</td>
                <td>${tr.of('{0} min', row.plan.estimatedDurationMinutes)}</td>
                <td class="when">${row.plan.nextDueDateText}</td>
                <td><details><summary>${fn:length(row.checklist)} ${fn:length(row.checklist) == 1 ? tr['task'] : tr['tasks']}</summary><ol><c:forEach items="${row.checklist}" var="item"><li><c:out value="${tr.written(item.itemText)}"/></li></c:forEach></ol></details></td>
                <td><span class="badge ${row.plan.active ? 'st-COMPLETED' : 'st-CANCELLED'}">${row.plan.active ? tr['Active'] : tr['Inactive']}</span></td>
                <td class="actions">
                    <a class="btn btn-outline btn-sm" href="${ctx}/preventive-plans/edit?id=${row.plan.id}">${tr['Edit']}</a>
                    <form method="post" action="${ctx}/preventive-plans/active">
                        <input type="hidden" name="_csrf" value="${csrf}">
                        <input type="hidden" name="id" value="${row.plan.id}">
                        <input type="hidden" name="active" value="${!row.plan.active}">
                        <button class="btn btn-outline btn-sm" type="submit">${row.plan.active ? tr['Deactivate'] : tr['Activate']}</button>
                    </form>
                </td>
            </tr></c:forEach></tbody>
        </table></div>
    </c:if>
</section>
<%@ include file="/WEB-INF/views/_footer.jspf" %>
