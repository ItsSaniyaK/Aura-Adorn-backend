# Aurum — Fine Earrings

A production-shaped e-commerce platform: a React 19 storefront over six
independently deployable Spring Boot services, with Razorpay checkout and a
MySQL/Aiven database.

```
┌──────────────────────────────────────────────────────────────────┐
│  frontend/            React 19 + Vite 7 + React Router 7          │
│  Vercel               the only thing a customer ever touches      │
└───────────────┬──────────────────────────────────────────────────┘
                │  HTTP, JWT in an HTTP-only cookie, CSRF double-submit
   ┌────────────┼────────────┬────────────┬────────────┬───────────┐
   ▼            ▼            ▼            ▼            ▼           ▼
 user        auth        product       cart        payment      order
 8081        8082         8083         8084         8085        8086
   │            │            │            │            │           │
   └────────────┴────────────┴─────┬──────┴────────────┴───────────┘
                                    │
                          Aiven MySQL  (one database, nine tables)
```

---

## Contents

1. [What each service owns](#what-each-service-owns)
2. [Local setup](#local-setup)
3. [Environment variables](#environment-variables)
4. [How authentication actually works](#how-authentication-actually-works)
5. [The checkout sequence](#the-checkout-sequence)
6. [Deploying to Render and Vercel](#deploying-to-render-and-vercel)
7. [The cookie problem you will hit on deploy](#the-cookie-problem-you-will-hit-on-deploy)
8. [Shared code: the sync script](#shared-code-the-sync-script)
9. [Database and migrations](#database-and-migrations)
10. [Troubleshooting](#troubleshooting)
11. [API reference](#api-reference)

---

## What each service owns

Each service owns its own tables and nobody else's. They share one MySQL
database because six databases on a free tier is not affordable, but the
schema is partitioned by ownership and no service writes another
service's rows.

| Service | Port | Owns | Notes |
|---|---|---|---|
| `user-service` | 8081 | `users` | registration, profile, the internal role change |
| `auth-service` | 8082 | `auth` | login, logout, the JWT cookie, the session check |
| `product-service` | 8083 | `product`, `category`, `product_image` | the only service with public reads |
| `cart-service` | 8084 | `cart` | one cart per customer, server-owned |
| `payment-service` | 8085 | `payment` | Razorpay create + verify, the only holder of the key secret |
| `order-service` | 8086 | `orders`, `order_items` | order history, totals, status state machine |

**Why not one service?** Because the checkout flow has three genuinely
different trust levels in it (anonymous browsing, an authenticated
customer, and a service acting with a shared secret), and they fail
differently. A catalog outage should not take the cart down. Payment
needs to be the only process that can move money, and the only one that
ever sees the Razorpay secret.

---

## Local setup

### Prerequisites

| Tool | Version | Check |
|---|---|---|
| JDK | 21 | `java -version` |
| Maven | 3.9+ | `mvn -v` |
| Node | 20+ | `node -v` |
| MySQL | 8.0+ | `mysql --version` |

### 1. Database

From the repository root:

```powershell
powershell -ExecutionPolicy Bypass -File scripts\setup-local-db.ps1
```

It prompts for your MySQL password, creates `earrings_db`, applies
`docs/schema.sql`, and then prints the table list and seed counts so you
can see it worked. The password is passed through the `MYSQL_PWD`
environment variable rather than on the command line, because a
`-pPASSWORD` argument is visible to every other process on the machine
while it runs. Re-running it is harmless.

If you would rather do it by hand:

```powershell
& "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" -u root -p `
    -e "CREATE DATABASE IF NOT EXISTS earrings_db CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;"

Get-Content docs\schema.sql -Raw -Encoding UTF8 |
    & "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" -u root -p earrings_db
```

`docs/schema.sql` creates the schema **and** seeds six categories and
twelve products, so the storefront is browsable immediately. It uses
`CREATE TABLE IF NOT EXISTS` and `ON DUPLICATE KEY UPDATE`, so
re-running it is harmless.

**If the password is wrong or unknown.** The service defaults are
`root`/`root`, so an `ERROR 1045 (28000): Access denied` means the
*password* is wrong, not the host. Either set it in each service's `.env`
(see [Environment variables](#environment-variables)) or reset it:

<details>
<summary>Reset the MySQL root password on Windows</summary>

Requires Administrator PowerShell. MySQL 8 keeps the account locked
behind `caching_sha2_password`, so the reset needs the
`skip-grant-tables` window below.

```powershell
# 1. Stop the service.
Stop-Service MySQL80

# 2. Start it with grant checking disabled, bypassing the config file.
#    --console keeps it attached so you can see it start.
mysqld --skip-grant-tables --skip-networking --console
```

Leave that running, open a **second** Administrator PowerShell, and:

```powershell
& "C:\Program Files\MySQL\MySQL Server 8.0\bin\mysql.exe" -u root
```

At the `mysql>` prompt:

```sql
FLUSH PRIVILEGES;
ALTER USER 'root'@'localhost' IDENTIFIED BY 'your-new-password';
```

Then press Ctrl+C in the first window to stop the temporary server, and
restart the service normally:

```powershell
Start-Service MySQL80
```

**Stopping the service is safe.** There is no data loss; only the server is
paused, and `--skip-networking` means nothing else can reach it during the
window. Do **not** use `SET PASSWORD ... = PASSWORD(...)` — that was removed
in MySQL 8.

</details>

### 2. Backend

Each service reads plain environment variables, and every one of them has a
working local default in `application.properties`. So with MySQL up, the
simplest path is to start them as-is:

```bash
cd user-service    && mvn spring-boot:run
cd auth-service    && mvn spring-boot:run
cd product-service && mvn spring-boot:run
cd cart-service    && mvn spring-boot:run
cd payment-service && mvn spring-boot:run
cd order-service   && mvn spring-boot:run
```

Six terminals. In practice you will also want the logs, so consider
`mvn spring-boot:run` over a shared screen/tmux session.

To point a service at a non-default database, set the variables rather
than editing `application.properties` — see
[Environment variables](#environment-variables).

### 3. Frontend

```bash
cd frontend
cp .env.example .env     # the defaults already match the ports above
npm install
npm run dev              # http://localhost:5173
```

`npm run build` produces the production bundle in `frontend/dist`.

### 4. Making yourself an admin

The schema seeds no admin, and that is deliberate — a committed admin
password is a committed vulnerability. Promote yourself once, locally,
with the internal token:

```bash
# INTERNAL_SERVICE_TOKEN must be set on user-service for this to work.
# With it unset the endpoint is closed, which is the safe default.
curl -X PUT http://localhost:8081/api/users/1/role \
  -H "X-Internal-Token: $INTERNAL_SERVICE_TOKEN" \
  -H "Content-Type: application/json" \
  -d '{"role":"ADMIN"}'
```

Then sign in again. The role is read from the JWT on every request, so the
token you already hold is still a `CUSTOMER` until you re-authenticate.

### 5. Testing payment

Use Razorpay **test** keys. The magic card that succeeds is
`4111 1111 1111 1111` with any future expiry, any CVV, and any OTP. To
test a failure or a dismissal, use any other card number or just close the
popup.

---

## Environment variables

Every service has a `.env.example` in its own directory, heavily commented
— start there rather than from this table. This is the shape:

### How these are loaded

Spring Boot reads real environment variables, not `.env` files, so each
service's `application.properties` begins with:

```properties
spring.config.import=optional:file:.env[.properties]
```

That imports a `.env` sitting in the service's working directory, reading
each `KEY=VALUE` line as a property. Three things follow from it:

- **`optional:`** means a service with no `.env` starts normally, so this
  line is safe to leave in place — which is what lets one committed
  config file serve local, Docker and Render.
- **Real environment variables win over the file**, so anything the
  platform injects is never shadowed by a stray local file.
- **It resolves against the working directory**, so run the service from
  its own folder (`cd cart-service; mvn spring-boot:run`). Running the jar
  from elsewhere will not find the `.env`.

The frontend reads `.env` natively, through Vite — same rule, different
mechanism. **Every `.env` is gitignored; only `.env.example` is committed.**

### Shared by all six (must be byte-identical)

| Variable | Used by | What breaks if it is wrong |
|---|---|---|
| `JWT_SECRET` | all six | Anything with a session 401s. A *different* secret per service is the single most common deployment mistake. |
| `JWT_COOKIE_NAME` | all six | The cookie is set on one host and looked for on another; a mismatch is a silent, total auth failure. |
| `DATABASE_URL`, `DATABASE_USERNAME`, `DATABASE_PASSWORD` | all six | Connection refused. |
| `CORS_ALLOWED_ORIGINS` | all six | The browser blocks the response. A wildcard is rejected outright when credentials are used. |

### Shared by pairs

| Variable | Between | Why |
|---|---|---|
| `INTERNAL_SERVICE_TOKEN` | order↔cart, payment→order, any→user | Authorises service-to-service writes. Empty means the endpoint is closed, which is the safe default. |
| `CART_SHIPPING_FLAT`, `CART_FREE_SHIPPING_THRESHOLD` | cart ↔ order | If these disagree the customer is quoted one total in the cart and charged another. |
| `CART_SERVICE_URL` | order→cart | |
| `ORDER_SERVICE_URL` | payment→order | |

### Only auth-service

| Variable | Default | Note |
|---|---|---|
| `COOKIE_SECURE` | `false` | Must be `true` in production. |
| `COOKIE_SAME_SITE` | `Lax` | Must be `None` in production, or the cookie is not sent cross-site at all. |
| `COOKIE_DOMAIN` | empty | Empty = host-only. See [the cookie problem](#the-cookie-problem-you-will-hit-on-deploy). |
| `JWT_VALIDATE_SESSION` | `true` | `false` makes you stateless, and you can then no longer revoke a token before it expires. |

### Only payment-service

| Variable | Note |
|---|---|
| `RAZORPAY_KEY_ID` | Safe to expose, but it should still come from the server, not from a `VITE_` variable. |
| `RAZORPAY_KEY_SECRET` | **Never** in the frontend, never in git. It lives only here. |

---

## How authentication actually works

There is no token in `localStorage` and no token in any React component.
The whole thing is a cookie plus a second cookie.

### Sign-in

1. The browser posts username and password to `POST /api/auth/login`.
2. auth-service verifies the BCrypt hash, signs a JWT containing
   `userid`, `username`, `email` and `role`, and stores a row in `auth`.
3. It returns the JWT **in a `Set-Cookie` header**:

   ```
   Set-Cookie: earrings_token=eyJhbGci...; HttpOnly; SameSite=Lax; Path=/
   ```

   `HttpOnly` is the load-bearing attribute: JavaScript cannot read the
   cookie, so an XSS bug cannot exfiltrate it. `document.cookie` will not
   show it.

4. The response **body** contains no token at all.

### Every later request

```
GET /api/cart
Cookie: earrings_token=eyJhbGci...; XSRF-TOKEN=9a1f...
```

Each service runs the same `JwtAuthenticationFilter`, which reads the
cookie, verifies the signature with the shared `JWT_SECRET`, and — because
`JWT_VALIDATE_SESSION=true` — checks that a matching row still exists in
`auth`. That last step is what makes "sign out everywhere" immediate
instead of "in 24 hours".

### Why CSRF protection is still on

A cookie is attached by the *browser*, not by your code. So any website
the customer visits can make their browser POST to `cart-service`, and the
cookie would go along. The defence is the double-submit pair:

- the server sets a readable `XSRF-TOKEN` cookie,
- the frontend copies that value into an `X-XSRF-TOKEN` header,
- the server compares the two.

An attacker's page cannot read the cookie, so it cannot produce the
header. (`frontend/src/services/api.js` does this in one interceptor for all six
clients.)

### The cross-origin wrinkle

In development this is invisible: `localhost:5173` can read a cookie set
by `localhost:8082`, because cookies ignore ports.

In production the app is on `*.vercel.app` and the services are on
`*.onrender.com`, so the frontend **cannot read** the `XSRF-TOKEN` cookie
— `document.cookie` only ever shows cookies for its own origin. The
browser still *sends* it, but nothing can read the value to copy into the
header, and every write would 403.

Each service therefore exposes `GET /api/csrf`, which returns the same
token in the response body, and the frontend falls back to it when the
cookie is not readable. It is not a secret: an attacker's page still
cannot read that response, and it is byte-for-byte the value the cookie
already carries.

---

## The checkout sequence

```
Cart page                    payment-service        order-service        cart-service
    │                             │                      │                    │
    │ POST /api/payment/create-order                     │                    │
    ├────────────────────────────►│                      │                    │
    │                             │ read the order's     │                    │
    │                             │ total, create the    │                    │
    │                             │ Razorpay order       │                    │
    │◄────────────────────────────┤                      │                    │
    │                             │                      │                    │
    │ Razorpay checkout.js popup opens                    │                    │
    │ customer pays                 │                    │                    │
    │                             │                      │                    │
    │ POST /api/payment/verify     │                      │                    │
    ├────────────────────────────►│                      │                    │
    │                             │ recompute the HMAC   │                    │
    │                             │ with the SECRET key  │                    │
    │                             │                      │                    │
    │                             │ PUT /api/orders/7/status ──►│            │
    │                             │ (X-Internal-Token)   │  mark SUCCESS     │
    │                             │                      │                    │
    │                             │                      │ DELETE /api/cart/clear ──►│
    │◄────────────────────────────┤                      │                    │
```

The three things worth understanding:

**The amount is never taken from the browser.** The frontend sends only
`orderId`; payment-service looks the total up itself. There is no field for
a visitor to edit.

**The signature is recomputed server-side.** The three values Razorpay
returns are untrusted input. payment-service recomputes the HMAC with
`RAZORPAY_KEY_SECRET` and rejects on mismatch.

**Only payment-service can mark an order paid.** `PUT
/api/orders/{id}/status` accepts either a valid `X-Internal-Token` or a
signed-in `ADMIN`, and rejects a plain customer — otherwise anyone could
mark their own order SUCCESS and collect earrings for free.

### Order status state machine

```
                 ┌──────────────┐
   checkout ────►│   CREATED    │
                 └──┬────────┬──┘
       payment ok   │        │  payment failed / popup dismissed
                    ▼        ▼
             ┌──────────┐  ┌──────────┐
             │ SUCCESS  │  │  FAILED  │
             └──────────┘  └──────────┘
                    │             │
                    │             └──► checkout can be retried
                    │                  (the cart is left alone on
                    │                   purpose, so "Pay" just works
                    ▼
              cart is emptied
```

Transitions are enforced in the service, not in the UI. A repeated
webhook or a double-clicked Pay button cannot rewrite a settled order.

---

## Deploying to Render and Vercel

### 1. Database (Aiven)

1. Create a MySQL service.
2. Copy its connection string. Apply the schema once:

   ```bash
   mysql --host=HOST --port=3306 --user=USER -p earrings_db < docs/schema.sql
   ```

3. Keep the credentials somewhere safe. You need them in the next step.

### 2. Backend (Render)

Push the repository to GitHub, then in Render choose **New → Blueprint**
and select it. Render reads `render.yaml` and creates all six services.

You must supply these yourself (`sync: false` in the file):

| Variable | Value |
|---|---|
| `JWT_SECRET` | `openssl rand -base64 48` — **the same string on all six** |
| `INTERNAL_SERVICE_TOKEN` | `openssl rand -hex 32` — same on all six |
| `CORS_ALLOWED_ORIGINS` | your Vercel URL, e.g. `https://shop.vercel.app` |
| `RAZORPAY_KEY_ID`, `RAZORPAY_KEY_SECRET` | from the Razorpay dashboard |

Then fill in `DATABASE_URL` / `DATABASE_USERNAME` / `DATABASE_PASSWORD` from
step 1 on each of the six services.

`render.yaml` sets `JPA_DDL_AUTO=validate`, which means a schema mismatch
**fails the deploy** instead of silently rewriting production tables. That
is the behaviour you want: you applied `docs/schema.sql` deliberately, and
validate will tell you if something drifted.

**The Dockerfile is shared.** All six services build from the one
`Dockerfile` at the root, selected by a build arg:

```bash
docker build --build-arg SERVICE=auth-service -t auth-service .
```

### 3. Frontend (Vercel)

1. **New Project** → import the repository.
2. Set **Root Directory** to `frontend`. This matters: the `vercel.json`
   and `package.json` are both in there.
3. Vercel reads `frontend/vercel.json` for the build command, the SPA
   rewrite, and the security headers.
4. Add the environment variables from `frontend/.env.example`:
   `VITE_USER_SERVICE_URL` … `VITE_ORDER_SERVICE_URL`, each set to that
   service's `onrender.com` URL.
5. Deploy. Note the final URL and put it in `CORS_ALLOWED_ORIGINS` on all
   six backend services, then redeploy them.

### 4. Smoke test

```bash
curl -i https://<service>.onrender.com/actuator/health      # {"status":"UP"}

curl -i -c jar.txt https://<auth>.onrender.com/api/auth/session
curl -i -b jar.txt https://<cart>.onrender.com/api/cart       # expect 401 first
```

Sign up through the UI, then check the cart badge increments. If it does
not, read [the cookie problem](#the-cookie-problem-you-will-hit-on-deploy)
— that is almost certainly the cause.

---

## The cookie problem you will hit on deploy

**This is the one thing that reliably breaks on first deploy, so read it
before you debug anything else.**

`auth-service` sets the login cookie on its own host. A browser only sends
a host-only cookie to the host that set it. So if the six services are on
six different `*.onrender.com` hosts and the frontend is on
`your-app.vercel.app`, then:

- the customer **can** sign in — the browser accepts the cookie;
- the frontend **can** see that it is signed in, because
  `GET /api/auth/session` reaches auth-service;
- but cart-service, order-service and payment-service **never receive the
  cookie**, because it belongs to auth-service's host.

Every authenticated call to those three returns 401. The shop looks
correct and the cart does nothing.

The CSRF side of this is already solved (body tokens from `/api/csrf`).
The JWT side needs a real decision:

### Option A — one domain for the API (recommended)

Put all six behind a single hostname with path routing, e.g.

```
https://api.yourshop.com/user/...     -> user-service
https://api.yourshop.com/auth/...     -> auth-service
https://api.yourshop.com/cart/...     -> cart-service
```

via a gateway or a Render custom-domain arrangement. They then share a
host, the host-only cookie reaches all of them, and nothing else in this
project changes.

### Option B — a shared parent domain

If you own `yourshop.com` you can put the frontend and the API on
subdomains of it (`shop.yourshop.com`, `api.yourshop.com`) and set
`COOKIE_DOMAIN=.yourshop.com`. That needs a wildcard DNS record.

**You cannot set `COOKIE_DOMAIN=.onrender.com`.** `onrender.com` is a
public suffix, so browsers reject any cookie scoped to it — and rightly so,
because that would let any Render app set a cookie for every other.

### Option C — a BFF

Put a same-origin backend-for-frontend in front of the six services which
holds the session and proxies requests. More work, but it removes the
whole class of problem and is the shape most production systems converge
on.

Do not work around this by putting the JWT in `localStorage`. It makes the
symptom disappear and creates a strictly worse security posture: any XSS
becomes a full account takeover, and `HttpOnly` — the single best property
of this design — is thrown away.

---

## Shared code: the sync script

`JwtAuthenticationFilter`, `CsrfCookieFilter`, `AuthenticatedUser`,
`InternalServiceToken` and `CsrfController` exist once in
`auth-service` and are **copied** into the other five by:

```bash
powershell -ExecutionPolicy Bypass -File scripts/sync-security.ps1
```

**If you change any of those files, run the script**, or your services will
silently disagree about how a token is validated — which is the kind of
bug that passes review and fails in production.

The per-service `SecurityConfig` is *not* synced. Each one differs, and
those differences are the point: only `product-service` has public reads,
only `order-service` accepts a status change from outside a session.

---

## Database and migrations

There is no migration tool. The schema is applied by hand from
`docs/schema.sql`, and `JPA_DDL_AUTO=validate` in production means a
divergence is caught at boot rather than papered over.

For a column added after the initial deploy, apply the `ALTER` yourself:

```sql
ALTER TABLE orders
  ADD COLUMN subtotal_amount DECIMAL(10,2) NOT NULL DEFAULT 0.00,
  ADD COLUMN shipping_amount  DECIMAL(10,2) NOT NULL DEFAULT 0.00;

-- Existing rows predate shipping, so their subtotal IS the total.
UPDATE orders SET subtotal_amount = total_amount, shipping_amount = 0.00;
```

The backfill matters. `docs/schema.sql` carries a
`CHECK (total_amount = subtotal_amount + shipping_amount)` constraint, and
leaving the new columns at `0.00` with a non-zero `total_amount` violates
it.

### Tables

| Table | Written by | Read by |
|---|---|---|
| `users` | user-service | auth-service (the password hash) |
| `auth` | auth-service | auth-service only |
| `category`, `product`, `product_image` | product-service | product, cart, order (for names) |
| `cart` | cart-service | cart, order |
| `payment` | payment-service | payment, admin UI |
| `orders`, `order_items` | order-service | order, admin UI |

---

## Troubleshooting

| Symptom | Likely cause |
|---|---|
| Every authenticated call 401s, sign-in "works" | `JWT_SECRET` differs between services, or the cookie problem above. |
| Sign-in itself fails with 403 | No CSRF token. Check `GET /api/csrf` is reachable on auth-service and `X-XSRF-TOKEN` is sent. |
| `Access denied for user 'root'@'localhost'` at startup | Your MySQL password is not `root`. Run `scripts\setup-local-db.ps1`, or set `DATABASE_PASSWORD` in the six `.env` files. |
| CORS error in the browser console | `CORS_ALLOWED_ORIGINS` missing the exact Vercel origin, no trailing slash, or a wildcard used with credentials. |
| Order stays `CREATED` after paying | payment-service could not reach order-service, or `INTERNAL_SERVICE_TOKEN` differs between them. |
| Cart is not emptied after payment | Same cause, for order→cart. |
| `401` in the admin console | Your JWT says `CUSTOMER`. Re-authenticate after promoting yourself. |
| Startup fails with a schema error | `JPA_DDL_AUTO=validate` and the schema has drifted. Apply `docs/schema.sql`. |
| Container restarts in a loop | Check `/actuator/health`; if it is not `UP`, the logs say why. |

For any of these, the per-service log is the fastest route. Every service
logs the reason a request was rejected, not just the status code.

---

## API reference

All responses share one envelope:

```json
{ "success": true, "message": "Order fetched.", "data": {}, "error": null }
```

The frontend's `unwrap()` helper in `src/services/api.js` reads `data` and
turns a non-`success` envelope into a thrown `Error` carrying `message`,
which is why components never see a raw status code.

| Method | Route | Service | Auth |
|---|---|---|---|
| `GET` | `/api/csrf` | all six | none |
| `POST` | `/api/users/register` | user | none |
| `GET` `PUT` | `/api/users/{id}` | user | owner or ADMIN |
| `PUT` | `/api/users/{id}/role` | user | internal token |
| `POST` | `/api/auth/login` | auth | none |
| `GET` | `/api/auth/session` | auth | none (reports the session) |
| `POST` | `/api/auth/logout` | auth | session |
| `GET` | `/api/auth/me` | auth | session |
| `GET` | `/api/products` | product | none |
| `GET` | `/api/products/{id}` | product | none |
| `POST` `PUT` `DELETE` | `/api/products[/{id}]` | product | ADMIN |
| `GET` | `/api/categories` | product | none |
| `GET` | `/api/cart` | cart | session |
| `POST` | `/api/cart/add` | cart | session |
| `PUT` `DELETE` | `/api/cart/{cid}` | cart | session |
| `DELETE` | `/api/cart/clear/{userid}` | cart | internal token |
| `POST` | `/api/orders/create` | order | session |
| `GET` | `/api/orders` | order | session (own) |
| `GET` | `/api/orders/{orderId}` | order | owner or ADMIN |
| `GET` | `/api/orders/admin/orders` | order | ADMIN |
| `GET` | `/api/orders/admin/orders/pending` | order | ADMIN |
| `PUT` | `/api/orders/{id}/status` | order | internal token or ADMIN |
| `GET` | `/api/payment/config` | payment | none |
| `POST` | `/api/payment/create-order` | payment | session |
| `POST` | `/api/payment/verify` | payment | session |

---

## Project layout

```
earrings-ecommerce/
├── docs/schema.sql          the schema, plus seed data
├── scripts/
│   └── sync-security.ps1    copies the shared security classes
├── Dockerfile               one Dockerfile, all six services
├── render.yaml              the six-service Render blueprint
├── .gitignore               keeps .env and the Razorpay CSV out of git
│
├── user-service/            8081
├── auth-service/            8082   <- the source of the shared classes
├── product-service/         8083
├── cart-service/            8084
├── payment-service/         8085
├── order-service/           8086
│
└── frontend/
    ├── vercel.json          SPA rewrite + security headers
    └── src/
        ├── services/api.js  the ONLY file that talks to the backend
        ├── context/         Auth, Cart, Checkout, Toast
        ├── components/      Header, Footer, cards, overlays
        ├── pages/           Home, Product, Cart, Orders, Admin, ...
        └── styles/          global, components, pages
```

`src/services/api.js` is the single place a service URL appears. If a
Render service is redeployed under a new hostname you change one `.env`
file, not twenty components.
