# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project

ClaimEase backend: a REST API for Sri Lankan vehicle insurance claims, from accident report to payment. There are six roles: policyholder, assessor, garage, claims officer, claims manager and admin.

**Repo layout:** the git root is `clamEase_Backend/`, but the Maven project is one level down in `clamEase_Backend/clamEase_Backend/`. Run all Maven commands from that inner folder. Note the spelling "clamEase" in folder, artifact and package names.

Sibling folders under `c:\Users\Asus\Desktop\projects\`:
- `ClaimEase_Frontend/`: React + Vite client (separate git repo with its own CLAUDE.md).
- `Docs/`: the source of truth for requirements and design.
  - `Docs/spec.md`: features, claim statuses, approval rules, suspicion rules, data model, API endpoint list, the two AI features.
  - `Docs/architecture.md`: package layout and conventions.

Read the relevant parts of both documents before building a feature.

**Current state:**
- Built: config, JPA auditing, JWT security and CORS, error handling, login/refresh/logout, audit log, policy management (CRUD, search, CSV import), user management and changing your own password.
- `DataSeeder` (dev only) adds one user per role, e.g. `officer@claimease.lk` with the password from `app.seed.password`, and two policies.
- Not built yet: `forgot-password` and every other business module (claims...).
- New error types extend `ApiException`. Add the ones listed under Errors below when first needed. For a problem with one field, throw `InvalidFieldException` or `DuplicateResourceException`, so the form can show it on that field.
- Policies: `EXPIRED` is never stored. Use `policy.statusOn(date)`. Renewals share one `Vehicle` row.
- Temporary passwords: `User.mustChangePassword` blocks every URL except `/api/v1/account/change-password`. Return a temporary password once and never log or audit it.
- To log a user out everywhere, call `AuthService.endSessions`. It also refuses access tokens already issued.
- Enum columns that will gain values need `@JdbcTypeCode(SqlTypes.VARCHAR)`. Hibernate otherwise creates a MySQL `enum` column, which refuses new values. H2 tests do not catch this.
- Audit: call `AuditService.log` inside the same transaction, passing DTOs and never entities.
- Use the injected `Clock` (Asia/Colombo) for the current time.
- Stack: Spring Boot 4.2.1, Java 17, war packaging (`spring-boot-starter-tomcat` is `provided`).
- JWT uses `jjwt-gson`, not `jjwt-jackson`, to avoid mixing Jackson 2 with Boot 4's Jackson 3.
- Local secrets go in the git-ignored `local.properties` (copy `local.properties.example`).
- Still to add, when needed: `com.anthropic:anthropic-java`.

## Git workflow (applies to this repo and the frontend repo)

- Branches: `main` is the release branch and `Development` is the integration branch (capital D).
- Every new feature gets its own branch created from `Development`, named `feat/<feature_name>`. Examples: `feat/claim_reporting`, `feat/jwt_auth`. Update `Development` before branching.
- Keep a clean, readable commit history in **both** repos:
  - small commits that each do one thing,
  - messages in the form `<type>: <what changed>`, where type is one of `feat`, `fix`, `refactor`, `docs`, `test`, `chore`. Example: `feat: add claim create endpoint`.
  - no "wip"/"update" commits.
- When a feature spans both repos, use the same `feat/<feature_name>` branch name in each.
- Never commit directly to `main` or `Development`.

## Commands (run from `clamEase_Backend/clamEase_Backend/`)

On Windows use `mvnw.cmd`; in Git Bash use `./mvnw`.

- `./mvnw spring-boot:run`: start on :8080. Use `-Dspring-boot.run.profiles=dev` once profiles exist.
- `./mvnw clean package`: build the war (runs tests).
- `./mvnw test`: all tests.
- `./mvnw test -Dtest=ClaimServiceImplTest`: a single test class.
- `./mvnw test -Dtest=ClaimServiceImplTest#createClaim_valid`: a single test method.

Spring tests use `@ActiveProfiles("test")`, which runs them on in-memory H2. They never touch MySQL.

## Currency

- All amounts are Sri Lankan Rupees. Wherever currency is shown or written (SMS templates, report exports, PDF/CSV output, API `message` text, chatbot answers), use the **`Rs.`** prefix with thousands separators and 2 decimals, for example `Rs. 1,250,000.00`. Do not use `LKR`, `$` or a bare number.
- In the database and JSON, amounts are plain numbers (`BigDecimal` / `DECIMAL(15,2)`). Field names keep the `Lkr` suffix (`approvedAmountLkr`). Formatting to `Rs.` happens only when building display text, using `util/LkrFormatter`.

## Architecture (target, from Docs/architecture.md)

Base package `lk.acpt.clamEase_Backend`, layered by type:

- **Packages:** `entity` (+ `entity/enums`), `controller` (+ `controller/admin`), `dto/request`, `dto/response`, `service` (interfaces), `service/impl` (`<Name>ServiceImpl`), `repo` (`<Entity>Repo extends JpaRepository`), `exception`, `security`, `config`, `integration/sms`, `integration/ai`, `util`.
- **Flow:** controller → service interface → service impl → repo.
  - Controllers take `@Valid` request DTOs and return response DTOs wrapped in `ApiResponse<T>` (`PageResponse<T>` for lists). They never expose entities or touch repos.
  - Business rules, `@Transactional`, ModelMapper (STRICT matching, used only in impls) and audit logging live in service impls.
  - Use constructor injection with Lombok `@RequiredArgsConstructor`.
- **Errors:**
  - Throw custom exceptions from `exception/`: `ResourceNotFoundException` 404, `BadRequestException` 400, `BusinessRuleException` 422, `DuplicateResourceException` 409, `UnauthorizedException` 401, `ForbiddenException` 403, `ExternalServiceException` 502.
  - `GlobalExceptionHandler` (`@RestControllerAdvice`) turns them into `ErrorResponse { success:false, status, error, message, errors{field:msg}, path, timestamp }`. The frontend relies on this exact shape.
- **Entities:**
  - All extend `BaseEntity` (id, createdAt/updatedAt/createdBy/updatedBy through JPA auditing).
  - Use Lombok `@Getter/@Setter/@Builder`, not `@Data`, on entities.
  - Enums use `EnumType.STRING`. Money is `BigDecimal` as `DECIMAL(15,2)`. Relations are LAZY.
  - Tables are snake_case and plural.
- **Security:**
  - Stateless JWT (HS256, secret from `JWT_SECRET`): about 15-minute access tokens; refresh tokens stored hashed in the DB.
  - `JwtAuthenticationFilter` runs before the username/password filter.
  - Public URLs: `/api/v1/auth/login|refresh|logout` (add `forgot-password` when built) and `OPTIONS /**`.
  - Roles are `ROLE_POLICYHOLDER|ASSESSOR|GARAGE|OFFICER|MANAGER|ADMIN`, enforced with `@PreAuthorize`.
  - Ownership checks (a policyholder sees only their claims, a garage only its invited claims, an assessor only assigned cases) belong in service impls through `SecurityUtil`.
- **CORS:** one `CorsConfigurationSource` bean wired into `SecurityConfig` through `.cors(...)`, with origins from `app.cors.allowed-origins` (dev `http://localhost:5173`). Never use per-controller `@CrossOrigin`.
- **Integrations:**
  - SMS goes through the `SmsProvider` interface (`NotifyLkSmsProvider` in prod, `LogSmsProvider` in dev, chosen by `app.sms.provider`).
  - Claude API (model `claude-opus-5-5`, official Java SDK) handles AI document reading (structured outputs) and the policyholder chatbot. Chatbot tools call existing services as the logged-in user.
  - SMS and AI calls are `@Async` with retries and must never block or fail the main claim flow.
- **Config:** profiles `dev`/`prod`. All secrets come from env vars: `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `ANTHROPIC_API_KEY`, `NOTIFY_LK_*`, `CORS_ALLOWED_ORIGINS`. Time zone is Asia/Colombo.

## Domain rules that cut across modules

- **Status changes:** claim status changes go through one `ClaimService` method. It checks that the change is allowed, writes `ClaimStatusHistory` and the audit log, and triggers the policyholder SMS.
- **Audit trail:** every decision, approval, override and admin change calls `AuditService` with who, what (old → new), when and **why**. A reason is required. `audit_logs` is add-only.
- **Approvals:**
  - The approval chain is chosen by versioned, admin-set `ApprovalRule`s, using amount bands plus suspicion level, vehicle type and cover type.
  - The recommending officer can't approve their own claim.
  - A `HIGH`-suspicion (flagged) claim can't be approved until an investigation outcome is recorded.
- **Suspicion flagging:** rule-based, not AI. Suspicion scores and flags must never reach policyholder DTOs, chatbot answers or SMS messages.
- **Payment:** the garage is always paid directly. The amount is the verified final bill minus excess, capped at the approved amount and the remaining cover.
