<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ include file="/WEB-INF/views/_header.jspf" %>
<section class="card form-card">
    <p class="muted">These settings apply across the application.</p>
    <c:set var="selectedPriority" value="${settings.defaultPriority}"/>
    <c:if test="${not empty formValues}"><c:set var="selectedPriority" value="${formValues.defaultPriority}"/></c:if>
    <form method="post" action="${ctx}/settings/save">
        <input type="hidden" name="_csrf" value="${csrf}">
        <div class="form-grid">
            <div class="form-group">
                <label for="organizationName">Organization name *</label>
                <input id="organizationName" name="organizationName" required maxlength="100"
                       value="<c:out value='${not empty formValues ? formValues.organizationName : settings.organizationName}'/>">
            </div>
            <div class="form-group">
                <label for="supportEmail">Support email</label>
                <input id="supportEmail" name="supportEmail" type="email" maxlength="100"
                       value="<c:out value='${not empty formValues ? formValues.supportEmail : settings.supportEmail}'/>">
            </div>
            <div class="form-group">
                <label for="defaultPriority">Default request priority</label>
                <select id="defaultPriority" name="defaultPriority">
                    <c:forEach items="${priorities}" var="priority">
                        <option value="${priority}" ${selectedPriority == priority.name() ? 'selected' : ''}>
                            ${priority}
                        </option>
                    </c:forEach>
                </select>
            </div>
            <div class="form-group">
                <label for="criticalSlaHours">CRITICAL SLA (hours)</label>
                <input id="criticalSlaHours" name="criticalSlaHours" type="number" min="1" max="8760" required
                       value="<c:out value='${not empty formValues ? formValues.criticalSlaHours : settings.slaCriticalHours}'/>">
            </div>
            <div class="form-group">
                <label for="highSlaHours">HIGH SLA (hours)</label>
                <input id="highSlaHours" name="highSlaHours" type="number" min="1" max="8760" required
                       value="<c:out value='${not empty formValues ? formValues.highSlaHours : settings.slaHighHours}'/>">
            </div>
            <div class="form-group">
                <label for="mediumSlaHours">MEDIUM SLA (hours)</label>
                <input id="mediumSlaHours" name="mediumSlaHours" type="number" min="1" max="8760" required
                       value="<c:out value='${not empty formValues ? formValues.mediumSlaHours : settings.slaMediumHours}'/>">
            </div>
            <div class="form-group">
                <label for="lowSlaHours">LOW SLA (hours; default 168 = 7 days)</label>
                <input id="lowSlaHours" name="lowSlaHours" type="number" min="1" max="8760" required
                       value="<c:out value='${not empty formValues ? formValues.lowSlaHours : settings.slaLowHours}'/>">
            </div>
        </div>
        <div class="form-actions">
            <a class="btn btn-outline" href="${ctx}/dashboard">Cancel</a>
            <button class="btn btn-primary" type="submit">Save settings</button>
        </div>
    </form>
</section>
<%@ include file="/WEB-INF/views/_footer.jspf" %>
