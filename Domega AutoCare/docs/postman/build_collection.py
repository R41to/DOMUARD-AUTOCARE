"""Builds docs/postman/iacademy-pms.postman_collection.json.

Run:  python docs/postman/build_collection.py
Then import the JSON into Postman (or run it with newman). Requests are in workflow order, so
"Run collection" walks the whole booking-to-receipt flow; every request has tests.
"""
import json
from pathlib import Path

def req(name, method, path, body=None, tests=(), token="token", prerequest=None, query=None):
    url_raw = "{{baseUrl}}" + path + ("?" + "&".join(f"{k}={v}" for k, v in query.items()) if query else "")
    r = {
        "name": name,
        "request": {
            "method": method,
            "header": [{"key": "Content-Type", "value": "application/json"}] if body is not None else [],
            "url": {"raw": url_raw, "host": ["{{baseUrl}}"], "path": [p for p in path.strip("/").split("/")],
                    **({"query": [{"key": k, "value": str(v)} for k, v in query.items()]} if query else {})},
        },
        "event": [],
    }
    if token:
        r["request"]["auth"] = {"type": "bearer", "bearer": [{"key": "token", "value": "{{" + token + "}}", "type": "string"}]}
    else:
        r["request"]["auth"] = {"type": "noauth"}
    if body is not None:
        r["request"]["body"] = {"mode": "raw", "raw": json.dumps(body, indent=2) if not isinstance(body, str) else body,
                                "options": {"raw": {"language": "json"}}}
    if tests:
        r["event"].append({"listen": "test", "script": {"type": "text/javascript", "exec": list(tests)}})
    if prerequest:
        r["event"].append({"listen": "prerequest", "script": {"type": "text/javascript", "exec": list(prerequest)}})
    return r

def status(code, label=None):
    return f'pm.test("{label or "Status " + str(code)}", () => pm.response.to.have.status({code}));'

def field_error(field):
    return f'pm.test("fieldErrors.{field} explains the problem", () => pm.expect(pm.response.json().fieldErrors).to.have.property("{field}"));'

def save(var, expr="pm.response.json().id"):
    return f'pm.collectionVariables.set("{var}", {expr});'

def folder(name, items, description=""):
    return {"name": name, "description": description, "item": items}

# Dates are computed before every request, in local time, as the API expects (LocalDateTime, no zone).
DATES = [
    "const pad = (n) => String(n).padStart(2, '0');",
    "const at = (days, hour) => { const d = new Date(); d.setDate(d.getDate() + days); d.setHours(hour, 0, 0, 0);",
    "  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:00:00`; };",
    "pm.collectionVariables.set('tomorrow9', at(1, 9));",
    "pm.collectionVariables.set('tomorrow13', at(1, 13));",
    "pm.collectionVariables.set('nextWeek9', at(7, 9));",
    "pm.collectionVariables.set('yesterday9', at(-1, 9));",
    "pm.collectionVariables.set('today', at(0, 0).slice(0, 10));",
    "pm.collectionVariables.set('runId', pm.collectionVariables.get('runId') || String(Date.now()).slice(-6));",
]

auth = folder("1. Auth", [
    req("Login as admin (saves {{token}})", "POST", "/api/auth/login",
        {"email": "admin@pms.test", "password": "Password123!"}, token=None,
        tests=[status(200), 'pm.test("Returns a token", () => pm.expect(pm.response.json().token).to.be.a("string"));',
               save("token", "pm.response.json().token")]),
    req("Login as staff (saves {{staffToken}})", "POST", "/api/auth/login",
        {"email": "staff@pms.test", "password": "Password123!"}, token=None,
        tests=[status(200), save("staffToken", "pm.response.json().token")]),
    req("Login as new user with no shop access (saves {{userToken}})", "POST", "/api/auth/login",
        {"email": "newuser@pms.test", "password": "Password123!"}, token=None,
        tests=[status(200), save("userToken", "pm.response.json().token")]),
    req("Register a new account", "POST", "/api/auth/register",
        '{\n  "firstName": "Postman",\n  "lastName": "Tester",\n  "email": "postman.{{runId}}@example.com",\n  "password": "Secret123"\n}',
        token=None, tests=[status(201)]),
    req("ERROR 401 – wrong password", "POST", "/api/auth/login",
        {"email": "admin@pms.test", "password": "not-the-password"}, token=None, tests=[status(401)]),
    req("ERROR 400 – invalid email on login", "POST", "/api/auth/login",
        {"email": "not-an-email", "password": "Password123!"}, token=None, tests=[status(400), field_error("email")]),
    req("My profile", "GET", "/api/users/me",
        tests=[status(200), 'pm.test("No password in the profile", () => pm.expect(pm.response.json()).to.not.have.property("password"));']),
])

public = folder("2. Public website", [
    req("Active packages (no token)", "GET", "/api/public/packages", token=None,
        tests=[status(200), 'pm.test("Three packages", () => pm.expect(pm.response.json()).to.have.lengthOf(3));']),
    req("Shop info (no token)", "GET", "/api/public/site-info", token=None, tests=[status(200)]),
])

customers = folder("3. Customers", [
    req("Create customer (saves {{customerId}})", "POST", "/api/customers",
        '{\n  "firstName": "Ana",\n  "lastName": "Garcia {{runId}}",\n  "email": "ana.{{runId}}@example.com",\n  "phone": "0920 123 4567",\n  "address": "Cebu City"\n}',
        tests=[status(201), save("customerId")]),
    req("List customers with search", "GET", "/api/customers", query={"q": "Garcia"},
        tests=[status(200), 'pm.test("Finds the new customer", () => pm.expect(pm.response.json().map(c => c.id)).to.include(Number(pm.collectionVariables.get("customerId"))));']),
    req("Get customer", "GET", "/api/customers/{{customerId}}", tests=[status(200)]),
    req("Update customer", "PUT", "/api/customers/{{customerId}}",
        '{\n  "firstName": "Ana",\n  "lastName": "Garcia {{runId}}",\n  "email": "ana.{{runId}}@example.com",\n  "phone": "0920 765 4321",\n  "address": "Mandaue City"\n}',
        tests=[status(200), 'pm.test("Address updated", () => pm.expect(pm.response.json().address).to.eql("Mandaue City"));']),
    req("ERROR 400 – bad phone number", "POST", "/api/customers",
        {"firstName": "Bad", "lastName": "Phone", "phone": "call me"}, tests=[status(400), field_error("phone")]),
    req("ERROR 400 – bad phone on update (path + body validation)", "PUT", "/api/customers/{{customerId}}",
        {"firstName": "Ana", "lastName": "Garcia", "phone": "x"}, tests=[status(400), field_error("phone")]),
    req("ERROR 404 – customer not found", "GET", "/api/customers/999999", tests=[status(404)]),
    req("ERROR 401 – no token", "GET", "/api/customers", token=None, tests=[status(401)]),
    req("ERROR 403 – staff cannot delete customers", "DELETE", "/api/customers/{{customerId}}", token="staffToken", tests=[status(403)]),
])

vehicles = folder("4. Vehicles", [
    req("Create vehicle (saves {{vehicleId}})", "POST", "/api/vehicles",
        '{\n  "customerId": {{customerId}},\n  "plateNumber": "PM {{runId}}",\n  "make": "Toyota",\n  "model": "Vios",\n  "year": 2020,\n  "color": "Silver",\n  "fuelType": "GASOLINE",\n  "transmission": "AUTOMATIC",\n  "odometerKm": 40000\n}',
        tests=[status(201), save("vehicleId")]),
    req("Customer's vehicles", "GET", "/api/customers/{{customerId}}/vehicles", tests=[status(200)]),
    req("List vehicles with search", "GET", "/api/vehicles", query={"q": "Vios"}, tests=[status(200)]),
    req("ERROR 400 – invalid VIN", "PUT", "/api/vehicles/{{vehicleId}}",
        '{\n  "customerId": {{customerId}},\n  "plateNumber": "PM {{runId}}",\n  "make": "Toyota",\n  "model": "Vios",\n  "year": 2020,\n  "vin": "TOO-SHORT",\n  "fuelType": "GASOLINE",\n  "transmission": "AUTOMATIC",\n  "odometerKm": 40000\n}',
        tests=[status(400), field_error("vin")]),
    req("ERROR 409 – customer with vehicles cannot be deleted", "DELETE", "/api/customers/{{customerId}}", tests=[status(409)]),
    req("PMS schedule before any service", "GET", "/api/vehicles/{{vehicleId}}/pms-schedule",
        tests=[status(200), 'pm.test("Basic is recommended", () => pm.expect(pm.response.json().recommendedPackage).to.eql("BASIC"));']),
])

packages = folder("5. Packages and service items", [
    req("List packages (saves package ids)", "GET", "/api/packages",
        tests=[status(200),
               'const byTier = Object.fromEntries(pm.response.json().map(p => [p.tier, p.id]));',
               'pm.collectionVariables.set("basicId", byTier.BASIC);',
               'pm.collectionVariables.set("standardId", byTier.STANDARD);',
               'pm.collectionVariables.set("fullId", byTier.FULL);',
               'pm.test("Basic 11, Standard 22, Full 35 items", () => pm.expect(pm.response.json().map(p => p.itemCount)).to.eql([11, 22, 35]));']),
    req("Items in Full PMS", "GET", "/api/packages/{{fullId}}/items",
        tests=[status(200), 'pm.test("35 items", () => pm.expect(pm.response.json()).to.have.lengthOf(35));']),
    req("Service items added by Standard", "GET", "/api/service-items", query={"tier": "STANDARD"}, tests=[status(200)]),
    req("ERROR 403 – staff cannot change prices", "PUT", "/api/packages/{{basicId}}",
        {"name": "Basic PMS", "price": 1, "intervalKm": 5000, "intervalMonths": 6, "durationMinutes": 60, "active": True},
        token="staffToken", tests=[status(403)]),
    req("ERROR 400 – negative price", "PUT", "/api/packages/{{basicId}}",
        {"name": "Basic PMS", "price": -5, "intervalKm": 5000, "intervalMonths": 6, "durationMinutes": 60, "active": True},
        tests=[status(400), field_error("price")]),
    req("ERROR 404 – package not found", "GET", "/api/packages/999", tests=[status(404)]),
])

mechanics = folder("6. Mechanics", [
    req("Add mechanic (saves {{mechanicId}})", "POST", "/api/mechanics",
        '{\n  "firstName": "Postman",\n  "lastName": "Mechanic {{runId}}",\n  "phone": "0917 000 1111",\n  "active": true\n}',
        tests=[status(201), save("mechanicId")]),
    req("Active mechanics", "GET", "/api/mechanics", query={"activeOnly": "true"}, tests=[status(200)]),
    req("ERROR 403 – staff cannot add mechanics", "POST", "/api/mechanics",
        {"firstName": "No", "lastName": "Access"}, token="staffToken", tests=[status(403)]),
])

appointments = folder("7. Appointments", [
    req("Book Basic PMS, no mechanic yet (saves {{appointmentId}})", "POST", "/api/appointments",
        '{\n  "vehicleId": {{vehicleId}},\n  "packageId": {{basicId}},\n  "scheduledAt": "{{tomorrow9}}",\n  "notes": "Booked from Postman"\n}',
        tests=[status(201), save("appointmentId"),
               'pm.test("Price locked in", () => pm.expect(Number(pm.response.json().quotedPrice)).to.be.above(0));']),
    req("Book Standard PMS next week (saves {{standardAppointmentId}})", "POST", "/api/appointments",
        '{\n  "vehicleId": {{vehicleId}},\n  "packageId": {{standardId}},\n  "scheduledAt": "{{nextWeek9}}"\n}',
        tests=[status(201), save("standardAppointmentId")]),
    req("Cancel the Standard booking", "POST", "/api/appointments/{{standardAppointmentId}}/cancel",
        {"reason": "Customer chose Basic"}, tests=[status(200),
        'pm.test("Cancelled", () => pm.expect(pm.response.json().status).to.eql("CANCELLED"));']),
    req("Book Full PMS next week, then cancel it (saves {{fullAppointmentId}})", "POST", "/api/appointments",
        '{\n  "vehicleId": {{vehicleId}},\n  "packageId": {{fullId}},\n  "mechanicId": {{mechanicId}},\n  "scheduledAt": "{{nextWeek9}}"\n}',
        tests=[status(201), save("fullAppointmentId")]),
    req("Cancel the Full booking", "POST", "/api/appointments/{{fullAppointmentId}}/cancel", {}, tests=[status(200)]),
    req("ERROR 400 – booking in the past", "POST", "/api/appointments",
        '{\n  "vehicleId": {{vehicleId}},\n  "packageId": {{basicId}},\n  "scheduledAt": "{{yesterday9}}"\n}', tests=[status(400)]),
    req("ERROR 409 – vehicle double-booked", "POST", "/api/appointments",
        '{\n  "vehicleId": {{vehicleId}},\n  "packageId": {{basicId}},\n  "scheduledAt": "{{tomorrow9}}"\n}', tests=[status(409)]),
    req("ERROR 409 – check in without a mechanic", "POST", "/api/appointments/{{appointmentId}}/start",
        {"odometerKm": 42500}, tests=[status(409)]),
    req("Assign mechanic", "PUT", "/api/appointments/{{appointmentId}}/mechanic",
        '{\n  "mechanicId": {{mechanicId}}\n}', tests=[status(200)]),
    req("Reschedule to the afternoon", "PUT", "/api/appointments/{{appointmentId}}",
        '{\n  "packageId": {{basicId}},\n  "scheduledAt": "{{tomorrow13}}",\n  "notes": "Moved to 1 PM"\n}', tests=[status(200)]),
    req("ERROR 400 – odometer lower than last reading", "POST", "/api/appointments/{{appointmentId}}/start",
        {"odometerKm": 100}, tests=[status(400)]),
    req("Check in with odometer (creates checklist)", "POST", "/api/appointments/{{appointmentId}}/start",
        {"odometerKm": 42500}, tests=[status(200),
        'pm.test("In progress", () => pm.expect(pm.response.json().status).to.eql("IN_PROGRESS"));']),
    req("List appointments in progress", "GET", "/api/appointments", query={"status": "IN_PROGRESS"}, tests=[status(200)]),
])

checklist = folder("8. Inspection checklist", [
    req("Get checklist (saves result ids)", "GET", "/api/appointments/{{appointmentId}}/checklist",
        tests=[status(200),
               'const rows = pm.response.json();',
               'pm.test("11 pending items for Basic", () => { pm.expect(rows).to.have.lengthOf(11); pm.expect(rows.every(r => r.status === "PENDING")).to.be.true; });',
               'pm.collectionVariables.set("firstResultId", rows[0].id);',
               'pm.collectionVariables.set("otherResultIds", JSON.stringify(rows.slice(1).map(r => r.id)));']),
    req("Update one item", "PUT", "/api/appointments/{{appointmentId}}/checklist/{{firstResultId}}",
        {"status": "NEEDS_ATTENTION", "remarks": "Oil was very dark"}, tests=[status(200)]),
    req("ERROR 409 – complete while items are pending", "POST", "/api/appointments/{{appointmentId}}/complete",
        tests=[status(409)]),
    req("Update the rest in bulk", "PUT", "/api/appointments/{{appointmentId}}/checklist",
        '{{bulkBody}}',
        prerequest=['const ids = JSON.parse(pm.collectionVariables.get("otherResultIds"));',
                    'pm.collectionVariables.set("bulkBody", JSON.stringify({ results: ids.map(id => ({ resultId: id, status: "GOOD" })) }));'],
        tests=[status(200), 'pm.test("Nothing left pending", () => pm.expect(pm.response.json().every(r => r.status !== "PENDING")).to.be.true);']),
])

procedures = folder("9. Procedures", [
    req("Record a procedure with an extra charge (saves {{procedureId}})", "POST", "/api/appointments/{{appointmentId}}/procedures",
        {"description": "Replaced oil and filter, 4 L 5W-30", "additionalCost": 350.00}, tests=[status(201), save("procedureId")]),
    req("Record a procedure by mistake", "POST", "/api/appointments/{{appointmentId}}/procedures",
        {"description": "Recorded by mistake"}, tests=[status(201), save("mistakeId")]),
    req("Remove the mistaken procedure", "DELETE", "/api/appointments/{{appointmentId}}/procedures/{{mistakeId}}", tests=[status(204)]),
    req("List procedures", "GET", "/api/appointments/{{appointmentId}}/procedures",
        tests=[status(200), 'pm.test("One procedure left", () => pm.expect(pm.response.json()).to.have.lengthOf(1));']),
    req("ERROR 409 – payment before completion", "POST", "/api/appointments/{{appointmentId}}/payments",
        {"amount": 100, "method": "CASH"}, tests=[status(409)]),
    req("Complete the service", "POST", "/api/appointments/{{appointmentId}}/complete",
        tests=[status(200), 'pm.test("Completed", () => pm.expect(pm.response.json().status).to.eql("COMPLETED"));']),
])

payments = folder("10. Payments and receipts", [
    req("Billing summary", "GET", "/api/appointments/{{appointmentId}}/billing",
        tests=[status(200), 'const b = pm.response.json();',
               'pm.test("Total = package + extra", () => pm.expect(Number(b.total)).to.eql(Number(b.packagePrice) + 350));',
               'pm.collectionVariables.set("balance", b.balance);']),
    req("ERROR 400 – overpayment", "POST", "/api/appointments/{{appointmentId}}/payments",
        {"amount": 999999, "method": "CASH"}, tests=[status(400)]),
    req("Partial payment by GCash (saves {{paymentId}})", "POST", "/api/appointments/{{appointmentId}}/payments",
        {"amount": 1000, "method": "GCASH", "reference": "GC-123456"},
        tests=[status(201), save("paymentId"),
               'pm.test("Partly paid", () => pm.expect(pm.response.json().billing.paymentStatus).to.eql("PARTIAL"));']),
    req("Pay the balance in cash (saves {{finalPaymentId}})", "POST", "/api/appointments/{{appointmentId}}/payments",
        '{\n  "amount": {{remaining}},\n  "method": "CASH"\n}',
        prerequest=['pm.collectionVariables.set("remaining", (Number(pm.collectionVariables.get("balance")) - 1000).toFixed(2));'],
        tests=[status(201), save("finalPaymentId"),
               'pm.test("Paid in full", () => pm.expect(pm.response.json().billing.paymentStatus).to.eql("PAID"));']),
    req("ERROR 409 – already fully paid", "POST", "/api/appointments/{{appointmentId}}/payments",
        {"amount": 1, "method": "CASH"}, tests=[status(409)]),
    req("Receipt for the first payment", "GET", "/api/payments/{{paymentId}}/receipt",
        tests=[status(200), 'pm.test("Shows the balance at that time", () => pm.expect(Number(pm.response.json().balance)).to.be.above(0));']),
    req("Receipt for the final payment", "GET", "/api/payments/{{finalPaymentId}}/receipt",
        tests=[status(200), 'pm.test("Zero balance", () => pm.expect(Number(pm.response.json().balance)).to.eql(0));']),
    req("Vehicle history after the service", "GET", "/api/vehicles/{{vehicleId}}/history",
        tests=[status(200), 'pm.test("One completed service", () => pm.expect(pm.response.json()).to.have.lengthOf(1));']),
    req("PMS schedule after the service", "GET", "/api/vehicles/{{vehicleId}}/pms-schedule",
        tests=[status(200), 'pm.test("Basic is now OK", () => pm.expect(pm.response.json().tiers[0].status).to.eql("OK"));']),
])

admin = folder("11. Roles and admin", [
    req("ERROR 403 – user without shop access", "GET", "/api/customers", token="userToken", tests=[status(403)]),
    req("ERROR 403 – staff cannot list users", "GET", "/api/admin/users", token="staffToken", tests=[status(403)]),
    req("List users (admin) and find the Postman sign-up", "GET", "/api/admin/users",
        tests=[status(200),
               'const u = pm.response.json().find(x => x.email === `postman.${pm.collectionVariables.get("runId")}@example.com`);',
               'pm.test("Sign-up exists", () => pm.expect(u).to.exist);',
               'pm.collectionVariables.set("newUserId", u.id);']),
    req("Grant staff access", "PUT", "/api/admin/users/{{newUserId}}/role/staff", tests=[status(200)]),
    req("Delete the Postman sign-up", "DELETE", "/api/admin/users/{{newUserId}}", tests=[status(204)]),
    req("ERROR 401 – malformed token", "GET", "/api/users/me", token="malformedToken", tests=[status(401)]),
])

collection = {
    "info": {
        "name": "iACADEMY PMS (DOMEGA Autocare)",
        "description": "Every API area in workflow order. Run the whole collection to go from login to receipt; each request has tests.\n\n"
                       "Needs the demo accounts (APP_DEMO_ENABLED=true). Set `baseUrl` if the API is not on http://localhost:8080.",
        "schema": "https://schema.getpostman.com/json/collection/v2.1.0/collection.json",
    },
    "auth": {"type": "bearer", "bearer": [{"key": "token", "value": "{{token}}", "type": "string"}]},
    "event": [{"listen": "prerequest", "script": {"type": "text/javascript", "exec": DATES}}],
    "variable": [{"key": "baseUrl", "value": "http://localhost:8080"},
                 {"key": "malformedToken", "value": "not.a.jwt"}],
    "item": [auth, public, customers, vehicles, packages, mechanics, appointments, checklist, procedures, payments, admin],
}

out = Path(__file__).with_name("iacademy-pms.postman_collection.json")
out.write_text(json.dumps(collection, indent=2) + "\n", encoding="utf-8")
print(f"Wrote {out} ({sum(len(f['item']) for f in collection['item'])} requests)")
