# Play Console: data safety answers

Keep in step with `docs/privacy.md`.

- Collects or shares user data: **yes, collects** (only after optional sign-in). **Shares: no.**
- Encrypted in transit: **yes**.
- Account creation: **OAuth (Google)**. Deletion URL: the published `account/delete` page. Deletion in app: **yes**.

| Data type | Collected | Optional | Purpose |
|---|---|---|---|
| Personal info: name | yes (held by Firebase Authentication) | yes | Account management |
| Personal info: email address | yes (held by Firebase Authentication) | yes | Account management |
| Personal info: user IDs | yes | yes | Account management, app functionality |
| App activity: other user-generated content (project progress and marks) | yes | yes | App functionality |
| Device or other IDs (random per-installation identifier) | yes | yes | App functionality |

Not collected: location, financial info, messages, photos or videos, files, contacts, calendar, health, web history, crash logs, diagnostics, advertising ID.

Firebase Authentication's own disclosure may change; check Google's current guidance when filling in the form.

Other declarations: no ads; target audience 13 and over; no restricted permissions.
