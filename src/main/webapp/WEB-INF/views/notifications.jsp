<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ include file="/WEB-INF/views/_header.jspf" %>
<div class="page-head">
    <div class="notification-actions">
        <span class="notification-unread">${unreadCount == 0 ? tr['Everything is read'] : unreadCount}${unreadCount == 0 ? '' : tr[' unread']}</span>
        <c:if test="${unreadCount > 0}"><form method="post" action="${ctx}/notifications">
            <input type="hidden" name="_csrf" value="${csrf}">
            <button class="btn btn-outline" type="submit"><svg class="icon icon-sm" aria-hidden="true"><use href="#i-check"/></svg>${tr['Mark all as read']}</button>
        </form></c:if>
    </div>
</div>
<section class="card" aria-label="${tr['Notifications']}">
    <c:if test="${empty items}"><div class="empty">${tr['No notifications yet. Updates about your requests and interventions appear here.']}</div></c:if>
    <ul class="notif" aria-label="${tr['Notification history']}">
<c:forEach items="${items}" var="n">
        <li class="${n.read ? 'is-read' : 'unread'}">
            <span class="notif-icon" aria-hidden="true"><svg class="icon"><use href="#i-${n.read ? 'check' : 'bell'}"/></svg></span>
            <div class="notif-content">
                <div class="notif-title-line">
                    <strong><c:out value="${said[n.title]}"/><c:if test="${!n.read}"><span class="sr-only"> ${tr['(unread)']}</span></c:if></strong>
                    <small><c:out value="${n.createdAtText}"/></small>
                </div>
                <span class="notif-message"><c:out value="${said[n.message]}"/></span>
                <c:if test="${not empty n.targetPath}">
                    <a class="notif-open" href="${ctx}${n.targetPath}">${fn:startsWith(n.targetPath, '/interventions/') ? tr['View intervention'] : tr['Open request']}</a>
                </c:if>
            </div>
        </li>
</c:forEach>
    </ul>
</section>
<%@ include file="/WEB-INF/views/_footer.jspf" %>
