# Local Infra Setup (PostgreSQL + Kafka)

This project can run with your existing Docker compose files:

- PostgreSQL compose: `/Users/sharaf/Documents/codes/batch/pgdb/docker-compose.yml`
- PostgreSQL init script: `/Users/sharaf/Documents/codes/batch/pgdb/init-scripts/init.sql`
- Kafka compose: `/Users/sharaf/Documents/codes/batch/kafka/docker-compose.yml`

## 1. Start PostgreSQL

```bash
cd /Users/sharaf/Documents/codes/batch/pgdb
docker compose up -d
```

Verify:

```bash
docker ps --filter name=postgres_db
```

## 2. Initialize Spring Batch metadata tables

Your current `init.sql` creates only the `drum` schema.  
Run the Spring Batch metadata SQL once:

```bash
docker exec -i postgres_db psql -U admin -d appdb < /Users/sharaf/Documents/codes/batch/batch-platform/docs/sql/spring-batch-metadata-postgresql.sql
```

Verify tables exist:

```bash
docker exec -it postgres_db psql -U admin -d appdb -c "SELECT to_regclass('drum.batch_job_instance'), to_regclass('drum.batch_job_execution');"
```

Expected: both values are non-null.

## 3. Start Kafka

```bash
cd /Users/sharaf/Documents/codes/batch/kafka
docker compose up -d
```

Verify:

```bash
docker ps --filter name=kafka
docker logs kafka --tail 50
```

## 4. Confirm app-side connectivity values

`agreement-processor-batch` expects:

- PostgreSQL: `jdbc:postgresql://localhost:5432/appdb?currentSchema=drum`
- Kafka bootstrap: `localhost:9094`

Reference:

- `/Users/sharaf/Documents/codes/batch/batch-platform/batch-jobs/agreement-processor-batch/src/main/resources/application.yml`

## 5. Optional: automate metadata creation at DB first boot

If you want metadata auto-created when Postgres data volume is fresh, append:

`/Users/sharaf/Documents/codes/batch/batch-platform/docs/sql/spring-batch-metadata-postgresql.sql`

to:

`/Users/sharaf/Documents/codes/batch/pgdb/init-scripts/init.sql`

or mount it as an additional file in `/docker-entrypoint-initdb.d`.

## 6. Run services

Start admin:

```bash
cd /Users/sharaf/Documents/codes/batch/batch-platform/batch-admin
java -jar target/batch-admin-1.0.0-SNAPSHOT.jar
```

Start agreement batch:

```bash
cd /Users/sharaf/Documents/codes/batch/batch-platform/batch-jobs/agreement-processor-batch
java -jar target/agreement-processor-batch-1.0.0-SNAPSHOT.jar
```

## 7. Troubleshooting

- `relation "batch_job_execution" does not exist`:
  - Metadata SQL not applied in `drum` schema.
- `Bootstrap broker localhost:9092 disconnected`:
  - Kafka external listener is on `9094`; use `localhost:9094` from host apps.
- Job remains `STARTED` forever:
  - Clear stale execution rows in `drum.batch_job_execution` and `drum.batch_step_execution`.
