# Homa MVP App Development Plan

How we build the Homa MVP end to end: backend, the customer and provider app, and the Support Console, from an empty repo to the first live reservations.

**Status:** Final · 6 December 2026

**Built only on:** [Homa MVP Features](https://app.notion.com/p/42d8436ade40812297fee81db079b576) v1.0, as fetched at 13:24 UTC on 6 December 2026, after F13 Provider Gallery was added (repo copy: [`docs/homa-mvp-features.md`](homa-mvp-features.md)). It has 13 features and 115 rules. Every product decision here traces to a rule ID. The decisions the build needed beyond the page are in §10, and each one that sets a rule is now on the page.

Engineering conventions (monorepo, Java + Spring backend, Next.js frontend, layering, tests and quality gates) come from Homa's engineering skills, not from any product document.

---

## 1. What we're building

| Part | Who uses it | Delivered as | From the Features page |
| --- | --- | --- | --- |
| **Backend** | Everything below | One Java + Spring deployable on AWS (Lambda behind API Gateway, Postgres on RDS, scheduled jobs on EventBridge) | All rules |
| **App** | Customers and providers | One app, in Bahasa Malaysia and English, for web and the iOS and Android stores. A user with a provider account switches between the customer and provider sides. | *App*, PRV-2 |
| **Support Console** | Support | A separate web app. Never in the store build. | *App*, F12 |

### Who does what in the MVP

- **Customer:** searches without signing in, then signs in with Google or Apple and verifies a phone number to reserve or ask (F1, F5).
- **Owner:** does everything for the provider in the app (PRV-7). Helpers have no accounts.
- **Support:** works in the Console, and uses the payment provider's and the identity verification service's own consoles for what they already handle: retrying refunds and transfers, verifying payout accounts, checking identities (*External services*).

## 2. Repository layout

```text
homa/
├── backend/                  Maven project, one deployable
│   ├── pom.xml
│   ├── src/main/java/com/homa/
│   │   ├── kernel/           Money, TimeInterval
│   │   ├── ie/{port,events}/ integration event contracts
│   │   ├── shared/notify/    push, SMS and email adapters (infra only)
│   │   ├── shared/outbox/    the outbox: appender, relay and processed-events ledger (infra only)
│   │   ├── customer/  provider/  reservation/  payment/  chat/  support/  rating/
│   │   │   └── {domain, usecase, infra}/
│   │   └── app/              composition root: wires the outbox, the scheduler and the use case beans
│   ├── src/test/java/com/homa/…
│   └── deploy/aws/
├── app/                      Next.js + TypeScript: customer and provider app (web + stores)
├── console/                  Next.js + TypeScript: Support Console (web only)
├── docs/
│   ├── homa-mvp-features.md
│   ├── homa-mvp-app-development-plan.md
│   └── openapi.yaml          API contract, generated from the backend controllers
└── README.md
```

- `backend/`, `app/` and `console/` each build, test and deploy on their own, and none imports another's code.
- The only link between them is `docs/openapi.yaml`, generated from the backend controllers. The API types in `app/` and `console/` are generated from it and never edited by hand.
- `console/` is a separate project because the Features page makes it a separate web console with its own sign-in (SUP-1), and it must never ship in the store build.

---

## 3. Backend

### 3.1 Bounded contexts and rule ownership

Each of the 115 rules has exactly one owning context: the one whose aggregate enforces it. Other contexts react to its events.

| Context | Owns | Rules | Count |
| --- | --- | --- | --- |
| **Customer** | F1 | CUS-1–7 | 7 |
| **Provider** | F2, F3, F4 except helper holds, and F13 | PRV-1–16, OFR-1–8, CAL-1, CAL-2, CAL-4, GAL-1–4, SUP-8 | 32 |
| **Reservation** (core) | F5, F6's reservation lifecycle, F8's outcomes, helper holds, outcomes of confirmed reports | CAL-3, SRCH-1–4, RES-1–6, RES-8–10, RES-12–22, RES-28–31, CNL-1–6, CNL-8, CNL-10, RPT-6, RPT-7, RPT-10, RPT-13 | 41 |
| **Payment** | Holding money, refunds, payouts, F11 | RES-7, RES-11, RES-23–27, CNL-7, CNL-9, ERN-1–3 | 12 |
| **Chat** | F7 | CHAT-1–5 | 5 |
| **Support** | F9 reports and suspensions, F12 cases and Console | RPT-1–5, RPT-8, RPT-9, RPT-11, RPT-12, SUP-1–7 | 16 |
| **Rating** | F10 | RATE-1–2 | 2 |
| | | **Total** | **115** |

How the split rules divide:

- **Search** sits in Reservation, because "could take that reservation" (SRCH-3) is RES-2–5 and CAL-3, which Reservation owns. Reservation keeps a read model of each provider's terms and calendar, built from Provider's events.
- **Helper holds** (CAL-3) live in Reservation. Provider owns the calendar inputs (working hours, buffer, synced events, active helpers); Reservation owns what is held.
- **No-shows and suspensions:** Support confirms no-shows (RPT-5, RPT-9) and decides suspensions (RPT-12). Reservation applies the outcome: the refund or fee, and the move to Cancelled (RPT-6, RPT-7, RPT-10, RPT-13).
- **Account deletion:** Customer owns CUS-7 and erases the account last. Reservation withdraws or cancels the open reservations first, with the usual money outcomes (CNL-2, CNL-4–6), so a deletion never skips a fee.
- **Payment confirmation:** Payment records the confirmation and holds the money (RES-7). Reservation then creates the Requested reservation.
- **Gallery:** Provider owns the gallery and its photos (GAL-1–4). Support's removal of a photo (SUP-8) is Provider's rule too, because the gallery is what enforces it: the Console calls a Provider use case that only a Support user can reach (SUP-1), so no event is needed. Only the provider's page shows the gallery (OFR-2), and Provider serves that page.

Sign-in isn't a context. Google and Apple tokens are verified in `infra/security` and mapped to a Customer, an Owner or a Support user. Notifications aren't a context either. Each context has a `Notifier` port, and the shared adapters in `shared/notify` deliver push, SMS and email.

### 3.2 Domain model

Each aggregate enforces its own rules. A rule listed against an aggregate is tested in that aggregate, with no framework.

**Kernel**
- `Money`: ringgit held in sen, rounded once per line to the nearest sen, half up (RES-26).
- `TimeInterval`: a start and an end, half-open, used for job time, holds, the Protection Window and working hours.

**Customer**
- `Customer`: Google or Apple subject (one customer per subject, CUS-2); name; optional photo; verified phone plus a pending phone (CUS-3); one address with its city (CUS-4); arrival note; accepted Terms version (CUS-1). It can be changed (CUS-5). It can be deleted in the app: open reservations are first withdrawn or cancelled under the usual rules and fees, then personal data is erased and payment records are kept (CUS-7). Their data can be requested in the app, which opens a Support case (CUS-6).

**Provider**
- `Provider`: owner, sign-in subject (one provider per subject, PRV-2), status, payout account (Pending or Verified, PRV-9), suspended flag. Reservable only with a verified payout account in the owner's name and at least one active helper, and while not suspended (PRV-8, RPT-12). It can't close while it has Requested or Reserved reservations (PRV-10), counted from a read model.
- `Person` (owner or helper): name, verified face photo plus a pending one (PRV-3), verification result and MyKad/MyPR number only (PRV-4), and the helper's own privacy consent (PRV-11). The identity number is never returned by any API (PRV-6).
- `Team`: helpers that are Active, Inactive or Removed (PRV-11–14). The owner can also be a helper (PRV-12). Deactivating or removing is refused if it would leave fewer active helpers than the minimum (PRV-15).
- `Offering`: jobs, tools and cities from Homa's presets (OFR-1), rate (OFR-3), travel fee (OFR-4), Instant or Request (OFR-5), minimum notice with its floors (OFR-6), and minimum helpers and duration (OFR-7). Minimum helpers can't exceed the active helpers (OFR-8).
- `Calendar`: working days and hours (CAL-1), buffer (CAL-2), last synced busy blocks and sync status (CAL-4).
- `Gallery`: up to 15 photos, the *Gallery photos* value (GAL-1), in the order the provider sets (GAL-2). The provider adds, removes, replaces and reorders photos at any time, and Support can remove any photo (GAL-3, SUP-8). Whether a photo follows the Terms of Service (GAL-4) is a judgement Homa can't make in code, so the add screen states the rule and Support enforces it by removing the photo. A photo is a file in `MediaStore` plus its ID and place in the gallery. Gallery photos aren't live media: no time or location is attached.

**Reservation**
- `Checkout`: what the customer picked, priced and checked before payment (RES-1–6, RES-28), with a snapshot of the provider's terms, Homa's values and the customer's address (RES-8). The Reservation ID is the Checkout ID.
- `Reservation`: status (Requested, Reserved, Completed, Withdrawn, Declined, Expired, Cancelled) and the end cause. Its behaviour:
  - accept (RES-13), auto-reserve for Instant (RES-12), with the acceptance deadline (RES-14)
  - expire (RES-15) and decline (RES-16)
  - withdraw (CNL-2); the first of withdrawal and acceptance recorded wins (CNL-3)
  - customer cancel with its cost (CNL-4–6), refused after the job end (CNL-8); provider cancel (CNL-10)
  - complete after the job end with completion media (RES-19); the booked hours are paid (RES-18)
  - outcomes of a confirmed Provider No Show, including from Completed (RPT-6, RPT-7), of a Customer No Show (RPT-10), and of a suspension (RPT-13)
  - no edits (CNL-1)
- What the provider sees of the customer: name and city from Requested; full address and arrival note from Reserved; never the phone number (RES-31). Every provider-facing reservation response is shaped by status.
- `MoneyOutcome`: the customer's refund and the provider's earning, which always add up to the Total (*Money outcomes*).
- `ProviderCapacity` (one per provider): working hours, synced blocks, buffer, active helpers and the holds of every Requested or Reserved reservation. `claim(helpers, interval)` succeeds only if the helpers held at every moment stay within the active helpers (CAL-3, RES-5). Claims are applied in the order payments are confirmed (RES-10, D3). Holds already made survive a deactivation (PRV-16).
- `CustomerSchedule`: no two overlapping Requested or Reserved reservations for one customer (RES-9).

**Payment**
- `Payment` (one per checkout): held from confirmation (RES-7). The first confirmed payment counts, and the rest are refunded in full (RES-11).
- `Refund`: sent once at once (CNL-7). If it fails, it opens a Support case (CNL-9).
- `Payout`: gross, platform fee (15.5%, snapshotted at checkout, RES-8 and RES-24), net, and status Waiting with a reason or Paid with a date (ERN-2). It's released only when the reservation is Completed, the Protection Window has ended, every report is resolved and the payout account is verified (RES-23, PRV-9). Fee payouts follow the same timing (RES-25). A failed transfer is retried once, then opens a Support case (RES-27).
- `Ledger`: append-only, kept 7 years, with no address or identity number (*Compliance list*).

**Chat**
- `Chat`: an Enquiry or a reservation chat; only a customer starts one (CHAT-1). A reservation chat is open from Requested to the end of the Protection Window, or read-only at once if the reservation ends before its start (CHAT-2, CHAT-5). Every response carries the off-platform reminder (CHAT-3). Support can read it (CHAT-4).

**Support**
- `Report`: filed in the Protection Window (RPT-1), with a category allowed for the filer (RPT-2), one description and optional media (RPT-3), and answers from the other side. A no-show report is filed after the job start (RPT-5, RPT-9). A Customer No Show needs live media (RPT-9).
- `SupportCase`: its type (report, failed refund, failed transfer, data request), status, outcome and note. Closed is final (SUP-7).
- `Suspension`: Support can suspend a provider only after a customer has reported it and Support has resolved that report, whatever its outcome (RPT-12). Resolving a customer's report offers Suspend in the same case (*Support cases*), and the suspension records that report. Support can lift it at any time, and it lasts until lifted (RPT-12, SUP-6). Lifting makes the provider reservable again at once, as long as PRV-8 still holds; nothing waits.
- `SupportUser`: an allow-list of the people Homa adds as Support (SUP-1).

**Rating**
- `HomaRating`: one per party per Completed reservation, 1–5 stars and an optional comment (RATE-1), readable only by Homa (RATE-2).

### 3.3 Integration events

Events carry primitives and kernel types only, plus `eventId` and `occurredAt`. They're written to an outbox in the same transaction as the change, and every handler ignores an `eventId` it has already processed. After the change commits, one dispatcher at a time delivers each event in the order it was written, in its own transaction. A handler that fails rolls back its own database work, and the event stays pending with its attempts and last error recorded, so the sweep retries it (every 5 seconds by default). An adapter that calls an outside service (push, SMS, email) therefore sends after commit, never inside a handler's transaction.

| Publisher | Event | Consumers | Why |
| --- | --- | --- | --- |
| Customer | `CustomerProfileChangedIE` | Reservation, Support | Address for checkout (RES-1, RES-8); name for the provider (RES-31); details and verified phone for Support's cases (SUP-4). Reservation never keeps the phone (RES-31). |
| Customer | `CustomerDataRequestedIE` | Support | CUS-6: opens a data request case |
| Customer | `CustomerDeletionRequestedIE` | Reservation | CUS-7: withdraw or cancel every open reservation under CNL-2 and CNL-4–6 |
| Reservation | `CustomerReservationsClosedIE` | Customer | CUS-7: once none is open, Customer erases the account |
| Customer | `CustomerDeletedIE` | Reservation, Chat, Support | CUS-7: anonymise that customer's personal data; payment records stay (*Compliance list*) |
| Provider | `ProviderTermsChangedIE` (reservable, cities, jobs, tools, rate, travel fee, policy, minimums, working hours, buffer, active helpers) | Reservation | SRCH-1–4, RES-1–6, CAL-3, PRV-16 |
| Provider | `ProviderCalendarSyncedIE` | Reservation | CAL-1, CAL-4, RES-2 |
| Provider | `PayoutAccountChangedIE` | Payment | PRV-9 |
| Reservation | `CheckoutStartedIE` | Payment | RES-6, RES-24 snapshot |
| Reservation | `CheckoutRejectedIE` | Payment | RES-10 refund |
| Reservation | `ReservationRequestedIE` (job time, Protection Window end, reserved at once) | Chat, Provider, Support | CHAT-2, PRV-10, RPT-1 |
| Reservation | `ReservationEndedIE` (status, cause, MoneyOutcome, ended before start) | Payment, Chat, Provider, Support | CNL-2–10, RES-15, RES-16, RPT-6–13, CHAT-5 |
| Reservation | `ReservationCompletedIE` | Payment, Rating | RES-23, RATE-1 |
| Payment | `PaymentConfirmedIE` | Reservation | RES-7 |
| Payment | `RefundFailedIE`, `TransferFailedIE` | Support | CNL-9, RES-27 cases |
| Support | `ReportOpenedIE`, `ReportResolvedIE` (outcome) | Payment, Reservation, Chat | RES-23, RPT-6, RPT-7, RPT-10, compliance hold |
| Support | `ProviderSuspendedIE`, `ProviderSuspensionLiftedIE` | Provider, Reservation | RPT-12, RPT-13. On a lift, Provider republishes `ProviderTermsChangedIE` as reservable, and the outbox dispatches it in-process after commit, so search shows the provider again straight away. |

### 3.4 Use cases and scheduled work

Each use case has one `port/in` interface, one implementation and its own request and response DTOs. Use cases carry no Spring annotations, because `usecase` may import only the JDK, the kernel, `ie` and its own context (ArchUnit). `app` registers each one as a bean and puts a transaction around it, so controllers only ever see the `port/in` interface; the first use case in slice 1 settles the pattern. Query use cases back the lists the rules describe: search results (SRCH-4), My reservations (RES-29), the request inbox (RES-30), Earnings (ERN-1–3) and the Console case list (SUP-3).

Scheduled work enters through `infra/transport/messaging` from EventBridge and calls ordinary use case ports:

| Job | Rules |
| --- | --- |
| Expire unanswered requests at their deadline | RES-15 |
| Remind providers at the job end and 2 hours later | RES-21 |
| Sync external calendars | CAL-1, CAL-4 |
| Release due payouts and fee payouts | RES-23, RES-25 |
| Retry a failed transfer once | RES-27 |
| Anonymise reservation data 12 months after the Protection Window; purge departed owner and helper identity data after 12 months | *Compliance list* |

### 3.5 External services

Every service sits behind a `port/out` in the context that needs it, with its adapter in `infra`. Each one only confirms facts; Homa decides every outcome (*External services*).

| Service | Needed for | Port | Vendor |
| --- | --- | --- | --- |
| Payment provider | Payments by card and FPX, holding, refunds, payouts, payout account checks | `PaymentGateway`, `RefundSender`, `PayoutTransferer`, `PayoutAccountVerifier` | Stripe Connect (D8) |
| Identity verification service | MyKad/MyPR checks and face photos for owners and helpers | `IdentityVerificationService` | innov8tif (founder's choice) |
| SMS | One-time codes (CUS-3) | `PhoneVerifier` | An SMS provider with Malaysian delivery (D8) |
| Push | The *Notifications* table | `Notifier` per context | Firebase Cloud Messaging (D8) |
| Email | Support case emails (SUP-2) | `SupportMailer` | Amazon SES (D8) |
| External calendars | CAL-1 sync | `ExternalCalendarReader` | Google Calendar API, and iCal links (CAL-1) |
| Google, Apple | Sign-in (CUS-2, PRV-2, SUP-1) | `SignInTokenVerifier` | — |
| Object storage | Completion, report and live media; profile photos; gallery photos | `MediaStore` | S3 |

### 3.6 Homa-set values

Each value on the Features page's *Homa-set values* table is defined once, under its Features name, in the context that owns its rule. The values a reservation keeps (P3) are copied onto the Checkout and travel with it. A value change is a one-line edit plus its test.

---

## 4. Frontend

### 4.1 Stack

| Choice | Decision | Why |
| --- | --- | --- |
| Framework | Next.js + TypeScript with **static export**, in both `app/` and `console/` | The store build must be static output with client-side fetching |
| Store shell | A native shell around `app/`'s static export (Capacitor, D8) | One codebase for web, iOS and Android |
| Languages | Bahasa Malaysia and English from the first screen, with every string in message files | *App* |
| Server state | TanStack Query over a typed fetch client | Loading, error, retry and cache in one place |
| API types | Generated from `docs/openapi.yaml` | Never hand-edited |
| Tests | Vitest + Testing Library next to each file; Playwright for each slice's journey | Rule ID in every `describe` name |

### 4.2 `app/` (customer and provider)

The folders are a ceiling, not a template. Each one is created only when it gets its first file.

```text
app/src/
├── pages/                    routes and composition root; wires platform/ into services/
├── features/
│   ├── customer/
│   │   ├── account/          F1: sign-in, register, phone code, My account, Request my data, Delete my account
│   │   ├── search/           F5: city, jobs, time, results, provider page with its gallery
│   │   └── reservations/     F6, F8: reserve and pay, My reservations, withdraw, cancel with its cost
│   ├── provider/
│   │   ├── account/          F2: owner check, payout account, team
│   │   ├── offerings/        F3
│   │   ├── calendar/         F4
│   │   ├── gallery/          F13: add, order, replace and remove photos; the gallery view the provider page shows
│   │   ├── reservations/     F6, F8: request inbox, accept, decline, cancel, mark Completed
│   │   └── earnings/         F11
│   ├── chat/                 F7, both sides
│   ├── report/               F9, both sides
│   └── rate-homa/            F10, both sides
├── components/  layouts/  hooks/  styles/  utils/
├── services/                 ApiClient; PushService, TokenStore, SignInService, CameraService, LocationService, PhotoPicker, PaymentSheet, IdentityCheck
├── platform/{web,native}/    one implementation per interface per target
└── types/api.ts              generated
```

### 4.3 `console/` (Support)

A small web app for F12. Sign-in is with Google, and only allow-listed Support users get in (SUP-1). Screens: the case list (SUP-3), the case view (SUP-4), resolving a report (SUP-5), Suspend on a resolved customer report about a provider, and a list of suspended providers with Lift, usable at any time (RPT-12, SUP-6), and closing with a note (SUP-7). A provider's gallery shows a Remove on each photo for Support (SUP-8).

### 4.4 Rules for every screen

- **No money or time maths in the client.** Totals, cancellation costs, deadlines, payouts and windows come from the API. The client formats sen as RM and shows times in Asia/Kuala_Lumpur.
- **Only valid choices.** Start times, hours and helper counts come from the backend's availability (RES-2–5, RES-28), so the app never offers something the checkout will refuse.
- **Live media is captured in the app.** The camera and location come through `CameraService` and `LocationService`, never from the photo library. Time and location are attached at capture (*Live media*).
- **Gallery photos aren't live media.** The provider can pick them from the photo library through `PhotoPicker` (F13), and no time or location is attached. The add screen states that photos must not show a customer's face, home address or personal details (GAL-4).
- **Vendor SDKs** (payment, identity, push, SMS) live only in `platform/`, behind `services/` interfaces.
- Every data screen has loading, error, offline and empty states.
- **Language:** the Features page's names in code and UI: Customer, Provider, Owner, Helper, Reservation, its statuses, Protection Window. Never "pros". "Booking" names only the action of booking a reservation; the thing booked is always a "Reservation" (D9).

---

## 5. Screens per slice

The screen list comes from each feature's journey. No screen is coded until its design is agreed through `uiux-discipline`, including its empty, loading, error and success states.

| Slice | Customer | Provider | Support Console |
| --- | --- | --- | --- |
| 1 Provider ready | — | Sign-in, owner check, payout account, add, deactivate and remove helpers, offerings, gallery (add, order, replace, remove), preview of the provider page, calendar and sync | — |
| 2 Search | City, jobs, time, results (cheapest first), provider page with its gallery | — | — |
| 3 Reserve and pay | Sign-in, register, phone code, reserve and pay, My reservations, withdraw, My account | Request inbox, accept, decline, reservation detail | — |
| 4 Job done and paid | Completed with media | Mark Completed with completion media, reminders, Earnings | Sign-in, case list, case view, close with a note (first case type: failed transfer) |
| 5 Cancellation | Cancel with its cost now | Cancel a Reserved reservation | Failed refund case |
| 6 Chat | Enquiry, reservation chat, read-only state | Same | Chat in the case view |
| 7 Report and suspension | Report, answer, outcome | Report with live media, answer, outcome | Report cases, resolve, Suspend once a customer's report is resolved, suspended providers with Lift at any time, remove a gallery photo |
| 8 Rate and compliance | Rate Homa, privacy notice (BM and EN), Request my data, Delete my account | Rate Homa | Data request case |

---

## 6. Delivery order

Slices follow the features' *Comes from · Leads to* chain: providers must exist before anyone can search, and a reservation must exist before it can be cancelled, chatted about, reported or rated.

Each slice ships end to end, built by two tracks that meet at the API contract (*How a slice is built*, below). A slice is done when every rule it lists has a passing tagged test on the side that shows it, and its exit check passes as one Playwright journey on the test environment.

### How a slice is built

Backend and frontend each settle what they own, without infra, meet at the contract, then connect to the real thing. Both work from the same slice rows: the rules and exit check in §6, the screens in §5 and the test cases in §12. All of them come from the Features page, so both sides use the same rule IDs and the same *Example setup* numbers.

| Step | Backend | Frontend (`app/` or `console/`) |
| --- | --- | --- |
| **1. Settle** (in parallel, no infra) | Domain, then the use case ports and DTOs, then the use cases and IE handlers. Tests need no framework and use in-memory fakes of `port/out`. Gates: ArchUnit, PIT, CRAP, rule tags. | Once the slice's designs are agreed: components and their props, the hooks that hold each screen's state and actions, and the loading, error, offline and empty states. Tests use fakes of the service interfaces, fixtures from the *Example setup*, queries by role, an axe check and the rule ID in the `describe` name. |
| **2. Meet at the contract** | Thin controllers over `port/in` and its DTOs only, then `docs/openapi.yaml` regenerated. The contract test mocks `port/in`, so it needs no database. | `api:generate`. `tsc` flags every hook, prop and fake that disagrees with the API; fix those, and add a mapper only where the screen really needs another shape. Fixtures are retyped from the generated types, so a fake can't drift from the API. |
| **3. Connect** (in parallel) | Infra: persistence with Testcontainers, security, event publisher and listeners, adapters for the outside services with WireMock, and the wiring in `app`. | The real services over `ApiClient`, the `platform/` adapters (camera, location, push, sign-in, payment sheet, identity check), and the wiring in `pages/`. |
| **4. Exit** | The slice's Playwright journey, from the Features page's cases, on the test environment. | |

Rules that keep both sides on the same requirement:

- **The shape is read before it is used.** The use case ports and DTOs are the backend's first pull request in a slice, so the frontend reads them before it fixes its props. The contract in step 2 then proves them.
- **One contract change, one pull request.** After step 2, a change to a use case or DTO is made backend first, then `openapi.yaml`, then the types, then the screens the type checker flags.
- **Fakes never ship.** They live in tests and fixtures. The production build holds only the real services.
- **Each rule is proven on the side that shows it.** The backend proves every rule in its aggregate. The frontend proves only what a screen shows of a rule, never its maths: totals, costs, deadlines and windows come from the API (§4.4).
- **Each wait is placed where it bites.** The AWS environments and the vendor accounts are needed only from step 3, and the designs only for the frontend's step 1. A slice's backend can therefore be settled and its contract published before either exists.

One engineer runs the tracks one after the other, backend first; two run them side by side.

### Phase 0 — Foundations

- **Repo and CI:** `backend/`, `app/` and `console/` skeletons, each with its own CI job, triggered by path.
- **Backend:** kernel (`Money`, `TimeInterval`), outbox and relay, ArchUnit rules, PIT and CRAP gates, the rule-tag check, a health endpoint, and the OpenAPI contract check.
- **Frontend:** static export, the native shell, generated API types, `ApiClient`, BM and EN message files, design tokens, and the shared loading, error, offline and empty states.
- **AWS:** test and production environments; the same artifact is promoted from one to the other.
- **Vendors:** test accounts for the services in §3.5.
- **Design:** screens for slices 1–3.
- **Exit:** all pipelines green on empty contexts, and the web builds deployed and calling `/health`.

### Phases 1–8 — Slices

| # | Slice | Rules | Exit check (from the Features page's cases) |
| --- | --- | --- | --- |
| 1 | Provider ready | PRV-1–9, PRV-11–15, OFR-1–8, CAL-1, CAL-2, CAL-4, GAL-1–4 | Azman verifies with his MyKad, his bank account is verified, Siti and Nurul are added, Kemas Home sets RM25, RM20 travel, Request and Mon–Sat 8:00–18:00, and it becomes reservable; with 12 photos in its gallery, Azman moves his best kitchen photo to the front, adds 3 more and is refused a 16th, and the page shows them in his order |
| 2 | Search | SRCH-1–4, CAL-3, RES-2–6, RES-28 | Aisyah chooses Salak Tinggi, kitchen cleaning and laundry folding, Saturday 10:00, 4 hours, 2 helpers, and sees Kemas Home at RM220, below a RM200 provider; Shah Alam shows nothing |
| 3 | Reserve and pay | CUS-1–5, RES-1, RES-7–16, RES-29–31, CNL-1–3, PRV-10, PRV-16 | Aisyah signs in, verifies 012-345 6789, pays RM220 by FPX on Monday 20:00, and Azman accepts at 22:00 from his inbox. Tests for paying in confirmation order (RES-10), the double payment (RES-11) and accept-versus-withdraw (CNL-3) pass. |
| 4 | Job done and paid | RES-17–27, ERN-1–3, SUP-1–4, SUP-7 | Marked Completed at 14:00 with a photo; Aisyah told at 14:01; Earnings shows "Waiting: Protection Window ends Sunday 14:00", then RM185.90 paid; a transfer failing twice opens a case in the Console and an email |
| 5 | Cancellation | CNL-4–10 | Every row of *Money outcomes* for cancellations: free on Wednesday, RM50/RM170 on Friday 22:00, RM70/RM150 at 10:30, refused at 15:00; a failed refund opens a case |
| 6 | Chat | CHAT-1–5 | The ladder Enquiry stays open; the reservation chat opens on Monday and is read-only after Sunday 14:00; Support reads it in the case view |
| 7 | Report and suspension | RPT-1–13, SUP-5, SUP-6, SUP-8 | Aisyah reports a Provider No Show at 10:10 and gets RM220 once Support confirms; a Customer No Show with live media pays Kemas Home RM70, with RM150 back to Aisyah; the payout waits on an open report; Aisyah reports Kemas Home for Safety & Misconduct, Support resolves the report and suspends Kemas Home on Thursday, and Saturday's reservation is cancelled with a full refund; Support lifts it on Friday and Kemas Home shows in search again straight away; Suspend isn't offered while the report is still open, or for a provider no customer has reported; Support removes a Kemas Home photo that shows a house number, and the provider's page no longer shows it. |
| 8 | Rate and compliance | RATE-1–2, CUS-6, CUS-7, *Compliance list* | Both rate Homa after Completed; a data request made in the app opens a Support case and is answered; Aisyah deletes her account in the app, and her open reservation is cancelled under the usual rules first; anonymisation and identity purges run on schedule |

What each track settles first, in step 1 of *How a slice is built*. The aggregates are those of §3.2 and the folders those of §4.2; the rules are the slice's rows above.

| # | Backend settles (domain, ports and DTOs, use cases, IE) | Frontend settles (components, props, hooks) |
| --- | --- | --- |
| 1 | Provider: `Provider`, `Person`, `Team`, `Offering`, `Calendar`, `Gallery`; owner, helper, offering, calendar and gallery use cases; the Provider events | `provider/account`, `provider/offerings`, `provider/calendar`, `provider/gallery`, and the provider page preview |
| 2 | Reservation: the provider read model, `ProviderCapacity` claims, the pricing and availability checks behind search, and the search query use case | `customer/search`: city, jobs, time, results and the provider page, with its gallery |
| 3 | Customer: `Customer`. Reservation: `Checkout`, `Reservation` (accept, withdraw), `CustomerSchedule`. Payment: `Payment`. Provider: closing and the helper-hold events | `customer/account`, `customer/reservations`, `provider/reservations` (inbox, accept, decline) |
| 4 | Reservation: completion. Payment: `Payout`, `Ledger`, Earnings queries. Support: `SupportUser`, `SupportCase` | `provider/reservations` (mark Completed), `provider/earnings`, and the Console's sign-in, case list and case view |
| 5 | Reservation: cancellation with its costs. Payment: `Refund` | The cancel screens on both sides, and the failed refund case in the Console |
| 6 | Chat: `Chat` | `chat/`, both sides, and the chat in the Console's case view |
| 7 | Support: `Report`, `Suspension`, `ReportResolver`. Reservation and Provider: the outcomes and suspension handlers | `report/`, both sides, and the Console's report cases, Suspend, Lift and gallery photo removal |
| 8 | Rating: `HomaRating`. Customer: data request and deletion. Scheduled anonymisation and purges | `rate-homa/`, `customer/account` (Request my data, Delete my account) |

All 115 rules appear in exactly one slice.

Chat (slice 6) and Rate (slice 8) depend only on slice 3, so they can run in parallel with slices 4–5 if there's more than one engineer.

### Phase 9 — Launch readiness

- Store submissions for Apple and Google, with Sign in with Apple and in-app account deletion (CUS-2, CUS-7).
- Alarms on outbox backlog, expiring requests, failed refunds and transfers, and payment webhook errors.
- A load test of concurrent payments for the same provider time (RES-10).
- A Support runbook for each case type in *Support cases*.
- `pending-rules.txt` is empty: every rule has a tagged test.

---

## 7. Testing and quality gates

| Gate | Backend | `app/` and `console/` |
| --- | --- | --- |
| Rules | Every one of the 115 rule IDs appears in at least one `@Tag`, or in `pending-rules.txt` while it has no test; a rule with a test can't stay listed, and no tag names an unknown ID (build step) | Rule ID in the `describe` name of every screen test that shows a rule's outcome |
| Where a rule is proven | In the aggregate that enforces it, with no framework; use case tests prove only orchestration. The full list of domain and use case tests is §12, and each slice starts by writing its tests from there. | — |
| Architecture | ArchUnit: domain imports only `kernel`; no context imports another; controllers use only `port/in` and DTOs | Lint: no deep imports past `index.ts`, no `features/` import from globals, no vendor SDK outside `platform/` |
| Mutation and complexity | PIT: kernel and domain ≥ 90%, use cases ≥ 80%, ratcheted; CRAP < 6 | — |
| Integration | Testcontainers (Postgres) for persistence and events; WireMock for every external service | Fakes of service interfaces |
| Contract | `openapi.yaml` matches the controllers | Generated types match `openapi.yaml`; `tsc` clean; fixtures use the generated types |
| Language | A CI check for "pros" in code and copy | Same |

Test fixtures follow the Features page's *Example setup* (Aisyah, Kemas Home, Azman, Siti, Nurul, the standard Saturday reservation), so every test number matches a rule's case.

---

## 8. Data and compliance

Each duty on the *Compliance list* has one owner:

| Duty | How | Owner |
| --- | --- | --- |
| Payment records for 7 years | Append-only Ledger with no address or identity number | Payment |
| Requests to see or correct data within 21 days | The customer requests it in the app, which opens a data request case in the Console; each context that holds personal data provides an export | Support, each context |
| Anonymise reservation data after 12 months | Scheduled job clears the address, arrival note, chat and media, and keeps IDs and money | Reservation, Chat, Support |
| Keep anything in an open case | The anonymiser skips reservations with an open report or case | Support, Reservation, Chat |
| Owner and helper identity data | Scheduled purge 12 months after removal or closure | Provider |
| Delete a customer's account on request, except payment records | Delete my account in the app, at once: open reservations are withdrawn or cancelled under the usual rules first | Customer, each context |
| Privacy notice in BM and EN | Versioned, shown at registration and during helper checks | Customer, Provider |
| Each helper's own consent | Recorded in the identity check; a helper can't become active without it | Provider |

---

## 9. Not in this plan

Everything under *Not in the MVP* on the Features page stays out of the backend, the app and the Console: no stubs, flags or hidden screens. When an item comes back, it arrives as a new Features version, and this plan gets a slice for it.

---

## 10. Founder decisions

Decisions the build needed that the Features page didn't settle at first. The founder made them on 6 December 2026, and each one that sets a rule is now on the Features page. Questions the build raised are still open. They follow the table, each with the default this plan builds until the founder answers. Q1 and Q2 came with the Provider Gallery (F13), added to the Features page later the same day; Q3 to Q6 came from settling every context's domain, use cases and events. Q1 and Q5 are answered and are now D11 and D12.

| # | Decision | On the Features page | Affects |
| --- | --- | --- | --- |
| D1 | Support can suspend a provider only after a customer's report on it is resolved, whatever the outcome. Lifting works at any time and takes effect at once. | RPT-12, *Support cases* | Slice 7 |
| D2 | A customer requests their personal data in the app; the request opens a Support case. | CUS-6 | Slice 8 |
| D3 | Payments for the same provider time count in the order Homa records their confirmations. | RES-10 | Slice 3 |
| D4 | Completion needs at least one item of live media. | RES-19 | Slice 4 |
| D5 | The provider sees the customer's name and city from Requested, the full address and arrival note from Reserved, and never the phone number. | RES-31, RPT-8 case | Slice 3 |
| D6 | Providers sync Google Calendar, or any calendar with an iCal link. | CAL-1 | Slice 1 |
| D7 | Sign-in stays Google or Apple. A customer deletes their account in the app at once; open reservations are withdrawn or cancelled under the usual rules first, and payment records are kept. | CUS-2, PRV-2, CUS-7 | Slice 8, launch |
| D8 | Vendors: Stripe Connect (cards and FPX), innov8tif (identity), an SMS provider with Malaysian delivery, Firebase Cloud Messaging, Amazon SES and Capacitor. | — (engineering choice) | Phase 0 |
| D9 | "Reservation Booking" keeps its name. "Booking" names only the action; the thing booked is always a Reservation. | F6 | Language gate |
| D10 | Every time limit is half-open: at the cut-off instant it has already ended. Cancelling at Friday 10:00 costs RM50, and a report at Sunday 14:00 is refused. | *Until* definition, CNL-4 and RPT-1 cases | Slices 5, 7 |
| D11 | A new gallery photo goes last, and the provider reorders. A replacing photo takes the place of the one it replaces. | — (GAL-2, GAL-3 leave the placement open) | Slice 1 |
| D12 | After a reservation is Completed, both sides are asked to rate Homa, as the *Rate to Homa* journey says. The prompt is not a notification. | RATE-1, *Rate to Homa* journey | Slice 8 |

### Open questions

| # | Question | Default until answered | Affects |
| --- | --- | --- | --- |
| Q2 | The founder says the Support feature states nothing about removing gallery photos, but the Features page still has SUP-8 (and GAL-4 points at Support). Is SUP-8 to be removed from the Features page? | The code keeps SUP-8 as the Features page states it, with no notification to the provider, until the page changes. | SUP-8 · Slice 7 |
| Q3 | The founder decided a provider has its owner's verified, registered individual name and a provider account username, and a username need not be unique. No rule on the Features page says so yet (PRV-4 stores the owner's name only). Which rules go on the page, and where do pages, results and reservations show the username? | Pages, results and reservations identify a provider by its ID until the rules are on the Features page. | OFR-2, SRCH-4, RES-29 · Slices 1–3 |
| Q4 | What are Homa's presets of jobs, tools and cities (OFR-1)? The Features page names three examples of each, not the list. | A `PresetCatalogue` port; Homa supplies the lists as configuration, and the code names none. | OFR-1 · Slice 1 |
| Q6 | The founder pointed to the Features page, which doesn't settle it. CUS-7 withdraws or cancels reservations "that haven't ended", but a Reserved reservation whose job has ended and isn't marked Completed can't be cancelled (CNL-8). Does deleting the account wait for it, or go ahead and leave it to complete? | The deletion waits until the provider marks it Completed; nothing is skipped. | CUS-7, CNL-8 · Slice 8 |

## 11. Keeping this plan current

This plan follows the Features page. When a rule changes there, update the repo copy (`docs/homa-mvp-features.md`) and this plan in the same change: the owning context in §3.1, the slice in §6, the tests in §12, and any decision above. The rule-tag check in §7 then shows every test that has to change.

---

## 12. Intent-focused test cases

Every test below states one intent in the Features page's language, and carries the rule ID it proves as its `@Tag`. Numbers come from the *Example setup* (Aisyah, Kemas Home, the standard Saturday reservation: Total RM220, Base RM50). Domain and kernel tests run with no framework. Use case tests use in-memory fakes of their `port/out` and check what the use case orchestrates: what it loads, which domain behaviour it calls, what it saves, which event it publishes and who it notifies. A rule is proven once, in the layer that owns it: a domain rule is never re-tested in a use case, only its orchestration.

### 12.1 Kernel

| Test | Rule |
| --- | --- |
| `moneyRoundsEachLineOnceToNearestSenHalfUp` (7.94375 → RM7.94) | RES-26 |
| `moneyRoundsHalfSenUp` (RM0.005 → RM0.01) | RES-26 |
| `timeIntervalExcludesItsEnd` (a limit until Friday 10:00 has ended at 10:00 exactly) | *Until* |
| `timeIntervalsTouchingAtOneInstantDoNotOverlap` | *Until*, CAL-3 |
| `moneyKeepsWholeSenAsTheyAre` | RES-26 |
| `moneyHoldsItsAmountInSen` | RES-26 |
| `timeIntervalIncludesItsStart` | *Until* |
| `timeIntervalsSharingAnyTimeOverlap` | CAL-3 |
| `timeIntervalsSeparatedByAGapDoNotOverlap` | CAL-3 |
| `timeIntervalMustEndAfterItStarts` | — |

### 12.2 Customer

**Domain**

| Aggregate | Test | Rule |
| --- | --- | --- |
| `Customer` | `registersWithNamePhoneAddressWithCityArrivalNoteAndAcceptedTerms` | CUS-1 |
| `Customer` | `refusesRegistrationWithoutCity` | CUS-1 |
| `Customer` | `refusesRegistrationWithoutAcceptingTermsOfService` | CUS-1 |
| `Customer` | `registersWithoutProfilePhoto` | CUS-1 |
| `Customer` | `phoneIsVerifiedOnlyWithItsOneTimeCode` | CUS-3 |
| `Customer` | `keepsOldPhoneUntilNewPhoneIsVerified` | CUS-3 |
| `Customer` | `holdsExactlyOneAddress` (a new address replaces the old one) | CUS-4 |
| `Customer` | `changesNamePhotoAddressAndArrivalNote` | CUS-5 |
| `Customer` | `erasesPersonalDataOnlyAfterItsReservationsAreClosed` | CUS-7 |
| `Customer` | `deletedCustomerHoldsNoPersonalData` | CUS-7 |

**Use cases**

| Use case | Test | Rule |
| --- | --- | --- |
| `CustomerSignIn` | `signsInExistingCustomerByGoogleOrAppleSubject` | CUS-2 |
| `CustomerSignIn` | `unknownSubjectIsAskedToRegister` | CUS-2 |
| `CustomerRegistrator` | `registersAndSendsOneTimeCodeBySms` | CUS-1, CUS-3 |
| `CustomerRegistrator` | `refusesSecondCustomerAccountForSameSubject` | CUS-2 |
| `PhoneVerifier` | `verifiedPhonePublishesProfileChanged` | CUS-3 |
| `MyAccountChanger` | `changedAddressPublishesProfileChanged` (Saturday's reservation keeps Salak Tinggi, see RES-8) | CUS-5 |
| `MyAccountChanger` | `changedPhoneSendsNewOneTimeCode` | CUS-3, CUS-5 |
| `MyDataRequester` | `dataRequestPublishesCustomerDataRequested` | CUS-6 |
| `MyAccountDeleter` | `deletionMarksCustomerPendingAndPublishesDeletionRequested` | CUS-7 |
| `CustomerReservationsClosedIEHandler` | `erasesAccountKeepsNoPaymentDetailsAndPublishesCustomerDeleted` | CUS-7 |

### 12.3 Provider

**Domain**

| Aggregate | Test | Rule |
| --- | --- | --- |
| `Provider` | `ownerMustBeMalaysianCitizenOrPermanentResident` | PRV-1 |
| `Provider` | `ownerMustBeAged18OrAbove` | PRV-1 |
| `Provider` | `ownerCanAlsoJoinTeamAsHelper` | PRV-12 |
| `Provider` | `reservableWithVerifiedPayoutAccountInOwnersNameAndOneActiveHelper` | PRV-8 |
| `Provider` | `notReservableWithoutActiveHelper` | PRV-8 |
| `Provider` | `payoutAccountMustBeInOwnersName` | PRV-5, PRV-8 |
| `Provider` | `changedPayoutAccountStaysPendingUntilVerified` | PRV-9 |
| `Provider` | `cannotCloseWhileItHasRequestedOrReservedReservations` | PRV-10 |
| `Provider` | `notReservableWhileSuspended` | RPT-12 |
| `Provider` | `reservableAgainAtOnceWhenSuspensionIsLifted` | RPT-12 |
| `Person` | `newFacePhotoReplacesOldOnlyOnceVerified` | PRV-3 |
| `Person` | `holdsOnlyNamePhotoVerificationResultAndIdentityNumber` | PRV-4 |
| `Person` | `helperMustBeAged18OrAbove` | PRV-11 |
| `Person` | `helperCannotBecomeActiveWithoutOwnPrivacyConsent` | PRV-11 |
| `Team` | `onlyActiveHelpersCanBeReserved` | PRV-13 |
| `Team` | `deactivatedHelperCanBeReactivated` | PRV-13 |
| `Team` | `removedHelperCannotBeReactivated` (only added and verified again) | PRV-14 |
| `Team` | `refusesDeactivationThatLeavesFewerActiveHelpersThanMinimum` | PRV-15 |
| `Team` | `refusesRemovalThatLeavesFewerActiveHelpersThanMinimum` | PRV-15 |
| `Offering` | `choosesJobsToolsAndCitiesOnlyFromHomaPresets` | OFR-1 |
| `Offering` | `setsOneHourlyRatePerHelper` | OFR-3 |
| `Offering` | `setsOneFlatTravelFee` | OFR-4 |
| `Offering` | `choosesInstantOrRequest` | OFR-5 |
| `Offering` | `minimumNoticeDefaultsToTwoHours` | OFR-6 |
| `Offering` | `instantMinimumNoticeCannotBeBelowOneHour` | OFR-6 |
| `Offering` | `requestMinimumNoticeCannotBeBelowTwoHours` | OFR-6 |
| `Offering` | `minimumsDefaultToOneHelperAndOneHour` | OFR-7 |
| `Offering` | `minimumDurationCannotBeBelowOneHour` | OFR-7 |
| `Offering` | `minimumHelpersCannotExceedActiveHelpers` (2 active: 1 or 2, not 3) | OFR-8 |
| `Calendar` | `workingDaysAndHoursAndSyncedEventsSetAvailability` | CAL-1 |
| `Calendar` | `bufferDefaultsToThirtyMinutes` | CAL-2 |
| `Calendar` | `failedSyncKeepsLastSyncedCalendar` | CAL-4 |
| `Gallery` | `holdsUpToFifteenPhotos` (12 photos, and 3 more fit) | GAL-1 |
| `Gallery` | `refusesA16thPhoto` | GAL-1 |
| `Gallery` | `showsPhotosInTheOrderTheProviderSet` | GAL-2 |
| `Gallery` | `movesAPhotoToTheFront` | GAL-2 |
| `Gallery` | `aNewPhotoGoesLastUntilTheProviderMovesIt` (D11) | GAL-2 |
| `Gallery` | `removesAPhotoAndKeepsTheOrderOfTheRest` | GAL-3 |
| `Gallery` | `replacesAPhotoInItsPlace` (D11) | GAL-3 |
| `Gallery` | `replacesAPhotoWhenFull` (15 photos stay 15) | GAL-1, GAL-3 |
| `Gallery` | `refusesToRemoveOrMoveAPhotoThatIsNotInTheGallery` | GAL-3 |

**Use cases**

| Use case | Test | Rule |
| --- | --- | --- |
| `OwnerVerifier` | `passedIdentityCheckOpensProviderWithOwner` | PRV-1 |
| `OwnerVerifier` | `failedIdentityCheckOpensNoProvider` | PRV-1 |
| `OwnerVerifier` | `keepsNoCopyOfIdentityDocumentOrFaceScan` | PRV-4 |
| `ProviderSignIn` | `sameSubjectHoldsOneProviderAlongsideItsCustomerAccount` | PRV-2 |
| `ProviderActions` | `onlyTheOwnerCanActForTheProvider` (accept, complete, report, settings) | PRV-7 |
| `PayoutAccountSetter` | `checksAccountNameAgainstOwnersIdentityNumber` | PRV-5 |
| `PayoutAccountSetter` | `everyChangeNotifiesProviderAndPublishesPayoutAccountChanged` | PRV-9 |
| `HelperAdder` | `helperIsVerifiedWithOwnPrivacyConsent` | PRV-11 |
| `HelperAdder` | `firstActiveHelperWithVerifiedAccountPublishesProviderReservable` | PRV-8 |
| `HelperDeactivator` | `deactivationPublishesNewActiveHelperCount` | PRV-13, PRV-16 |
| `HelperRemover` | `removalPublishesNewActiveHelperCount` | PRV-14, PRV-16 |
| `OfferingsSetter` | `changedOfferingsPublishProviderTermsChanged` | OFR-1, OFR-3–7 |
| `ProviderPageViewer` | `pageShowsJobsToolsRateTravelFeeAndPolicy` ("RM25 per helper per hour, RM20 travel, Request") | OFR-2 |
| `ProviderPageViewer` | `noResponseEverContainsAnIdentityNumber` | PRV-6 |
| `ProviderPageViewer` | `pageShowsTheGalleryInTheProvidersOrder` | OFR-2, GAL-2 |
| `GalleryPhotoAdder` | `storesThePhotoInMediaStoreAndAddsItToTheGallery` | GAL-1, GAL-3 |
| `GalleryPhotoAdder` | `refusesA16thPhotoAndStoresNothing` | GAL-1 |
| `GalleryPhotoAdder` | `addsWhileTheProviderIsSuspended` ("at any time") | GAL-3 |
| `GalleryPhotoReplacer` | `storesTheNewPhotoTakesTheOldOnesPlaceAndDeletesTheOldFile` (D11) | GAL-3 |
| `GalleryPhotoRemover` | `removesThePhotoAndDeletesItsFile` | GAL-3 |
| `GalleryPhotosOrderer` | `savesTheOrderTheProviderSet` | GAL-2 |
| `SupportPhotoRemover` | `removesAPhotoFromAnyProvidersGallery` (a Kemas Home photo that shows a house number) | SUP-8, GAL-4 |
| `ProviderCloser` | `refusedWhileReadModelShowsOpenReservations` | PRV-10 |
| `CalendarSetter` | `workingHoursAndBufferPublishProviderTermsChanged` | CAL-1, CAL-2 |
| `ExternalCalendarSync` | `syncsGoogleCalendarAndICalLinksAndPublishesCalendarSynced` | CAL-1 |
| `ExternalCalendarSync` | `failedSyncNotifiesProvider` | CAL-4 |
| `ProviderSuspendedIEHandler` | `marksSuspendedAndPublishesNotReservable` | RPT-12 |
| `ProviderSuspensionLiftedIEHandler` | `clearsSuspensionAndRepublishesReservableTerms` | RPT-12 |

GAL-4 is a content rule that code can't check. It is proven where it's enforced: Support removes a photo that breaks it (SUP-8), and the add screen states it (§4.4).

### 12.4 Reservation

**Domain**

| Aggregate | Test | Rule |
| --- | --- | --- |
| `Checkout` | `needsAtLeastOneOfTheProvidersJobs` | RES-1 |
| `Checkout` | `refusesAddressInCityTheProviderDoesNotCover` (Shah Alam) | RES-1 |
| `Checkout` | `refusesJobTimeOutsideWorkingHours` (Saturday 16:00 for 4 hours) | RES-2 |
| `Checkout` | `refusesJobTimeOverlappingSyncedEvent` (Tuesday 15:00) | RES-2 |
| `Checkout` | `refusesNoticeShorterThanMinimumNotice` (at 7:00 the earliest start is 9:00) | RES-3 |
| `Checkout` | `refusesDurationBelowMinimumDuration` | RES-4 |
| `Checkout` | `acceptsOnlyFifteenMinuteSteps` (1h 15m yes, 1h 10m no) | RES-4 |
| `Checkout` | `refusesFewerHelpersThanMinimumHelpers` | RES-5 |
| `Checkout` | `totalIsRateTimesHoursTimesHelpersPlusTravelFee` (RM220) | RES-6 |
| `Checkout` | `keepsTermsHomaValuesAndAddressShownAtCheckout` (rate raised at 19:59 still RM220) | RES-8 |
| `Checkout` | `refusesJobStartMoreThanThirtyDaysAhead` | RES-28 |
| `Reservation` | `instantIsReservedAsSoonAsRequested` | RES-12 |
| `Reservation` | `requestIsReservedWhenAcceptedByDeadline` | RES-13 |
| `Reservation` | `cannotBeAcceptedAtOrAfterDeadline` | RES-13, *Until* |
| `Reservation` | `acceptanceDeadlineIs24HoursAfterRequest` (Monday 20:00 → Tuesday 20:00) | RES-14 |
| `Reservation` | `acceptanceDeadlineIsOneHourBeforeStartWhenEarlier` (7:00 request for 10:00 → 9:00) | RES-14 |
| `Reservation` | `unacceptedRequestExpiresWithFullRefund` | RES-15 |
| `Reservation` | `declinedRequestRefundsInFull` | RES-16 |
| `Reservation` | `holdsTheHelperCountThatMustArriveByJobStart` | RES-17 |
| `Reservation` | `customerPaysBookedHoursWhenTeamFinishesEarly` | RES-18 |
| `Reservation` | `completedOnlyAfterJobEnd` | RES-19 |
| `Reservation` | `refusesCompletionWithoutLiveMedia` | RES-19 |
| `Reservation` | `termsCannotChangeOnceRequested` | CNL-1 |
| `Reservation` | `withdrawnRequestRefundsInFull` | CNL-2 |
| `Reservation` | `firstRecordedOfWithdrawalAndAcceptanceWins` (accepted 21:02:10 beats withdrawn 21:02:12) | CNL-3 |
| `Reservation` | `cancellingMoreThan24HoursBeforeStartIsFree` | CNL-4 |
| `Reservation` | `cancellingAtExactly24HoursBeforeStartIsNotFree` (Friday 10:00 pays RM50) | CNL-4, *Until* |
| `Reservation` | `cancellingWithin24HoursPaysBaseCancellationFee` (RM50, RM170 back) | CNL-5 |
| `Reservation` | `cancellingAfterStartPaysBasePlusTravelFee` (RM70, RM150 back) | CNL-6 |
| `Reservation` | `customerCannotCancelAfterJobEnd` | CNL-8 |
| `Reservation` | `providerCancellationRefundsInFull` | CNL-10 |
| `Reservation` | `confirmedProviderNoShowRefundsInFull` | RPT-6 |
| `Reservation` | `providerNoShowCancelsEvenAfterCompleted` | RPT-7 |
| `Reservation` | `customerNoShowCancelsWithBasePlusTravelFee` (RM70, RM150 back) | RPT-10 |
| `Reservation` | `suspensionCancelsNotStartedReservationWithFullRefund` | RPT-13 |
| `Reservation` | `suspensionStopsJobInProgressWithFullRefund` | RPT-13 |
| `MoneyOutcome` | `refundAndEarningAlwaysAddUpToTotal` | RES-6, CNL-5, CNL-6 |
| `ProviderCapacity` | `holdsHelpersFromJobStartToJobEndPlusBuffer` (10:00–14:30) | CAL-3 |
| `ProviderCapacity` | `allowsOverlappingReservationsWithinActiveHelpers` (Mei's 1 helper 11:00–13:00) | CAL-3 |
| `ProviderCapacity` | `refusesClaimExceedingActiveHelpersAtAnyMoment` | CAL-3, RES-5 |
| `ProviderCapacity` | `offersOnlyHelpersFreeForWholeJobTime` (1 at 10:00, 2 from 10:30) | RES-5 |
| `ProviderCapacity` | `declineExpiryOrCancellationFreesHelpers` | CAL-3 |
| `ProviderCapacity` | `claimsCountInOrderConfirmationsAreRecorded` (20:01 beats 20:02) | RES-10 |
| `ProviderCapacity` | `holdsAlreadyMadeSurviveDeactivation` | PRV-16 |
| `CustomerSchedule` | `refusesOverlappingReservationsForOneCustomer` | RES-9 |
| `CustomerDetailsForProvider` | `requestedShowsNameAndCityOnly` | RES-31 |
| `CustomerDetailsForProvider` | `reservedShowsFullAddressAndArrivalNote` | RES-31 |
| `CustomerDetailsForProvider` | `neverShowsPhoneNumber` | RES-31 |

**Use cases**

| Use case | Test | Rule |
| --- | --- | --- |
| `ProviderSearch` | `requiresCity` | SRCH-1 |
| `ProviderSearch` | `showsOnlyReservableProvidersCoveringCity` | SRCH-1 |
| `ProviderSearch` | `showsOnlyProvidersOfferingEveryChosenJob` | SRCH-2 |
| `ProviderSearch` | `showsOnlyProvidersThatCouldTakeTheReservation` | SRCH-3 |
| `ProviderSearch` | `sortsByTotalWhenHoursAndHelpersAreChosen` (RM200 above RM220) | SRCH-4 |
| `ProviderSearch` | `sortsByHourlyRateOtherwise` | SRCH-4 |
| `ProviderSearch` | `shufflesTiesForEachSearch` | SRCH-4 |
| `AvailabilityViewer` | `offersOnlyStartTimesHoursAndHelpersCheckoutWouldAccept` | RES-2–5, RES-28 |
| `CheckoutStarter` | `pricesAndPublishesCheckoutStartedWithSnapshot` | RES-6, RES-8 |
| `CheckoutStarter` | `refusesWhenCustomerHasOverlappingReservation` | RES-9 |
| `PaymentConfirmedIEHandler` | `createsRequestedReservationHoldingHelpers` | RES-7, CAL-3 |
| `PaymentConfirmedIEHandler` | `instantReservationIsReservedAndCustomerIsTold` | RES-12 |
| `PaymentConfirmedIEHandler` | `requestNotifiesProviderWithAcceptanceDeadline` | RES-13, RES-14 |
| `PaymentConfirmedIEHandler` | `paymentThatNoLongerFitsPublishesCheckoutRejected` | RES-10 |
| `PaymentConfirmedIEHandler` | `publishesReservationRequested` | RES-7 |
| `ReservationAcceptor` | `acceptedReservationNotifiesCustomer` | RES-13 |
| `ReservationDecliner` | `declinePublishesEndedWithFullRefundAndNotifiesCustomer` | RES-16 |
| `RequestExpirer` | `expiresDueRequestsAndNotifiesCustomers` | RES-15 |
| `ReservationWithdrawer` | `withdrawalPublishesEndedAndNotifiesProvider` | CNL-2 |
| `ReservationWithdrawer` | `withdrawalAfterRecordedAcceptanceIsRefused` | CNL-3 |
| `CancellationCostViewer` | `showsWhatCancellingCostsNow` | CNL-4–6 |
| `CustomerCanceller` | `cancellationPublishesEndedWithOutcomeAndNotifiesProvider` | CNL-4–6 |
| `ProviderCanceller` | `providerCancellationPublishesFullRefundAndNotifiesCustomer` | CNL-10 |
| `ReservationCompleter` | `completionPublishesCompletedAndTellsCustomerWithMedia` | RES-19, RES-20 |
| `CompletionReminder` | `remindsProviderAtJobEndAndTwoHoursLater` (14:00 and 16:00) | RES-21 |
| `CompletionReminder` | `sendsNoReminderOnceCompleted` | RES-21 |
| `MyReservationsViewer` | `listsUpcomingFirstWithStatusProviderJobTimeAndTotal` | RES-29 |
| `RequestInboxViewer` | `listsRequestedSoonestDeadlineFirst` ("Accept by Tuesday 20:00") | RES-30 |
| `ProviderReservationViewer` | `showsHelperCountJobStartAndCustomerDetailsByStatus` | RES-17, RES-31 |
| `ReportResolvedIEHandler` | `appliesConfirmedProviderNoShowOutcome` | RPT-6, RPT-7 |
| `ReportResolvedIEHandler` | `appliesConfirmedCustomerNoShowOutcome` | RPT-10 |
| `ProviderSuspendedIEHandler` | `cancelsEveryReservationAndNotifiesItsCustomers` | RPT-13 |
| `ProviderTermsChangedIEHandler` | `updatesReadModelWithoutTouchingHolds` | PRV-16 |
| `CustomerDeletionRequestedIEHandler` | `withdrawsOrCancelsEachOpenReservationWithUsualOutcome` (Friday 22:00: RM50, RM170 back) | CUS-7 |
| `CustomerDeletionRequestedIEHandler` | `publishesReservationsClosedOnceNoneIsOpen` | CUS-7 |
| `ReservationAnonymiser` | `clearsAddressAndArrivalNote12MonthsAfterProtectionWindow` | *Compliance list* |
| `ReservationAnonymiser` | `skipsReservationsWithOpenReportOrCase` | *Compliance list* |

### 12.5 Payment

**Domain**

| Aggregate | Test | Rule |
| --- | --- | --- |
| `Payment` | `heldFromConfirmation` | RES-7 |
| `Payment` | `firstConfirmedPaymentCountsAndSecondIsRefundedInFull` (20:06 refunded) | RES-11 |
| `Refund` | `isSentAtOnceWhenDecided` | CNL-7 |
| `Refund` | `failedRefundIsNotRetried` | CNL-9 |
| `Payout` | `releasedWhenCompletedWindowEndedAndReportsResolved` (Sunday 14:00) | RES-23 |
| `Payout` | `waitsWhileAReportIsOpen` | RES-23 |
| `Payout` | `waitsUntilNewPayoutAccountIsVerified` | PRV-9 |
| `Payout` | `platformFeeIs15Point5Percent` (RM220 → fee RM34.10, net RM185.90) | RES-24 |
| `Payout` | `feePayoutIsAlsoCharged` (RM50 → RM42.25) | RES-24 |
| `Payout` | `feePayoutFollowsReservationPayoutTiming` | RES-25 |
| `Payout` | `failedTransferIsRetriedOnceOnly` | RES-27 |
| `Payout` | `showsWaitingWithReasonOrPaidWithDate` | ERN-2 |
| `Ledger` | `totalsPaidForEachMonth` (10 × RM185.90 = RM1,859.00) | ERN-3 |
| `Ledger` | `entriesHoldNoAddressOrIdentityNumber` | *Compliance list* |

**Use cases**

| Use case | Test | Rule |
| --- | --- | --- |
| `PaymentConfirmer` | `confirmationPublishesPaymentConfirmedOnce` | RES-7 |
| `PaymentConfirmer` | `secondPaymentForSameCheckoutIsRefunded` | RES-11 |
| `CheckoutRejectedIEHandler` | `refundsInFullAndTellsCustomer` | RES-10 |
| `ReservationEndedIEHandler` | `sendsRefundAtOnce` | CNL-7 |
| `ReservationEndedIEHandler` | `failedRefundPublishesRefundFailed` | CNL-9 |
| `ReservationEndedIEHandler` | `createsWaitingFeePayoutForProvider` | RES-25 |
| `ReservationCompletedIEHandler` | `createsWaitingPayout` | RES-23 |
| `ReportOpenedIEHandler` | `holdsReservationsPayout` | RES-23 |
| `DuePayoutReleaser` | `releasesDuePayoutsAndTellsProvider` | RES-23, ERN-2 |
| `TransferRetrier` | `retriesOnceThenPublishesTransferFailed` | RES-27 |
| `PayoutAccountChangedIEHandler` | `pausesPayoutsUntilAccountIsVerified` | PRV-9 |
| `EarningsViewer` | `showsAmountFeeAndWhatProviderGets` | ERN-1 |
| `EarningsViewer` | `showsPayoutStatus` ("Waiting: Protection Window ends Sunday 14:00") | ERN-2 |
| `EarningsViewer` | `showsMonthlyPaidTotal` | ERN-3 |

### 12.6 Chat

**Domain**

| Aggregate | Test | Rule |
| --- | --- | --- |
| `Chat` | `onlyCustomerCanStartChat` | CHAT-1 |
| `Chat` | `enquiryStaysOpenWhenReservationChatOpens` | CHAT-1 |
| `Chat` | `reservationChatIsOpenFromRequestedUntilProtectionWindowEnds` | CHAT-2 |
| `Chat` | `becomesReadOnlyWhenProtectionWindowEnds` | CHAT-5 |
| `Chat` | `becomesReadOnlyAtOnceWhenReservationEndsBeforeStart` | CHAT-5 |

**Use cases**

| Use case | Test | Rule |
| --- | --- | --- |
| `EnquiryStarter` | `signedInCustomerStartsEnquiry` | CHAT-1 |
| `MessageSender` | `everyChatResponseCarriesOffPlatformReminder` | CHAT-3 |
| `MessageSender` | `refusedOnReadOnlyChat` | CHAT-5 |
| `ReservationRequestedIEHandler` | `opensReservationChat` | CHAT-2 |
| `ReservationEndedIEHandler` | `endedBeforeStartMakesChatReadOnly` | CHAT-5 |
| `SupportChatReader` | `onlySupportReadsReservationChatForACase` | CHAT-4 |
| `ChatAnonymiser` | `clearsMessages12MonthsAfterProtectionWindowUnlessCaseIsOpen` | *Compliance list* |

### 12.7 Support

**Domain**

| Aggregate | Test | Rule |
| --- | --- | --- |
| `Report` | `canBeMadeDuringProtectionWindow` | RPT-1 |
| `Report` | `reportAtProtectionWindowEndIsTooLate` (Sunday 14:00) | RPT-1, *Until* |
| `Report` | `categoryMustBeAllowedForFiler` (Provider No Show by customer, Customer No Show by provider) | RPT-2 |
| `Report` | `hasOneCategoryAndDescriptionWithOptionalMedia` | RPT-3 |
| `Report` | `providerNoShowCoversNotArrivingOrLeavingBeforeJobEnd` | RPT-4 |
| `Report` | `providerNoShowIsConfirmedOnlyFromReportAfterJobStart` | RPT-5 |
| `Report` | `providerAnswersWithLiveMediaTakenAtAddress` | RPT-5 |
| `Report` | `customerNoShowIsReportedByProviderAfterTeamArrived` | RPT-8 |
| `Report` | `customerNoShowNeedsLiveMediaAfterJobStart` | RPT-9 |
| `Report` | `otherReportResolvesWithSupportsOutcomeAndNoHomaPayment` | RPT-11 |
| `SupportCase` | `reportIsResolvedByChoosingItsOutcome` | SUP-5 |
| `SupportCase` | `closingNeedsANote` | SUP-7 |
| `SupportCase` | `closedCaseOutcomeAndNoteCannotChange` | SUP-7 |
| `Suspension` | `allowedAfterCustomersReportOnProviderIsResolved` | RPT-12 |
| `Suspension` | `refusedWhileTheReportIsOpen` | RPT-12 |
| `Suspension` | `refusedWithoutACustomersReport` (a provider's own report doesn't count) | RPT-12 |
| `Suspension` | `canBeLiftedAtAnyTime` | RPT-12, SUP-6 |

**Use cases**

| Use case | Test | Rule |
| --- | --- | --- |
| `SupportSignIn` | `onlyAllowListedSupportUsersSignIn` | SUP-1 |
| `ReportFiler` | `filedReportOpensCaseAndTellsOtherSide` | RPT-1, SUP-2 |
| `ReportAnswerer` | `otherSideAnswersOpenReport` | RPT-5 |
| `CaseOpener` | `everyCaseIsEmailedToSupport` (report, failed refund, failed transfer, data request) | SUP-2 |
| `OpenCasesViewer` | `listsOldestFirstWithTypeReservationAndAge` | SUP-3 |
| `CaseViewer` | `showsReservationBothSidesMediaReportAndPayments` (the chat is read in Chat, by `SupportChatReader`, CHAT-4) | SUP-4, RES-22 |
| `ReportResolver` | `publishesReportResolvedWithOutcome` | SUP-5 |
| `ReportResolver` | `resolvedCustomerReportOffersSuspend` | RPT-12 |
| `ProviderSuspender` | `publishesProviderSuspended` | RPT-12, RPT-13, SUP-6 |
| `SuspensionLifter` | `publishesSuspensionLifted` | RPT-12, SUP-6 |
| `CaseCloser` | `closingTellsBothSides` | SUP-7 |
| `RefundFailedIEHandler` | `opensFailedRefundCase` | CNL-9 |
| `TransferFailedIEHandler` | `opensFailedTransferCase` | RES-27 |
| `CustomerDataRequestedIEHandler` | `opensDataRequestCase` | CUS-6 |

### 12.8 Rating

**Domain**

| Aggregate | Test | Rule |
| --- | --- | --- |
| `HomaRating` | `allowedOnlyAfterReservationIsCompleted` | RATE-1 |
| `HomaRating` | `oncePerPartyPerReservation` | RATE-1 |
| `HomaRating` | `starsAreOneToFiveWithOptionalComment` | RATE-1 |

**Use cases**

| Use case | Test | Rule |
| --- | --- | --- |
| `HomaRater` | `customerAndProviderEachRateCompletedReservation` | RATE-1 |
| `ReservationCompletedIEHandler` | `asksBothSidesToRateHoma` | RATE-1 |
| `HomaRatingsViewer` | `ratingsAreReadableOnlyByHoma` | RATE-2 |
