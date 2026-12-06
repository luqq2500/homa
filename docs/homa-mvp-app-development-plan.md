# Homa MVP App Development Plan

How we build the Homa MVP end to end: backend, the customer and provider app, and the Support Console, from an empty repo to the first live reservations.

**Status:** Final · 6 December 2026

**Built only on:** [Homa MVP Features](https://app.notion.com/p/42d8436ade40812297fee81db079b576) v1.0, as last edited at 12:05 on 6 December 2026 (repo copy: [`docs/homa-mvp-features.md`](homa-mvp-features.md)). It has 12 features and 110 rules. Every product decision here traces to a rule ID. The decisions the build needed beyond the page are in §10, and each one that sets a rule is now on the page.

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
│   │   ├── customer/  provider/  reservation/  payment/  chat/  support/  rating/
│   │   │   └── {domain, usecase, infra}/
│   │   └── app/              composition root, outbox relay, scheduler wiring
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

Each of the 110 rules has exactly one owning context: the one whose aggregate enforces it. Other contexts react to its events.

| Context | Owns | Rules | Count |
| --- | --- | --- | --- |
| **Customer** | F1 | CUS-1–7 | 7 |
| **Provider** | F2, F3, and F4 except helper holds | PRV-1–16, OFR-1–8, CAL-1, CAL-2, CAL-4 | 27 |
| **Reservation** (core) | F5, F6's reservation lifecycle, F8's outcomes, helper holds, outcomes of confirmed reports | CAL-3, SRCH-1–4, RES-1–6, RES-8–10, RES-12–22, RES-28–31, CNL-1–6, CNL-8, CNL-10, RPT-6, RPT-7, RPT-10, RPT-13 | 41 |
| **Payment** | Holding money, refunds, payouts, F11 | RES-7, RES-11, RES-23–27, CNL-7, CNL-9, ERN-1–3 | 12 |
| **Chat** | F7 | CHAT-1–5 | 5 |
| **Support** | F9 reports and suspensions, F12 cases and Console | RPT-1–5, RPT-8, RPT-9, RPT-11, RPT-12, SUP-1–7 | 16 |
| **Rating** | F10 | RATE-1–2 | 2 |
| | | **Total** | **110** |

How the split rules divide:

- **Search** sits in Reservation, because "could take that reservation" (SRCH-3) is RES-2–5 and CAL-3, which Reservation owns. Reservation keeps a read model of each provider's terms and calendar, built from Provider's events.
- **Helper holds** (CAL-3) live in Reservation. Provider owns the calendar inputs (working hours, buffer, synced events, active helpers); Reservation owns what is held.
- **No-shows and suspensions:** Support confirms no-shows (RPT-5, RPT-9) and decides suspensions (RPT-12). Reservation applies the outcome: the refund or fee, and the move to Cancelled (RPT-6, RPT-7, RPT-10, RPT-13).
- **Account deletion:** Customer owns CUS-7 and erases the account last. Reservation withdraws or cancels the open reservations first, with the usual money outcomes (CNL-2, CNL-4–6), so a deletion never skips a fee.
- **Payment confirmation:** Payment records the confirmation and holds the money (RES-7). Reservation then creates the Requested reservation.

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

Events carry primitives and kernel types only, plus `eventId` and `occurredAt`. They're written to an outbox in the same transaction as the change, and every handler ignores an `eventId` it has already processed.

| Publisher | Event | Consumers | Why |
| --- | --- | --- | --- |
| Customer | `CustomerProfileChangedIE` | Reservation, Support | Address for checkout (RES-1, RES-8); name for the provider (RES-31); details for cases (SUP-4) |
| Customer | `CustomerDataRequestedIE` | Support | CUS-6: opens a data request case |
| Customer | `CustomerDeletionRequestedIE` | Reservation | CUS-7: withdraw or cancel every open reservation under CNL-2 and CNL-4–6 |
| Reservation | `CustomerReservationsClosedIE` | Customer | CUS-7: once none is open, Customer erases the account |
| Customer | `CustomerDeletedIE` | Reservation, Chat, Support | CUS-7: anonymise that customer's personal data; payment records stay (*Compliance list*) |
| Provider | `ProviderTermsChangedIE` (reservable, cities, jobs, tools, rate, travel fee, policy, minimums, working hours, buffer, active helpers) | Reservation | SRCH-1–4, RES-1–6, CAL-3, PRV-16 |
| Provider | `ProviderCalendarSyncedIE` | Reservation | CAL-1, CAL-4, RES-2 |
| Provider | `PayoutAccountChangedIE` | Payment | PRV-9 |
| Reservation | `CheckoutStartedIE` | Payment | RES-6, RES-24 snapshot |
| Reservation | `CheckoutRejectedIE` | Payment | RES-10 refund |
| Reservation | `ReservationRequestedIE` | Chat, Provider | CHAT-2, PRV-10 |
| Reservation | `ReservationEndedIE` (status, cause, MoneyOutcome, ended before start) | Payment, Chat, Provider, Support | CNL-2–10, RES-15, RES-16, RPT-6–13, CHAT-5 |
| Reservation | `ReservationCompletedIE` | Payment, Rating | RES-23, RATE-1 |
| Payment | `PaymentConfirmedIE` | Reservation | RES-7 |
| Payment | `RefundFailedIE`, `TransferFailedIE` | Support | CNL-9, RES-27 cases |
| Support | `ReportOpenedIE`, `ReportResolvedIE` (outcome) | Payment, Reservation, Chat | RES-23, RPT-6, RPT-7, RPT-10, compliance hold |
| Support | `ProviderSuspendedIE`, `ProviderSuspensionLiftedIE` | Provider, Reservation | RPT-12, RPT-13. On a lift, Provider republishes `ProviderTermsChangedIE` as reservable, and the outbox dispatches it in-process after commit, so search shows the provider again straight away. |

### 3.4 Use cases and scheduled work

Each use case has one `port/in` interface, one implementation and its own request and response DTOs. Query use cases back the lists the rules describe: search results (SRCH-4), My reservations (RES-29), the request inbox (RES-30), Earnings (ERN-1–3) and the Console case list (SUP-3).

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
| Object storage | Completion, report and live media; profile photos | `MediaStore` | S3 |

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
│   │   ├── search/           F5: city, jobs, time, results, provider page
│   │   └── reservations/     F6, F8: reserve and pay, My reservations, withdraw, cancel with its cost
│   ├── provider/
│   │   ├── account/          F2: owner check, payout account, team
│   │   ├── offerings/        F3
│   │   ├── calendar/         F4
│   │   ├── reservations/     F6, F8: request inbox, accept, decline, cancel, mark Completed
│   │   └── earnings/         F11
│   ├── chat/                 F7, both sides
│   ├── report/               F9, both sides
│   └── rate-homa/            F10, both sides
├── components/  layouts/  hooks/  styles/  utils/
├── services/                 ApiClient; PushService, TokenStore, SignInService, CameraService, LocationService, PaymentSheet, IdentityCheck
├── platform/{web,native}/    one implementation per interface per target
└── types/api.ts              generated
```

### 4.3 `console/` (Support)

A small web app for F12. Sign-in is with Google, and only allow-listed Support users get in (SUP-1). Screens: the case list (SUP-3), the case view (SUP-4), resolving a report (SUP-5), Suspend on a resolved customer report about a provider, and a list of suspended providers with Lift, usable at any time (RPT-12, SUP-6), and closing with a note (SUP-7).

### 4.4 Rules for every screen

- **No money or time maths in the client.** Totals, cancellation costs, deadlines, payouts and windows come from the API. The client formats sen as RM and shows times in Asia/Kuala_Lumpur.
- **Only valid choices.** Start times, hours and helper counts come from the backend's availability (RES-2–5, RES-28), so the app never offers something the checkout will refuse.
- **Live media is captured in the app.** The camera and location come through `CameraService` and `LocationService`, never from the photo library. Time and location are attached at capture (*Live media*).
- **Vendor SDKs** (payment, identity, push, SMS) live only in `platform/`, behind `services/` interfaces.
- Every data screen has loading, error, offline and empty states.
- **Language:** the Features page's names in code and UI: Customer, Provider, Owner, Helper, Reservation, its statuses, Protection Window. Never "pros". "Booking" names only the action of booking a reservation; the thing booked is always a "Reservation" (D9).

---

## 5. Screens per slice

The screen list comes from each feature's journey. No screen is coded until its design is agreed through `uiux-discipline`, including its empty, loading, error and success states.

| Slice | Customer | Provider | Support Console |
| --- | --- | --- | --- |
| 1 Provider ready | — | Sign-in, owner check, payout account, add, deactivate and remove helpers, offerings, preview of the provider page, calendar and sync | — |
| 2 Search | City, jobs, time, results (cheapest first), provider page | — | — |
| 3 Reserve and pay | Sign-in, register, phone code, reserve and pay, My reservations, withdraw, My account | Request inbox, accept, decline, reservation detail | — |
| 4 Job done and paid | Completed with media | Mark Completed with completion media, reminders, Earnings | Sign-in, case list, case view, close with a note (first case type: failed transfer) |
| 5 Cancellation | Cancel with its cost now | Cancel a Reserved reservation | Failed refund case |
| 6 Chat | Enquiry, reservation chat, read-only state | Same | Chat in the case view |
| 7 Report and suspension | Report, answer, outcome | Report with live media, answer, outcome | Report cases, resolve, Suspend once a customer's report is resolved, suspended providers with Lift at any time |
| 8 Rate and compliance | Rate Homa, privacy notice (BM and EN), Request my data, Delete my account | Rate Homa | Data request case |

---

## 6. Delivery order

Slices follow the features' *Comes from · Leads to* chain: providers must exist before anyone can search, and a reservation must exist before it can be cancelled, chatted about, reported or rated.

Each slice ships end to end: domain, then use cases, then infra, then the regenerated contract, then screens. A slice is done when every rule it lists has a passing tagged test, and its exit check passes as one Playwright journey on the test environment.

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
| 1 | Provider ready | PRV-1–9, PRV-11–15, OFR-1–8, CAL-1, CAL-2, CAL-4 | Azman verifies with his MyKad, his bank account is verified, Siti and Nurul are added, Kemas Home sets RM25, RM20 travel, Request and Mon–Sat 8:00–18:00, and it becomes reservable |
| 2 | Search | SRCH-1–4, CAL-3, RES-2–6, RES-28 | Aisyah chooses Salak Tinggi, kitchen cleaning and laundry folding, Saturday 10:00, 4 hours, 2 helpers, and sees Kemas Home at RM220, below a RM200 provider; Shah Alam shows nothing |
| 3 | Reserve and pay | CUS-1–5, RES-1, RES-7–16, RES-29–31, CNL-1–3, PRV-10, PRV-16 | Aisyah signs in, verifies 012-345 6789, pays RM220 by FPX on Monday 20:00, and Azman accepts at 22:00 from his inbox. Tests for paying in confirmation order (RES-10), the double payment (RES-11) and accept-versus-withdraw (CNL-3) pass. |
| 4 | Job done and paid | RES-17–27, ERN-1–3, SUP-1–4, SUP-7 | Marked Completed at 14:00 with a photo; Aisyah told at 14:01; Earnings shows "Waiting: Protection Window ends Sunday 14:00", then RM185.90 paid; a transfer failing twice opens a case in the Console and an email |
| 5 | Cancellation | CNL-4–10 | Every row of *Money outcomes* for cancellations: free on Wednesday, RM50/RM170 on Friday 22:00, RM70/RM150 at 10:30, refused at 15:00; a failed refund opens a case |
| 6 | Chat | CHAT-1–5 | The ladder Enquiry stays open; the reservation chat opens on Monday and is read-only after Sunday 14:00; Support reads it in the case view |
| 7 | Report and suspension | RPT-1–13, SUP-5, SUP-6 | Aisyah reports a Provider No Show at 10:10 and gets RM220 once Support confirms; a Customer No Show with live media pays Kemas Home RM70, with RM150 back to Aisyah; the payout waits on an open report; Aisyah reports Kemas Home for Safety & Misconduct, Support resolves the report and suspends Kemas Home on Thursday, and Saturday's reservation is cancelled with a full refund; Support lifts it on Friday and Kemas Home shows in search again straight away; Suspend isn't offered while the report is still open, or for a provider no customer has reported. |
| 8 | Rate and compliance | RATE-1–2, CUS-6, CUS-7, *Compliance list* | Both rate Homa after Completed; a data request made in the app opens a Support case and is answered; Aisyah deletes her account in the app, and her open reservation is cancelled under the usual rules first; anonymisation and identity purges run on schedule |

All 110 rules appear in exactly one slice.

Chat (slice 6) and Rate (slice 8) depend only on slice 3, so they can run in parallel with slices 4–5 if there's more than one engineer.

### Phase 9 — Launch readiness

- Store submissions for Apple and Google, with Sign in with Apple and in-app account deletion (CUS-2, CUS-7).
- Alarms on outbox backlog, expiring requests, failed refunds and transfers, and payment webhook errors.
- A load test of concurrent payments for the same provider time (RES-10).
- A Support runbook for each case type in *Support cases*.

---

## 7. Testing and quality gates

| Gate | Backend | `app/` and `console/` |
| --- | --- | --- |
| Rules | Every one of the 110 rule IDs appears in at least one `@Tag`, and no tag names an unknown ID (build step) | Rule ID in the `describe` name of every screen test that shows a rule's outcome |
| Where a rule is proven | In the aggregate that enforces it, with no framework; use case tests prove only orchestration | — |
| Architecture | ArchUnit: domain imports only `kernel`; no context imports another; controllers use only `port/in` and DTOs | Lint: no deep imports past `index.ts`, no `features/` import from globals, no vendor SDK outside `platform/` |
| Mutation and complexity | PIT: kernel and domain ≥ 90%, use cases ≥ 80%, ratcheted; CRAP < 6 | — |
| Integration | Testcontainers (Postgres) for persistence and events; WireMock for every external service | Fakes of service interfaces |
| Contract | `openapi.yaml` matches the controllers | Generated types match `openapi.yaml`; `tsc` clean |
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

Decisions the build needed that the Features page didn't settle at first. The founder made them on 6 December 2026, and each one that sets a rule is now on the Features page. Nothing in this plan is left open.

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

## 11. Keeping this plan current

This plan follows the Features page. When a rule changes there, update the repo copy (`docs/homa-mvp-features.md`) and this plan in the same change: the owning context in §3.1, the slice in §6, and any decision above. The rule-tag check in §7 then shows every test that has to change.
