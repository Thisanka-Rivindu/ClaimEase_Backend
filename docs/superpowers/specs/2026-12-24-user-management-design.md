# User management: design and plan

**Date:** 2026-12-24
**Branch:** `feat/user_management` in both repos
**Covers:** FR-ADM-1 in `Docs/spec.md`

## Why

Only the demo accounts can log in today. Admins need to add real users of every role, keep their details correct, and remove their access.

## Approaches for the first password

| Option | Trade-off |
|---|---|
| **A. The system creates a temporary password, shown to the admin once (chosen)** | Works now, and the admin never knows the final password |
| B. The admin types a password | Weak passwords, and the admin knows them |
| C. The user gets a link by SMS | Has to wait for SMS |

## Rules

- **List:** search, filter by role and status. NICs are masked. Opening one user shows the full NIC and phone number.
- **Add:** name, email, phone and role. A NIC is required for policyholders, because CSV import finds them by NIC, and is optional for other roles.
- **Temporary password:** returned once, in the response to adding a user or resetting a password. Only its hash is stored.
- **Must change:** a user with a temporary password can only change their password. The backend refuses every other request.
- **New password:** at least 8 characters, at most 72 bytes (the BCrypt limit), and different from the current one.
- **Reset, deactivate, password change:** all earlier sessions stop working at once, including access tokens already issued.
- **Reasons:** required to edit, deactivate, reactivate or reset. Everything is audited, never with a password.
- **Limits:** a role cannot be changed after creation. Admins cannot deactivate or reset themselves; they use "Change password" in the account menu.
- **Inactive policyholders:** their existing policies can still be edited, but they cannot be given another policy.

**Not included:** forgot password, SMS delivery of the password, and garage and assessor details.

## API

| Endpoint | Who |
|---|---|
| `GET /api/v1/admin/users?role=&status=&search=` | Admin |
| `GET /api/v1/admin/users/{id}` | Admin |
| `POST /api/v1/admin/users` returns `{ user, temporaryPassword }` | Admin |
| `PUT /api/v1/admin/users/{id}` | Admin |
| `POST /api/v1/admin/users/{id}/deactivate`, `/reactivate` | Admin |
| `POST /api/v1/admin/users/{id}/reset-password` returns `{ user, temporaryPassword }` | Admin |
| `POST /api/v1/account/change-password` returns a new session | Any logged-in user |

`change-password` is outside `/auth` because the frontend sends no access token to `/auth/**`.

## Plan

Each task is written test-first and ends with a commit.

1. **Backend, sessions and password change:** `mustChangePassword` and `sessionsValidFrom` on `User`, checks in the JWT filter and `SecurityConfig`, `AccountController`. Tests: `AccountApiTest`.
2. **Backend, managing users:** `UserService` and `AdminUserController`. Tests: `UserApiTest`.
3. **Backend, inactive policyholders:** `PolicyServiceImpl`. Tests: `PolicyApiTest`.
4. **Frontend, change password page:** `ChangePasswordPage`, redirect in `ProtectedRoute`, account menu item. Tests: `App.test.jsx`.
5. **Frontend, users pages:** `UsersPage`, `UserFormPage`. Tests: `users.test.jsx`.
6. **Check it on MySQL and in the browser, update the documents, push.**
