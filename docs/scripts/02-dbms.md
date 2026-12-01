# Script for the DBMS teacher

**Goal:** show that the data is stored in a properly designed relational database, not in text files.

Do the 5-minute demo first ([01-demo-script.md](01-demo-script.md)), then explain this part (about 5–7 minutes).

## 1. Which database (30 s)
> "We use **H2**, a Java SQL database, running in **MySQL compatibility mode**. It is stored in
> `data/db/microgrid.mv.db`. We connect with **JDBC**. Because it speaks MySQL syntax, the same SQL
> works on a real MySQL server; only the connection line in `data/db.properties` would change."

## 2. The schema: 7 tables (2 min)
Open `data/schema.sql` and show it.

| Table | What it stores | Keys |
|---|---|---|
| `building_types` | 7 kinds of building, their priority and default size | PK `type` |
| `buildings` | every building on the map | PK `id`, UNIQUE `name`, FK `type` → `building_types` |
| `hourly_readings` | one row after every simulated hour | PK `id`, UNIQUE (`sim_day`, `sim_hour`) |
| `notifications` | alerts (load shedding, battery low...) | PK `id`, INDEX (`is_read`, `created_at`) |
| `users` | login accounts | PK `id`, UNIQUE `username` |
| `sessions` | who is logged in | PK `token`, FK `user_id` → `users` ON DELETE CASCADE |
| `settings` | key/value settings | PK `setting_key` |

> "**Normalisation:** priority is not stored in every building row. It belongs to the *type*, so it is stored
> once in `building_types`, and buildings point to it with a **foreign key**. If we change a type's priority,
> every building of that type changes with it, with no update anomaly. That is third normal form: every non-key
> column depends only on the key."

## 3. Constraints: the database protects itself (1 min)
Point at these lines in `schema.sql`:
- `CHECK (priority IN ('Critical','High','Medium','Low'))`: only valid values.
- `CHECK (rated_kw > 0 AND rated_kw <= 500)`: no negative or absurd power ratings.
- `CHECK (supplied_kw >= 0 AND supplied_kw <= demand_kw)`: you cannot supply more than was asked for.
- `UNIQUE (sim_day, sim_hour)`: the same hour cannot be saved twice.
- `ON DELETE CASCADE` on sessions: delete a user, and their sessions go too.

> "Even if the Java code had a bug, the database would refuse wrong data."

**Live proof:** on the Buildings page, try to add a building with the same name as an existing one.
It is rejected with a clear message.

## 4. SQL queries we use (1.5 min)
Open the **Reports** page, then show the code.

- **Aggregates + GROUP BY** (`db/JdbcReadingRepository.java`):
  `SUM(demand_kw)`, `SUM(supplied_kw)`, `AVG(renewable_kw...)`, `MIN(battery_pct)`, `COUNT(...)` ... `GROUP BY sim_day ORDER BY sim_day DESC LIMIT ?`
  > "Each row of the 'Day by day' table is one GROUP BY group."
- **JOIN** (`db/JdbcBuildingRepository.java`): `buildings b JOIN building_types t ON t.type = b.type GROUP BY t.priority`
  > "The 'Buildings by priority' table is a JOIN plus GROUP BY with COUNT and SUM."
- **CRUD:** the Buildings page does INSERT (add on map), SELECT (list), UPDATE (edit), DELETE (delete).

## 5. Transactions (45 s)
Show `db/DatabaseSeeder.java` (or the repository with `setAutoCommit(false)`).
> "When we insert the demo data, all inserts run in one **transaction**: `setAutoCommit(false)`, then `commit()`.
> If any insert fails, `rollback()` undoes all of them, so the table is never half-filled. That is the **A** in ACID: atomicity."

## 6. Security: prepared statements (30 s)
> "Every query uses `PreparedStatement` with `?` placeholders. User input is sent as a value, never glued
> into the SQL string, so **SQL injection is impossible**. Passwords are stored as PBKDF2 hashes with a
> random salt per user, never as plain text."

## 7. Repository pattern (30 s)
> "The rest of the program never writes SQL. It talks to interfaces like `BuildingRepository`, and
> `JdbcBuildingRepository` is the SQL implementation. To switch to MySQL or a file, we would only write a new class."

## Likely questions
| Question | Answer |
|---|---|
| Why H2 and not MySQL? | It needs no installation, so the project runs on any laptop. It runs in MySQL mode, so the SQL is the same. |
| What normal form? | 3NF: priority depends on the type, so it lives in `building_types`, not in `buildings`. |
| What are the indexes for? | `idx_buildings_type` speeds up the JOIN; `idx_notifications_read_time` speeds up "unread alerts, newest first"; `idx_sessions_expires` speeds up removing expired logins. |
| What if two hours are saved twice? | `UNIQUE (sim_day, sim_hour)` rejects it. |
| How do you avoid SQL injection? | PreparedStatement with `?` parameters everywhere. |
| Where is the ER diagram? | building_types 1 — N buildings; users 1 — N sessions. readings, notifications and settings stand alone. |
