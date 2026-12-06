# Dila-Dila – User Accounts, Authentication, Profile and Password Management (Increments 1 to 3)

Spring Boot 3 + PostgreSQL backend, React (Vite) frontend. Server-side sessions, BCrypt hashes, RBAC in both tiers.

## Run it
Requirements: JDK 17+, Maven 3.9+, Node 18+, PostgreSQL 14+.

1. Database: `createdb dila_dila` (tables are created automatically; `database/schema.sql` is the equivalent SQL).
2. Backend (credentials come from environment variables, nothing is committed):
   ```
   cd backend
   export DB_URL=jdbc:postgresql://localhost:5432/dila_dila DB_USERNAME=postgres DB_PASSWORD=<your password>
   mvn test              # integration tests (H2 in-memory)
   mvn spring-boot:run   # http://localhost:8080
   ```
3. Frontend: `cd frontend && npm install && npm run dev` then open http://localhost:5173

## Features
| Requirement | Where |
|---|---|
| Registration, validation, duplicate prevention, BCrypt(12), role assignment | `AuthController`, `AuthService`, `RegisterRequest`, unique index on `users.email` |
| Login / logout, generic error for bad credentials, session fixation protection, CSRF, 8h HttpOnly session | `AuthController`, `SecurityConfig` |
| Role dashboards (LEAD / MEMBER), redirect after login, role-based nav | `Login.jsx`, `Layout.jsx`, `*DashboardController` |
| RBAC backend: URL rules + `@PreAuthorize`; frontend: `ProtectedRoute` | `SecurityConfig`, controllers, `ProtectedRoute.jsx` |

API: `POST /api/auth/register|login|logout`, `GET /api/auth/me`, `GET /api/member/dashboard` (MEMBER, LEAD), `GET /api/lead/dashboard`, `GET /api/lead/users` (LEAD only). Errors: 400 validation, 401 bad/no session, 403 wrong role, 409 duplicate email.

## Demo script
1. Register a Project Lead and a Team Member at `/register`; try a duplicate email (409 message) and a weak password.
2. Check the DB: `select email, role, password_hash from users;` (hashes start with `$2a$12$`).
3. Sign in wrong password -> "Invalid email or password."
4. Sign in as Member -> `/member`; nav shows no lead links; open `/lead` -> 403 page; `curl` of `/api/lead/dashboard` with the member session -> 403.
5. Sign in as Lead -> `/lead` with account stats; `/lead/team` lists accounts.
6. Sign out -> back to login; the old session cookie now gets 401; `/member` redirects to login.

## Increment 2: profile and password management
| Requirement | Where |
|---|---|
| View/edit own profile (name, phone, bio, photo link); email and role are read-only | `ProfileController`, `AccountService`, `ProfileRequest`, `Profile.jsx` |
| Change password (current password required, confirm, new != old, BCrypt) | `POST /api/account/change-password`, `ChangePasswordRequest`, `Profile.jsx` |
| Forgot / reset password (random 256-bit token, SHA-256 hash stored, expires in 30 min, single use, same answer for unknown emails, 60 s per-account cool-down) | `PasswordResetController`, `PasswordResetService`, `PasswordResetToken`, `ForgotPassword.jsx`, `ResetPassword.jsx` |

New endpoints: `GET/PUT /api/profile`, `POST /api/account/change-password`, `POST /api/auth/forgot-password`, `POST /api/auth/reset-password`.
New tables/columns: `users.phone, bio, avatar_url, updated_at` and `password_reset_tokens` (see `database/schema.sql`; Hibernate creates them automatically).

**Reset emails.** With no SMTP configured (default), the reset link is printed in the backend console ("DEV MODE password reset link ...") so the flow can be demonstrated. To send real email set these environment variables: `SPRING_MAIL_HOST`, `SPRING_MAIL_PORT` (587), `SPRING_MAIL_USERNAME`, `SPRING_MAIL_PASSWORD`, `SPRING_MAIL_PROPERTIES_MAIL_SMTP_AUTH=true`, `SPRING_MAIL_PROPERTIES_MAIL_SMTP_STARTTLS_ENABLE=true`, `MAIL_FROM`. Use an app password, never a personal one in a file.

### Demo script (Increment 2)
1. Sign in, open **My Profile**, change the name/phone/bio, save; try an empty name and a `http://` photo link to see validation errors.
2. **Change password**: wrong current password (error), mismatch (error), then a valid change. Sign out; the old password is rejected, the new one works.
3. **Forgot password** on the login page: enter the email, then copy the link from the backend console (or email). Set a new password, sign in with it.
4. Open the same link again: "invalid or has expired". Check `select email, password_hash from users;` and `select * from password_reset_tokens;` (only hashes).

## SRS note
The SRS specifies Google sign-in (FR-001, NFR-004) with per-project roles. This increment implements local email/password accounts with account-level roles (LEAD, MEMBER) as the assignment requires. Suggested SRS addendum: local credentials are an additional sign-in method; Google OAuth remains planned for a later increment.


## Increment 3: projects, task board, discussion and dashboard

Core SRS features (see `docs/Increment-3-Completion-Report.pdf` for FR IDs):
projects with per-project roles (Lead/Member), invitations (applied at registration for new emails),
task board with one owner per task, status changes (owner or lead), task discussion,
decision log with search, progress dashboard (totals, completion rate, overdue, workload), CSV export.
New API: `/api/projects/**` (403 non-member/non-lead, 404 unknown, 409 archived or conflict, 422 business-rule errors).
Schema: `database/schema.sql` (projects, project_members, project_invitations, tasks, task_status_history, task_comments).
Tests: `mvn test` (adds `ProjectsFlowTest`).

### Demo script (Increment 3)
1. Register `lead.demo@diladila.test` and `member.demo@diladila.test` (password `DemoPass123`).
2. As the lead: Projects -> create a project -> Members -> invite the member -> Task board -> New task (owner = member, due date in the past for an Overdue marker).
3. As the member: open the task, change status, post a comment; mark it as a decision.
4. Check Decision log, Dashboard, and that the member cannot see lead-only buttons.
Not implemented: Google sign-in, FCM reminders, Google Calendar sync, @mentions.

## Hardening (no new features)

What changed: consistent JSON errors (400/401/403/404/405/409/422/429/500/503, no stack traces), pagination on list endpoints,
sessions end after a password change (ISS-02), failed-login limit (ISS-03), drag-and-drop board (ISS-04), reopen project and
cancel invitation (ISS-05), React 401 redirect, Not Found page, double-submit guards, and two resilient external systems:
**Google sign-in** (token verified by the backend, 3 s connect / 5 s read timeout, 503 + fallback to password sign-in) and
**SMTP email** (5 s timeouts, failures logged, user still gets the generic answer). Details: `docs/` hardening report.

### Run the backend tests
```
cd backend
mvn test                      # all tests, H2 in memory, no database or internet needed
mvn test -Dtest=HardeningTest # only the hardening tests
```
Windows PowerShell is the same. Reports are written to `backend/target/surefire-reports`.
No `mvnw` wrapper is committed, so use an installed Maven 3.9+.

### Environment variables (never commit values)
| Variable | Purpose |
|---|---|
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | PostgreSQL / Supabase |
| `CORS_ALLOWED_ORIGINS` | Frontend origin(s), default `http://localhost:5173`. `*` is rejected at startup |
| `GOOGLE_CLIENT_ID` | Optional. Enables the "Sign in with Google" button (OAuth Web client id; no client secret is used) |
| `SPRING_MAIL_HOST`, `SPRING_MAIL_PORT`, `SPRING_MAIL_USERNAME`, `SPRING_MAIL_PASSWORD` | Optional real reset emails |
| `COOKIE_SECURE=true` | When served over HTTPS |

Google setup: Google Cloud Console > APIs & Services > Credentials > Create OAuth client ID > Web application, add
`http://localhost:5173` under Authorized JavaScript origins, then set `GOOGLE_CLIENT_ID` before starting the backend.

### Pagination
`GET /api/projects`, `/api/projects/{id}/tasks`, `/comments`, `/decisions` and `/api/lead/users` accept `?page=0&size=50`
(size 1-200, default 100). The body stays an array; `X-Total-Count`, `X-Page`, `X-Page-Size` headers describe the page.

### Branches
`main` (stable) <- `develop` <- `fix/iss-02-iss-03-session-and-login-limit`, `hardening/api-errors-and-pagination`,
`hardening/integration-resilience`, `fix/iss-04-iss-05-board-and-project-lifecycle`, `test/hardening-tests`.
