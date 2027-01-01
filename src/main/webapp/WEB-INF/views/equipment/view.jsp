<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ include file="/WEB-INF/views/_header.jspf" %>
<a class="back-link" href="${ctx}/equipment"><svg class="icon icon-sm" aria-hidden="true"><use href="#i-left"/></svg>Equipment</a>
<div class="grid-2">
<section class="card">
    <figure class="machine-photo"><img src="${ctx}${e.picturePath}" alt="<c:out value='${e.name}'/>"><c:if test="${!e.photographed}"><figcaption>Illustration<c:if test="${roleName == 'ADMIN'}"> · <a href="${ctx}/equipment/edit?id=${e.id}#photo">Add the real photo</a></c:if></figcaption></c:if></figure>
    <div class="card-head"><h2><c:out value="${e.name}"/></h2><span class="badge eq-${e.status}">${e.status.label}</span></div>
    <dl class="details">
        <dt>Serial number</dt><dd><c:out value="${e.serialNumber}" default="—"/></dd>
        <dt>Location</dt><dd><c:out value="${e.location}" default="—"/></dd>
        <dt>Required specialty</dt><dd><c:out value="${e.requiredSpecialty}" default="—"/></dd>
        <dt>Type</dt><dd><c:out value="${e.equipmentType.name}" default="—"/></dd>
        <dt>Purchase date</dt><dd>${empty e.purchaseDate ? '—' : e.purchaseDate}</dd>
        <dt>Description</dt><dd><c:out value="${e.description}" default="—"/></dd>
    </dl>
    <div class="form-actions">
        <c:if test="${roleName == 'ADMIN'}"><a class="btn btn-primary" href="${ctx}/equipment/edit?id=${e.id}">Edit</a></c:if>
    </div>
</section>
<section class="card">
    <div class="card-head"><h2>Maintenance history</h2></div>
    <c:if test="${empty history}"><div class="empty">No history yet.</div></c:if>
    <ul class="timeline">
        <c:forEach items="${history}" var="h">
            <li><strong><c:out value="${h.action}"/></strong> <small class="muted">${h.changedAtText}</small><br>
                <span class="muted"><c:out value="${h.details}"/></span></li>
        </c:forEach>
    </ul>
</section>
</div>
<section class="card">
    <div class="card-head"><h2>Related requests</h2></div>
    <c:if test="${empty relatedRequests}"><div class="empty">No requests for this equipment.</div></c:if>
    <c:if test="${not empty relatedRequests}">
    <div class="table-wrap"><table class="table"><thead><tr><th>Title</th><th>Priority</th><th>Status</th><th>Created</th></tr></thead><tbody>
        <c:forEach items="${relatedRequests}" var="r">
            <tr><td><a href="${ctx}/requests/view?id=${r.id}"><c:out value="${r.title}"/></a></td>
                <td><span class="badge pr-${r.priority}">${r.priority.label}</span></td>
                <td><span class="badge st-${r.status}">${r.status.label}</span></td><td class="when">${r.createdAtText}</td></tr>
        </c:forEach></tbody></table></div>
    </c:if>
</section>
<%@ include file="/WEB-INF/views/_footer.jspf" %>
