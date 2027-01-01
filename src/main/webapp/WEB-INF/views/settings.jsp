<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ include file="/WEB-INF/views/_header.jspf" %>
<section class="card form-card">
    <div class="card-head"><h2>${tr['Organization']}</h2></div>
    <p class="muted">${tr['These settings apply to everyone.']}</p>
    <c:set var="selectedPriority" value="${settings.defaultPriority}"/>
    <c:if test="${not empty formValues}"><c:set var="selectedPriority" value="${formValues.defaultPriority}"/></c:if>
    <form method="post" action="${ctx}/settings/save">
        <input type="hidden" name="_csrf" value="${csrf}">
        <div class="form-grid">
            <div class="form-group">
                <label for="organizationName">${tr['Organization name']} *</label>
                <input id="organizationName" name="organizationName" required maxlength="100"
                       value="<c:out value='${not empty formValues ? formValues.organizationName : settings.organizationName}'/>">
            </div>
            <div class="form-group">
                <label for="supportEmail">${tr['Support email']}</label>
                <input id="supportEmail" name="supportEmail" type="email" maxlength="100"
                       value="<c:out value='${not empty formValues ? formValues.supportEmail : settings.supportEmail}'/>">
            </div>
            <div class="form-group">
                <label for="defaultPriority">${tr['Default request priority']}</label>
                <select id="defaultPriority" name="defaultPriority">
                    <c:forEach items="${priorities}" var="priority">
                        <option value="${priority}" ${selectedPriority == priority.name() ? 'selected' : ''}>
                            ${tr[priority.label]}
                        </option>
                    </c:forEach>
                </select>
            </div>
            <div class="form-section"><h3>${tr['Response targets']}</h3><p class="muted">${tr['Hours allowed before a request counts as overdue, by priority.']}</p></div>
            <div class="form-group">
                <label for="criticalSlaHours">${tr['Critical (hours)']}</label>
                <input id="criticalSlaHours" name="criticalSlaHours" type="number" min="1" max="8760" required
                       value="<c:out value='${not empty formValues ? formValues.criticalSlaHours : settings.slaCriticalHours}'/>">
            </div>
            <div class="form-group">
                <label for="highSlaHours">${tr['High (hours)']}</label>
                <input id="highSlaHours" name="highSlaHours" type="number" min="1" max="8760" required
                       value="<c:out value='${not empty formValues ? formValues.highSlaHours : settings.slaHighHours}'/>">
            </div>
            <div class="form-group">
                <label for="mediumSlaHours">${tr['Medium (hours)']}</label>
                <input id="mediumSlaHours" name="mediumSlaHours" type="number" min="1" max="8760" required
                       value="<c:out value='${not empty formValues ? formValues.mediumSlaHours : settings.slaMediumHours}'/>">
            </div>
            <div class="form-group">
                <label for="lowSlaHours">${tr['Low (hours; 168 is 7 days)']}</label>
                <input id="lowSlaHours" name="lowSlaHours" type="number" min="1" max="8760" required
                       value="<c:out value='${not empty formValues ? formValues.lowSlaHours : settings.slaLowHours}'/>">
            </div>
        </div>
        <div class="form-actions">
            <a class="btn btn-outline" href="${ctx}/dashboard">${tr['Cancel']}</a>
            <button class="btn btn-primary" type="submit">${tr['Save settings']}</button>
        </div>
    </form>
</section>
<section class="card form-card">
    <div class="card-head"><h2>${tr['Knowledge model']}</h2></div>
    <p class="muted">${tr['These are design choices, not scientific constants. Changing them recalculates every estimate; recorded results never change.']}</p>
    <form method="post" action="${ctx}/settings/knowledge">
        <input type="hidden" name="_csrf" value="${csrf}">
        <div class="form-grid">
            <div class="form-group"><label for="minimumCases">${tr['Solved cases needed before causes are ranked']}</label>
                <input id="minimumCases" name="minimumCases" type="number" min="1" max="1000" required value="${knowledge.minimumCases}"></div>
            <div class="form-group"><label for="expertSupportPercent">${tr['Starting value with expert support (%; 50 ignores opinions)']}</label>
                <input id="expertSupportPercent" name="expertSupportPercent" type="number" min="50" max="95" required value="${knowledge.expertSupportPercent}"></div>
            <div class="form-group"><label for="halfLifeMonths">${tr['Months after which a result counts half (0 = never)']}</label>
                <input id="halfLifeMonths" name="halfLifeMonths" type="number" min="0" max="240" required value="${knowledge.halfLifeMonths}"></div>
        </div>
        <div class="form-actions"><button class="btn btn-primary" type="submit">${tr['Save knowledge settings']}</button></div>
    </form>
</section>
<%@ include file="/WEB-INF/views/_footer.jspf" %>
