# Postman collection

`iacademy-pms.postman_collection.json` covers every API area in workflow order, with tests on every request
(71 requests, 99 assertions): login → customer → vehicle → book → assign mechanic → check in → checklist
(single and bulk) → procedures → complete → partial and full payment → receipts → history and schedule → admin.
It includes example errors: 400 (validation, with `fieldErrors`), 401, 403, 404 and 409.

## Use it in Postman

1. Start the app with demo accounts on (`APP_DEMO_ENABLED=true`, the default locally).
2. Postman → **Import** → choose `iacademy-pms.postman_collection.json`.
3. If the API isn't on `http://localhost:8080`, change the collection variable `baseUrl`.
4. Click the collection → **Run** to run everything in order, or send requests one by one starting with
   *1. Auth / Login as admin*. That request saves the token, and the rest of the collection uses it.

## Run it from the command line

```
npx newman run docs/postman/iacademy-pms.postman_collection.json
```

Each run makes a new customer, vehicle and mechanic (names end in a run number), so it can be repeated on the same database.

## Edit it

The JSON is generated from `build_collection.py`. Change the Python file, then run
`python docs/postman/build_collection.py` to regenerate the JSON.
