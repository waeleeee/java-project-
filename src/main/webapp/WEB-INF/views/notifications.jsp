<%@ page contentType="text/html;charset=UTF-8" language="java" %>
<%@ include file="/WEB-INF/views/_header.jspf" %>
<div class="notification-page-head">
    <div class="notification-heading">
        <span class="eyebrow">ACTIVITY CENTER</span>
        <h2>Stay in the loop</h2>
        <p>Important updates about requests, equipment, and interventions.</p>
    </div>
    <div class="notification-actions">
        <span class="notification-unread"><span aria-hidden="true"></span>${unreadCount} unread</span>
        <form method="post" action="${ctx}/notifications">
            <input type="hidden" name="_csrf" value="${csrf}">
            <button class="btn btn-outline" type="submit"><span aria-hidden="true">✓</span> Mark all as read</button>
        </form>
    </div>
</div>
<section class="card notifications-card" aria-label="Recent notifications">
    <div class="notifications-card-head">
        <div>
            <h2>Recent activity</h2>
            <p>Your latest workspace updates</p>
        </div>
        <span class="activity-live"><span aria-hidden="true"></span> LIVE FEED</span>
    </div>
    <c:if test="${empty items}">
        <div class="notification-empty">
            <span aria-hidden="true">✦</span>
            <strong>You're all caught up</strong>
            <p>New updates will appear here as they happen.</p>
        </div>
    </c:if>
    <ul class="notif" aria-label="Notification history">
<c:forEach items="${items}" var="n">
        <li class="${n.read ? 'is-read' : 'unread'}">
            <span class="notif-icon" aria-hidden="true">${n.read ? '✓' : '✦'}</span>
            <div class="notif-content">
                <div class="notif-title-line">
                    <strong><c:out value="${n.title}"/></strong>
                    <c:if test="${!n.read}"><span class="notif-new">NEW</span></c:if>
                </div>
                <span class="notif-message"><c:out value="${n.message}"/></span>
                <small><span aria-hidden="true">◷</span><c:out value="${n.createdAtText}"/></small>
                <c:if test="${not empty n.targetPath}">
                    <a class="notif-open" href="${ctx}${n.targetPath}">
                        ${fn:startsWith(n.targetPath, '/interventions/') ? 'View intervention' : 'Open request'} →
                    </a>
                </c:if>
            </div>
            <c:if test="${!n.read}"><span class="notif-dot" aria-label="Unread"></span></c:if>
        </li>
</c:forEach>
    </ul>
</section>
<%@ include file="/WEB-INF/views/_footer.jspf" %>
