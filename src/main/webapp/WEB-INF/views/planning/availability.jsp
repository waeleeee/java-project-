<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ include file="/WEB-INF/views/_header.jspf" %>
<section class="card form-card">
    <div class="card-head"><h2>${tr['Block unavailable time']}</h2></div>
    <p class="muted">${tr['A period cannot overlap active scheduled work. Reschedule that work first; booking overrides are disabled.']}</p>
    <form method="post" action="${ctx}/planning/availability">
        <input type="hidden" name="_csrf" value="${csrf}">
        <div class="form-grid">
            <div class="form-group"><label for="technicianId">${tr['Technician']} *</label>
                <select id="technicianId" name="technicianId" required><option value="">${tr['Select technician']}</option>
                    <c:forEach items="${technicians}" var="t">
                        <option value="${t.id}"><c:out value="${t.fullName}"/> · <c:out value="${tr[t.specialty]}" default="—"/></option>
                    </c:forEach>
                </select>
            </div>
            <div class="form-group"><label for="startDate">${tr['Starts']} *</label>
                <input id="startDate" type="datetime-local" name="startDate" required value="<c:out value='${formValues.startDate}'/>">
            </div>
            <div class="form-group"><label for="endDate">${tr['Ends']} *</label>
                <input id="endDate" type="datetime-local" name="endDate" required value="<c:out value='${formValues.endDate}'/>">
            </div>
            <div class="form-group full"><label for="reason">${tr['Reason']} *</label>
                <textarea id="reason" name="reason" maxlength="500" required><c:out value="${formValues.reason}"/></textarea>
            </div>
        </div>
        <div class="form-actions"><a class="btn btn-outline" href="${ctx}/planning">${tr['Calendar']}</a>
            <button class="btn btn-primary" type="submit">${tr['Save unavailability']}</button></div>
    </form>
</section>
<section class="card">
    <div class="card-head"><h2>${tr['Upcoming unavailability']}</h2></div>
    <c:choose><c:when test="${empty unavailability}"><div class="empty">${tr['No upcoming unavailable periods.']}</div></c:when>
    <c:otherwise><div class="table-wrap"><table class="table">
        <thead><tr><th>${tr['Technician']}</th><th>${tr['Starts']}</th><th>${tr['Ends']}</th><th>${tr['Reason']}</th><th>${tr['Entered by']}</th></tr></thead>
        <tbody><c:forEach items="${unavailability}" var="u">
            <tr><td><c:out value="${u.technician.fullName}"/></td><td class="when">${u.startsAtText}</td><td class="when">${u.endsAtText}</td>
                <td><c:out value="${tr.written(u.reason)}"/></td><td><c:out value="${u.createdBy.fullName}"/></td></tr>
        </c:forEach></tbody>
    </table></div></c:otherwise></c:choose>
</section>
<%@ include file="/WEB-INF/views/_footer.jspf" %>
