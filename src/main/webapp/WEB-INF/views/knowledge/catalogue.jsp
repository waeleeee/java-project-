<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ include file="/WEB-INF/views/_header.jspf" %>
<c:set var="tab" value="lists"/><%@ include file="/WEB-INF/views/knowledge/_tabs.jspf" %>
<div class="grid-2">
<section class="card">
    <div class="card-head"><h2>Equipment types</h2></div>
    <p class="muted">The observation period is how long a repair must last before it can count as fully successful.</p>
    <ul class="edit-list"><c:forEach items="${types}" var="t"><li><form method="post" action="${ctx}/catalogue/type">
        <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${t.id}">
        <input name="name" aria-label="Type name" required maxlength="100" value="<c:out value='${t.name}'/>">
        <input class="narrow" type="number" name="observationDays" aria-label="Observation days" min="1" max="365" required value="${t.observationDays}"><span class="muted">days</span>
        <button class="btn btn-outline btn-sm" type="submit">Save</button></form></li></c:forEach>
        <li><form method="post" action="${ctx}/catalogue/type"><input type="hidden" name="_csrf" value="${csrf}">
        <input name="name" aria-label="New type name" required maxlength="100" placeholder="New equipment type">
        <input class="narrow" type="number" name="observationDays" aria-label="Observation days" min="1" max="365" required value="14"><span class="muted">days</span>
        <button class="btn btn-primary btn-sm" type="submit">Add</button></form></li></ul>
</section>
<section class="card">
    <div class="card-head"><h2>Experts</h2></div>
    <p class="muted">Experts can review and publish solutions, and rule on returned problems, for their type of equipment.</p>
    <c:if test="${empty experts}"><div class="empty">No expert designated.</div></c:if>
    <ul class="kv"><c:forEach items="${experts}" var="x"><li><span><c:out value="${x.user.fullName}"/> <span class="muted">· <c:out value="${x.equipmentType.name}"/></span></span>
        <c:if test="${roleName == 'ADMIN'}"><form method="post" action="${ctx}/catalogue/remove-expert" data-confirm="Remove this expert?">
            <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${x.id}"><button class="btn btn-outline btn-sm" type="submit">Remove</button></form></c:if></li></c:forEach></ul>
    <c:if test="${roleName == 'ADMIN'}"><form class="inline-form" method="post" action="${ctx}/catalogue/expert">
        <input type="hidden" name="_csrf" value="${csrf}">
        <select name="userId" aria-label="Technician" required><option value="">Technician…</option><c:forEach items="${possibleExperts}" var="u"><option value="${u.id}"><c:out value="${u.fullName}"/></option></c:forEach></select>
        <select name="equipmentTypeId" aria-label="Equipment type" required><option value="">Equipment type…</option><c:forEach items="${types}" var="t"><option value="${t.id}"><c:out value="${t.name}"/></option></c:forEach></select>
        <button class="btn btn-primary btn-sm" type="submit">Add</button></form></c:if>
</section>
</div>
<div class="grid-2">
<section class="card">
    <div class="card-head"><h2>Symptoms</h2></div>
    <p class="muted">Give symptoms with the same origin the same phenomenon (for example “Air leak” for hissing and for air felt by hand). They then share one vote instead of being counted twice.</p>
    <datalist id="phenomena"><c:forEach items="${symptoms}" var="s"><option value="<c:out value='${s.phenomenon}'/>"></option></c:forEach></datalist>
    <ul class="edit-list"><c:forEach items="${symptoms}" var="s"><li><form method="post" action="${ctx}/catalogue/symptom">
        <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${s.id}">
        <input name="name" aria-label="Symptom" required maxlength="150" value="<c:out value='${s.name}'/>">
        <input name="phenomenon" aria-label="Phenomenon" list="phenomena" required maxlength="100" value="<c:out value='${s.phenomenon}'/>">
        <button class="btn btn-outline btn-sm" type="submit">Save</button></form></li></c:forEach>
        <li><form method="post" action="${ctx}/catalogue/symptom"><input type="hidden" name="_csrf" value="${csrf}">
        <input name="name" aria-label="New symptom" required maxlength="150" placeholder="New symptom">
        <input name="phenomenon" aria-label="Phenomenon" list="phenomena" required maxlength="100" placeholder="Phenomenon">
        <button class="btn btn-primary btn-sm" type="submit">Add</button></form></li></ul>
</section>
<section class="card">
    <div class="card-head"><h2>Causes</h2></div>
    <ul class="edit-list"><c:forEach items="${causes}" var="cause"><li><form method="post" action="${ctx}/catalogue/cause">
        <input type="hidden" name="_csrf" value="${csrf}"><input type="hidden" name="id" value="${cause.id}">
        <input name="name" aria-label="Cause" required maxlength="150" value="<c:out value='${cause.name}'/>">
        <input name="description" aria-label="Description" maxlength="500" placeholder="Description" value="<c:out value='${cause.description}'/>">
        <button class="btn btn-outline btn-sm" type="submit">Save</button></form></li></c:forEach>
        <li><form method="post" action="${ctx}/catalogue/cause"><input type="hidden" name="_csrf" value="${csrf}">
        <input name="name" aria-label="New cause" required maxlength="150" placeholder="New cause">
        <input name="description" aria-label="Description" maxlength="500" placeholder="Description">
        <button class="btn btn-primary btn-sm" type="submit">Add</button></form></li></ul>
</section>
</div>
<%@ include file="/WEB-INF/views/_footer.jspf" %>
