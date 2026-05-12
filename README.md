# Java Spring Security + OAuth2 (Google) — Learning Guide

This project is a full-stack demo that shows how Spring Security handles OAuth2 login with Google, issues a JWT stored in an HttpOnly cookie, and protects API endpoints. The code is annotated with `[AUTH FLOW 1/5]` … `[AUTH FLOW 5/5]` log messages so you can watch every step in the terminal.

---

## Get started

### Prerequisites

- Java 21+
- Node.js 18+
- Docker (for Redis)
- A Google Cloud project with OAuth2 credentials

### 1. Google Cloud Console setup

1. Go to [Google Cloud Console](https://console.cloud.google.com/) → APIs & Services → Credentials
2. Create an **OAuth 2.0 Client ID** (type: Web application)
3. Add this **Authorized redirect URI**:
   ```
   http://localhost:4000/login/oauth2/code/google
   ```
4. Copy the **Client ID** and **Client Secret** into `backend/src/main/resources/application.yml`

### 2. Start Redis

```bash
docker compose up -d
```

Redis is used to store the OAuth return path (`to`) across server instances. It runs on `localhost:6379`.

### 3. Start the backend

```bash
cd backend
export JWT_SECRET="$(openssl rand -hex 32)"   # use a real secret; any long random string works
./mvnw spring-boot:run
# API runs on http://localhost:4000
```

### 4. Start the frontend

```bash
cd frontend
npm install
npm run dev
# UI runs on http://localhost:3000
```

### 5. Try it

Open `http://localhost:3000` and click **Log in**. Watch the Spring Boot terminal — you will see:

```
[AUTH FLOW 1/5] Login start — to=/ storedReturn=/ ...
[AUTH FLOW 2/5] Browser hit /oauth2/authorization/google ...
[AUTH FLOW 3/5] OAuth callback — path=/login/oauth2/code/google code?=true state?=true ...
[AUTH FLOW 4/5] OAuth2 OK — name=... email=... → Set-Cookie JWT (access_token)
[AUTH FLOW 5/5] JWT OK — GET /api/me email=...
```

### Cloud / production

| What to change | How |
|---|---|
| JWT secret | Set env var `JWT_SECRET` to a strong random value |
| Redis host | Set env vars `REDIS_HOST` and `REDIS_PORT` |
| Cookie security | Set `app.jwt.cookie-secure: true` (requires HTTPS) |
| Frontend URL | Set `app.frontend-url` to your production domain |
| Google redirect URI | Add your production callback URL in Google Cloud Console |

---

## Project layout

```
backend/          → Spring Boot 3.4.2, Java 21 (port 4000)
frontend/         → React + TypeScript / Vite (port 3000)
docker-compose.yml → Redis for session storage
```

Backend runs on **port 4000**. The frontend proxies `/api/**` to it via Vite.

---

## The complete auth flow — step by step

```
Browser (React)                  Spring Boot (port 4000)            Google
     │                                    │                             │
     │ 1. click "Log in"                  │                             │
     │ GET /oauth/redirect?to=/users ───► │                             │
     │                         store "to" in HTTP session               │
     │ ◄──────────── 302 /oauth2/authorization/google                   │
     │                                    │                             │
     │ 2. GET /oauth2/authorization/google│                             │
     │ ───────────────────────────────►  │                             │
     │         Spring builds redirect URL (client_id, scope, state)    │
     │ ◄──────────── 302 accounts.google.com/o/oauth2/auth?...         │
     │                                    │                             │
     │ 3. GET accounts.google.com/...─────┼─────────────────────────►  │
     │    user logs in at Google          │                             │
     │ ◄──────────────────────────────── 302 /login/oauth2/code/google?code=...&state=...
     │                                    │                             │
     │ 4. GET /login/oauth2/code/google?code=...                        │
     │ ───────────────────────────────►  │                             │
     │              Spring exchanges code for tokens ──────────────►   │
     │              Spring fetches user info (email, name, picture) ◄─ │
     │         OAuth2LoginSuccessHandler:                               │
     │           • create JWT                                           │
     │           • Set-Cookie: access_token=<jwt>; HttpOnly             │
     │ ◄──────────── 302 http://localhost:3000/users                    │
     │                                    │                             │
     │ 5. every subsequent API call        │                             │
     │ GET /api/me (cookie sent auto) ──► │                             │
     │              JwtAuthenticationFilter reads cookie                │
     │              validates JWT, sets SecurityContext                 │
     │ ◄──────────── 200 { name, email, picture }                       │
```

---

## Key concepts, file by file

### 1. `SecurityConfig.java` — the master blueprint

```java
@Configuration
@EnableWebSecurity
public class SecurityConfig { ... }
```

`SecurityFilterChain` is the ordered list of filters every HTTP request passes through. You build it with `HttpSecurity`:

| What you configure | What it does |
|---|---|
| `sessionManagement(IF_REQUIRED)` | Sessions exist only for the OAuth handshake; API calls are stateless (JWT). |
| `cors(Customizer.withDefaults())` | Enables CORS using the `CorsConfigurationSource` bean below. |
| `csrf(ignoringRequestMatchers("/api/**"))` | CSRF tokens protect browser-form flows; JWT-cookie API calls don't need them because `SameSite=Strict` prevents cross-site requests. |
| `authorizeHttpRequests(...)` | Rules: `/api/public/**` is open, everything else requires authentication. |
| `oauth2Login(successHandler)` | Turns on the full OAuth2 Authorization Code flow and wires in your success handler. |
| `addFilterBefore(jwtFilter, ...)` | Inserts your custom JWT filter into the chain before Spring's own password filter. |
| `exceptionHandling(...)` | Returns `401 JSON` for protected API endpoints instead of a login redirect. |

**CORS** (`corsConfigurationSource` bean):
The React dev server is `localhost:3000` but the API is `localhost:4000` — a different origin. Without CORS the browser blocks the response. Spring reads this bean automatically when you write `cors(Customizer.withDefaults())`.

---

### 2. `OAuthRedirectController.java` — step 1/5, the login entry point

```
GET /oauth/redirect?to=/users
```

The frontend builds this URL: `http://localhost:4000/oauth/redirect?to=/users` and navigates to it (full page navigation, not `fetch`). This is necessary because the OAuth flow involves multiple browser redirects — it cannot happen inside a `fetch` call.

This controller does two things:
1. Saves the `to` path in the **HTTP session** so it can be restored after login.
2. Redirects to `/oauth2/authorization/google` — a URL handled entirely by Spring.

The session is backed by **Redis** (`spring-session-data-redis`), so the `to` value survives across multiple server instances — any pod can read it when Google redirects back. Without Redis, saving `to` in memory would break in a multi-pod deployment because the callback might land on a different pod than the one that saved the value.

`sanitizeReturnPath` prevents **open-redirect attacks**: it only allows known safe paths like `/`, `/about`, `/users`.

---

### 3. `AuthFlowLoggingFilter.java` — step 2/5 and 3/5

A demo-only filter that logs when Spring hits `/oauth2/authorization/google` (step 2) and when Google calls back at `/login/oauth2/code/google` (step 3). It extends `OncePerRequestFilter` so it runs exactly once per request, regardless of forwarding.

---

### 4. Spring's built-in OAuth2 machinery (no code required)

When you add `spring-boot-starter-oauth2-client` and configure `application.yml`, Spring auto-registers two filters:

**`OAuth2AuthorizationRequestRedirectFilter`**
- Listens on `/oauth2/authorization/{registrationId}`.
- Builds the full Google authorization URL with `client_id`, `redirect_uri`, `scope`, and a random `state` parameter (CSRF protection for the OAuth flow itself).
- Redirects the browser to Google.

**`OAuth2LoginAuthenticationFilter`**
- Listens on `/login/oauth2/code/{registrationId}` (the redirect URI you register in Google Cloud Console).
- Validates the `state` parameter against the session.
- Makes a back-channel HTTP call to Google to exchange the `code` for access + ID tokens.
- Fetches user info (email, name, picture) from Google's UserInfo endpoint.
- Calls your `OAuth2LoginSuccessHandler`.

`application.yml` tells Spring everything it needs:

```yaml
spring:
  security:
    oauth2:
      client:
        registration:
          google:
            client-id: ...
            client-secret: ...
            scope: [openid, profile, email]
```

`openid` triggers the OIDC flow so Google returns an ID token with a stable `sub` (subject) identifier. `profile` and `email` grant access to the user's name and email.

---

### 5. `OAuth2LoginSuccessHandler.java` — step 4/5

Called by Spring after it has verified the Google tokens and built an `OAuth2User` object containing the user's profile. This is where the app switches from OAuth2 sessions to JWTs:

```java
OAuth2User user = (OAuth2User) authentication.getPrincipal();
String jwt = jwtService.createAccessToken(user);  // mint a JWT
ResponseCookie cookie = ResponseCookie.from("access_token", jwt)
    .httpOnly(true)      // JS cannot read it (XSS protection)
    .sameSite("Strict")  // browser never sends it cross-site (CSRF protection)
    .maxAge(...)
    .build();
response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
response.sendRedirect(frontendUrl + returnPath);  // back to React
```

Key cookie flags:
- **`HttpOnly`** — JavaScript cannot access the cookie, protecting against XSS token theft.
- **`SameSite=Strict`** — browser only sends the cookie when the request originates from the same site, blocking CSRF even without a CSRF token.
- **`Secure`** (production only) — only sent over HTTPS.

The handler also retrieves the saved return path from the session so the user lands back on the page they were visiting before login.

---

### 6. `JwtService.java` — creating and validating JWTs

A JWT has three parts: `header.payload.signature`, all Base64-encoded and dot-separated.

**Creating a token:**
```java
Jwts.builder()
    .subject(sub)                          // Google's stable user ID
    .claim("email", ...)
    .claim("name", ...)
    .claim("picture", ...)
    .issuedAt(now)
    .expiration(exp)
    .signWith(signingKey())                // HMAC-SHA256 signature
    .compact();
```

**The signing key** is derived by SHA-256 hashing the secret string from `application.yml`. HMAC-SHA256 requires a 256-bit key, and SHA-256 always produces exactly 256 bits.

**Validating a token:**
```java
Claims claims = Jwts.parser()
    .verifyWith(signingKey())
    .build()
    .parseSignedClaims(token)
    .getPayload();
```
The library throws `JwtException` if the signature is invalid, the token has expired, or it is malformed.

---

### 7. `JwtAuthenticationFilter.java` — step 5/5, every API request

Runs on every `/api/**` request (except `/api/public/**`):

```java
SecurityContextHolder.clearContext();          // ignore any session-based auth
String token = resolveTokenFromCookie(request);// read HttpOnly cookie
AppUserPrincipal principal = jwtService.parseAndValidate(token);
UsernamePasswordAuthenticationToken auth =
    new UsernamePasswordAuthenticationToken(principal, null, roles);
SecurityContextHolder.getContext().setAuthentication(auth);
```

After this filter runs, the rest of Spring Security sees a fully authenticated `Authentication` object in the `SecurityContext`. If the JWT is missing or invalid, the context stays empty and Spring returns 401.

`SecurityContextHolder.clearContext()` is important: without it, an old session cookie could accidentally authenticate an API request that should require a JWT.

---

### 8. `AppUserPrincipal.java` — the user identity object

A plain Java object that carries the user fields extracted from the JWT claims. It is stored as the `principal` inside `Authentication`.

In controllers, Spring injects it automatically:

```java
@GetMapping("/me")
public Map<String, Object> me(@AuthenticationPrincipal AppUserPrincipal principal) { ... }
```

`@AuthenticationPrincipal` unwraps `SecurityContextHolder → Authentication → getPrincipal()` for you.

---

### 9. `LogoutController.java` — clearing the session

```
POST /api/logout
```

Logout is just clearing the cookie by setting `maxAge=0`. The server does not need to store a blocklist because the JWT already has an expiry baked in. This is a common trade-off with JWTs — they are stateless but you can't invalidate them before expiry without extra infrastructure.

---

### 10. `JwtProperties.java` — typed configuration

```java
@ConfigurationProperties(prefix = "app.jwt")
public class JwtProperties { ... }
```

Spring Boot maps every `app.jwt.*` key in `application.yml` to a field in this class. This is the idiomatic way to bind typed configuration — safer than `@Value` for groups of related properties.

---

## Frontend: how React participates

| File | Role |
|---|---|
| `config.ts` | `BACKEND = "http://localhost:4000"` for full-page navigations; `API = "/api"` for fetch (proxied by Vite). |
| `AuthContext.tsx` | On mount, calls `GET /api/me` with `credentials: 'include'` (sends the cookie). Provides `me`, `logout`, `refreshMe` to all components. |
| `Layout.tsx` | Builds the login URL as `BACKEND/oauth/redirect?to=<currentPath>` and navigates to it with a regular `<a href>` (full page load, required for OAuth). |

The `credentials: 'include'` option on `fetch` is critical — without it the browser strips cookies from cross-origin requests.

---

## Security decisions summarised

| Decision | Why |
|---|---|
| HttpOnly JWT cookie (not `localStorage`) | JS can't read it, so XSS can't steal the token. |
| `SameSite=Strict` | Browsers block the cookie on cross-site requests, replacing the need for CSRF tokens on API calls. |
| CSRF disabled for `/api/**` | Safe because `SameSite=Strict` + CORS allowlist already block cross-site writes. |
| Stateless JWT for API | No server-side session store needed; scales horizontally. |
| Session only during OAuth handshake | Session holds the return path and the OAuth `state` nonce, then the session attribute is deleted. |
| Redis-backed session | Ensures the OAuth return path is readable by any pod, not just the one that saved it. |
| `sanitizeReturnPath` allowlist | Prevents open-redirect attacks where an attacker crafts `?to=https://evil.com`. |
