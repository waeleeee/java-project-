<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ taglib prefix="fmt" uri="jakarta.tags.fmt" %>
<%@ include file="/WEB-INF/views/_header.jspf" %>
<fmt:setLocale value="${tr.getCode()}" scope="request"/>
<section class="card">
        <form class="filters report-filters" method="get" action="${ctx}/reports">
        <div class="form-group"><label for="fromDate">${tr['From']} *</label>
            <input id="fromDate" type="date" name="fromDate" required value="${filter.fromDate}"></div>
        <div class="form-group"><label for="toDate">${tr['To']} *</label>
            <input id="toDate" type="date" name="toDate" required value="${filter.toDate}"></div>
        <div class="form-group"><label for="equipmentId">${tr['Equipment']}</label>
            <select id="equipmentId" name="equipmentId"><option value="">${tr['All equipment']}</option>
                <c:forEach items="${equipmentList}" var="e"><option value="${e.id}" ${filter.equipmentId == e.id ? 'selected' : ''}><c:out value="${e.name}"/></option></c:forEach>
            </select></div>
        <div class="form-group"><label for="location">${tr['Location']}</label>
            <select id="location" name="location"><option value="">${tr['All locations']}</option>
                <c:forEach items="${locations}" var="item"><option value="${fn:escapeXml(item)}" ${filter.location == item ? 'selected' : ''}><c:out value="${item}"/></option></c:forEach>
            </select></div>
        <div class="form-group"><label for="technicianId">${tr['Technician']}</label>
            <select id="technicianId" name="technicianId"><option value="">${tr['All technicians']}</option>
                <c:forEach items="${technicians}" var="t"><option value="${t.id}" ${filter.technicianId == t.id ? 'selected' : ''}><c:out value="${t.fullName}"/></option></c:forEach>
            </select></div>
        <div class="form-group"><label for="priority">${tr['Priority']}</label>
            <select id="priority" name="priority"><option value="">${tr['All priorities']}</option>
                <c:forEach items="${priorities}" var="p"><option value="${p}" ${filter.priority == p ? 'selected' : ''}>${tr[p.label]}</option></c:forEach>
            </select></div>
        <div class="form-actions report-filter-actions">
            <button class="btn btn-primary" type="submit">${tr['Apply filters']}</button>
            <a class="btn btn-outline" href="${ctx}/reports">${tr['Reset']}</a>
            <a class="btn btn-outline push" href="<c:out value='${csvUrl}'/>"><svg class="icon icon-sm" aria-hidden="true"><use href="#i-download"/></svg>${tr['Data (CSV)']}</a>
            <a class="btn btn-outline" href="<c:out value='${pdfUrl}'/>"><svg class="icon icon-sm" aria-hidden="true"><use href="#i-download"/></svg>${tr['Report (PDF)']}</a>
            <a class="btn btn-outline" href="<c:out value='${xlsxUrl}'/>"><svg class="icon icon-sm" aria-hidden="true"><use href="#i-download"/></svg>${tr['Workbook (Excel)']}</a>
        </div>
    </form>
    <p class="muted">${tr['Requests are counted by the day they were created, technician hours by the day they were planned. Each figure is compared with the period of the same length just before.']}</p>
</section>

<c:set var="m" value="${report.metrics}"/>
<c:set var="previous" value="${report.previousMetrics}"/>
<section class="card findings"><div class="card-head"><h2>${tr['What stands out']}</h2></div>
    <ul><c:forEach items="${report.findings}" var="x"><li><c:out value="${x}"/></li></c:forEach></ul></section>
<div class="stats report-stats">
    <article class="stat"><div class="stat-value">${m.backlog}</div><div class="stat-label">${tr['Open requests']}</div><small class="muted">${tr.of('Before: {0}', previous.backlog)}</small></article>
    <article class="stat"><div class="stat-value"><c:out value="${m.mttrText}" default="—"/></div><div class="stat-label">${tr['Average repair time']}</div><small class="muted">${tr['Before:']} <c:out value="${previous.mttrText}" default="—"/></small></article>
    <article class="stat"><div class="stat-value"><c:out value="${m.responseText}" default="—"/></div><div class="stat-label">${tr['Average response time']}</div><small class="muted">${tr['Before:']} <c:out value="${previous.responseText}" default="—"/></small></article>
    <article class="stat"><div class="stat-value"><c:choose><c:when test="${empty m.slaCompliancePercent}">—</c:when><c:otherwise><fmt:formatNumber value="${m.slaCompliancePercent}" maxFractionDigits="1"/>${tr['%']}</c:otherwise></c:choose></div><div class="stat-label">${tr['Deadlines met']}</div><small class="muted">${tr['Before:']} <c:choose><c:when test="${empty previous.slaCompliancePercent}">—</c:when><c:otherwise><fmt:formatNumber value="${previous.slaCompliancePercent}" maxFractionDigits="1"/>${tr['%']}</c:otherwise></c:choose></small></article>
    <article class="stat"><div class="stat-value">${m.failures}</div><div class="stat-label">${tr['Breakdowns']}</div><small class="muted">${tr.of('Before: {0}', previous.failures)}</small></article>
    <article class="stat"><div class="stat-value"><c:choose><c:when test="${empty m.downtimeHours}">—</c:when><c:otherwise><fmt:formatNumber value="${m.downtimeHours}" maxFractionDigits="1"/></c:otherwise></c:choose></div><div class="stat-label">${tr['Downtime (hours)']}</div><small class="muted">${tr['Before:']} <c:choose><c:when test="${empty previous.downtimeHours}">—</c:when><c:otherwise><fmt:formatNumber value="${previous.downtimeHours}" maxFractionDigits="1"/></c:otherwise></c:choose></small></article>
    <article class="stat"><div class="stat-value"><c:choose><c:when test="${empty m.preventiveRatioPercent}">—</c:when><c:otherwise><fmt:formatNumber value="${m.preventiveRatioPercent}" maxFractionDigits="1"/>${tr['%']}</c:otherwise></c:choose></div><div class="stat-label">${tr['Preventive share']}</div><small class="muted">${tr['Before:']} <c:choose><c:when test="${empty previous.preventiveRatioPercent}">—</c:when><c:otherwise><fmt:formatNumber value="${previous.preventiveRatioPercent}" maxFractionDigits="1"/>${tr['%']}</c:otherwise></c:choose></small></article>
    <article class="stat"><div class="stat-value"><c:choose><c:when test="${empty m.technicianUtilizationPercent}">—</c:when><c:otherwise><fmt:formatNumber value="${m.technicianUtilizationPercent}" maxFractionDigits="1"/>${tr['%']}</c:otherwise></c:choose></div><div class="stat-label">${tr['Technician utilization']}</div><small class="muted">${tr['Before:']} <c:choose><c:when test="${empty previous.technicianUtilizationPercent}">—</c:when><c:otherwise><fmt:formatNumber value="${previous.technicianUtilizationPercent}" maxFractionDigits="1"/>${tr['%']}</c:otherwise></c:choose></small></article>
</div>

<div class="grid-2">
    <section class="card">
        <div class="card-head"><h2>${tr['Breakdowns by machine']}</h2></div>
        <c:if test="${empty report.equipmentMetrics}"><div class="empty">${tr['No breakdown matches these filters.']}</div></c:if>
        <c:if test="${not empty report.equipmentMetrics}">
            <c:set var="maxFailures" value="1"/>
            <c:forEach items="${report.equipmentMetrics}" var="row"><c:if test="${row.failures > maxFailures}"><c:set var="maxFailures" value="${row.failures}"/></c:if></c:forEach>
            <div class="table-wrap"><table class="table"><thead><tr><th>${tr['Machine']}</th><th>${tr['Location']}</th><th>${tr['Breakdowns']}</th><th>${tr['Downtime (hours)']}</th></tr></thead>
                <tbody><c:forEach items="${report.equipmentMetrics}" var="row"><tr>
                    <td><a href="${ctx}/equipment/view?id=${row.equipmentId}"><c:out value="${row.name}"/></a></td>
                    <td><c:out value="${row.location}"/></td><td><div class="with-value"><div class="bar"><span style="width:${row.failures * 100 / maxFailures}%"></span></div>${row.failures}</div></td><td><fmt:formatNumber value="${row.downtimeHours}" maxFractionDigits="1"/></td>
                </tr></c:forEach></tbody></table></div>
        </c:if>
    </section>
    <section class="card">
        <div class="card-head"><h2>${tr['Technician utilization']}</h2></div>
        <c:if test="${empty report.technicianMetrics}"><div class="empty">${tr['No technicians match these filters.']}</div></c:if>
        <c:if test="${not empty report.technicianMetrics}">
            <div class="table-wrap"><table class="table"><thead><tr><th>${tr['Technician']}</th><th>${tr['Scheduled hours']}</th><th>${tr['Utilization']}</th><th>${tr['Previous period']}</th></tr></thead>
                <tbody><c:forEach items="${report.technicianMetrics}" var="row"><tr>
                    <td><c:out value="${row.technician.fullName}"/></td><td><fmt:formatNumber value="${row.scheduledHours}" maxFractionDigits="1"/></td>
                    <td><div class="with-value"><div class="bar"><span style="width:${empty row.utilizationPercent ? 0 : (row.utilizationPercent > 100 ? 100 : row.utilizationPercent)}%"></span></div><span><c:choose><c:when test="${empty row.utilizationPercent}">—</c:when><c:otherwise><fmt:formatNumber value="${row.utilizationPercent}" maxFractionDigits="1"/>${tr['%']}</c:otherwise></c:choose></span></div></td>
                    <td><c:choose><c:when test="${empty row.previousUtilizationPercent}">—</c:when><c:otherwise><fmt:formatNumber value="${row.previousUtilizationPercent}" maxFractionDigits="1"/>${tr['%']}</c:otherwise></c:choose></td>
                </tr></c:forEach></tbody></table></div>
        </c:if>
    </section>
</div>

<section class="card">
    <div class="card-head"><h2>${tr['Requests behind this report']}</h2><span class="muted">${tr.of('{0} matching records', report.totalRequests)}</span></div>
    <c:if test="${empty report.requests}"><div class="empty">${tr['No requests match these filters. Try a wider date range.']}</div></c:if>
    <c:if test="${not empty report.requests}">
        <div class="table-wrap"><table class="table"><thead><tr><th>${tr['Request']}</th><th>${tr['Equipment']}</th><th>${tr['Priority']}</th><th>${tr['Status']}</th><th>${tr['Requester']}</th><th>${tr['Created']}</th><th>${tr['Type']}</th></tr></thead>
            <tbody><c:forEach items="${report.requests}" var="r"><tr>
                <td><a href="${ctx}/requests/view?id=${r.id}">#${r.id} · <c:out value="${tr.written(r.title)}"/></a></td>
                <td><c:out value="${r.equipment.name}"/></td><td><span class="badge pr-${r.priority}">${tr[r.priority.label]}</span></td>
                <td><span class="badge st-${r.status}">${tr[r.status.label]}</span></td>
                <td><c:out value="${r.requester.fullName}"/></td><td class="when">${r.createdAtText}</td>
                <td>${r.preventive ? tr['Preventive'] : tr['Corrective']}</td>
            </tr></c:forEach></tbody></table></div>
        <div class="pagination">
            <c:if test="${report.hasPreviousPage}"><a class="btn btn-outline btn-sm" href="<c:out value='${previousPageUrl}'/>">${tr['Previous']}</a></c:if>
            <span>${tr.of('Page {0} of {1}', report.pageNumber, report.totalPages)}</span>
            <c:if test="${report.hasNextPage}"><a class="btn btn-outline btn-sm" href="<c:out value='${nextPageUrl}'/>">${tr['Next']}</a></c:if>
        </div>
    </c:if>
</section>
<%@ include file="/WEB-INF/views/_footer.jspf" %>
