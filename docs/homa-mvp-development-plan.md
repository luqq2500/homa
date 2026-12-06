# Homa MVP Development Plan

**Status:** Draft for founder confirmation · 6 December 2026
**Built on:** [Homa MVP Features v1.0](homa-mvp-features.md) (Notion copy in `docs/`). Every rule ID below (FIND-1, RES-8…) points there. Code follows that page; this plan only says how we build it.
**Companion:** [homa-mvp-test-cases.md](homa-mvp-test-cases.md) has the intent-focused domain and use-case test cases, one or more per rule.

This plan takes the repo from empty to a production deployment that can take real reservations, payments and payouts in Malaysia. Items marked **[Confirm Cn]** wait on a founder decision (see §13). The default shown next to each one is what we build if you accept it.

---

## 1. What we ship

| Part | Users | Delivered as |
| --- | --- | --- |
| **Backend** | All apps | One Java 21 + Spring Boot deployable in `backend/`: AWS Lambda behind API Gateway, PostgreSQL on RDS, EventBridge Scheduler |
| **Homeowner app** | Homeowners (Aisyah) | Web (mobile and desktop), iOS and Android |
| **Provider app** | Owners (Azman) | Same codebase and store app as the homeowner app. One sign-in switches between the two (SETUP-9) |
| **Support console** | Homa Support | Web only. Never in the store build |

Everything on the Features page's **Not in the MVP** list is left out entirely: no stubs, flags or hidden screens.

## 2. Repository layout

```text
homa/
├── backend/                     Maven, one deployable
│   ├── pom.xml
│   ├── src/main/java/com/homa/
│   │   ├── kernel/              Money, TimeInterval
│   │   ├── ie/{port,events}/    integration event contracts
│   │   ├── homeowner/  provider/  reservation/  payment/
│   │   ├── support/  chat/  feedback/  notification/
│   │   │   └── {domain, usecase, infra}/
│   │   ├── shared/media/        presigned upload URLs (infra only, no domain)
│   │   └── app/                 composition root, outbox relay, schedules, Lambda handler
│   ├── src/main/resources/db/migration/   Flyway, one schema per context
│   ├── src/test/java/com/homa/…
│   └── deploy/aws/              AWS CDK (Java)
├── app/                         Next.js + TypeScript, Capacitor shell
│   └── src/{pages,features,components,services,platform,layouts,hooks,styles,types,utils}/
├── docs/
│   ├── homa-mvp-features.md
│   ├── homa-mvp-development-plan.md
│   ├── homa-mvp-test-cases.md
│   └── openapi.yaml             generated from backend controllers; the only link to app/
└── .github/workflows/           backend.yml, app.yml, deploy.yml, mobile.yml
```

`backend/` and `app/` build, test and deploy on their own. Neither imports the other's code.

---

## 3. Backend architecture

### 3.1 Bounded contexts

There is one `src/main/java`, with one package root per context. Each has `domain / usecase / infra` layering, and ArchUnit enforces the boundaries.

| Context | Owns (rules) | Aggregates and value objects | Why it's separate |
| --- | --- | --- | --- |
| **homeowner** | RES-1, RES-2; homeowner data requests | `Homeowner`, `Address` (incl. `City`), `ArrivalNote` | Customer profile language; no reservation rules |
| **provider** | SETUP-1–9, TEAM-1–5, OFFER-1–10, provider side of REPORT-10 | `Provider` (root), `Person` (owner or helper), `IdentityVerification`, `IdentityNumber`, `ProfilePhoto`, `Helper`, `PayoutAccount`, `Offering`, `ReservationSettings`, `WorkingHours`, `CalendarConnection`, `IdentityReveal` (audit) | Onboarding, team and offering change on their own clock |
| **reservation** | FIND-1–4, RES-3–18, CHANGE-1–8, JOB-1–3, HANDLE-1–5, outcomes of REPORT-4–8 and REPORT-11 | `Checkout`, `Reservation`, `Quote`, `Settlement`, `ProtectionWindow`, `AcceptanceDeadline`, `ProviderTerms` (replica), `AvailabilityPolicy`, `SlotClaim` | The core: the reservation lifecycle and the money it decides |
| **payment** | PAID-1–6, CHANGE-7, CHANGE-9, money side of RES-12 and RES-13 | `Payment`, `Refund`, `Payout`, `PlatformFee` | Vendor-facing money movement; decides *when* money moves, never *how much* a reservation owes |
| **support** | REPORT-1–3, REPORT-9, REPORT-10 decision | `Report`, `ReportCategory`, `ReportAnswer`, `Suspension`, `ReservationWindow` (replica) | Cases, evidence, Support's decisions |
| **chat** | CHAT-1–5 | `Chat` (Enquiry or reservation chat), `Message` | Messaging language and lifecycle |
| **feedback** | RATE-1, RATE-2 | `HomaRating` | Ratings only Homa sees |
| **notification** | Delivering the "is told" in JOB-3, RES-15–17, HANDLE-4, OFFER-5, SETUP-7, PAID-6 and CHANGE-9 | `Device`, `Notice` | Push delivery for every event; no business decisions |

**Who decides the money.** The reservation context computes every `Settlement`: what the homeowner gets back and what fee the provider is owed (Money outcomes table, CHANGE-4–6, REPORT-6, REPORT-8, REPORT-11). The payment context then moves that money: refunds at once (CHANGE-7), payouts after the Protection Window (PAID-2, PAID-4), and the 15.5% platform fee (PAID-3). Each rule has exactly one owner.

**Who confirms a no-show.** Support decides in the console, and the reservation context applies the decision, because that context owns the state machine. The console calls `reservation`'s `SupportConfirmNoShow` port. The reservation context refuses anything the rules forbid, such as a Customer No Show after Completed. Its `ReservationEndedIE` then closes the report in the `support` context.

### 3.2 Kernel

| Type | Why it's in the kernel | Behaviour |
| --- | --- | --- |
| `Money` | Used by reservation, payment and provider | Whole sen (`long`), MYR only; add, subtract (never below zero), `times(BigDecimal)` rounded once, half up, to the sen (PAID-5) |
| `TimeInterval` | Used by reservation, provider and support | Half-open `[start, end)` instants; `overlaps`, `contains`, `extendEnd(Duration)` |

All rules use business time **Asia/Kuala_Lumpur**. Instants are stored in UTC. Every use case gets `now` from a `Clock` out-port; domain methods take `now` as an argument and never read the system clock.

### 3.3 Integration events (`ie/events`)

Events carry primitives, Strings and kernel types only. They are written to a transactional **outbox** in the same transaction as the state change. A relay dispatches them in-process after commit, and a scheduled sweep retries anything not yet delivered. Handlers are idempotent, keyed by event id.

| Event | From | To | Carries |
| --- | --- | --- | --- |
| `HomeownerProfileIE` | homeowner | reservation, chat | homeownerId, name, address, city, arrival note, photo ref |
| `HomeownerDeletedIE` | homeowner | reservation, chat, support, feedback, notification | homeownerId |
| `ProviderTermsPublishedIE` | provider | reservation, chat | full snapshot: reservable, name, photo, jobs, tools, cities, rate, travel fee, policy, notice, buffer, min helpers, min duration, active helper count, working hours |
| `ProviderBusyTimesSyncedIE` | provider | reservation | providerId, busy intervals, synced-at |
| `CalendarSyncFailedIE` | provider | notification | providerId (OFFER-5) |
| `PayoutAccountChangedIE` | provider | payment, notification | providerId, verified flag (SETUP-7) |
| `CheckoutPaymentRejectedIE` | reservation | payment, notification | paymentId, reason (slot taken RES-12, already paid RES-13, checkout expired) |
| `ReservationRequestedIE` | reservation | provider, payment, support, chat, notification | ids, job interval, policy, total, acceptance deadline |
| `ReservationReservedIE` | reservation | notification | ids |
| `ReservationEndedIE` | reservation | provider, payment, support, chat, notification | ids, end status, cause (withdrawn, declined, expired, homeowner/provider cancel, provider/customer no-show, suspension), refund, provider fee, job interval, report id |
| `ReservationCompletedIE` | reservation | payment, feedback, notification | ids, total, completed-at, photo refs, Protection Window end |
| `CompletionReminderDueIE` | reservation | notification | ids (HANDLE-4) |
| `PaymentConfirmedIE` | payment | reservation | paymentId, checkoutId, amount |
| `RefundFailedIE` | payment | notification | reservationId (CHANGE-9) |
| `PayoutSentIE` / `PayoutNeedsSupportIE` | payment | notification | providerId, amount (PAID-6) |
| `ReportOpenedIE` / `ReportResolvedIE` | support | payment, notification | reportId, reservationId (PAID-2) |
| `ProviderSuspendedIE` / `ProviderSuspensionLiftedIE` | support | provider, reservation, notification | providerId (REPORT-10, REPORT-11) |
| `MessageSentIE` | chat | notification | chatId, recipient |

### 3.4 Use cases (port/in), by context

Each use case has one `port/in` interface, named for the actor and intent, and one implementation in a separate file, with DTOs of its own. Controllers expose only those DTOs. All the use cases are listed here. Their tests are in the companion file.

**homeowner**

| Use case | Trigger | Rules |
| --- | --- | --- |
| `HomeownerRegister` | `POST /homeowner` | RES-1, RES-2 |
| `HomeownerViewProfile` | `GET /homeowner` | RES-1 |
| `HomeownerUpdateProfile` **[Confirm C9]** | `PUT /homeowner` | RES-1, RES-9 |
| `SupportExportHomeownerData` | console | Compliance (21 days) |
| `SupportDeleteHomeowner` | console | Compliance (delete on request) |

**provider**

| Use case | Trigger | Rules |
| --- | --- | --- |
| `OwnerOpenProvider` | `POST /provider` | SETUP-9 |
| `OwnerViewOnboarding` | `GET /provider/onboarding` | SETUP-2, F8 journey |
| `OwnerStartIdentityCheck` | `POST /provider/owner/identity-check` | SETUP-1, SETUP-4 |
| `OwnerAddHelper` | `POST /provider/helpers` | TEAM-1 |
| `HandleIdentityCheckResult` | vendor webhook | SETUP-1, SETUP-4, SETUP-5, TEAM-1 |
| `OwnerJoinTeamAsHelper` | `POST /provider/helpers/owner` | TEAM-2 |
| `OwnerDeactivateHelper` / `OwnerReactivateHelper` | `POST /provider/helpers/{id}/…` | TEAM-3, TEAM-5 |
| `OwnerRemoveHelper` | `DELETE /provider/helpers/{id}` | TEAM-4, TEAM-5 |
| `OwnerReplaceProfilePhoto` | `POST /provider/people/{id}/photo` | SETUP-4 |
| `OwnerSetPayoutAccount` | `PUT /provider/payout-account` | SETUP-2, SETUP-7 |
| `HandlePayoutAccountVerification` | vendor webhook | SETUP-2, SETUP-7 |
| `OwnerSetOffering` | `PUT /provider/offering` | OFFER-1–3 |
| `OwnerSetReservationSettings` | `PUT /provider/settings` | OFFER-6–10 |
| `OwnerSetWorkingHours` | `PUT /provider/working-hours` | OFFER-4 |
| `OwnerConnectCalendar` / `OwnerDisconnectCalendar` | `POST/DELETE /provider/calendar` | OFFER-4 |
| `SyncProviderCalendars` | schedule, every 10 min **[Confirm C11]** | OFFER-4, OFFER-5 |
| `OwnerCloseProvider` | `POST /provider/close` | SETUP-8 |
| `SupportRevealIdentityNumber` | console | SETUP-6 |
| `HandleProviderSuspended` / `HandleProviderSuspensionLifted` | events | REPORT-10 |
| `HandleReservationRequested` / `HandleReservationEnded` (open-reservation count) | events | SETUP-8 |
| `RetireLeftIdentityData` | schedule, daily | Compliance (12 months) |

**reservation**

| Use case | Trigger | Rules |
| --- | --- | --- |
| `HomeownerFindProviders` | `GET /providers?city&jobs&date&start&hours&helpers` | FIND-1, FIND-3, FIND-4 |
| `HomeownerViewProvider` | `GET /providers/{id}` | FIND-2 |
| `HomeownerViewAvailability` | `GET /providers/{id}/availability?date&hours&helpers` | RES-4–6, RES-18 |
| `HomeownerStartCheckout` | `POST /checkouts` | RES-3–7, RES-9, RES-11, RES-18, SETUP-2 |
| `HandlePaymentConfirmed` | `PaymentConfirmedIE` | RES-8, RES-10–14 |
| `OwnerAcceptReservation` | `POST /provider/reservations/{id}/accept` | RES-15, RES-16, CHANGE-3 |
| `OwnerDeclineReservation` | `POST /provider/reservations/{id}/decline` | HANDLE-1 |
| `ExpireUnacceptedRequests` | schedule, every minute | RES-16, RES-17 |
| `HomeownerWithdrawReservation` | `POST /reservations/{id}/withdraw` | CHANGE-2, CHANGE-3 |
| `HomeownerViewCancellationCost` | `GET /reservations/{id}/cancellation` | CHANGE-4–6, CHANGE-8 |
| `HomeownerCancelReservation` | `POST /reservations/{id}/cancel` | CHANGE-4–8 |
| `OwnerCancelReservation` | `POST /provider/reservations/{id}/cancel` | HANDLE-2 |
| `OwnerMarkCompleted` | `POST /provider/reservations/{id}/complete` | HANDLE-3, JOB-3 |
| `RemindUncompletedJobs` | schedule, every minute | HANDLE-4 |
| `SupportConfirmNoShow` | console | REPORT-4–8 |
| `HandleProviderSuspended` | `ProviderSuspendedIE` | REPORT-11 |
| `HandleProviderTermsPublished` / `HandleProviderBusyTimesSynced` / `HandleHomeownerProfile` | events | replicas for FIND, RES |
| `HomeownerListReservations` / `HomeownerViewReservation` | `GET /reservations…` | F2, F4, F5 journeys |
| `OwnerListReservations` / `OwnerViewReservation` | `GET /provider/reservations…` | F11 journey, PAID-3 shown |
| `SupportViewReservation` | console | HANDLE-5, CHAT-4 context |
| `AnonymiseOldReservations` | schedule, daily | Compliance (12 months) |

**payment**

| Use case | Trigger | Rules |
| --- | --- | --- |
| `HomeownerPayCheckout` | `POST /checkouts/{id}/payment` | RES-8 |
| `HandlePaymentWebhook` | payment provider webhook | RES-8, PAID-1, CHANGE-9, PAID-6 |
| `HandleCheckoutPaymentRejected` | event | RES-12, RES-13 |
| `HandleReservationEnded` | event | CHANGE-2, CHANGE-4–7, HANDLE-1, HANDLE-2, RES-17, REPORT-6–8, REPORT-11, PAID-4 |
| `HandleReservationCompleted` | event | PAID-2, PAID-3 |
| `HandleReportOpened` / `HandleReportResolved` | events | PAID-2, PAID-4 |
| `HandlePayoutAccountChanged` | event | SETUP-7 |
| `ReleaseDuePayouts` | schedule, every 5 min | PAID-2–6 |
| `OwnerViewPayouts` | `GET /provider/payouts` | F12 journey |
| `SupportListMoneyNeedingSupport` / `SupportRecordManualRefund` / `SupportRecordManualPayout` | console | CHANGE-9, PAID-6 |

**support**

| Use case | Trigger | Rules |
| --- | --- | --- |
| `HomeownerReportProblem` / `OwnerReportProblem` | `POST /reports` | REPORT-1–3, REPORT-5, REPORT-8 |
| `AnswerReport` | `POST /reports/{id}/answers` | F6 journey, REPORT-5 |
| `SupportListReports` / `SupportViewReport` | console | REPORT-9 |
| `SupportResolveReport` | console | REPORT-9 |
| `HandleReservationEnded` | event | closes no-show reports; counts toward REPORT-10 |
| `HandleReservationRequested` | event | replica for REPORT-1 |
| `SupportSuspendProvider` / `SupportLiftSuspension` | console | REPORT-10 |
| `SupportViewProviderRecord` | console | REPORT-10 (cancellation and no-show counts) |

**chat**: `HomeownerStartEnquiry` (CHAT-1, CHAT-3), `SendMessage` (CHAT-2, CHAT-5), `ViewChat` / `ListChats` (CHAT-3), `HandleReservationRequested` (CHAT-1, CHAT-2), `HandleReservationEnded` (CHAT-5), `SupportReadReservationChat` (CHAT-4), `AnonymiseOldChats` (Compliance).

**feedback**: `HandleReservationCompleted` (RATE-1 invitation), `RateHoma` (RATE-1), `SupportListRatings` (RATE-2).

**notification**: `RegisterDevice`, plus one handler per event in §3.3 that tells someone something.

### 3.5 Key mechanisms

| Concern | Design | Rules |
| --- | --- | --- |
| **Slot claim, first paid wins** | `HandlePaymentConfirmed` loads the provider's Requested and Reserved reservations around the job time, and the homeowner's, in one transaction, under a per-provider Postgres advisory lock. `SlotClaim` decides. A Postgres exclusion constraint on `(provider_id, tstzrange(start, end + buffer))` for active reservations is the backstop. The loser gets `CheckoutPaymentRejectedIE` and a full refund. | RES-10–13 |
| **Payment held** | The charge is captured at once into Homa's balance ("separate charges and transfers"). A card authorisation hold expires after 7 days, which is too short for reservations made weeks ahead. | PAID-1 |
| **Terms snapshot** | `Checkout` copies `ProviderTerms`, the Homa-set values and the address when it's created. The reservation is built from the checkout and never re-reads the provider. | RES-9, P3 |
| **Checkout lifetime** | A checkout can be paid for 15 minutes **[Confirm C3]**. A payment confirmed later is refunded in full. | P1, RES-9 |
| **Deadlines and windows** | Computed by domain value objects (`AcceptanceDeadline`, `ProtectionWindow`, `CancellationPolicy`) from the job interval. Schedules only *trigger* use cases; they never decide. | RES-16, CHANGE-4–6, REPORT-1, PAID-2 |
| **Homa-set values** | One `HomaValues` class per owning context, holding constants named as in the Features table (e.g. `PLATFORM_FEE = 15.5%` in payment, `FREE_CANCELLATION_BEFORE = 24h` in reservation). Each value is defined once. | Homa-set values |
| **Media** | The client uploads to private S3 through a presigned URL from `shared/media`; domains store only the object key. After-photos, report media, chat photos and profile photos all work this way. | HANDLE-3, REPORT-3 |
| **Identity number** | Stored encrypted at application level (KMS data key), in the provider schema only, and never in any DTO except `SupportRevealIdentityNumber`, which writes an audit row first. | SETUP-5, SETUP-6 |
| **Idempotency** | Every write endpoint takes an `Idempotency-Key`. Webhooks are deduplicated by vendor event id. | RES-13, P1 |
| **App version** | Every request carries `X-Homa-App-Version`. Below the minimum, the API answers `426` and the app shows the update screen. | — |

### 3.6 External services (behind ports)

| Port (usecase `port/out`) | MVP vendor **[Confirm C1, C2]** | Notes |
| --- | --- | --- |
| `PaymentGateway` (payment) | Stripe (MY): cards and FPX; Connect payouts to the owner's bank | Webhook signature verified in infra |
| `IdentityVerifier` (provider) | Malaysian eKYC vendor (e.g. innov8tif): MyKad/MyPR scan, liveness, face photo | Returns result, document type, number, name, date of birth, consent flag. Document images stay with the vendor (SETUP-5) |
| `PayoutAccountVerifier` (provider) | The payment provider's account verification, plus a name match against the verified owner | SETUP-2 |
| `CalendarReader` (provider) | Google Calendar free/busy, read-only **[Confirm C11]** | OFFER-4 |
| `PushSender` (notification) | Firebase Cloud Messaging (Android, iOS through APNs, web) | Email fallback **[Confirm C10]** |
| Sign-in | Amazon Cognito with Google and Apple identity providers; API Gateway JWT authoriser **[Confirm C8]** | `sub` is the sign-in identity (RES-2, SETUP-9). Support staff are a Cognito group |

---

## 4. Frontend architecture

| Choice | Decision |
| --- | --- |
| Framework | Next.js (pages router), TypeScript, **static export** |
| Store shell | Capacitor, wrapping the static export; native plugins for push, secure storage, camera, Google and Apple sign-in |
| Server state | TanStack Query over a typed `ApiClient` |
| API types | `openapi-typescript` generates `app/src/types/api.ts` from `docs/openapi.yaml`; never hand-edited |
| Styling | CSS modules; tokens in `styles/` (breakpoints, spacing, touch targets) |
| Tests | Vitest + Testing Library next to each file; Playwright journey per slice; axe in Playwright |

```text
app/src/
├── pages/                      routes; wires platform/ into services/
├── features/
│   ├── homeowner/{find-provider, reserve, reservations, profile}/
│   ├── provider/{onboarding, team, offering, reservations, payouts}/
│   ├── chat/  report/  rate-homa/          used by both apps
│   └── support/                            console (web build only)
├── components/   services/   platform/{web,native}/
├── layouts/  hooks/  styles/  types/api.ts  utils/
```

These folders are a ceiling: each one is created only when it gets its first file.

**Homa rules for the app:**
- **No money or time maths in the app.** Totals, cancellation costs, deadlines, payouts and windows all come from the API. The app formats `Money` (sen) as RM and shows times in Asia/Kuala_Lumpur.
- The availability endpoint provides the only start times and helper counts offered (RES-4–6, RES-18).
- Payment, identity and push SDKs live only in `platform/`, behind `services/` interfaces.
- Every data screen has loading, error, offline and empty states.
- Same words as the rules: Reservation, Homeowner, Provider, Owner, Helper, Protection Window. Never "booking", never "pros".
- No screen is coded before its design is agreed through `uiux-discipline`.

## 5. Screens per slice

| Slice | Homeowner | Provider | Support console |
| --- | --- | --- | --- |
| 1 Provider ready | City choice, provider list with job and time filters, provider page | Sign-in, onboarding checklist, owner verification, payout account, team, offering, settings, working hours, calendar, "you're live" | Identity reveal (audited) |
| 2 Reserve and pay | Reservation builder, sign-in and register, review and pay, status (Requested, Reserved, Declined, Expired, payment rejected), withdraw | Request inbox with deadline and **payout after fee**, accept, decline, reservation detail with arrival note | — |
| 3 Job done and paid | Completion with after-photo, Protection Window end | Mark Completed with photo, reminders, payouts (line by line, why it's waiting) | Money needing Support |
| 4 Change or cancel | Cancellation cost now and next cut-off, cancel, refund status | Cancel Reserved (suspension warning), close provider | — |
| 5 Chat | Enquiry, reservation chat, read-only, off-platform notice | Same, from inbox and reservation | Read chat as evidence |
| 6 Report and suspension | Report, answer, outcome | Report (incl. Customer No Show with photo and location), answer | Report queue, confirm no-show, resolve, suspend and lift, provider record, completion photos |
| 7 Rate Homa and compliance | Rate Homa, privacy notice (BM and EN), account deletion request | Rate Homa | Ratings, data export, homeowner deletion |

---

## 6. Delivery order

Each slice ships end to end: domain, then use case, then infra, then the regenerated contract, then screens. A slice is **done** when its domain and use-case tests (all rule IDs in the slice tagged and passing), its infra tests (Testcontainers) and its Playwright journey all pass in staging.

| Phase | Slice | Exit check (example setup) |
| --- | --- | --- |
| 0 | **Foundations** | Repo skeletons; CI for both sides; kernel and outbox; ArchUnit, PIT, CRAP, rule-tag check; Flyway; Cognito; staging and production stacks deployed; web build calls `/health`; vendor test accounts open |
| 1 | **Provider ready** (homeowner, provider, reservation find) | Azman opens Kemas Home, verifies, adds Siti and Nurul, sets the offering; Aisyah in Salak Tinggi finds it, her sister in Shah Alam doesn't |
| 2 | **Reserve and pay** (reservation, payment) | Aisyah pays RM220 on Monday 20:00, Azman accepts at 22:00, she sees Reserved. Race tests for RES-12, RES-13 and CHANGE-3 pass with concurrent requests |
| 3 | **Job done and paid** | Completed with a photo at 14:00, Aisyah notified, RM185.90 paid out after Sunday 14:00 |
| 4 | **Change or cancel** | Every row of the Money outcomes table, end to end, with the right amounts on screen |
| 5 | **Chat** | The ladder Enquiry stays open; Saturday's chat is read-only on Monday |
| 6 | **Report and suspension** | Payout waits on an open report; a Provider No Show after Completed refunds RM220; suspension cancels unstarted reservations |
| 7 | **Rate Homa and compliance** | Both rate Homa; a data export is produced; anonymisation runs on 12-month-old data |
| 8 | **Launch readiness** | See §10 |

Slices 5 and 7 need only events from slices 2 and 3, so they can run in parallel with slices 3 and 4 if there are two engineers.

---

## 7. Quality gates

| Gate | Backend | Frontend |
| --- | --- | --- |
| Rules | Build step: every rule ID on the Features page has at least one `@Tag("<ID>")` test | Rule ID in the `describe` name of every screen test that shows a rule's outcome |
| Architecture | ArchUnit: domain imports only `kernel` and the JDK; usecase has no framework or infra imports; no context imports another's internals; IE handlers live in `usecase/ie` | ESLint: no deep imports across `index.ts`; no `features/` import from globals; no vendor SDK outside `platform/` |
| Mutation | PIT: kernel and domain ≥ 90%, usecase ≥ 80%, ratcheted in `quality/ratchet.json` | — |
| Complexity | CRAP < 6 for every method | — |
| Contract | `docs/openapi.yaml` matches the controllers (springdoc in CI) | `types/api.ts` matches `openapi.yaml`; `tsc` clean |
| Infra | Testcontainers (Postgres), WireMock (Stripe, eKYC, Google, FCM) | Playwright per slice; axe |
| Language | CI grep fails on "booking" or "pros" in code, API or UI copy | Same |
| Security | OWASP dependency check; no secrets in the repo (gitleaks) | No secret in the bundle |

---

## 8. Production infrastructure (`backend/deploy/aws`, CDK)

| Component | Production setup |
| --- | --- |
| Region | `ap-southeast-5` (Malaysia) **[Confirm C12]** |
| Accounts | Separate AWS accounts for staging and production (AWS Organizations) |
| API | API Gateway HTTP API + WAF (rate limits per IP and per user), custom domain `api.<domain>` **[Confirm C13]** |
| Compute | One Lambda (Java 21, SnapStart, 1–2 GB), Spring Cloud Function adapter; a second handler entry point for schedules and the outbox sweep |
| Database | RDS PostgreSQL 16, Multi-AZ, encrypted, point-in-time recovery 14 days, RDS Proxy; one schema per context; Flyway migration runs as a pre-deploy step |
| Schedules | EventBridge Scheduler: request expiry (1 min), completion reminders (1 min), outbox sweep (1 min), payout release (5 min), calendar sync (10 min), anonymisation and retention (daily 03:00 MYT) |
| Media | Private S3 bucket, SSE-KMS, presigned PUT/GET (5 min), lifecycle rules for anonymised objects |
| Web | S3 + CloudFront for the static export; the console runs at `support.<domain>` behind Cognito group check |
| Secrets | Secrets Manager (Stripe, eKYC, Google, FCM); KMS key for identity numbers |
| Observability | JSON logs with correlation id; CloudWatch dashboards; alarms on 5xx rate, Lambda errors, outbox backlog > 5 min, webhook failures, refunds or payouts needing Support, requests within 1 hour of expiry with no action, calendar sync failure rate |
| Backups and DR | RDS PITR plus a daily snapshot copied to a second region; restore drill before launch |

### CI/CD (GitHub Actions)

1. **PR:** `backend.yml` runs `mvn verify` (unit, ArchUnit, PIT, CRAP, Testcontainers, contract check). `app.yml` runs lint, `tsc`, Vitest and build. Path filters keep them separate.
2. **Main:** build the Lambda jar and the web export once, deploy to **staging** (OIDC role), run migrations, run Playwright journeys against staging.
3. **Release:** manual approval promotes *the same artifacts* to **production**. Rollback is to the previous Lambda version alias. Migrations must be backward compatible for one release.
4. **Mobile (`mobile.yml`):** Capacitor builds signed with fastlane go to TestFlight and Play internal testing; store release is manual.

---

## 9. Security and compliance

| Duty | How |
| --- | --- |
| Identity numbers (SETUP-5, SETUP-6) | Encrypted column; reveal only through an audited Support use case; never logged (log scrubber test) |
| Document images and face scans (SETUP-5) | Never stored by Homa; the eKYC vendor keeps them; contract confirms it |
| Helper's own privacy consent (TEAM-1, Compliance) | Required field in the vendor result; helper not activated without it; checked in Phase 0 with the vendor |
| Payment records 7 years | Payment schema excluded from anonymisation; holds only ids, amounts, dates and the minimum identity needed |
| Data access/correction within 21 days | `SupportExport…` use cases per context, composed in the console; runbook with a 21-day clock |
| Anonymise reservation data 12 months after the Protection Window | Daily jobs in reservation, chat and support; S3 objects deleted; skipped while a report or case is open |
| Owner and helper identity data: 12 months after removal or closure | Daily `RetireLeftIdentityData` |
| Homeowner deletion on request | `SupportDeleteHomeowner`; payment records kept |
| Privacy notice in BM and EN | Static pages in the app, linked at registration and in the helper check |
| Payments | Card data never touches Homa (Stripe-hosted elements); webhook signatures verified |
| Access | Least-privilege IAM; Support console behind Cognito group with MFA; all Support actions audit-logged |

---

## 10. Launch readiness (Phase 8)

- **Store submissions:** privacy labels, in-app account deletion path (Apple requires one; here, a request to Support), Sign in with Apple, review accounts.
- **Load and race:** concurrent payment test on one slot (RES-12) at 50 parallel confirmations in staging.
- **Runbooks:** no-show confirmation, suspension, failed refund (CHANGE-9), failed payout (PAID-6), data request, chargeback (case by case), incident response.
- **Legal:** Terms of Service, privacy notice (BM and EN), provider agreement, Stripe account in the company's name **[Confirm C14]**.
- **Restore drill** of the production database.
- **Concierge pilot:** 5 providers onboarded in person, 10 homeowners recruited by hand, the first 10 reservations followed from request to payout.
- **Go/no-go:** all gates green, alarms routed to on-call, Support staffed during pilot hours.

---

## 11. Rule coverage

Every rule ID has at least one domain or use-case test (see the companion file), plus infra and Playwright tests where the rule touches the database, a vendor or a screen.

| Code | Count | Domain owner | Main use cases |
| --- | --- | --- | --- |
| FIND | 4 | reservation (`ProviderTerms`, `AvailabilityPolicy`) | `HomeownerFindProviders`, `HomeownerViewProvider` |
| RES | 18 | homeowner (1–2), reservation (3–18) | `HomeownerRegister`, `HomeownerStartCheckout`, `HandlePaymentConfirmed`, `OwnerAcceptReservation`, `ExpireUnacceptedRequests` |
| CHAT | 5 | chat | `HomeownerStartEnquiry`, `SendMessage`, `SupportReadReservationChat` |
| CHANGE | 9 | reservation (1–6, 8), payment (7, 9) | `HomeownerWithdrawReservation`, `HomeownerCancelReservation`, `HandleReservationEnded` |
| JOB | 3 | reservation | `OwnerMarkCompleted`, notification |
| REPORT | 11 | support (1–3, 9–10), reservation (4–8, 11) | `…ReportProblem`, `SupportConfirmNoShow`, `SupportSuspendProvider`, `HandleProviderSuspended` |
| RATE | 2 | feedback | `RateHoma`, `SupportListRatings` |
| SETUP | 9 | provider | onboarding use cases |
| TEAM | 5 | provider | team use cases |
| OFFER | 10 | provider (reservation enforces 4–9 at checkout) | `OwnerSetOffering`, `OwnerSetReservationSettings`, `SyncProviderCalendars` |
| HANDLE | 5 | reservation | owner reservation use cases |
| PAID | 6 | payment | `ReleaseDuePayouts`, `HandleReservationCompleted` |
| **Total** | **87** | | |

---

## 12. Rules we read the same way (interpretations)

These follow from the rules as written. They're listed so nobody reads them differently later.

| # | Interpretation | From |
| --- | --- | --- |
| I1 | A provider holds one reservation at a time, **whatever its team size**: two 1-helper jobs can't overlap. | RES-10 |
| I2 | A Customer No Show can't be confirmed once the job is Completed; only a Provider No Show can reopen a Completed reservation. | REPORT-7, REPORT-8 |
| I3 | A provider with a verified payout account and an active helper, but no offering yet, isn't shown anywhere, because it covers no city (FIND-1) and has no jobs (RES-3). "Live" in the app means reservable **and** offering set. | SETUP-2, F8 journey |
| I4 | The owner who joins their own team (TEAM-2) is active on the strength of their owner verification; no second check. | TEAM-2, SETUP-1 |
| I5 | A payout for a cancellation fee waits for the same Protection Window as the job would have had, even if cancelled days before. | PAID-4 |
| I6 | When a Completed job's payout is voided by a later Provider No Show (REPORT-7), no payout is made. If it was already sent, that can't happen, because payouts wait for the window to end. | PAID-2, REPORT-7 |
| I7 | A provider's "repeated" cancellations and no-shows are judged by Support; Homa shows counts but suspends nothing automatically. | REPORT-10 |
| I8 | Notice (RES-5) and every other availability rule are checked when the checkout is created; the payment then only has to win the slot (RES-12). | RES-5, RES-9 |

---

## 13. To confirm before this plan is final

| # | Question | Default if you agree |
| --- | --- | --- |
| **C1** | Payment provider and methods | Stripe Malaysia, cards and FPX; payouts to the owner's bank through Stripe Connect. No e-wallets in the MVP |
| **C2** | Identity verification vendor | innov8tif eKYC (MyKad/MyPR, liveness, face), contract confirming document images stay with them and helper consent is recorded |
| **C3** | Checkout lifetime (how long a total can be paid before it must be rebuilt) | 15 minutes; later payments refunded in full |
| **C4** | Time-boundary convention: "until 24 hours before" and "until 24 hours after" | Half-open: free cancellation ends *at* Friday 10:00 (cancelling at exactly 10:00 costs RM50); reports close *at* Sunday 14:00 |
| **C5** | Start times offered to homeowners | Every 15 minutes (matching RES-6's 15-minute steps) |
| **C6** | How far ahead a homeowner can reserve | 60 days |
| **C7** | Can a provider cancel a Reserved reservation after the job start (HANDLE-2)? | No: from the job start, leaving early is a Provider No Show (REPORT-4); provider cancellation ends at the job start |
| **C8** | Sign-in and Support staff access | Cognito with Google and Apple; Support staff in a Cognito group with MFA, added by the founder |
| **C9** | Can a homeowner edit their name, address and arrival note after registering? No rule covers it | Yes, with RES-1's validation; existing reservations keep the old address (RES-9) |
| **C10** | Notifications channel | Push (FCM) plus an email copy for homeowners on the web, since iOS web push needs the app installed |
| **C11** | Calendar sync | Google Calendar only, read-only free/busy, every 10 minutes, next 60 days |
| **C12** | AWS region | `ap-southeast-5` (Malaysia) for data residency under PDPA |
| **C13** | Domain names | `homa.my`, `api.homa.my`, `support.homa.my` (placeholders) |
| **C14** | Legal entity for Stripe, the app stores and e-invoicing of the platform fee | A registered Malaysian company (Sdn Bhd) owns all accounts; the MyInvois e-invoice obligation for platform fee invoices is checked with an accountant |
| **C15** | Enquiry before registering: does starting an Enquiry need full registration (name, address, arrival note) or only sign-in? | Sign-in plus name only; address and arrival note at first checkout |
| **C16** | One person, several providers: can one MyKad own two providers? | No: one owner identity number owns at most one open provider (identity number "recognises a person", SETUP-6) |
| **C17** | Homeowner deletion while a reservation is Requested or Reserved | Support cancels or completes those first, then deletes |
| **C18** | The older "platform fee 12% → 10%" commit on `main` | Superseded: 15.5% (PAID-3) |
