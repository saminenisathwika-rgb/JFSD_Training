# Approval Workflow REST API (Spring Boot + MongoDB)

Mini project built from the guide **"Spring Boot Approval Workflow - Two MongoDB Collections"**.

* Java 21, Spring Boot 3.3.x, Maven
* Two collections: `users` and `requests` (SLA, decision and history are embedded in `requests`)

## 1. Prerequisites
| Tool | Notes |
|------|-------|
| JDK 21 | `java -version` |
| Maven 3.9+ | `mvn -version` (or let VS Code's *Maven for Java* handle it) |
| MongoDB | local install, or `docker compose up -d` (file included), or Atlas |
| MongoDB Database Tools | only for `mongoimport` |

## 2. Open in VS Code
1. Unzip, then **File -> Open Folder** -> `approval-flow`.
2. Accept the "Install recommended extensions" prompt (Java Extension Pack, Spring Boot Extension Pack, REST Client, MongoDB).
3. Wait for Maven to download dependencies (bottom-right status bar).

## 3. Start MongoDB and import sample data
```bash
docker compose up -d                 # optional, if you do not have MongoDB installed
./data/import.sh                     # Linux/macOS/Git-Bash
# Windows PowerShell:  .\data\import.ps1
```
Manual equivalent:
```bash
mongoimport --uri="mongodb://localhost:27017/approval_flow_db" --collection=users    --jsonArray --file=data/users.json
mongoimport --uri="mongodb://localhost:27017/approval_flow_db" --collection=requests --jsonArray --file=data/requests.json
```
> `data/*.json` are **sample files** I generated to match the schema in the guide (7 users, 13 requests, Extended JSON `$oid` / `$date`).
> If you have your own `users.json` / `requests.json`, just replace them. `passwordHash` values are dummy strings.

Atlas: `export MONGODB_URI="mongodb+srv://user:pass@cluster/approval_flow_db"` (Windows: `$env:MONGODB_URI="..."`).

## 4. Run
```bash
mvn spring-boot:run
```
or open `ApprovalFlowApplication.java` in VS Code and click **Run**. API runs on http://localhost:8080.

## 5. Test
Open `api-tests.http` (REST Client extension) and click **Send Request** on each call.

## Project structure
```
com.example.approvalflow
|-- config/       WorkflowProperties (SLA hours per priority)
|-- common/       ApiResponse, ApiErrorResponse, PageResponse
|-- controller/   UserController, RequestController
|-- dto/          CreateRequestDto, RequestDecisionDto, SubmitRequestDto, RequestActionDto,
|                 ActiveStatusDto, UserResponseDto, RequestResponseDto
|-- enums/        Role, RequestStatus, RequestPriority, RequestCategory
|-- exception/    ResourceNotFound/BadRequest/Forbidden exceptions, GlobalExceptionHandler
|-- model/        User, ApprovalRequest (+ embedded UserSnapshot, SlaInfo, Decision, DecisionActor, HistoryEntry)
|-- repository/   UserRepository, RequestRepository
`-- service/      UserService, RequestService, RequestNumberService
```

## Endpoints
| Method | URL | Purpose |
|--------|-----|---------|
| GET | `/api/users` | list users (safe DTO) |
| GET | `/api/users/{id}` | one user |
| PATCH | `/api/users/{id}/active` | activate / deactivate |
| POST | `/api/requests` | create DRAFT |
| GET | `/api/requests?status&category&priority&page&size` | list / filter / paginate (hides soft-deleted) |
| GET | `/api/requests/{id}` | details |
| GET | `/api/requests/by-user/{userId}` | a user's requests |
| POST | `/api/requests/{id}/submit` | DRAFT -> PENDING (assigns reviewer + SLA) |
| POST | `/api/requests/{id}/approve` | PENDING/ESCALATED -> APPROVED |
| POST | `/api/requests/{id}/reject` | PENDING/ESCALATED -> REJECTED (reason required) |
| POST | `/api/requests/{id}/escalate` | PENDING -> ESCALATED (only if SLA overdue) |
| POST | `/api/requests/{id}/close` | APPROVED/REJECTED -> CLOSED |
| POST | `/api/requests/{id}/archive` | CLOSED -> archived flag |
| DELETE | `/api/requests/{id}?actorUserId=` | soft delete |

## Business rules I chose (the guide leaves authorization open - adjust as needed)
* There is no login/JWT in this mini project, so the acting user's id is sent in the request body.
* Only `REVIEWER` / `ADMIN` can approve, reject or escalate; nobody can approve their own request.
* A `PENDING` request can only be decided by its assigned reviewer (or an ADMIN); an `ESCALATED` one by any reviewer/admin.
* Close / archive / delete: owner or ADMIN. Non-admin owners can delete only DRAFTs.
* `activeRequestCount` = the user's requests currently PENDING or ESCALATED.
* Request numbers (`REQ-2026-000014`) come from `RequestNumberService` (no `count()+1`, no third collection); a unique index on `requestNo` is the safety net.
* `version` uses Spring Data `@Version` (optimistic locking) -> concurrent edits return HTTP 409.
* Saving a request and updating `activeRequestCount` are two writes. For atomicity use a MongoDB replica set + `@Transactional`.
