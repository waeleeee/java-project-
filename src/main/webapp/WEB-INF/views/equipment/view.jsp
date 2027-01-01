<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ include file="/WEB-INF/views/_header.jspf" %>
<a class="back-link" href="${ctx}/equipment"><svg class="icon icon-sm" aria-hidden="true"><use href="#i-left"/></svg>${tr['Equipment']}</a>
<div class="grid-2">
<section class="card">
    <figure class="machine-photo"><img src="${ctx}${e.picturePath}" alt="<c:out value='${e.name}'/>"><c:if test="${!e.photographed}"><figcaption>${tr['Illustration']}<c:if test="${roleName == 'ADMIN'}"> · <a href="${ctx}/equipment/edit?id=${e.id}#photo">${tr['Add the real photo']}</a></c:if></figcaption></c:if></figure>
    <div class="card-head"><h2><c:out value="${e.name}"/></h2><span class="badge eq-${e.status}">${tr[e.status.label]}</span></div>
    <dl class="details">
        <dt>${tr['Serial number']}</dt><dd><c:out value="${e.serialNumber}" default="—"/></dd>
        <dt>${tr['Location']}</dt><dd><c:out value="${e.location}" default="—"/></dd>
        <dt>${tr['Required specialty']}</dt><dd><c:out value="${tr[e.requiredSpecialty]}" default="—"/></dd>
        <dt>${tr['Type']}</dt><dd><c:out value="${tr[e.equipmentType.name]}" default="—"/></dd>
        <dt>${tr['Purchase date']}</dt><dd>${empty e.purchaseDate ? '—' : e.purchaseDate}</dd>
        <dt>${tr['Description']}</dt><dd><c:out value="${tr.written(e.description)}" default="—"/></dd>
    </dl>
    <div class="form-actions">
        <c:if test="${roleName == 'ADMIN'}"><a class="btn btn-primary" href="${ctx}/equipment/edit?id=${e.id}">${tr['Edit']}</a></c:if>
    </div>
</section>
<section class="card">
    <div class="card-head"><h2>${tr['Maintenance history']}</h2></div>
    <c:if test="${empty history}"><div class="empty">${tr['No history yet.']}</div></c:if>
    <ul class="timeline">
        <c:forEach items="${history}" var="h">
            <li><strong><c:out value="${said[h.action]}"/></strong> <small class="muted">${h.changedAtText}</small><br>
                <span class="muted"><c:out value="${h.action == 'Intervention completed' ? tr.written(h.details) : said[h.details]}"/></span></li>
        </c:forEach>
    </ul>
</section>
</div>
<section class="card">
    <div class="card-head"><h2>${tr['Related requests']}</h2></div>
    <c:if test="${empty relatedRequests}"><div class="empty">${tr['No requests for this equipment.']}</div></c:if>
    <c:if test="${not empty relatedRequests}">
    <div class="table-wrap"><table class="table"><thead><tr><th>${tr['Title']}</th><th>${tr['Priority']}</th><th>${tr['Status']}</th><th>${tr['Created']}</th></tr></thead><tbody>
        <c:forEach items="${relatedRequests}" var="r">
            <tr><td><a href="${ctx}/requests/view?id=${r.id}"><c:out value="${tr.written(r.title)}"/></a></td>
                <td><span class="badge pr-${r.priority}">${tr[r.priority.label]}</span></td>
                <td><span class="badge st-${r.status}">${tr[r.status.label]}</span></td><td class="when">${r.createdAtText}</td></tr>
        </c:forEach></tbody></table></div>
    </c:if>
</section>
<%@ include file="/WEB-INF/views/_footer.jspf" %>
