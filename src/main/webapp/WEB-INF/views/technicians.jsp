<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ include file="/WEB-INF/views/_header.jspf" %>
<section class="card">
<c:choose><c:when test="${empty rows}"><div class="empty">No technicians yet. An administrator can create them in Users.</div></c:when>
<c:otherwise>
<div class="table-wrap"><table class="table">
    <thead><tr><th>Technician</th><th>Specialty</th><th>Availability</th><th>Open interventions</th><th>Completed</th></tr></thead>
    <tbody>
    <c:forEach items="${rows}" var="w">
        <tr><td><c:out value="${w.technician.fullName}"/></td><td><c:out value="${w.technician.specialty}" default="—"/></td>
            <td><span class="badge ${w.technician.available ? 'availability-on' : 'availability-off'}">${w.technician.available ? 'Available' : 'Unavailable'}</span></td>
            <td>${w.open}</td><td>${w.completed}</td></tr>
    </c:forEach>
    </tbody>
</table></div>
</c:otherwise></c:choose>
</section>
<%@ include file="/WEB-INF/views/_footer.jspf" %>
