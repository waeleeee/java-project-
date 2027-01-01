# MAINTENIX — Overview

MAINTENIX manages the full life of a maintenance intervention inside an organization:
an employee reports a problem on a piece of equipment → a manager reviews and prioritizes it →
a technician is assigned and an intervention is scheduled → the technician records progress and the work performed →
everyone concerned is notified, and the equipment keeps a maintenance history.

Each repair also feeds a knowledge base: symptoms, confirmed causes and validated results help diagnose the next problem,
with the uncertainty of every estimate shown. See `KNOWLEDGE_MANAGEMENT.md`.

## Roles
| Role | Can do |
|---|---|
| ADMIN | Everything a manager does + manage users and equipment |
| MANAGER | Review/approve/reject/hold requests, set priority, assign technicians, schedule, follow interventions, reports |
| TECHNICIAN | See own interventions, start work, update progress, add notes, record work performed, complete |
| EMPLOYEE | Create requests, follow own requests, receive notifications |

## Request life cycle
`NEW → (PENDING) → APPROVED → ASSIGNED → IN_PROGRESS → COMPLETED`, with `REJECTED` (at review) and `CANCELLED`
(before work starts). Rules live in one place: `util/RequestWorkflow.java` (unit-tested).
Starting an intervention sets the equipment to `UNDER_MAINTENANCE`; completion keeps it there while another intervention is still `IN_PROGRESS`, and never overwrites a manual `OUT_OF_SERVICE` status.
