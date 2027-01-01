# MAINTENIX — Project and Role Guide

## 1. Project in one minute

MAINTENIX is a web-based maintenance management system. Employees report problems with equipment, managers review and assign requests, and technicians record the work through completion. The application keeps request status, intervention progress, equipment maintenance history, and notifications together.

The main workflow is:

```text
Report a problem
  → Review and prioritize
  → Approve and assign a technician
  → Schedule and perform the intervention
  → Record the work and complete the request
  → Keep equipment history and notify relevant users
```

Request statuses include `NEW`, `PENDING`, `APPROVED`, `ASSIGNED`, `IN_PROGRESS`, `COMPLETED`, `REJECTED`, and `CANCELLED`.

## 2. Technology and architecture

- Java 17, Jakarta EE 10, Servlets, JSP, and JSTL
- Hibernate 6.5 / JPA for persistence
- PostgreSQL for application data
- Apache Tomcat 10.1 to host the WAR
- Maven for builds and tests
- BCrypt for password hashing

The application is a server-rendered Servlet/JSP web application, not a separate REST API.

```text
Browser → AuthFilter → Servlet controller → Service → Repository/JPA → PostgreSQL
                                      └──────────────────────→ JSP response
```

Controllers handle HTTP requests and role checks, services implement application rules and transactions, repositories access the database, and entities represent the stored domain data. JSP views are under `WEB-INF` and are not directly accessible.

## 3. Roles and available actions

All permissions are enforced on the server. Hiding a menu item or button is not the only access check.

### EMPLOYEE

- Open the dashboard and view their own maintenance requests.
- Create a request by selecting equipment, choosing a priority, and describing the problem.
- Open the details of a request they submitted and follow its status.
- Cancel their own request while it is `NEW` or `PENDING`.
- Read notifications sent to them and follow a request link when available.
- Log out.

Employees cannot review or assign requests, view other employees' requests, manage equipment, or access staff reports.

### MANAGER

- View all requests and filter by text, status, or priority.
- Review `NEW` or `PENDING` requests:
  - Approve
  - Reject
  - Put on hold (`PENDING`)
  - Set or update priority
- Assign an approved request to an enabled technician and schedule a date/time.
- View all interventions and their details.
- View equipment details and maintenance history (read-only).
- View technician workload.
- View reports for request status, priority, technician workload, completed interventions, and selected equipment history.
- Cancel a non-final request before work is in progress.
- Create a request, read their own notifications, and log out.

Managers cannot manage user accounts, change application settings, or edit equipment.

### TECHNICIAN

- View their assigned interventions and filter the list by status.
- Open only their own assigned intervention details.
- Start an assigned intervention.
- While work is in progress:
  - Save progress from 0% to 99%.
  - Add notes.
  - Record work performed.
  - Complete the intervention; work performed is required.
- View equipment details and maintenance history (read-only).
- View requests assigned to them and read their notifications.
- Create a request and log out.

Starting work changes the equipment status to `UNDER_MAINTENANCE`. Completing work changes it back to `OPERATIONAL` unless other work is in progress or the equipment was marked `OUT_OF_SERVICE`; it also completes the request, records maintenance history, and notifies relevant users.

Technicians cannot update another technician's intervention or access manager reports and user administration.

### ADMIN

Admin has manager capabilities, plus:

- Manage users:
  - Search and filter by role.
  - Create and edit users.
  - Set role, specialty, and technician availability.
  - Activate or deactivate accounts.
  - Reassign any `ASSIGNED` or `IN_PROGRESS` interventions before changing a user's role or deactivating the account; the error lists the affected interventions.
- Manage equipment:
  - Create, view, edit, and delete equipment.
  - Filter by name, serial number, location, or status.
  - Deletion is blocked when requests refer to the equipment; mark it out of service instead.
- Change application settings:
  - Organization name
  - Support email
  - Default priority for new requests

The current interface deactivates accounts rather than deleting users.

## 4. Actions shared across the application

- **Dashboard:** role-aware overview of maintenance activity.
- **Requests:** create, search/filter, paginate, view details, and perform allowed review, assignment, or cancellation actions.
- **Notifications:** view recent notifications and mark all as read. Some notifications contain a direct link to the related request or intervention.
- **Authentication:** log in and log out. Passwords are stored as BCrypt hashes.
- **Security:** server-side role and ownership checks, CSRF checks on POST requests, session renewal at login, and security response headers. Every authenticated request reloads the current account status and role, so disabled users are signed out and role changes apply immediately. Five failed sign-in attempts for the same username/IP within 15 minutes trigger a 15-minute lock; sign-in errors do not reveal whether a username exists.

Notifications are sent to relevant users, not broadcast to every account. For example, new requests notify administrators/managers; an assigned technician and the requester are notified about assignment; requesters are notified when work starts or completes.

## 5. Local demo accounts

`database/sample-data.sql` creates these local demo accounts:

| Username | Role |
|---|---|
| `admin` | ADMIN |
| `manager` | MANAGER |
| `tech1` | TECHNICIAN |
| `tech2` | TECHNICIAN |
| `employee1` | EMPLOYEE |
| `employee2` | EMPLOYEE |
| `employee3` | EMPLOYEE |

The demo accounts share the password `Password123!`. This is for local demonstration only; never use it for a real deployment.

## 6. Current implementation and verification

- Core request, assignment, intervention, equipment-history, notification, and reporting workflows are implemented.
- Advanced intervention planning is implemented: calendar, technician filters, workload and suggestions, guarded reassignment/rescheduling, availability, and configurable SLA deadlines/alerts.
- `mvn clean package` and the automated test counts/status are tracked in `docs/PROJECT_PROGRESS.md` and `docs/TESTING.md`.
- PostgreSQL integration tests cover concurrent assignment, V4/V5 migrations, booking conflicts, unavailability, reassignment/history, and SLA behavior.
- Notification links were corrected for existing demo data and future sample-data setup in `database/migrations/V3__backfill_notification_target_paths.sql` and `database/sample-data.sql`.
- Preventive maintenance, reports with CSV/PDF/XLSX exports, and knowledge management with uncertainty are implemented.

## 7. Known gaps and possible next improvements

The current project is a local development application, not a production deployment. Cross-environment testing and production deployment hardening are outstanding.

Possible product extensions for future discussion:

1. Spare-parts inventory and usage tracking per intervention.
2. QR codes on equipment to open its record or start a request.
3. Photo and document attachments for requests and work.
4. Preventive plans suggested from recurring faults.
5. Email notifications, localization, or a REST API/mobile client.

## 8. Further documentation

- [Project overview](PROJECT_OVERVIEW.md)
- [Architecture](ARCHITECTURE.md)
- [Database design](DATABASE_DESIGN.md)
- [Knowledge management](KNOWLEDGE_MANAGEMENT.md), including the detailed permissions
- [Installation guide](INSTALLATION_GUIDE.md)
- [User guide](USER_GUIDE.md)
- [Testing](TESTING.md)
- [Progress and known limitations](PROJECT_PROGRESS.md)
