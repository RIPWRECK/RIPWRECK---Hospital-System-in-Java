# Hospital Management Demo

A small Java 17 / MariaDB hospital management demo with a server-rendered web UI.

## Requirements

- Java 17+
- Maven 3.9+
- MariaDB 10.6+

## Configuration

| Variable | Required | Default | Meaning |
|---|---|---|---|
| `HOSPITAL_DB_URL` | Yes | — | `jdbc:mariadb://host:port/hospital` |
| `HOSPITAL_DB_USER` | Yes | — | MariaDB user |
| `HOSPITAL_DB_PASSWORD` | Yes | — | MariaDB password (may be empty) |
| `HOSPITAL_DB_MODE` | No | `USE` | `CREATE`, `SEED`, `CREATE_AND_SEED`, or `USE` |
| `HOSPITAL_HTTP_URL` | No | `http://127.0.0.1:8080` | Local bind URL, e.g. `http://localhost:8080` |

`HOSPITAL_HTTP_URL` must use `127.0.0.1` or `localhost`. The application refuses to bind to any other interface.

## Database modes

- `CREATE` — create the `hospital` database and the 16 tables. Aborts if any table exists.
- `SEED` — seed the existing empty schema. Aborts if tables are missing or any table has data.
- `CREATE_AND_SEED` — create the database, tables, and seed data. Aborts if any table exists.
- `USE` — verify the 16 tables and use the existing data. No DDL or DML is run.

Every abort logs the reason and exits non-zero.

## Build and run

```bash
mvn clean package
export HOSPITAL_DB_URL='jdbc:mariadb://127.0.0.1:3306/hospital'
export HOSPITAL_DB_USER='hospital'
export HOSPITAL_DB_PASSWORD='hospital'
export HOSPITAL_DB_MODE='CREATE_AND_SEED'
java -jar target/hospital-demo.jar
```

Open the URL printed in the console (default `http://127.0.0.1:8080`).

## Demo walkthrough

1. **Summary** — inspect available services, unpaid bills, and seeded receipts.
2. **Reception** — register a patient or a staff member; search existing patients.
3. **Visits** — open an outpatient, inpatient, or emergency visit; admit, discharge, or close it.
4. **Clinical** — assign staff, record a consultation, and save medical notes.
5. **Pharmacy** — dispense a drug; stock decreases atomically.
6. **Services** — record a lab, imaging, surgery, chronic-care, maternity, dental, or optical service.
7. **Billing** — inspect the generated bill, adjust insurance coverage before the first payment, and record cash/insurance payments.
8. **Receipts** — open a receipt from Billing or Summary and print it.

Bills are generated automatically when a visit is closed or discharged. Receipts are the only printable documents.
