<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ include file="/WEB-INF/views/_header.jspf" %>
<div class="page-head">
    <div><h2>Week of ${weekOf}</h2><p class="muted page-sub">Open work planned until ${weekEnd}, compared with a 40-hour week.</p></div>
    <form class="filters week-nav" method="get" action="${ctx}/planning/workload">
        <a class="btn btn-outline" href="${ctx}/planning/workload?weekOf=${weekOf.minusDays(7)}" aria-label="Previous week"><svg class="icon icon-sm" aria-hidden="true"><use href="#i-left"/></svg></a>
        <input type="date" name="weekOf" value="${weekOf}" aria-label="Week starting">
        <button class="btn btn-outline" type="submit">Show</button>
        <a class="btn btn-outline" href="${ctx}/planning/workload?weekOf=${weekOf.plusDays(7)}" aria-label="Next week"><svg class="icon icon-sm" aria-hidden="true"><use href="#i-right"/></svg></a>
    </form>
</div>
<div class="grid-2 grid-main">
<section class="card">
    <div class="card-head"><h2>Technicians</h2><a href="${ctx}/planning">Open calendar</a></div>
    <c:if test="${empty workload}"><div class="empty">No technicians found.</div></c:if>
    <c:forEach items="${workload}" var="w">
    <details class="load" ${not empty w.jobs ? 'open' : ''}>
        <summary><span class="avatar" aria-hidden="true">${fn:substring(w.technician.firstName, 0, 1)}${fn:substring(w.technician.lastName, 0, 1)}</span>
            <span class="load-name"><strong><c:out value="${w.technician.fullName}"/></strong><small><c:out value="${w.technician.specialty}" default="No specialty"/></small></span>
            <span class="load-bar"><span class="bar"><span style="width:${w.loadPercent > 100 ? 100 : w.loadPercent}%"></span></span><small>${w.scheduledHours} h of 40 h</small></span>
            <span class="badge ${w.technician.available ? 'availability-on' : 'availability-off'}">${w.technician.available ? 'Available' : 'Unavailable'}</span>
            <svg class="icon icon-sm load-arrow" aria-hidden="true"><use href="#i-right"/></svg></summary>
        <c:if test="${empty w.jobs}"><p class="muted">Nothing planned this week.</p></c:if>
        <ul class="jobs"><c:forEach items="${w.jobs}" var="j"><li><a href="${ctx}/interventions/view?id=${j.id}">
            <img class="thumb" src="${ctx}${j.maintenanceRequest.equipment.thumbnailPath}" alt="" loading="lazy">
            <span><strong><c:out value="${j.maintenanceRequest.title}"/></strong><small><c:out value="${j.maintenanceRequest.equipment.name}"/> · ${j.scheduledDay} · ${j.durationText}</small></span>
            <span class="badge st-${j.status}">${j.status.label}</span></a></li></c:forEach></ul>
        <a class="load-calendar" href="${ctx}/planning?view=week&amp;date=${weekOf}&amp;technicianId=${w.technician.id}">Open in the calendar</a>
    </details>
    </c:forEach>
</section>
<section class="card">
    <div class="card-head"><h2>Who should do it?</h2></div>
    <c:choose><c:when test="${empty approvedRequests}"><div class="empty">No approved request is waiting for a technician. <a href="${ctx}/requests?status=NEW">Review new requests</a></div></c:when>
    <c:otherwise>
    <form method="get" action="${ctx}/planning/workload">
        <input type="hidden" name="weekOf" value="${weekOf}">
        <div class="form-group"><label for="requestId">Approved request *</label>
            <select id="requestId" name="requestId" required>
                <option value="">Select a request</option>
                <c:forEach items="${approvedRequests}" var="r"><option value="${r.id}" ${selectedRequestId == r.id ? 'selected' : ''}>#${r.id} · <c:out value="${r.title}"/> (${r.priority.label})</option></c:forEach>
            </select></div>
        <div class="form-group"><label for="scheduledDate">Planned start *</label>
            <input id="scheduledDate" type="datetime-local" name="scheduledDate" required value="<c:out value='${selectedScheduledDate}'/>"></div>
        <div class="form-group"><label for="durationMinutes">Estimated duration (minutes) *</label>
            <input id="durationMinutes" type="number" name="durationMinutes" min="1" max="10080" required value="${empty selectedDuration ? 120 : selectedDuration}"></div>
        <button class="btn btn-primary btn-block" type="submit">Find a technician</button>
    </form></c:otherwise></c:choose>
    <c:if test="${not empty selectedRequestId}">
        <c:if test="${empty suggestions}"><div class="empty">No enabled technician accounts are available.</div></c:if>
        <ul class="kv suggestions-list"><c:forEach items="${suggestions}" var="s">
            <li><div><strong><c:out value="${s.technician.fullName}"/></strong><small class="muted">${s.specialtyMatch ? 'Right specialty' : 'Other specialty'} · ${s.scheduledHours} h planned<c:if test="${!s.available}"> · <c:out value="${s.unavailableReason}"/></c:if></small></div>
                <c:choose><c:when test="${s.available}"><a class="btn btn-outline btn-sm" href="${ctx}/requests/view?id=${selectedRequestId}&amp;technicianId=${s.technician.id}&amp;scheduledDate=<c:out value='${selectedScheduledDate}'/>&amp;durationMinutes=${selectedDuration}">Choose</a></c:when>
                <c:otherwise><span class="badge availability-off">Busy</span></c:otherwise></c:choose></li>
        </c:forEach></ul>
    </c:if>
</section>
</div>
<%@ include file="/WEB-INF/views/_footer.jspf" %>
