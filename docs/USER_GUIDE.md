# User guide

Choose **EN** or **FR** at the top of any page. The same switch is on the sign-in page.

* **Employee** — *My requests → New request*: choose equipment, priority, describe the problem. Follow the status on the request page; notifications appear in the sidebar badge. You can cancel while it is NEW/PENDING.
* **Manager** — *Requests*: open a NEW request → **Approve / Put on hold / Reject** (you may change the priority). For APPROVED requests choose a technician (workload shown) and a date → **Assign & schedule**. Follow *Interventions*, *Technicians*, *Reports*.
* **Technician** — *Interventions*: open yours → **Start work** → talk with the **Repair assistant** (describe what you see, answer Yes/No, ask "What should I do?" or "Why?") and tick the steps → add photos before, during and after → explain in **How did you repair it?** → **Finish the repair**. A repair cannot be finished without this explanation.
  Preventive work also requires completing each checklist item before completion is accepted.
* **Admin** — everything above plus *Users* (create, edit, activate/deactivate, roles, specialty/availability) and *Equipment* (add/edit/delete, photo of the machine; deletion is blocked when requests exist — set OUT_OF_SERVICE instead). Reassign a technician's active interventions before deactivating them or changing their role; MAINTENIX lists the work that needs reassignment.

## Knowledge base

* **Employee** — tick the symptoms you noticed when creating a request. When the observation period after the repair is over, open the request and answer **Yes, it is still fixed**, or **The problem came back** at any time.
* **Technician** — from your intervention, open **Diagnosis and repairs**. Mark symptoms as present, absent or not checked, follow the suggested check, confirm or rule out causes, then record each repair you tried with its result. For a simple repair, the form at the bottom of the intervention is enough: it records the cause, the steps and the result together. Completed repairs are frozen.
* **Expert / Manager** — **Knowledge base → Validation** lists returned problems to rule on and repairs nobody confirmed. Experts also give their opinion on solutions of their type of equipment.
* **Manager** — **Insights** shows recurring faults, conflicting solutions and know-how held by one person. **Lists** maintains equipment types, symptoms and causes.
* **Admin** — designates experts in **Lists** and adjusts the model in **Settings**.

Anyone can change their password by clicking their name at the top of the page.

Notifications are created automatically on: new request, review decision, assignment, start, completion, cancellation.

* **Admin/Manager — Preventive plans**: create or edit a plan for equipment with a frequency in days, checklist, estimated duration, next due date, and active status. The background job runs every 15 minutes. It creates one request per due plan, using the plan creator as requester; missed extra dates appear in the equipment's maintenance history. The next due date advances to the first future date. Generated requests have MEDIUM priority and retain the checklist version captured when they were created.

* **Admin/Manager — Reports**: choose a date range and optionally filter by equipment, location, technician, and priority. Review KPI trends, equipment failures/downtime, technician utilization, and the paginated request drill-down. **What stands out** sums up the period in a few sentences. Download the same filtered report as **Data (CSV)**, **Report (PDF)** or **Workbook (Excel)**; the CSV and the workbook also say how each request was repaired. KPI formulas and date semantics are in `REPORTING.md`.
