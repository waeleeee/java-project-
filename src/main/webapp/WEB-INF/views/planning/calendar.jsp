<%@ page contentType="text/html;charset=UTF-8" language="java" import="java.time.LocalDate" %>
<%@ include file="/WEB-INF/views/_header.jspf" %>
<div class="page-head">
    <form class="filters" method="get" action="${ctx}/planning">
        <input type="hidden" name="view" value="${view}">
        <input type="date" name="date" aria-label="${tr['Date']}" value="${calendar.periodStart}">
        <c:if test="${roleName != 'TECHNICIAN'}">
            <select name="technicianId" aria-label="${tr['Technician']}"><option value="">${tr['All technicians']}</option>
                <c:forEach items="${technicians}" var="t">
                    <option value="${t.id}" ${selectedTechnicianId == t.id ? 'selected' : ''}><c:out value="${t.fullName}"/></option>
                </c:forEach>
            </select>
        </c:if>
        <select name="equipmentId" aria-label="${tr['Equipment']}"><option value="">${tr['All equipment']}</option>
            <c:forEach items="${equipmentList}" var="e">
                <option value="${e.id}" ${selectedEquipmentId == e.id ? 'selected' : ''}><c:out value="${e.name}"/></option>
            </c:forEach>
        </select>
        <select name="priority" aria-label="${tr['Priority']}"><option value="">${tr['All priorities']}</option>
            <c:forEach items="${priorities}" var="p">
                <option value="${p}" ${selectedPriority == p ? 'selected' : ''}>${tr[p.label]}</option>
            </c:forEach>
        </select>
        <button class="btn btn-outline" type="submit">${tr['Filter']}</button>
    </form>
    <c:if test="${roleName == 'ADMIN' || roleName == 'MANAGER'}">
        <div class="actions-inline">
            <a class="btn btn-outline" href="${ctx}/planning/workload">${tr['Workload and suggestions']}</a>
            <a class="btn btn-outline" href="${ctx}/planning/availability">${tr['Manage unavailability']}</a>
        </div>
    </c:if>
</div>
<section class="card calendar-card">
    <div class="calendar-toolbar">
        <div class="calendar-nav">
            <a class="btn btn-outline btn-sm" href="${ctx}/planning?view=${view}&amp;date=${calendar.previousAnchor}&amp;technicianId=${selectedTechnicianId}&amp;equipmentId=${selectedEquipmentId}&amp;priority=${selectedPriority}" aria-label="${tr['Previous period']}"><svg class="icon icon-sm" aria-hidden="true"><use href="#i-left"/></svg></a>
            <h2><c:out value="${calendar.periodLabel}"/></h2>
            <a class="btn btn-outline btn-sm" href="${ctx}/planning?view=${view}&amp;date=${calendar.nextAnchor}&amp;technicianId=${selectedTechnicianId}&amp;equipmentId=${selectedEquipmentId}&amp;priority=${selectedPriority}" aria-label="${tr['Next period']}"><svg class="icon icon-sm" aria-hidden="true"><use href="#i-right"/></svg></a>
        </div>
        <div class="actions-inline">
            <a class="btn btn-sm ${view == 'week' ? 'btn-primary' : 'btn-outline'}" href="${ctx}/planning?view=week&amp;date=${calendar.periodStart}">${tr['Week']}</a>
            <a class="btn btn-sm ${view == 'month' ? 'btn-primary' : 'btn-outline'}" href="${ctx}/planning?view=month&amp;date=${calendar.periodStart}">${tr['Month']}</a>
        </div>
    </div>
    <div class="calendar-grid">
        <c:forEach items="${calendar.weeks[0].days}" var="day">
            <div class="calendar-weekday"><c:out value="${day.dayName}"/></div>
        </c:forEach>
        <c:forEach items="${calendar.weeks}" var="week">
            <c:forEach items="${week.days}" var="day">
                <div class="calendar-day ${day.inPeriod ? '' : 'outside-period'} ${empty day.interventions ? 'is-free' : ''} ${day.date == LocalDate.now() ? 'is-today' : ''}">
                    <div class="calendar-date"><b>${day.date.dayOfMonth}</b><span><c:out value="${day.dayName}"/></span></div>
                    <c:choose>
                        <c:when test="${empty day.interventions}">
                            <span class="calendar-empty">${tr['No work']}</span>
                        </c:when>
                        <c:otherwise>
                            <c:forEach items="${day.interventions}" var="i">
                                <a class="calendar-event st-${i.status}" href="${ctx}/interventions/view?id=${i.id}">
                                    <strong><c:out value="${fn:substring(i.scheduledDateText, 11, 16)}"/></strong>
                                    <span><c:out value="${tr.written(i.maintenanceRequest.title)}"/></span>
                                    <small><c:out value="${i.technician.fullName}"/> · ${tr[i.maintenanceRequest.priority.label]}</small>
                                </a>
                            </c:forEach>
                        </c:otherwise>
                    </c:choose>
                </div>
            </c:forEach>
        </c:forEach>
    </div>
    <p class="muted calendar-note">${tr['Calendar is limited to one week or month and shows up to 500 matching interventions.']}</p>
</section>
<%@ include file="/WEB-INF/views/_footer.jspf" %>
