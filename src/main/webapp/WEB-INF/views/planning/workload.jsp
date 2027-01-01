<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ include file="/WEB-INF/views/_header.jspf" %>
<section class="card">
    <div class="card-head"><h2>Scheduled hours by technician</h2><a href="${ctx}/planning">Open calendar</a></div>
    <form class="filters" method="get" action="${ctx}/planning/workload">
        <label for="weekOf">Week starting</label>
        <input id="weekOf" type="date" name="weekOf" value="${weekOf}">
        <button class="btn btn-outline" type="submit">Show week</button>
    </form>
    <p class="muted"><c:out value="${weekOf}"/> through <c:out value="${weekEnd}"/>. Hours are summed from active scheduled interventions.</p>
    <c:choose>
        <c:when test="${empty workload}"><div class="empty">No technicians found.</div></c:when>
        <c:otherwise>
            <div class="table-wrap"><table class="table">
                <thead><tr><th>Technician</th><th>Specialty</th><th>Availability</th><th>Scheduled hours</th></tr></thead>
                <tbody><c:forEach items="${workload}" var="w">
                    <tr><td><c:out value="${w.technician.fullName}"/></td>
                        <td><c:out value="${w.technician.specialty}" default="—"/></td>
                        <td><span class="badge ${w.technician.available ? 'availability-on' : 'availability-off'}">
                            ${w.technician.available ? 'Available' : 'Unavailable'}</span></td>
                        <td>${w.scheduledHours} h</td></tr>
                </c:forEach></tbody>
            </table></div>
        </c:otherwise>
    </c:choose>
</section>
<section class="card">
    <div class="card-head"><h2>Suggested technicians</h2></div>
    <form class="form-grid" method="get" action="${ctx}/planning/workload">
        <input type="hidden" name="weekOf" value="${weekOf}">
        <div class="form-group"><label for="requestId">Approved request *</label>
            <select id="requestId" name="requestId" required>
                <option value="">Select a request</option>
                <c:forEach items="${approvedRequests}" var="r">
                    <option value="${r.id}" ${selectedRequestId == r.id ? 'selected' : ''}>
                        #${r.id} · <c:out value="${r.title}"/> (${r.priority.label})
                    </option>
                </c:forEach>
            </select>
        </div>
        <div class="form-group"><label for="scheduledDate">Planned start *</label>
            <input id="scheduledDate" type="datetime-local" name="scheduledDate" required
                   value="<c:out value='${selectedScheduledDate}'/>">
        </div>
        <div class="form-group"><label for="durationMinutes">Estimated duration (minutes) *</label>
            <input id="durationMinutes" type="number" name="durationMinutes" min="1" max="10080" required
                   value="${empty selectedDuration ? 120 : selectedDuration}">
        </div>
        <div class="form-actions"><button class="btn btn-primary" type="submit">Check suggestions</button></div>
    </form>
    <c:if test="${not empty selectedRequestId}">
        <c:choose><c:when test="${empty suggestions}"><div class="empty">No enabled technician accounts are available.</div></c:when>
        <c:otherwise>
            <div class="table-wrap"><table class="table">
                <thead><tr><th>Technician</th><th>Specialty fit</th><th>Weekly load</th><th>Slot</th><th>Action</th></tr></thead>
                <tbody><c:forEach items="${suggestions}" var="s">
                    <tr><td><c:out value="${s.technician.fullName}"/></td>
                        <td>${s.specialtyMatch ? 'Match' : 'No direct match'} · <c:out value="${s.technician.specialty}" default="—"/></td>
                        <td>${s.scheduledHours} h</td>
                        <td><c:choose><c:when test="${s.available}"><span class="badge availability-on">Available</span></c:when>
                            <c:otherwise><span class="badge availability-off"><c:out value="${s.unavailableReason}"/></span></c:otherwise></c:choose></td>
                        <td><c:if test="${s.available}">
                            <a class="btn btn-outline btn-sm" href="${ctx}/requests/view?id=${selectedRequestId}&amp;technicianId=${s.technician.id}&amp;scheduledDate=<c:out value='${selectedScheduledDate}'/>&amp;durationMinutes=${selectedDuration}">Use suggestion</a>
                        </c:if></td></tr>
                </c:forEach></tbody>
            </table></div>
        </c:otherwise></c:choose>
    </c:if>
</section>
<%@ include file="/WEB-INF/views/_footer.jspf" %>
