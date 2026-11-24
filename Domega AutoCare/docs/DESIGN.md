# PMS design notes

## Scope
Preventive maintenance only: Basic, Standard and Full PMS. No collision, bodywork, accident or major repairs.

## Domain model
Customer 1-* Vehicle 1-* Appointment *-1 ServicePackage (BASIC/STANDARD/FULL)
Appointment *-1 Mechanic (optional until check-in), 1-* InspectionResult, 1-* MaintenanceProcedure, 1-* Payment (each with a receipt number).
ServiceItem belongs to the lowest tier that includes it; a package covers every active item of its tier and below.
InspectionResult copies the item name at check-in, so renaming a service item never rewrites history.

## Decisions (change if your instructor/client disagrees)
* Roles: ROLE_USER (registered, no shop access), ROLE_STAFF, ROLE_ADMIN. Self-registration cannot reach customer data.
* Mechanics are records, not login accounts.
* Price is snapshotted onto the appointment at booking; extra parts are `additionalCost` on a procedure.
* Payments only after completion; partial payments allowed; one receipt per payment.
* Inspection statuses: PENDING (system), GOOD, NEEDS_ATTENTION, NEEDS_REPLACEMENT, plus NOT_APPLICABLE (e.g. spark plugs on a diesel).
* Due logic: a higher package satisfies a lower one; defaults 5k km/6 mo, 10k/12 mo, 20k/24 mo (editable per package).
* Currency is not stored (assumed PHP).
