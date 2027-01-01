<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ include file="/WEB-INF/views/_header.jspf" %>
<section class="card">
    <div class="card-head"><h2>Report filters</h2></div>
    <form class="filters report-filters" method="get" action="${ctx}/reports">
        <div class="form-group"><label for="fromDate">From *</label>
            <input id="fromDate" type="date" name="fromDate" required value="${filter.fromDate}"></div>
        <div class="form-group"><label for="toDate">To *</label>
            <input id="toDate" type="date" name="toDate" required value="${filter.toDate}"></div>
        <div class="form-group"><label for="equipmentId">Equipment</label>
            <select id="equipmentId" name="equipmentId"><option value="">All equipment</option>
                <c:forEach items="${equipmentList}" var="e"><option value="${e.id}" ${filter.equipmentId == e.id ? 'selected' : ''}><c:out value="${e.name}"/></option></c:forEach>
            </select></div>
        <div class="form-group"><label for="location">Location</label>
            <select id="location" name="location"><option value="">All locations</option>
                <c:forEach items="${locations}" var="item"><option value="${fn:escapeXml(item)}" ${filter.location == item ? 'selected' : ''}><c:out value="${item}"/></option></c:forEach>
            </select></div>
        <div class="form-group"><label for="technicianId">Technician</label>
            <select id="technicianId" name="technicianId"><option value="">All technicians</option>
                <c:forEach items="${technicians}" var="t"><option value="${t.id}" ${filter.technicianId == t.id ? 'selected' : ''}><c:out value="${t.fullName}"/></option></c:forEach>
            </select></div>
        <div class="form-group"><label for="priority">Priority</label>
            <select id="priority" name="priority"><option value="">All priorities</option>
                <c:forEach items="${priorities}" var="p"><option value="${p}" ${filter.priority == p ? 'selected' : ''}>${p}</option></c:forEach>
            </select></div>
        <div class="form-actions report-filter-actions">
            <button class="btn btn-primary" type="submit">Apply filters</button>
            <a class="btn btn-outline" href="${ctx}/reports">Reset</a>
            <a class="btn btn-outline" href="<c:out value='${csvUrl}'/>">Export CSV</a>
            <a class="btn btn-outline" href="<c:out value='${pdfUrl}'/>">Export PDF</a>
            <a class="btn btn-outline" href="<c:out value='${xlsxUrl}'/>">Export XLSX</a>
        </div>
    </form>
    <p class="muted">Request KPIs use the request creation date range. Technician utilization uses scheduled dates. Trends compare the immediately preceding period of equal length.</p>
</section>

<c:set var="m" value="${report.metrics}"/>
<c:set var="previous" value="${report.previousMetrics}"/>
<div class="stats report-stats">
    <article class="stat"><div class="stat-value">${m.backlog}</div><div class="stat-label">Open backlog</div><small class="muted">Previous: ${previous.backlog}</small></article>
    <article class="stat"><div class="stat-value"><c:choose><c:when test="${empty m.mttrMinutes}">—</c:when><c:otherwise><fmt:formatNumber value="${m.mttrMinutes}" maxFractionDigits="2"/></c:otherwise></c:choose></div><div class="stat-label">MTTR (minutes)</div><small class="muted">Previous: <c:choose><c:when test="${empty previous.mttrMinutes}">—</c:when><c:otherwise><fmt:formatNumber value="${previous.mttrMinutes}" maxFractionDigits="2"/></c:otherwise></c:choose></small></article>
    <article class="stat"><div class="stat-value"><c:choose><c:when test="${empty m.responseMinutes}">—</c:when><c:otherwise><fmt:formatNumber value="${m.responseMinutes}" maxFractionDigits="2"/></c:otherwise></c:choose></div><div class="stat-label">Response time (minutes)</div><small class="muted">Previous: <c:choose><c:when test="${empty previous.responseMinutes}">—</c:when><c:otherwise><fmt:formatNumber value="${previous.responseMinutes}" maxFractionDigits="2"/></c:otherwise></c:choose></small></article>
    <article class="stat"><div class="stat-value"><c:choose><c:when test="${empty m.slaCompliancePercent}">—</c:when><c:otherwise><fmt:formatNumber value="${m.slaCompliancePercent}" maxFractionDigits="2"/>%</c:otherwise></c:choose></div><div class="stat-label">SLA compliance</div><small class="muted">Previous: <c:choose><c:when test="${empty previous.slaCompliancePercent}">—</c:when><c:otherwise><fmt:formatNumber value="${previous.slaCompliancePercent}" maxFractionDigits="2"/>%</c:otherwise></c:choose></small></article>
    <article class="stat"><div class="stat-value"><c:choose><c:when test="${empty m.preventiveRatioPercent}">—</c:when><c:otherwise><fmt:formatNumber value="${m.preventiveRatioPercent}" maxFractionDigits="2"/>%</c:otherwise></c:choose></div><div class="stat-label">Preventive request ratio</div><small class="muted">Previous: <c:choose><c:when test="${empty previous.preventiveRatioPercent}">—</c:when><c:otherwise><fmt:formatNumber value="${previous.preventiveRatioPercent}" maxFractionDigits="2"/>%</c:otherwise></c:choose></small></article>
    <article class="stat"><div class="stat-value">${m.failures}</div><div class="stat-label">Corrective failures</div><small class="muted">Previous: ${previous.failures}</small></article>
    <article class="stat"><div class="stat-value"><fmt:formatNumber value="${m.downtimeHours}" maxFractionDigits="2"/></div><div class="stat-label">Downtime (hours)</div><small class="muted">Previous: <fmt:formatNumber value="${previous.downtimeHours}" maxFractionDigits="2"/></small></article>
    <article class="stat"><div class="stat-value"><c:choose><c:when test="${empty m.technicianUtilizationPercent}">—</c:when><c:otherwise><fmt:formatNumber value="${m.technicianUtilizationPercent}" maxFractionDigits="2"/>%</c:otherwise></c:choose></div><div class="stat-label">Average technician utilization</div><small class="muted">Previous: <c:choose><c:when test="${empty previous.technicianUtilizationPercent}">—</c:when><c:otherwise><fmt:formatNumber value="${previous.technicianUtilizationPercent}" maxFractionDigits="2"/>%</c:otherwise></c:choose></small></article>
</div>

<div class="grid-2">
    <section class="card">
        <div class="card-head"><h2>Failures per equipment</h2></div>
        <c:if test="${empty report.equipmentMetrics}"><div class="empty">No equipment failures match these filters.</div></c:if>
        <c:if test="${not empty report.equipmentMetrics}">
            <c:set var="maxFailures" value="1"/>
            <c:forEach items="${report.equipmentMetrics}" var="row"><c:if test="${row.failures > maxFailures}"><c:set var="maxFailures" value="${row.failures}"/></c:if></c:forEach>
            <ul class="bars report-bars"><c:forEach items="${report.equipmentMetrics}" var="row">
                <li><span><c:out value="${row.name}"/></span><div class="bar"><span style="width:${row.failures * 100 / maxFailures}%"></span></div><strong>${row.failures}</strong></li>
            </c:forEach></ul>
            <div class="table-wrap"><table class="table"><thead><tr><th>Equipment</th><th>Location</th><th>Failures</th><th>Downtime (hours)</th></tr></thead>
                <tbody><c:forEach items="${report.equipmentMetrics}" var="row"><tr>
                    <td><a href="${ctx}/equipment/view?id=${row.equipmentId}"><c:out value="${row.name}"/></a></td>
                    <td><c:out value="${row.location}"/></td><td>${row.failures}</td><td><fmt:formatNumber value="${row.downtimeHours}" maxFractionDigits="2"/></td>
                </tr></c:forEach></tbody></table></div>
        </c:if>
    </section>
    <section class="card">
        <div class="card-head"><h2>Technician utilization</h2></div>
        <c:if test="${empty report.technicianMetrics}"><div class="empty">No technicians match these filters.</div></c:if>
        <c:if test="${not empty report.technicianMetrics}">
            <ul class="bars report-bars"><c:forEach items="${report.technicianMetrics}" var="row">
                <li><span><c:out value="${row.technician.fullName}"/></span>
                    <div class="bar"><span style="width:${empty row.utilizationPercent ? 0 : (row.utilizationPercent > 100 ? 100 : row.utilizationPercent)}%"></span></div>
                    <strong><c:choose><c:when test="${empty row.utilizationPercent}">—</c:when><c:otherwise><fmt:formatNumber value="${row.utilizationPercent}" maxFractionDigits="2"/>%</c:otherwise></c:choose></strong></li>
            </c:forEach></ul>
            <div class="table-wrap"><table class="table"><thead><tr><th>Technician</th><th>Scheduled hours</th><th>Utilization</th><th>Previous period</th></tr></thead>
                <tbody><c:forEach items="${report.technicianMetrics}" var="row"><tr>
                    <td><c:out value="${row.technician.fullName}"/></td><td><fmt:formatNumber value="${row.scheduledHours}" maxFractionDigits="2"/></td>
                    <td><c:choose><c:when test="${empty row.utilizationPercent}">—</c:when><c:otherwise><fmt:formatNumber value="${row.utilizationPercent}" maxFractionDigits="2"/>%</c:otherwise></c:choose></td>
                    <td><c:choose><c:when test="${empty row.previousUtilizationPercent}">—</c:when><c:otherwise><fmt:formatNumber value="${row.previousUtilizationPercent}" maxFractionDigits="2"/>%</c:otherwise></c:choose></td>
                </tr></c:forEach></tbody></table></div>
        </c:if>
    </section>
</div>

<section class="card">
    <div class="card-head"><h2>Requests behind this report</h2><span class="muted">${report.totalRequests} matching records</span></div>
    <c:if test="${empty report.requests}"><div class="empty">No requests match these filters. Try a wider date range.</div></c:if>
    <c:if test="${not empty report.requests}">
        <div class="table-wrap"><table class="table"><thead><tr><th>Request</th><th>Equipment</th><th>Priority</th><th>Status</th><th>Requester</th><th>Created</th><th>Type</th></tr></thead>
            <tbody><c:forEach items="${report.requests}" var="r"><tr>
                <td><a href="${ctx}/requests/view?id=${r.id}">#${r.id} · <c:out value="${r.title}"/></a></td>
                <td><c:out value="${r.equipment.name}"/></td><td><span class="badge pr-${r.priority}">${r.priority}</span></td>
                <td><span class="badge st-${r.status}">${r.status}</span></td>
                <td><c:out value="${r.requester.fullName}"/></td><td>${r.createdAtText}</td>
                <td>${r.preventive ? 'Preventive' : 'Corrective'}</td>
            </tr></c:forEach></tbody></table></div>
        <div class="pagination">
            <c:if test="${report.hasPreviousPage}"><a class="btn btn-outline btn-sm" href="<c:out value='${previousPageUrl}'/>">Previous</a></c:if>
            <span>Page ${report.pageNumber} of ${report.totalPages}</span>
            <c:if test="${report.hasNextPage}"><a class="btn btn-outline btn-sm" href="<c:out value='${nextPageUrl}'/>">Next</a></c:if>
        </div>
    </c:if>
</section>
<%@ include file="/WEB-INF/views/_footer.jspf" %>
