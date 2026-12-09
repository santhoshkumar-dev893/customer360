# Customer 360 (decoupled)

Customer 360 is a self-configuring Zoho CRM extension. On install, an admin runs a scan; the
auto-mapper reads the org's modules and fields (no records), works out the business domain, and
proposes a **domain pack**: which module is the customer, which modules are their holdings, what goes
on the timeline, what to mask and how to label it. Once the admin approves it, the widget shows a
Customer 360 built from that pack. No domain-specific code exists anywhere.

```
Zoho CRM org (tenant = org ID)
  ├─ setup.html (admin)   POST /api/v1/tenants/{org}/setup/scan     -> proposed DomainPack + reasons
  │                       POST /api/v1/tenants/{org}/setup/approve  -> pack goes live
  └─ widget.html (users)  GET  /api/v1/tenants/{org}/ui-config      -> labels + panels from the pack
                          GET  /api/v1/tenants/{org}/customers/{id}/360
        ▼
Spring Boot engine on Catalyst AppSail (backend)
  setup/   SchemaScanner -> DomainDetector -> AutoMapper -> DomainPack (PROPOSED)
  pack/    PackStore (in memory now; Catalyst NoSQL next)
  engine/  Customer360Engine follows the APPROVED pack, masks on the server
  zoho/    CrmClient (records + metadata), server-side OAuth
```

## Security model
- **Every API call needs a Zoho sign-in.** Inside CRM the widget calls the engine through the Zoho CRM
  connection `c360engine`, which adds the signed-in user's own Zoho token. The engine asks Zoho who owns
  the token (`/users?type=CurrentUser`, `/org`), and the org id in the URL must be that org. No token: 401.
  Another org's id: 403.
- **The engine reads CRM with the caller's own token**, so a user only ever sees what Zoho already lets
  them see, in their own org. Production needs no Zoho secret at all.
- **Setup (scan, approve) is for CRM administrators only** (Zoho profile "Administrator"). An approved
  pack can add masking but never remove what the scan masked. One scan per org per minute; the pack store
  holds at most 1000 orgs.
- **Local dev mode** (`run-local.sh`): calls from your own machine without a token act as an admin of
  `C360_DEV_ORG`, using the refresh token in `backend/.env`. Off by default, ignored for proxied or remote
  calls, and the app refuses to start with it on Catalyst.
- Still to verify on the live CRM: the connection setup and the exact shape of its response
  (`widget.html`, `setup.html`).

## Backend
Needs Java 21 and Maven.

```
cd backend
mvn test            # 8 tests, no Zoho access needed
mvn package         # target/customer-360-api.jar
```

Environment variables. On Catalyst they go in `app-config.json` (see below), because a CLI redeploy replaces any variables set only in the Console:

| Variable | Where | Example |
|---|---|---|
| ZOHO_API_BASE | everywhere | https://www.zohoapis.in/crm/v8 (default) |
| C360_ALLOWED_ORIGINS | everywhere | origins the widget is served from (CORS) |
| ZOHO_CLIENT_ID / _SECRET / _REFRESH_TOKEN | local `.env` only | Self Client, read-only scopes |
| C360_DEV_ORG | local `.env` only | your CRM org id |

Run locally: fill `backend/.env` from `.env.example`, then `./run-local.sh` (dev mode) and
`./scan.sh <ORG> <contactId>` to scan, approve and fetch one 360.

### Getting the refresh token (once)
1. api-console.zoho.in -> Add Client -> Self Client.
2. Generate Code with scope `ZohoCRM.modules.READ,ZohoCRM.settings.READ,ZohoCRM.users.READ,ZohoCRM.org.READ,ZohoCRM.coql.READ` (all read-only).
3. Exchange it within its validity window:
   `curl -X POST "https://accounts.zoho.in/oauth/v2/token" -d grant_type=authorization_code -d client_id=... -d client_secret=... -d code=...`
   and keep the `refresh_token` from the response.

### Deploy to Catalyst AppSail
Your Catalyst org is on the India DC and already has a Development project, **Project-Rainfall** (no AppSail yet).
1. `npm i -g zcatalyst-cli`, `catalyst login`, then in `backend/` run `catalyst init` and pick Project-Rainfall.
2. `catalyst appsail:add` (stack Java 21, build path `./dist`). This creates `app-config.json`.
3. Copy the contents of `app-config.example.json` into `app-config.json` and fill in the three Zoho values.
   `app-config.json` is in `.gitignore`, so the secrets never get committed.
4. Test locally first: `catalyst serve`, then hit `/actuator/health` and `/api/v1/customers/<contactId>/360`.
5. `catalyst deploy appsail --name customer-360-api -ni` (the predeploy script builds the jar into `dist/`).
6. Check the Development URL, and promote to Production only after that.

Notes: the app reads `X_ZOHO_CATALYST_LISTEN_PORT` (set by AppSail) and starts in about 4 seconds, inside AppSail's 10-second limit.
`catalyst_auth` stays `false` because the API is called from the CRM widget, not by Catalyst-authenticated users.

## Widget
1. `npm i -g zoho-extension-toolkit`, then `zet init` (Zoho CRM) and copy `widget/app/*` into the generated `app/` folder.
2. Set `api-base` in `widget.html` to the AppSail URL.
3. `zet run` to test locally, `zet pack` to build the zip, then upload it in CRM: Setup -> Developer Hub -> Widgets, and place it on the Contacts detail page.

## Adding a new domain
Nothing to code for a typical org: the scan maps it. To teach the detector a new domain, add its
vocabulary to `DomainDetector.VOCAB` and its wording to `Layouts.WORDS`.

## Still to do
- Store packs in Catalyst NoSQL instead of memory (they are lost on restart today).
- Per-tenant OAuth: each installing org gets its own token (today one org's token from app-config.json).
- Verify the tenant from a signed token, and allow setup endpoints for CRM admins only.
- Admin editing of the proposal (the approve endpoint already accepts an edited pack).
- Optional AI step for orgs where the rules are unsure, sending only fields Zoho's AI governance allows.
- Package as a Zoho Marketplace extension (Zoho Developer Console / Sigma).
