# Homa MVP App Development Plan

How we build the whole Homa MVP: backend, homeowner app, provider app and Support console, from an empty repo to the first live reservations.

**Status:** Final · 6 December 2026 · Changes when the Features page changes. Notion: [Homa MVP App Development Plan](https://app.notion.com/p/42e8436ade40818dbb5efb74292cbbaf).

**Built on:**

| Source | What it owns |
| --- | --- |
| [Homa MVP Features](homa-mvp-features.md) v1.0 ([Notion](https://app.notion.com/p/42d8436ade40812297fee81db079b576)) | Every rule (85) and journey. Code follows it. |
| [Homa MVP Backend Development Plan](https://app.notion.com/p/42c8436ade4081168c5cf7217fd91a32) (Final, Notion) | Contexts, aggregates, events, use cases, backend tests per rule. This plan builds on it without repeating it. Where the two differ (rule count, new rules, vendors), this plan is current. |
| [Homa MVP User Journey 101](https://app.notion.com/p/42e8436ade4081f1bc89d1715837322a) (Draft, Notion) | Screens, what each person needs to see, what to test first. |

This plan adds what those three pages don't cover: the monorepo, the frontend, the API contract, the order that backend and screens ship in, and how we launch.

---

## 1. What we're building

| Part | Who uses it | Delivered as |
| --- | --- | --- |
| **Backend** | All apps | One Java + Spring deployable: AWS Lambda behind API Gateway, Postgres on RDS, EventBridge schedules |
| **Homeowner app** | Homeowners (Aisyah) | Web (mobile and desktop) plus iOS and Android store apps |
| **Provider app** | Owners (Azman) | Web plus iOS and Android store apps. Same codebase and same store app as the homeowner app; one sign-in can switch between the two (SETUP-9) |
| **Support console** | Homa's Support team and staff | Web only, never in the store build |

There's one frontend codebase. Homeowner, provider and Support features live side by side in it, and each audience has its own feature folders.

## 2. Repository layout

Monorepo. Backend and frontend build, test and deploy on their own, and the only link between them is the API contract.

```text
homa/
├── backend/                 Maven project, one deployable
│   ├── pom.xml
│   ├── src/main/java/com/homa/
│   │   ├── kernel/          Money, TimeInterval
│   │   ├── ie/{port,events}/
│   │   ├── shared/push/     push adapter (infra only)
│   │   ├── reservation/  provider/  payment/  support/  chat/  homeowner/  feedback/
│   │   │   └── {domain, usecase, infra}/   per the backend plan
│   │   └── app/             composition root, outbox relay, scheduler wiring
│   ├── src/test/java/com/homa/…
│   └── deploy/aws/
├── app/                     Next.js + TypeScript
│   ├── package.json
│   └── src/  (see §4)
├── docs/
│   ├── homa-mvp-features.md
│   ├── homa-mvp-development-plan.md
│   └── openapi.yaml         the API contract, generated from backend controllers
└── README.md
```

The Notion backend plan shows `pom.xml` at the repo root. Here it moves under `backend/`, and nothing else changes.

## 3. Backend

The [Backend Development Plan](https://app.notion.com/p/42c8436ade4081168c5cf7217fd91a32) is followed for everything below, with the changes listed in this section and in §8:

- 7 bounded contexts (Reservation core; Provider, Payment, Support, Chat, Homeowner, Feedback), with decisions D1–D11
- 16 integration events, sent through a transactional outbox, with idempotent handlers
- about 45 use cases, each with one `port/in` interface, one implementation and its own DTOs
- 8 build slices (0–7), each built domain → usecase → infra, with a test per rule tagged with its rule ID
- quality gates: ArchUnit, CRAP < 6, PIT (domain ≥ 90%, usecase ≥ 80%, ratcheted), Testcontainers and WireMock, and a build step that checks every one of the 85 rule IDs has a tagged test

The backend plan was written against 81 rules. Since then, FIND-1 and RES-3 have changed and four rules have been added. Each goes to the context that owns its invariant:

| Rule | Owner | Where it's enforced |
| --- | --- | --- |
| FIND-1 (search by a chosen city) | Provider | `HomeownerFindProviders` requires a city |
| RES-3 (address in a covered city) | Reservation | A Checkout invariant, replacing the old FIND-1 coverage check |
| CHANGE-8 (no cancelling after the job end) | Reservation | `Reservation.cancelByHomeowner(now)` refuses from the job end |
| CHANGE-9 (refund sent once, then Support) | Payment | A failed refund goes to NeedsSupport, with no retry |
| TEAM-5 (active helpers stay at or above the minimum) | Provider | `Provider` refuses a deactivation or removal that would drop below the OFFER-9 minimum |
| OFFER-10 (minimum helpers up to the active helpers) | Provider | `Offering` refuses a minimum above the active helper count, which `Provider` supplies |

This plan adds three things on the backend side:

1. **The API contract.** springdoc generates `docs/openapi.yaml` from the controllers in CI. CI fails if the committed file differs from the generated one. Controllers expose only `port/in` DTOs (the ArchUnit rule already enforces this).
2. **Read endpoints for screens.** Every screen in §5 is backed by a `port/in` use case. Where a screen needs data that no use case in the backend plan returns yet (a homeowner's reservation list, the provider's request inbox, the payouts list, the Support report queue), it's added as a query use case in the owning context during that slice. These add no rules.
3. **App version header.** Every request carries the app version. Below the minimum supported version, the API answers with a "force update" response (frontend-engineer §7).

## 4. Frontend

### Stack

| Choice | Decision | Why |
| --- | --- | --- |
| Framework | Next.js, TypeScript, pages router with **static export** | The store build must be static output with client-side fetching. A static export also hosts cheaply on S3 + CloudFront next to the backend. |
| Store shell | **Capacitor** wrapping the static export | One codebase for web, iOS and Android. Native plugins cover push, secure storage, camera and Google/Apple sign-in. |
| Server state | TanStack Query over a typed fetch client | Loading, error, retry and cache in one place. No global store until something truly shared needs one. |
| API types | `openapi-typescript` generates `app/src/types/api.ts` from `docs/openapi.yaml` | Never hand-edited. A backend change shows up as type errors on the screens that use it. |
| Styling | CSS modules with tokens in `styles/` | Breakpoints, spacing and touch targets are tokens. |
| Tests | Vitest + Testing Library next to each file; Playwright for each slice's end-to-end check | Rule ID in every `describe` name, e.g. `describe('CHANGE-5 cancel within 24 hours', …)` |

### Source layout

The folders are a ceiling, not a template. Each one is created only when it gets its first file.

```text
app/src/
├── pages/                     routes and composition root; wires platform/ into services/
│   ├── index.tsx              city choice → provider list
│   ├── providers/[id].tsx
│   ├── reserve/…  reservations/…  chat/…
│   ├── provider/…             provider app routes
│   └── support/…              console routes (web build only)
├── features/
│   ├── homeowner/
│   │   ├── find-provider/     FIND-1–4
│   │   ├── reserve/           F2: builder, sign-in and register, review and pay
│   │   ├── reservations/      status, withdraw, cancel with exact cost (F4), completion (F5)
│   │   └── profile/           RES-1
│   ├── provider/
│   │   ├── onboarding/        F8: checklist, owner verification, payout account
│   │   ├── team/              F9
│   │   ├── offering/          F10: offering, reservation settings, availability and calendar sync
│   │   ├── reservations/      F11: request inbox, accept, decline, cancel, mark Completed
│   │   └── payouts/           F12
│   ├── chat/                  F3, used by both apps
│   ├── report/                F6, used by both apps
│   ├── rate-homa/             F7, used by both apps
│   └── support/               console: reports, no-shows, suspensions, identity reveal, payouts needing Support, data requests, ratings
├── components/                design-system atoms, money and time display, status badge, empty, loading and error states
├── services/                  ApiClient; interfaces PushService, TokenStore, SignInService, CameraService
├── platform/{web,native}/     one implementation per interface per target
├── layouts/  hooks/  styles/  types/api.ts  utils/
```

**Rules that matter most for Homa:**

- **No money or time maths in the app.** Totals, cancellation costs, deadlines, payouts and the Protection Window all come from the API, which owns the rules. The app formats `Money` (sen) as RM and shows times in Asia/Kuala_Lumpur. This keeps each Homa-set value defined once, in the backend.
- Only valid start times and helper counts are offered. The backend provides them through an availability query (RES-4–6, RES-18), so the app never guesses.
- Vendor SDKs (payment, identity verification, push) live only in `platform/`, behind `services/` interfaces. Features never import them.
- Every data screen has loading, error, offline and empty states, using the shared components.
- Ubiquitous language in code and UI: Reservation, Homeowner, Provider, Owner, Helper, Protection Window. No "booking", no "pros".

### Payment and identity checks in the app

| Capability | How | Interface |
| --- | --- | --- |
| Pay a checkout | Stripe payment sheet (native) or Payment Element (web), using a client secret from `HomeownerPayCheckout`. Confirmation arrives through the backend webhook, never from the client (RES-8). | `PaymentSheet` |
| Owner and helper verification | innov8tif's eKYC flow (MyKad/MyPR scan and face photo), opened from the owner's phone. The result arrives at the backend from the vendor. | `IdentityCheck` |
| Push | Capacitor push on native, Web Push on web | `PushService` |
| Sign-in | Google and Apple native sign-in, or web OAuth. The app sends the ID token, and the backend verifies it (D2). | `SignInService` |
| After-photos, report media | Camera or file picker, then an upload to a pre-signed S3 URL from the API | `CameraService` |

## 5. Screens per slice

Screens come from the User Journey hand-off (§12). No screen is coded before its design is agreed through `uiux-discipline` (empty, loading, error and success states included).

| Slice | Homeowner | Provider | Support console |
| --- | --- | --- | --- |
| 1 Provider ready | City choice (FIND-1), provider list with job and time filters, provider page | Sign-in, onboarding checklist, owner verification, payout account, add and manage helpers, offering, reservation settings, availability and calendar sync, "you're live" | — |
| 2 Reserve and pay | Reservation builder (valid times only, live total), sign-in and register, review and pay, status Requested / Reserved / Declined / Expired, withdraw | Request inbox with deadline and **his payout**, accept, decline, reservation detail with arrival note | — |
| 3 Job done and paid | Completion with after-photo, Protection Window end shown | Mark Completed with photo, reminders, payouts list (line by line, why it's waiting) | Payouts needing Support (PAID-6) |
| 4 Change or cancel | Cancel with exact cost now and next cut-off, refund with expected arrival | Cancel Reserved (with the suspension warning), close provider | — |
| 5 Chat | Enquiry from the provider page, reservation chat, read-only state, off-platform reminder | Same, from the inbox and reservation detail | Read a chat as evidence |
| 6 Report and suspension | Report (category, description, photos), answer, outcome | Report Customer No Show with photo and location, answer reports | Report queue, confirm no-shows, resolve, suspend and lift with history, reveal identity number (audited), completion photos |
| 7 Rate Homa and compliance | Rate Homa, privacy notice (BM and EN), delete account request | Rate Homa | Ratings view, personal data export, homeowner account deletion |

## 6. Delivery order

Each slice ships end to end: backend first, then the regenerated contract, then screens. A slice is done when its backend exit check (from the backend plan) **and** its Playwright journey both pass on the test environment.

### Phase 0 — Foundations (backend slice 0, in parallel with design)

- **Repo:** `backend/` and `app/` skeletons. CI with separate jobs per side, triggered by path.
- **Backend:** slice 0 as in the backend plan (kernel, outbox and relay, ArchUnit, PIT, CRAP, rule-tag check, health endpoint), plus the springdoc contract check.
- **Frontend:** Next.js static export, Capacitor shell, generated API types, `ApiClient` with the app-version header, design tokens, shared state components, `TokenStore` and `SignInService` interfaces.
- **Infra:** `deploy/aws` for a test and a production environment (Lambda, API Gateway, RDS, EventBridge, S3, and CloudFront for the web build). Build once, promote the same artifact.
- **Decisions:** set up innov8tif, FCM and Stripe (cards and FPX) test accounts, and update the `uiux-discipline` skill to Features v1.0 (§8).
- **Design:** UI/UX for slices 1–2 screens, starting with the Discover → Pay → Wait prototype test with 5 homeowners (Journey §11).
- **Exit:** both pipelines green on empty contexts; the web build is deployed and calls `/health`.

### Phases 1–7 — Slices

| Phase | Slice | Exit check, end to end |
| --- | --- | --- |
| 1 | Provider ready | Azman onboards Kemas Home on his phone, adds Siti and Nurul, sets the offering; Aisyah in Salak Tinggi finds it; Shah Alam doesn't |
| 2 | Reserve and pay | Aisyah pays RM220 Monday 20:00, Azman accepts at 22:00, she sees Reserved. Race tests for RES-12, RES-13 and CHANGE-3 pass. |
| 3 | Job done and paid | Completed with a photo at 14:00, Aisyah notified, RM185.90 paid out from Sunday 14:00 |
| 4 | Change or cancel | Every row of the Money outcomes table, shown with the right amounts on screen |
| 5 | Chat | Enquiry about the ladder stays open; Saturday's chat is read-only on Monday |
| 6 | Report and suspension | Payout waits on an open report; a no-show after Completed refunds RM220; suspension cancels unstarted reservations |
| 7 | Rate Homa and compliance | Both rate Homa; a data request is answered from the export endpoint |

Slices 5 (Chat) and 7 (Rate Homa) depend only on events from slice 2 and slice 3, so they can be built in parallel with slices 3–4 once slice 2 is done. That parallelism is optional: with one engineer, follow the table order.

### Phase 8 — Launch readiness

- Store submissions (Apple and Google): privacy labels, account deletion path, sign in with Apple.
- Observability: structured logs, alarms on outbox backlog, failed transfers, expiring requests nobody acted on, and webhook errors.
- Load and race check on the slot claim (RES-12) in the test environment.
- Runbooks for Support: no-show confirmation, suspension, failed transfer, data request (21-day clock).
- **Concierge pilot** (Journey §2, §11): 5 providers onboarded in person, 10 homeowners recruited by hand, the first 10 reservations followed from request to payout.

## 7. Quality gates for the whole app

| Gate | Backend | Frontend |
| --- | --- | --- |
| Rules | All 85 rule IDs tagged in tests (build step) | Rule IDs in `describe` names for every screen that shows a rule's outcome |
| Architecture | ArchUnit allowlist | Lint rules: no deep imports across `index.ts`, no `features/` import from globals, no vendor SDK outside `platform/` |
| Contract | `openapi.yaml` matches the controllers | `types/api.ts` matches `openapi.yaml`; `tsc` clean |
| Tests | PIT and CRAP as in the backend plan | Vitest for each component, hook and mapper with logic; one Playwright journey per slice |
| Accessibility | — | axe check in Playwright; touch targets from tokens |
| Language | No "booking" or "pros" in code, API or UI copy (a grep check in CI) | Same |

## 8. Decisions

### Settled

| # | Decision | Basis |
| --- | --- | --- |
| 1 | **Platform fee is 15.5%** of every payout (PAID-3). The older "12% to 10%" commit on `main` is superseded. | The Features page is the source of truth |
| 2 | **A homeowner's address includes its city.** The city decides which providers they can find (FIND-1, RES-1, *Address* in Definitions). | Features v1.0, updated 6 December 2026 |
| 3 | **Store shell: Capacitor** around the Next.js static export | One codebase for web and both stores (§4) |
| 4 | **Push: Firebase Cloud Messaging** for Android and web, with APNs through FCM for iOS, behind `PushService` and the backend `Notifier` ports | Needed by slice 2; one vendor for every target |
| 5 | **Payment methods: cards and FPX** through Stripe. Each refund screen shows the expected arrival time for its method. | Journey Q6; both are supported by Stripe in Malaysia |
| 6 | **Identity verification: innov8tif**, behind the backend's `IdentityVerificationService` port and the app's `IdentityCheck` interface. Its flow runs the MyKad/MyPR check and face photo on the owner's phone. Phase 0 confirms that it records the helper's own privacy consent and keeps document images on its side (SETUP-5, TEAM-1, Compliance). | Founder decision, 6 December 2026; blocks slice 1 |
| 7 | **Existing code on `main` is reference only.** This branch starts empty, and code is rebuilt slice by slice under the new language. | Backend plan |
| 8 | **The `uiux-discipline` skill is updated to Features v1.0 in Phase 0**, before any screen is designed. It still describes a 15% homeowner service fee, foreign helpers and check-in. | Journey Q7 |

### Rule questions, settled on the Features page

The founder settled each one on 6 December 2026, and the Features page (still v1.0) now holds the answers as rules.

| # | Question | Settled by |
| --- | --- | --- |
| R1 | City before sign-in | **FIND-1**: a homeowner must choose a city to search. **RES-3**: the reservation's address must be in a city the provider covers. |
| R2 | Cancelling after the job end (G1) | **CHANGE-8**: a homeowner can't cancel after the job end; problems go through a report. |
| R3 | A provider below its own minimum helpers (G2) | **TEAM-5**: a helper can be deactivated or removed only if the active helpers stay at or above the minimum (OFFER-9). **OFFER-10**: the minimum helpers can be set only up to the active helpers. Together they mean a live provider can always be reserved. |
| R4 | Customer No Show after Completed (G3) | No new rule. REPORT-7 is the only rule that moves a Completed reservation to Cancelled, and only for a Provider No Show. So a Customer No Show can't be confirmed once the job is Completed. The backend test `endedReservationsAreFinal()` already pins this. |
| R5 | A failed refund (G4) | **CHANGE-9**: a refund is sent once; if it fails, Support handles it manually. |
| R6 | Sign-in to send an Enquiry | Confirmed by the founder: an Enquiry needs a sign-in. No new rule: CHAT-1 lets only a homeowner start a chat, and a homeowner is registered (Definitions). The F3 journey now shows the step. |

## 9. Not in this plan

Everything under "Not in the MVP" on the Features page stays out of both the backend and the app: no stubs, flags or hidden screens. When an item comes back, it arrives as a new Features version, and this plan gets a new slice for it.
