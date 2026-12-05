# Homa MVP Backend Development Plan (Features v1.0)

> Snapshot of the Notion page "Homa MVP Backend Development Plan (Features v1.0)". Notion is where this page is edited; copy changes here when it changes.

Backend development plan for [Homa MVP Features](homa-mvp-features.md) v1.0 (5 Dec 2026). **Status: Final**, checked against the features page as updated on 5 Dec 2026 (81 rules). Every earlier planning question is now settled by a rule on that page. This plan replaces the earlier plan built on rules v2.0 and does not build on it. Each rule ID below (FIND, RES, CHAT, CHANGE, JOB, REPORT, RATE, SETUP, TEAM, OFFER, HANDLE, PAID) comes from the features page. Anything listed under "Not in the MVP" there stays out of the code completely. It isn't stubbed.

## Summary and key decisions

Features v1.0 has 12 features and 81 rules. They map to 7 bounded contexts, 16 integration events and 8 build slices. The code uses the features page's ubiquitous language: **Reservation**, **User**, **Customer**, **Provider**, **Helper**, **Protection Window**, **Hours Fee**, **Base Cancellation Fee**.

| # | Decision | Basis |
| --- | --- | --- |
| D1 | Seven contexts: **Reservation** (core), plus Provider, Payment, Support, Chat, Customer and Feedback as supporting contexts. The earlier Identity and Notification contexts are gone. | Simplicity, M3 |
| D2 | Sign-in is not a context. Google and Apple token checks live in `infra/security` and map claims to a User, who is a Customer, a Provider or both. | RES-2, skill (security maps claims) |
| D3 | Notifications are not a context. Each context that must tell someone has a `port/out` notifier, and one shared push adapter implements them all. | JOB-3, HANDLE-4, OFFER-5, SETUP-7 |
| D4 | The payout account lives in **Provider**: the provider's name and identity number are there, so the holder check never leaves the context. Payment receives only a verified account reference. | SETUP-2, SETUP-6, SETUP-7 |
| D5 | A Reservation exists only once the payment is confirmed. Before that, a **Checkout** holds the quote and the terms snapshot. The Reservation ID is the Checkout ID. | RES-8, RES-9, P1 |
| D6 | **ProviderSchedule** is the per-provider aggregate that decides "first confirmed payment wins". The loser's checkout is rejected and Payment refunds it in full. | RES-10, RES-12 |
| D7 | P3 is enforced by snapshots, not a versioned values table. Reservation copies the provider's terms and Homa's values onto the Checkout. Payment copies the platform fee onto the Payout. A later change never touches existing aggregates. | P3, RES-9 |
| D8 | Reservation decides the **MoneyOutcome** (customer refund, provider earning). Payment applies the 15.5% fee, decides the timing and executes. Payment never works the amounts out again. | Money outcomes, PAID-3 |
| D9 | When two changes race, the first one recorded wins, enforced by optimistic locking on the Reservation aggregate. | CHANGE-3 |
| D10 | Contexts talk only through `ie/` events, written to an outbox in the same transaction. Every handler is idempotent by `eventId`. | skill |
| D11 | The kernel holds just two types, **Money** and **TimeInterval**. Percentage moves into Payment's domain because only Payment uses it. Clock handling stays in each usecase through an injected `java.time.Clock`. | kernel admission test |

The planning questions raised earlier are now rules on the features page. The last section maps each question to the rule that settles it.

## Bounded contexts and rule ownership

Each of the 81 rules has exactly one owner. Other contexts react to that owner's events.

| Context | Package | Kind | Owns rules | Aggregates |
| --- | --- | --- | --- | --- |
| Reservation | `com.homa.reservation` | Core | RES-3–12, RES-14–18, CHANGE-1–7, JOB-1–3, HANDLE-1–4, REPORT-6, REPORT-7, REPORT-11 (32) | Checkout, Reservation, ProviderSchedule, CustomerSchedule |
| Provider | `com.homa.provider` | Supporting | FIND-1–2, SETUP-1–9, TEAM-1–4, OFFER-1–9 (24) | Provider (with Helpers and PayoutAccount), Person, Offering, CalendarSync |
| Payment | `com.homa.payment` | Supporting | RES-13, PAID-1–6 (7) | Payment, Payout, Ledger |
| Support | `com.homa.support` | Supporting | REPORT-1–5, REPORT-8–10, HANDLE-5 (9) | Report, Suspension |
| Chat | `com.homa.chat` | Supporting | CHAT-1–5 (5) | Chat |
| Customer | `com.homa.customer` | Supporting | RES-1–2 (2) | Customer |
| Feedback | `com.homa.feedback` | Supporting | RATE-1–2 (2) | HomaRating |

Where a rule is split across contexts, the owner is the context that enforces the invariant:

- **No-shows.** Support confirms them (REPORT-5, REPORT-8). Reservation applies the outcome, including the Completed → Cancelled change (REPORT-6, REPORT-7).
- **Suspension.** Support decides it (REPORT-10). Provider turns off reservable status, and Reservation cancels or stops the affected reservations (REPORT-11).

**External services** (from the features page): the payment provider and the identity verification service sit behind `port/out` adapters in `infra/transport/client`. They only confirm facts, such as "payment confirmed", "check passed" or "holder matches". Every outcome is decided in a domain or usecase.

**Context map.**

- Provider and Customer are upstream of Reservation. Reservation keeps read models of provider terms, schedules and customer addresses, built from their events.
- Reservation is upstream of Payment, Support, Chat and Feedback.
- Support is upstream of Provider and Reservation for suspensions, and of Reservation for no-shows.

## Source layout

One Maven project with one `src/main/java` and one package per context under `com.homa`. ArchUnit enforces the boundaries.

```txt
homa/
├── pom.xml
└── src/main/java/com/homa/
    ├── kernel/            Money, TimeInterval
    ├── ie/{port,events}/
    ├── shared/push/       push-notification adapter (infra only; no domain may import it)
    ├── reservation/
    │   ├── domain/{exception}/
    │   ├── usecase/{port/in,port/out,dto,exception,ie}/
    │   └── infra/{persistent,transport/{controller,messaging,client},security,event}/
    ├── provider/  payment/  support/  chat/  customer/  feedback/
    └── app/               composition root, outbox relay, scheduler wiring
deploy/aws/                Lambda + API Gateway, EventBridge schedules, RDS
```

A context only creates its subfolders once they have content. For example, Feedback has no `transport/client`.

**Kernel** (both types are used by four or more contexts):

- `Money`: ringgit held in sen. Rounding is half up to the sen, applied once per line (PAID-5).
- `TimeInterval`: start and end instants, used for job time, the Protection Window, blocked time and working hours.

**ArchUnit allowlist** (the build fails on any other dependency):

| From | May import |
| --- | --- |
| `kernel` | JDK only |
| `ie` | `kernel` |
| `<ctx>.domain` | `kernel`, its own domain |
| `<ctx>.usecase` | its own domain, `kernel`, `ie` |
| `<ctx>.infra` | its own usecase and domain, `kernel`, `ie`, `shared`, frameworks |
| `app` | everything |

ArchUnit also enforces:

- No context imports another context's packages.
- Controllers depend only on `port/in` and `dto`.
- IE handler implementations live in `usecase/ie`.
- An interface and its implementation never share a file.

**Naming:** the interface is named for the actor and the implementation for the action, e.g. `ReservationCanceller` and `CustomerCancelReservation.cancel()`. Tests use the features' language in camelCase and carry the rule ID, e.g. `cancellingWithinTwentyFourHoursPaysTheBaseCancellationFee()` tagged `@Tag("CHANGE-5")`.

## Integration events

16 events carry everything that crosses a context boundary. Each carries primitives and kernel types only, plus `eventId` and `occurredAt`.

| Publisher | Event | Consumers | Rules |
| --- | --- | --- | --- |
| Customer | `CustomerProfileChangedIE` (city, address, arrival note) | Reservation, Chat | RES-1, FIND-1, RES-9 |
| Customer | `CustomerDataErasedIE` | Reservation, Chat, Support, Feedback | Compliance |
| Provider | `ProviderTermsChangedIE` (reservable, jobs, cities, rate, travel fee, policy, minimum notice, buffer, minimum helpers, minimum duration, working hours, active helper count) | Reservation, Chat | SETUP-2, OFFER-1–9, TEAM-3 |
| Provider | `ProviderCalendarSyncedIE` (busy intervals) | Reservation | OFFER-4, OFFER-5 |
| Provider | `PayoutAccountChangedIE` (account reference, verified yes/no) | Payment | SETUP-2, SETUP-7 |
| Reservation | `CheckoutStartedIE` (checkout ID, customer, amount) | Payment | RES-7 |
| Reservation | `CheckoutRejectedIE` (slot lost or no longer reservable) | Payment | RES-12 |
| Reservation | `ReservationRequestedIE` (parties, job time, Protection Window) | Chat, Support, Provider | RES-8, CHAT-2, SETUP-8 |
| Reservation | `ReservationEndedIE` (Withdrawn / Declined / Expired / Cancelled, cause, MoneyOutcome, ended before start yes/no) | Payment, Chat, Support, Provider | CHANGE-2–7, HANDLE-1–2, RES-17, REPORT-6–8, REPORT-11 |
| Reservation | `ReservationCompletedIE` (provider earning, Protection Window end) | Payment, Feedback, Provider | HANDLE-3, PAID-2, RATE-1 |
| Payment | `PaymentConfirmedIE` (checkout ID, confirmed at) | Reservation | RES-8 |
| Support | `ReportOpenedIE` / `ReportResolvedIE` | Payment, Reservation, Chat | PAID-2, PAID-4, Compliance |
| Support | `NoShowConfirmedIE` (Provider or Customer) | Reservation | REPORT-5–8 |
| Support | `ProviderSuspendedIE` / `ProviderSuspensionLiftedIE` | Provider, Reservation | REPORT-10, REPORT-11 |

**Delivery:**

- Events go into an `outbox` table in the same transaction as the state change.
- After the commit, the publisher dispatches them in-process at once. A relay in `app/` retries anything still undelivered every minute.
- Every handler checks `ProcessedMessageStore` by `eventId`, so a replay changes nothing.
- Each context has one publisher, e.g. `ReservationIEPublisher.publish(ReservationIE)`.
- Listeners in `infra/event` inject only the handler interface.

## Domain model per context

Each aggregate enforces its own invariants. A rule listed below as an invariant must never be checked only in a usecase.

### Reservation (core)

**Checkout** (before payment):

- Fields: `CheckoutId`, customer, provider, jobs, `TimeInterval job`, helpers, address snapshot, `ReservationTerms` snapshot, quoted Total.
- Invariants:
  - At least one of the provider's jobs, plus a date, start, hours, helpers and address (RES-3).
  - The job time falls inside working hours (RES-4).
  - Notice ≥ the provider's minimum notice (RES-5).
  - At least the provider's minimum duration (never under 1 hour), in 15-minute steps (RES-6, OFFER-9).
  - Total = rate × hours × helpers + travel fee (RES-7).
  - The provider covers the customer's city and is reservable (FIND-1).
  - Helpers are at least the provider's minimum and no more than its active helpers at checkout (RES-18).

**ReservationTerms** (value object), taken at checkout and carried unchanged into the Requested reservation, as P3 and RES-9 require: hourly rate, helpers, travel fee, acceptance policy, buffer, and the Homa values in force when the checkout started:

- acceptance deadline rule (24 h after the request or 1 h before the job start)
- free-cancellation cut-off (24 h)
- Protection Window extension (24 h)
- reminder offsets (job end, +2 h)

Derived amounts: Hours Fee, Total and Base Cancellation Fee (rate × helpers × 1 h).

**Reservation** aggregate:

- Fields: `ReservationId` (= checkout ID), status (Requested, Reserved, Completed, Withdrawn, Declined, Expired, Cancelled), `EndCause`, terms, job time, address, acceptance deadline, Protection Window, after-photos, `version`.
- Behaviour:
  - `accept` (RES-15)
  - `decline` (HANDLE-1)
  - `withdraw` (CHANGE-2)
  - `expire(now)` (RES-17)
  - `cancelByCustomer(now)` returns a **MoneyOutcome**: free more than 24 h before the job start, Base within 24 h, Base + travel fee after the job start (CHANGE-4–6)
  - `cancelByProvider` returns a full refund (HANDLE-2)
  - `complete(now, photos)`: only after the job end, with at least one photo (HANDLE-3)
  - `confirmProviderNoShow`: full refund, and also valid from Completed, which then becomes Cancelled (REPORT-6, REPORT-7)
  - `confirmCustomerNoShow`: Base + travel fee, ending Cancelled with cause CustomerNoShow (REPORT-8)
  - `stopForSuspension(now)`: full refund (REPORT-11)
- Invariants:
  - No edits (CHANGE-1).
  - An Instant reservation is Reserved the moment it's Requested (RES-14).
  - The deadline is the earlier of request + 24 h and job start − 1 h (RES-16).
  - The booked hours are paid even if the team finishes early (JOB-2).
  - All end statuses are final, except Completed → Cancelled through REPORT-7.

**MoneyOutcome** (value object): customer refund and provider earning, which together always equal the Total.

**ProviderSchedule** (one per provider):

- Holds working hours, synced busy blocks, the buffer, and held intervals (job start to job end + buffer for every Requested or Reserved reservation).
- `claim(reservationId, interval)` fails if the interval isn't free, so the first confirmed payment wins (RES-4, RES-10, RES-12).
- `release(reservationId)` frees the time when a reservation ends.

**CustomerSchedule**: rejects overlapping Requested or Reserved reservations for the same customer (RES-11).

### Provider

**Provider** aggregate:

- Fields: the provider's `PersonId`, the provider's Google or Apple sign-in subject (one provider per subject; the same subject can also hold one customer account, SETUP-9), status (Onboarding, Live, Closed), suspended flag.
- **Helpers** (entities): Active, Inactive or Removed.
- **PayoutAccount** (entity): account reference, Pending or Verified.
- Invariants:
  - Reservable only when the payout account is verified and in the provider's own name, there's at least one active helper, and the provider isn't suspended (SETUP-2, REPORT-10).
  - The provider can also be a helper (TEAM-2).
  - Only active helpers count (TEAM-3).
  - A removed helper comes back only by being added and verified again (TEAM-4).
  - A changed payout account stays Pending until it's verified (SETUP-7).
  - The provider can't close while it has open reservations (SETUP-8). The count comes from a read model.

**Person** aggregate (provider or helper):

- Fields: name, verified face photo plus a pending photo, verification result, encrypted MyKad/MyPR number.
- Invariants:
  - Age 18 or above, and a provider must be a citizen or PR (SETUP-1, TEAM-1).
  - A new photo replaces the old one only once it's verified (SETUP-4).
  - No document copies or face-scan data are stored (SETUP-5).
  - `revealNumberTo(SupportAgent)` records every view (SETUP-6).
  - The helper's own privacy consent is recorded before activation (TEAM-1, Compliance).

**Offering** aggregate:

- Jobs, tools and cities, all chosen from Homa's presets (OFFER-1).
- One hourly rate per helper (OFFER-2) and one flat travel fee (OFFER-3).
- Working days and hours (OFFER-4).
- Instant or Request policy (OFFER-6).
- Minimum notice: default 2 h, floor 1 h for Instant and 2 h for Request (OFFER-7).
- Buffer: default 30 min (OFFER-8).
- Minimum helpers (default 1) and minimum duration (default 1 h, never under 1 h) (OFFER-9).

**CalendarSync** aggregate: last synced busy blocks and sync status. When a sync fails, the last blocks stay in use and the provider is told (OFFER-4, OFFER-5).

### Payment

**Payment** (one per checkout):

- Holds the Pending amount, confirmed at, and status (Confirmed and held, Refunded).
- The first confirmation for a checkout counts, and any later one is refunded in full at once (RES-13).
- The amount is held from confirmation (PAID-1).

**Payout** aggregate:

- Fields: reservation, provider, earning, platform fee `Percentage` snapshot (15.5%), net amount, Protection Window end, open report count, status (Waiting, Released, Retrying, NeedsSupport).
- Invariants:
  - It's releasable only when the job is Completed (for job payouts), the Protection Window has ended, every report is resolved, and a verified account exists (PAID-2, PAID-4, SETUP-7).
  - The fee applies to every payout, including fee payouts (PAID-3).
  - Each line is rounded once (PAID-5).
  - A failed transfer is retried once, then goes to Support (PAID-6).

**Ledger**: append-only and kept for 7 years (Compliance).

### Support

**Report** aggregate:

- Fields: reservation, filer (customer or provider), category, description, optional media, answers from the other side, status (Open or Resolved), resolution.
- Invariants:
  - It can be filed only inside the Protection Window (REPORT-1).
  - The category must be allowed for the filer (REPORT-2).
  - A report has one category and a description; media is optional (REPORT-3).
  - A Provider No Show report is filed by the customer after the job start, and the provider can answer with a photo and location. Support confirms it (REPORT-4, REPORT-5).
  - A Customer No Show report is filed by the provider after the job start, with a photo and location (REPORT-8).
  - Other categories are resolved case by case, with no Homa payment (REPORT-9).
- Read models:
  - reservation facts (parties, job time, Protection Window, ended before start), from Reservation events
  - completion photos, read through Reservation's API in the console (HANDLE-5)

**Suspension** aggregate: a Support decision, made with the provider's cancellations and confirmed no-shows shown, that lasts until lifted (REPORT-10).

### Chat, Customer, Feedback

**Chat**:

- Kind is Enquiry or Reservation. Only the customer can start one (CHAT-1).
- An Enquiry stays open, and each reservation starts its own chat (CHAT-1).
- A reservation chat is open from Requested until the Protection Window ends (CHAT-2).
- It becomes read-only when the window ends, or at once if the reservation ends before its job start (CHAT-5).
- Every chat response carries the off-platform reminder (CHAT-3).
- Support can read it as evidence (CHAT-4).

**Customer**:

- Name, address with city, arrival note, optional photo, and the accepted Terms of Service version (RES-1).
- One Google or Apple subject maps to exactly one customer (RES-2).

**HomaRating**:

- One per party per Completed reservation, 1–5 stars, optional comment (RATE-1).
- Visible only to Homa staff (RATE-2).

## Use cases per context

There are about 45 use cases. Each has one `port/in` interface, one implementation, and its own request and response DTOs.

| Context | Use case (interface → implementation) | Rules |
| --- | --- | --- |
| Reservation | `CheckoutStarter` → `CustomerStartCheckout` | RES-3–7, RES-10–11, FIND-1 |
| Reservation | `PaymentConfirmedIEHandler` → `HandlePaymentConfirmedIE` (claim the slot, create a Requested reservation, auto-accept for Instant, otherwise reject the checkout) | RES-8–12, RES-14 |
| Reservation | `ReservationAcceptor` → `ProviderAcceptReservation` | RES-15, RES-16, CHANGE-3 |
| Reservation | `ReservationDecliner` → `ProviderDeclineReservation` | HANDLE-1 |
| Reservation | `ReservationWithdrawer` → `CustomerWithdrawReservation` | CHANGE-2, CHANGE-3 |
| Reservation | `CancellationQuoter` → `CustomerQuoteCancellation` (cost right now) | F4 journey, CHANGE-4–6 |
| Reservation | `ReservationCanceller` → `CustomerCancelReservation` | CHANGE-4–7 |
| Reservation | `ProviderReservationCanceller` → `ProviderCancelReservation` | HANDLE-2 |
| Reservation | `JobCompleter` → `ProviderCompleteJob` (after-photo, notifies the customer) | HANDLE-3, JOB-2, JOB-3 |
| Reservation | `RequestExpirer` → `ExpireUnansweredRequests` (scheduled) | RES-17 |
| Reservation | `CompletionReminder` → `RemindProvidersToComplete` (scheduled) | HANDLE-4 |
| Reservation | `NoShowConfirmedIEHandler` → `HandleNoShowConfirmedIE` | REPORT-6–8 |
| Reservation | `ProviderSuspendedIEHandler` → `HandleProviderSuspendedIE` | REPORT-11 |
| Reservation | Read-model handlers for provider terms, calendar and customer profile | RES-4, RES-9, FIND-1 |
| Provider | `ProviderOnboarder` → `ProviderOpenAccount` (verification through the service) | SETUP-1, SETUP-4, SETUP-5 |
| Provider | `HelperAdder`, `HelperDeactivator`, `HelperReactivator`, `HelperRemover`, `ProviderHelperJoiner` | TEAM-1–4 |
| Provider | `ProfilePhotoReplacer` → `PersonReplaceProfilePhoto` | SETUP-4 |
| Provider | `OfferingEditor` → `ProviderEditOffering` | OFFER-1–3, OFFER-6–9 |
| Provider | `WorkingHoursSetter`, `CalendarConnector`, `SyncProviderCalendars` (scheduled) | OFFER-4, OFFER-5 |
| Provider | `PayoutAccountChanger` → `ProviderChangePayoutAccount` (holder check, provider told) | SETUP-2, SETUP-6, SETUP-7 |
| Provider | `ProviderCloser` → `ProviderCloseAccount` | SETUP-8 |
| Provider | `IdentityNumberRevealer` → `SupportRevealIdentityNumber` (audited) | SETUP-6 |
| Provider | `ProviderFinder` → `CustomerFindProviders`; `ProviderPageViewer` → `CustomerViewProviderPage` | FIND-1, FIND-2 |
| Provider | Handlers for suspension and the open-reservation count | REPORT-10, SETUP-8 |
| Payment | `CheckoutPayer` → `CustomerPayCheckout`; `PaymentConfirmationRecorder` → `RecordPaymentConfirmation` (webhook) | PAID-1, RES-13 |
| Payment | `CheckoutRejectedIEHandler` → full refund at once | RES-12 |
| Payment | `ReservationEndedIEHandler` → `ExecuteMoneyOutcome` (refund now, fee payout waits) | CHANGE-7, PAID-4 |
| Payment | `ReservationCompletedIEHandler`, plus report opened/resolved handlers | PAID-2 |
| Payment | `PayoutReleaser` → `ReleaseDuePayouts` (scheduled); `TransferRetrier` → `RetryFailedTransfer` | PAID-2–6 |
| Payment | `PayoutAccountChangedIEHandler` | SETUP-7 |
| Support | `ReportFiler` → `PartyFileReport`; `ReportAnswerer` → `PartyAnswerReport`; `ReportResolver` → `SupportResolveReport` | REPORT-1–4, REPORT-9 |
| Support | `NoShowConfirmer` → `SupportConfirmNoShow` | REPORT-5, REPORT-7, REPORT-8 |
| Support | `ProviderSuspender` / `SuspensionLifter` | REPORT-10 |
| Chat | `EnquiryStarter` → `CustomerStartEnquiry`, `MessagePoster` → `PartyPostMessage`, `ChatViewer` → `PartyViewChat`, `ChatLister` → `PartyListChats`, `ChatEvidenceReader` → `SupportReadChat`; handlers for reservation requested (open its chat), ended, and the customer profile and provider terms (who is who) | CHAT-1–5 |
| Customer | `CustomerRegistrar` → `CustomerRegister` | RES-1, RES-2 |
| Feedback | `HomaRater` → `PartyRateHoma`; `HomaRatingReader` (Homa staff) | RATE-1, RATE-2 |
| Reservation, Chat, Support | `ReservationDataAnonymiser` → `AnonymiseExpiredReservationData` (scheduled; skips anything in an open report) | Compliance |
| Provider | `IdentityDataPurger` → `PurgeDepartedIdentityData` (scheduled) | Compliance |
| Customer | `CustomerAccountDeleter` → `SupportDeleteCustomerAccount` | Compliance |

Scheduled work (expiry, reminders, calendar sync, payout release, transfer retry) enters through `infra/transport/messaging`, triggered by EventBridge schedules, and calls these ordinary ports.

## Key end-to-end flows

1. **Find and reserve.**
   - The customer starts a checkout. Reservation checks coverage, working hours, notice, duration and overlaps, prices the job, snapshots the terms, and publishes `CheckoutStartedIE`.
   - The customer pays the checkout in Payment.
   - `PaymentConfirmedIE` reaches Reservation, which runs `ProviderSchedule.claim`. If the claim succeeds, the reservation is Requested, or Reserved for Instant. If it fails, `CheckoutRejectedIE` goes out and the customer gets a full refund at once (RES-8–14).
2. **Request to Reserved.**
   - The provider accepts by the deadline (RES-15, RES-16). Otherwise the scheduler expires the reservation with a full refund (RES-17).
   - If a withdrawal and an acceptance race, the first one committed wins (CHANGE-3).
3. **Change or cancel.**
   - The customer sees the cost now, then withdraws or cancels. Reservation returns the MoneyOutcome and `ReservationEndedIE` carries it.
   - Payment refunds at once and holds any fee payout until the Protection Window ends (CHANGE-2–7, PAID-4).
4. **Job to payout.**
   - After the job end, the provider marks the job Completed with a photo, and the customer is notified (HANDLE-3, JOB-3). Reminders go out at the job end and 2 h later (HANDLE-4).
   - `ReservationCompletedIE` creates a Waiting payout. It's released after the Protection Window with no open report, less 15.5% (PAID-2, PAID-3).
5. **Report.**
   - `ReportOpenedIE` holds the payout.
   - A confirmed no-show goes to Reservation as `NoShowConfirmedIE`. Reservation returns a MoneyOutcome, and Payment executes it.
   - `ReportResolvedIE` lets the payout go (REPORT-1–9).

## External services and compliance

| Service | Port (`port/out`) | Adapter | Used for |
| --- | --- | --- | --- |
| Payment provider (Stripe Connect) | `PaymentGateway`, `RefundSender`, `PayoutTransferer` (Payment); `PayoutAccountVerifier` (Provider) | `infra/transport/client`, WireMock in tests | PAID-1, PAID-6, RES-12–13, CHANGE-7, SETUP-7 |
| Identity verification service (Kenal or Persona) | `IdentityVerificationService` | `infra/transport/client` | SETUP-1, SETUP-4, SETUP-5, TEAM-1 |
| Google, Apple | `SignInTokenVerifier` | `infra/security` | RES-2, SETUP-9 |
| Calendar providers | `ExternalCalendarReader` | `infra/transport/client` | OFFER-4, OFFER-5 |
| Push service (vendor not chosen) | a `Notifier` port per context | `shared/push` | F2 journey, JOB-3, HANDLE-4, OFFER-5, SETUP-7 |
| Object storage (S3) | a `MediaStore` per context | `infra/persistent` | HANDLE-3, REPORT-3, REPORT-5, SETUP-4 |

| Compliance duty | Plan item | Owner |
| --- | --- | --- |
| Keep payment records for 7 years, with only the identity details they need | The Ledger is append-only and holds only IDs, names and amounts (no address or identity number). No deletion path touches it. | Payment |
| Answer access or correction requests within 21 days | A Support-only `PersonalDataExporter` port in each context that holds personal data, plus one export endpoint in the admin console | Support, each context |
| Anonymise a reservation's personal data 12 months after its Protection Window ends | A scheduled `AnonymiseExpiredReservationData` in Reservation, Chat and Support clears the address, arrival note, chat and photos. The reservation keeps its IDs and money lines. | Reservation, Chat, Support |
| Keep anything in an open report or Support case until it closes | The anonymiser skips any reservation with an open report. Reservation and Chat learn this from `ReportOpenedIE` / `ReportResolvedIE`. | Support, Reservation, Chat |
| Keep provider and helper identity data while they're on the team or the provider is open, then 12 months after removal or closure | A scheduled `PurgeDepartedIdentityData` deletes the Person data of removed helpers and closed providers after 12 months. | Provider |
| Delete a customer's account on request, except payment records | `SupportDeleteCustomerAccount` publishes `CustomerDataErasedIE`, and each context deletes or anonymises its data. Payment keeps its records. | Customer, each context |
| Privacy notice in Bahasa Malaysia and English | A versioned notice, accepted with the Terms of Service | Customer, Provider |
| Each helper gives their own consent | The consent is recorded from the verification flow, and a helper can't be activated without it: `helperCannotBeActivatedWithoutOwnConsent()` | Provider |

## Build slices

There are 8 vertical slices. Each is built domain first, then usecase, then infra, and closes with every rule it covers tested and tagged.

| Slice | Delivers | Contexts | Rules | Exit check |
| --- | --- | --- | --- | --- |
| 0 Skeleton | Maven build, kernel, outbox and relay, ArchUnit, PIT, CRAP gate, rule-tag check, CI, health endpoint | kernel, ie, app | — | All gates green on an empty context |
| 1 Provider ready | Provider and helper verification, team, offering, calendar, payout account, finding providers | Provider | SETUP-1–7, SETUP-9, TEAM-1–4, OFFER-1–9, FIND-1–2 | Kemas Home is live and found by a Salak Tinggi customer |
| 2 Reserve and pay | Sign-in, registration, checkout, payment, slot claim, accept, decline, expire, withdraw | Customer, Reservation, Payment | RES-1–18, HANDLE-1, CHANGE-1–3, PAID-1 | Saturday reservation goes Requested → Reserved; race tests for RES-12, RES-13 and CHANGE-3 |
| 3 Job done and paid | Completion with photo, reminders, payout release, fee, rounding, retry | Reservation, Payment | JOB-1–3, HANDLE-3–4, PAID-2–6 | RM220 job pays out RM185.90 after Sunday 14:00 |
| 4 Change or cancel | Cancellation quote, customer and provider cancellation, closing | Reservation, Payment, Provider | CHANGE-4–7, HANDLE-2, SETUP-8 | Every row of the Money outcomes table passes |
| 5 Chat | Enquiry and reservation chats, read-only rules, evidence access | Chat | CHAT-1–5 | Saturday chat is read-only on Monday |
| 6 Report and suspension | Reports, answers, no-shows, suspension | Support, Reservation, Provider, Payment | REPORT-1–11, HANDLE-5 | Payout waits on an open report; a no-show after Completed refunds RM220 |
| 7 Rate Homa and compliance | Homa rating, export, account deletion, retention jobs, privacy notice, consent record | Feedback, all | RATE-1–2, Compliance | A data request is answered from the export endpoint |

The test cases for every rule are in the **Test cases** section below.

**Quality gates:**

- CRAP below 6.
- PIT mutation score: kernel and domain ≥ 90%, usecase ≥ 80%. The score is ratcheted, and each report gives the overall score and test strength.
- Testcontainers (Postgres) for persistent and event infra; WireMock for clients.
- ArchUnit dependency rules.
- Every one of the 81 rule IDs appears in at least one `@Tag`, checked by a build step.
- Startup within the Lambda budget.

## Test cases

Every rule has at least one test, named in the features page's language in camelCase and tagged with its rule ID, e.g. `@Tag("CHANGE-5")`. Cases reuse the example setup from the features page, so every number matches a rule's case.

### Conventions

**Layers** (the L column below):

| L | Layer | How it runs |
| --- | --- | --- |
| D | domain or kernel | Plain JUnit with no framework and no mocks. Time is passed in as an `Instant`. |
| U | usecase | In-memory fakes for every `port/out` and a fixed `Clock`. The test asserts the response DTO, the saved state, the events published and the notifications sent. |
| I | infra | Testcontainers (Postgres) for persistent and event, WireMock for clients, and the running app over HTTP for controllers and security. |
| A | architecture | ArchUnit and build checks over the compiled code. Nothing runs. |

A rule is proven at D, in the aggregate that enforces it. U tests prove only orchestration: the ports called, the events published, the notifications sent and who may act. A rule that is tested only at U is a gap.

**Fixtures:** each context has its own test builders. Contexts never share fixtures across their boundaries.

- `aKemasHome()`: provider Azman; helpers Siti and Nurul; RM25 per helper per hour; RM20 travel fee; Request policy; 2 h minimum notice; 30 min buffer; minimum 1 helper and 1 hour; Mon–Sat 8:00–18:00; covers Salak Tinggi, Cyberjaya and Putrajaya.
- `aisyah()`: a customer in Salak Tinggi.
- `theStandardReservation()`: Sat 12 Dec 2026, 10:00–14:00, 2 helpers, requested Mon 7 Dec 2026 at 20:00 (Asia/Kuala_Lumpur).

Derived times used throughout: deadline Tue 8 Dec 20:00; free cancellation until Fri 11 Dec 10:00; Protection Window Sat 12 Dec 10:00 → Sun 13 Dec 14:00.

**Time boundaries:**

- Every window and cut-off is half-open, `[from, until)`: the cut-off instant belongs to what comes after it. A report at Sun 13:59 is in the Protection Window and one at 14:00 is not; the payout releases from 14:00.
- Acceptance must happen before the deadline: Tue 19:59 is accepted and 20:00 is refused. The domain checks the clock itself, so a late acceptance fails even if the expiry job hasn't run yet.
- Free cancellation runs until Fri 10:00: 9:59 is free and 10:00 pays the Base Cancellation Fee. The job start belongs to the job, so cancelling at Sat 10:00 pays Base + travel.
- Notice includes its minimum: a 9:00 start requested at 7:00 meets 2 hours.

**Readings the tests pin down** (interpretations of existing rules, not new rules):

- **First confirmed** (RES-12) means the first claim that Reservation records. The payment provider's confirmations can arrive out of order, so Homa's own record decides.
- **Re-checks at payment.** Notice runs from when the reservation is Requested, so `HandlePaymentConfirmedIE` re-checks notice, reservable status and the customer's overlaps before it claims the time. Any failure rejects the checkout with a full refund, the same path as RES-12.

### Kernel

| Test | L | Rules | Case |
| --- | --- | --- | --- |
| `moneyRoundsHalfUpToTheSen()` | D | PAID-5 | 7.94375 → RM7.94; 0.005 → RM0.01 |
| `moneyIsEqualByValue()` | D | — | RM220.00 equals 22000 sen |
| `intervalsThatIntersectOverlap()` | D | RES-10, RES-11 | 10:00–14:30 overlaps 12:00–13:00 |
| `touchingIntervalsDoNotOverlap()` | D | RES-10 | 10:00–14:30 doesn't overlap 14:30–16:00 |
| `moneyCannotBeNegative()` | D | Money outcomes | RM220 − RM230 → refused, so no outcome can pay out more than was paid |

### Reservation

| Test | L | Rules | Case |
| --- | --- | --- | --- |
| `checkoutNeedsAtLeastOneOfTheProvidersJobs()` | D | RES-3 | No jobs → refused |
| `checkoutRefusesAJobTheProviderDoesNotOffer()` | D | RES-3 | Window cleaning at Kemas Home → refused |
| `checkoutNeedsDateStartHoursHelpersAndAddress()` | D | RES-3 | Kitchen cleaning and laundry folding, Sat 10:00, 4 h, 2 helpers, Aisyah's address → accepted |
| `jobOutsideWorkingHoursIsRefused()` | D | RES-4 | Sat 17:00–19:00 → refused |
| `workingHoursAreReadInMalaysiaTime()` | D | RES-4 | Sat 10:00 in Kuala Lumpur (02:00 UTC) is inside 8:00–18:00 |
| `earliestStartAfterAnotherJobIsTenThirty()` | D | RES-4, RES-10 | Job elsewhere 8:00–10:00 + 30 min buffer: 10:15 refused, 10:30 accepted |
| `syncedBusyBlockMakesThatTimeUnavailable()` | D | RES-4, OFFER-4 | Tue 14:00–16:00 synced event → Tue 15:00 refused |
| `startEarlierThanMinimumNoticeIsRefused()` | D | RES-5 | At Sat 7:00: 8:45 refused, 9:00 accepted |
| `durationMustBeInFifteenMinuteSteps()` | D | RES-6 | 1 h 15 m accepted, 1 h 10 m refused |
| `reservationShorterThanProviderMinimumDurationIsRefused()` | D | RES-6, OFFER-9 | Provider minimum 3 h → 2 h refused |
| `totalIsTwoHundredTwentyRinggit()` | D | RES-7 | 25 × 4 × 2 + 20 = RM220 |
| `oneHourFifteenWithOneHelperTotalsFiftyOneTwentyFive()` | D | RES-7, PAID-5 | 25 × 1.25 + 20 = RM51.25 |
| `baseCancellationFeeIsFiftyRinggit()` | D | Definitions | 25 × 2 × 1 = RM50 |
| `helpersBelowProviderMinimumAreRefused()` | D | RES-18, OFFER-9 | Minimum 2 → 1 helper refused |
| `threeHelpersAreRefusedWhenOnlyTwoAreActive()` | D | RES-18, JOB-1 | 2 active → 3 refused, 2 accepted |
| `checkoutForAnUncoveredCityIsRefused()` | D | FIND-1 | Customer in Shah Alam → refused |
| `checkoutForAnUnreservableProviderIsRefused()` | D | FIND-1, SETUP-2 | Provider with no active helper → refused |
| `reservationKeepsTheTermsShownAtCheckout()` | U | RES-9, P3 | Checkout 19:58 at RM25; rate raised to RM30 at 19:59; paid 20:00 → reservation total RM220 |
| `reservationKeepsHomaValuesShownAtCheckout()` | U | RES-9, P3 | Free-cancellation cut-off changed after checkout → the reservation keeps 24 h |
| `startingCheckoutPublishesTheAmountToPay()` | U | RES-7 | `CheckoutStartedIE` with RM220 |
| `confirmedPaymentMakesTheReservationRequested()` | U | RES-8 | `PaymentConfirmedIE` Mon 20:00 → Requested, `ReservationRequestedIE` published |
| `paymentConfirmedTooLateForTheNoticeIsRejected()` | U | RES-5, RES-8 | Checkout Sat 6:30 for 9:00; paid 7:15 → notice 1 h 45 m < 2 h → rejected, refund RM220 |
| `paymentForAProviderNoLongerReservableIsRejected()` | U | FIND-1, SETUP-2 | Checkout 19:58; provider suspended 19:59; paid 20:00 → rejected, refund RM220 |
| `secondOverlappingReservationOfTheSameCustomerIsRejectedAtPayment()` | U | RES-11 | Checkouts for Kemas Home Sat 10:00 and another provider Sat 12:00, both paid → the second is rejected and refunded in full |
| `requestedOrReservedReservationBlocksJobPlusBuffer()` | D | RES-10 | Holds Sat 10:00–14:30; a 14:15 start refused, 14:30 accepted |
| `declineOrExpiryFreesTheProvidersTime()` | D | RES-10 | After a decline, Sat 10:00 can be claimed again |
| `customerCannotHoldOverlappingReservations()` | D | RES-11 | Another provider Sat 12:00 → refused |
| `secondConfirmedPaymentForTheSameTimeIsRejected()` | U | RES-12 | Aisyah confirms 20:01, Mei 20:02 → Mei's checkout rejected, `CheckoutRejectedIE` published. The winner is the first claim Reservation records. |
| `concurrentClaimsForTheSameTimeLetOnlyOneWin()` | I | RES-12 | Two parallel claims on Postgres → exactly one Requested |
| `instantReservationIsReservedTheMomentItIsRequested()` | D | RES-14 | Instant provider → Reserved at 20:00 |
| `acceptanceBeforeTheDeadlineReservesIt()` | D | RES-15 | Accepted Mon 22:00 → Reserved |
| `acceptanceAtTheDeadlineIsRefused()` | D | RES-15, RES-16 | Accepted Tue 20:00 → refused |
| `acceptanceAfterTheDeadlineFailsBeforeTheExpiryJobRuns()` | U | RES-15, RES-16 | Tue 20:05, scheduler not yet run → refused; the request then expires |
| `acceptanceDeadlineIsTuesdayTwentyHundred()` | D | RES-16 | Requested Mon 20:00 → Tue 20:00 |
| `shortNoticeDeadlineIsOneHourBeforeStart()` | D | RES-16 | Requested Sat 7:00 for 10:00 → 9:00 |
| `unansweredRequestExpiresAtItsDeadlineWithFullRefund()` | U | RES-17 | Scheduler at Tue 20:00 → Expired, outcome refund RM220 |
| `requestCannotExpireBeforeItsDeadline()` | D | RES-17 | `expire(Tue 19:59)` → refused; still Requested |
| `reservationTermsCannotBeChanged()` | D | CHANGE-1, P2 | `ReservationTerms` is immutable, and Reservation has no operation that changes hours, helpers or time |
| `withdrawingARequestedReservationRefundsInFull()` | D | CHANGE-2 | Mon 21:00 → Withdrawn, refund RM220 |
| `reservedReservationCannotBeWithdrawn()` | D | CHANGE-2, CHANGE-3 | Accepted 21:02:10, withdraw 21:02:12 → refused; still Reserved |
| `concurrentAcceptAndWithdrawLetTheFirstCommitWin()` | I | CHANGE-3 | Parallel accept and withdraw → one wins, the other gets a conflict |
| `endedReservationsAreFinal()` | D | Statuses | Withdrawn, Declined, Expired and Cancelled refuse every change; Completed refuses cancellation by either party (only REPORT-7 moves it) |
| `cancellationIsFreeUntilFridayTenOClock()` | D | CHANGE-4 | Wed → refund RM220; Fri 9:59 → refund RM220 |
| `cancellationAtFridayTenOClockPaysFiftyRinggit()` | D | CHANGE-5 | Fri 10:00 → pays RM50, refund RM170 |
| `fridayNightCancellationRefundsOneHundredSeventy()` | D | CHANGE-5 | Fri 22:00 → RM50 / RM170 |
| `cancellingAfterJobStartPaysSeventyRinggit()` | D | CHANGE-6 | Sat 10:30 → pays RM70, refund RM150 |
| `cancellingAtTheJobStartPaysSeventyRinggit()` | D | CHANGE-6 | Sat 10:00 → pays RM70, refund RM150 |
| `cancellationQuoteShowsTheCostRightNow()` | U | CHANGE-4–6 | Quote Wed → RM0; Fri 10:00 → RM50; Sat 10:00 → RM70 |
| `cancellationPublishesItsOutcome()` | U | CHANGE-7 | `ReservationEndedIE` carries refund RM170 at Fri 22:00 |
| `decliningARequestedReservationRefundsInFull()` | D | HANDLE-1 | → Declined, refund RM220 |
| `reservedReservationCannotBeDeclined()` | D | HANDLE-1 | → refused |
| `declineAtTheDeadlineIsRefused()` | D | HANDLE-1, RES-17 | Tue 20:00 → refused; the request expires instead |
| `providerCancellationRefundsInFull()` | D | HANDLE-2 | Fri 20:00 → Cancelled, cause ProviderCancelled, refund RM220 |
| `providerCannotCancelARequestedReservation()` | D | HANDLE-2, HANDLE-1 | Requested → refused; the provider declines instead |
| `completionBeforeJobEndIsRefused()` | D | HANDLE-3 | Sat 13:59 → refused |
| `completionWithoutAnAfterPhotoIsRefused()` | D | HANDLE-3 | No photo → refused |
| `completionAtJobEndSucceeds()` | D | HANDLE-3 | Sat 14:00 with a photo → Completed |
| `finishingEarlyStillEarnsTheBookedHours()` | D | JOB-2 | Team done 13:30, marked 14:00 → provider earning RM220 |
| `completingTheJobNotifiesTheCustomerWithThePhoto()` | U | JOB-3 | Notifier gets Aisyah + the photo; `ReservationCompletedIE` published |
| `customerIsToldWhenReservedDeclinedOrExpired()` | U | F2 journey, RES-14–17 | One notification for each outcome |
| `providerIsToldOfANewRequest()` | U | F11 journey | Requested → provider notified with the Tue 20:00 deadline |
| `reminderTimesAreJobEndAndTwoHoursLater()` | D | HANDLE-4 | Sat 14:00 and 16:00; nothing after |
| `dueRemindersAreSentToTheProvider()` | U | HANDLE-4 | Scheduler at 14:00 and 16:00 sends one each; at 18:00 sends nothing |
| `noReminderOnceCompletedOrEnded()` | U | HANDLE-4 | Completed 14:30, or Cancelled → no 16:00 reminder |
| `confirmedProviderNoShowRefundsInFull()` | D | REPORT-6 | Reserved → Cancelled, cause ProviderNoShow, refund RM220 |
| `completedReservationBecomesCancelledOnConfirmedProviderNoShow()` | D | REPORT-7 | Completed → Cancelled, refund RM220 |
| `confirmedCustomerNoShowEndsCancelledAndPaysSeventy()` | D | REPORT-8 | → Cancelled, cause CustomerNoShow; pays RM70, refund RM150 |
| `moneyOutcomeAlwaysAddsUpToTheTotal()` | D | Money outcomes | Every row of the Money outcomes table: refund + provider earning = RM220 |
| `suspensionCancelsUnstartedReservationsWithFullRefund()` | D | REPORT-11 | Requested or Reserved, suspended Thu → Cancelled, cause Suspended, refund RM220 |
| `suspensionEndsEveryAffectedReservation()` | U | REPORT-11 | All of Kemas Home's Requested, Reserved and in-progress reservations end; Completed ones are left alone |
| `suspensionStopsAJobInProgressWithFullRefund()` | D | REPORT-11 | Suspended Sat 11:00 → Cancelled, refund RM220 |
| `replayedPaymentConfirmationChangesNothing()` | U | D10 | Same `eventId` twice → one reservation |
| `providerCannotActOnAnotherProvidersReservation()` | U | SETUP-3 | Another provider accepting Aisyah's request → refused |
| `customerCannotActOnSomeoneElsesReservation()` | U | — | Mei withdrawing Aisyah's reservation → refused |

### Provider

| Test | L | Rules | Case |
| --- | --- | --- | --- |
| `providerMustBeEighteenOrAbove()` | D | SETUP-1 | 17 → refused |
| `providerMustBeACitizenOrPermanentResident()` | D | SETUP-1 | Passport holder → refused; MyKad or MyPR → accepted |
| `providerIsReservableOnlyWithVerifiedPayoutAccountAndActiveHelper()` | D | SETUP-2 | No account / pending account / no active helper → not reservable; all met → reservable |
| `suspendedProviderIsNotReservable()` | D | SETUP-2, REPORT-10 | Suspended → not reservable; lifted → reservable |
| `onlyTheProvidersOwnSignInCanActForIt()` | I | SETUP-3 | Another sign-in calling Kemas Home's endpoints → 403 |
| `newPhotoReplacesTheOldOneOnlyOnceVerified()` | D | SETUP-4 | Pending photo → old photo still shown; verified → replaced |
| `verificationResultKeepsNoDocumentImages()` | I | SETUP-5 | WireMock response with images → stored: name, photo, result, number only |
| `revealingAnIdentityNumberRecordsTheView()` | D | SETUP-6 | Support reveal → one `NumberViewed` entry per view |
| `providerPageNeverContainsAnIdentityNumber()` | I | SETUP-6 | Provider page and team responses have no identity number field |
| `changedPayoutAccountStaysPendingUntilVerified()` | D | SETUP-7 | New account Thu → Pending; verified Mon → Verified |
| `providerIsToldOfEveryPayoutAccountChange()` | U | SETUP-7 | Notifier called on change and on verification |
| `payoutAccountHolderMustMatchTheProvider()` | U | SETUP-2, SETUP-6 | Verifier says holder doesn't match → stays Pending |
| `providerWithOpenReservationsCannotClose()` | D | SETUP-8 | One Requested or one Reserved → refused; none → Closed |
| `oneSignInHoldsOneProvider()` | D | SETUP-9 | Second provider for the same sign-in → refused |
| `sameSignInCanHoldACustomerAndAProvider()` | I | SETUP-9 | Azman's Google sign-in reaches both accounts |
| `helperMustBeEighteenOrAbove()` | D | TEAM-1 | 17 → refused |
| `helperCannotBeActivatedWithoutOwnConsent()` | D | TEAM-1, Compliance | Verified without consent → not active |
| `providerCanJoinAsAHelper()` | D | TEAM-2 | Azman joins → active helper count +1 |
| `deactivatedHelperDoesNotCount()` | D | TEAM-3 | Nurul deactivated → 1 active; reactivated → 2 |
| `teamChangesRepublishTheActiveHelperCount()` | U | TEAM-3, RES-18 | Nurul deactivated → `ProviderTermsChangedIE` with 1 active helper |
| `removedHelperCannotBeReactivated()` | D | TEAM-4 | Reactivate after removal → refused |
| `removedHelperReturnsOnlyThroughNewVerification()` | D | TEAM-4 | Add again → new verification required |
| `offeringAcceptsOnlyHomaPresets()` | D | OFFER-1 | A job, tool or city not in the presets → refused |
| `rateIsPerHelperPerHour()` | D | OFFER-2 | RM25, 2 h, 2 helpers → RM100 before travel |
| `travelFeeIsOneFlatAmount()` | D | OFFER-3 | RM20 for every job |
| `workingHoursAndSyncedEventsArePublished()` | U | OFFER-4 | `ProviderTermsChangedIE` and `ProviderCalendarSyncedIE` carry Mon–Sat 8–18 and Tue 14–16 |
| `failedSyncKeepsTheLastBlocks()` | D | OFFER-5 | Sync fails → Tue 14:00–16:00 still blocks; status Failed |
| `providerIsToldWhenCalendarSyncFails()` | U | OFFER-5 | Calendar fake fails → provider notified, no new event |
| `providerHasExactlyOneAcceptancePolicy()` | D | OFFER-6 | Instant or Request, never both |
| `defaultMinimumNoticeIsTwoHours()` | D | OFFER-7 | New offering → 2 h |
| `instantMinimumNoticeCanBeOneHour()` | D | OFFER-7 | Instant, 1 h → accepted |
| `requestMinimumNoticeBelowTwoHoursIsRefused()` | D | OFFER-7 | Request, 1 h → refused |
| `defaultBufferIsThirtyMinutes()` | D | OFFER-8 | New offering → 30 min |
| `defaultMinimumsAreOneHelperAndOneHour()` | D | OFFER-9 | New offering → 1 helper, 1 h |
| `minimumDurationBelowOneHourIsRefused()` | D | OFFER-9 | 45 min → refused |
| `findingProvidersReturnsOnlyReservableProvidersInTheCity()` | U | FIND-1 | Salak Tinggi → Kemas Home; Shah Alam → none; unreservable provider hidden |
| `providerPageShowsJobsToolsRateTravelFeeAndPolicy()` | U | FIND-2 | "RM25 per helper per hour, RM20 travel, Request" |

### Payment

| Test | L | Rules | Case |
| --- | --- | --- | --- |
| `confirmedPaymentIsHeld()` | D | PAID-1 | Mon 20:00 → RM220 held |
| `secondPaymentOfOneCheckoutIsRefunded()` | D | RES-13 | Card 20:04 counts; bank 20:06 → refunded in full |
| `duplicateWebhookIsNotASecondPayment()` | U | RES-13 | The same provider payment ID delivered twice → one confirmation, no refund |
| `rejectedCheckoutIsRefundedInFullAtOnce()` | U | RES-12 | `CheckoutRejectedIE` → refund RM220 sent |
| `refundIsSentAsSoonAsTheOutcomeArrives()` | U | CHANGE-7 | `ReservationEndedIE` Fri 22:00 → RM170 refund sent at 22:00 |
| `payoutIsReleasableFromTheWindowEndWithNoReport()` | D | PAID-2 | Sun 13:59 → not yet; Sun 14:00 → releasable, net RM185.90 |
| `releaseJobTransfersEveryDuePayout()` | U | PAID-2 | Scheduler at Sun 14:00 → one transfer of RM185.90 and a Ledger entry |
| `payoutWaitsUntilEveryReportIsResolved()` | D | PAID-2 | Two reports open; one resolved → still waiting; both resolved → releasable |
| `reportEventsHoldAndFreeThePayout()` | U | PAID-2 | `ReportOpenedIE` → held past 14:00; `ReportResolvedIE` → released |
| `payoutWaitsUntilTheJobIsCompleted()` | D | PAID-2, HANDLE-4 | Not marked by Sun 14:00 → waiting; marked Mon → releasable at once |
| `payoutIsCancelledWhenACompletedReservationIsCancelled()` | U | REPORT-7, PAID-2 | `ReservationEndedIE` after Completed → waiting payout cancelled, RM220 refunded |
| `platformFeeOnTwoHundredTwentyIsThirtyFourTen()` | D | PAID-3 | RM220 → fee RM34.10, net RM185.90 |
| `feePayoutOfFiftyPaysFortyTwoTwentyFive()` | D | PAID-3 | RM50 → net RM42.25 |
| `customerNoShowFeePaysFiftyNineFifteen()` | D | REPORT-8, PAID-3 | RM70 → fee RM10.85, net RM59.15 |
| `payoutUsesTheFeeInForceAtCheckout()` | D | P3, PAID-3 | Fee changes after checkout → payout still at 15.5% |
| `cancellationFeeIsReleasableWhenTheProtectionWindowEnds()` | D | PAID-4 | Fri cancellation → RM42.25 releasable Sun 14:00, with no completion needed |
| `platformFeeRoundsHalfUpOncePerLine()` | D | PAID-5 | RM51.25 → fee 7.94375 → RM7.94 |
| `netPlusFeeAlwaysEqualsGross()` | D | PAID-5 | Net is gross minus the rounded fee: RM51.25 → RM7.94 + RM43.31 |
| `failedTransferIsRetriedOnce()` | D | PAID-6 | First failure → Retrying |
| `secondTransferFailureGoesToSupport()` | D | PAID-6 | Second failure → NeedsSupport, no third attempt |
| `payoutWaitsWhileThePayoutAccountIsUnverified()` | D | SETUP-7 | `PayoutAccountChangedIE` (unverified) Thu → Sun payout waits; verified Mon → released |
| `paymentProviderAdapterMapsConfirmationsAndRefunds()` | I | RES-8, CHANGE-7 | WireMock webhook → `RecordPaymentConfirmation` called; refund request sent |

### Support

| Test | L | Rules | Case |
| --- | --- | --- | --- |
| `reportBeforeTheJobStartIsRefused()` | D | REPORT-1 | Sat 9:59 → refused |
| `reportAtTheEndOfTheProtectionWindowIsRefused()` | D | REPORT-1 | Sun 13:59 accepted; Sun 14:00 refused |
| `reservationEndedBeforeItsStartCannotBeReported()` | D | REPORT-1 | Withdrawn Mon → no Protection Window, report refused |
| `onlyThePartiesOfAReservationCanReport()` | U | REPORT-2 | Mei reporting Aisyah's reservation → refused |
| `customerCannotFileACustomerNoShow()` | D | REPORT-2 | → refused |
| `providerCannotFileAProviderNoShow()` | D | REPORT-2 | → refused |
| `bothPartiesCanFileDamageMisconductAndOther()` | D | REPORT-2 | Aisyah files Property Damage → accepted |
| `reportNeedsOneCategoryAndADescription()` | D | REPORT-3 | No description → refused; media optional |
| `providerNoShowCoversNoArrivalAndLeavingEarly()` | D | REPORT-4 | Reported 10:10 for no arrival, or 12:00 for leaving early → accepted |
| `providerCanAnswerAProviderNoShowWithPhotoAndLocation()` | D | REPORT-5 | Answer stored with photo and location |
| `eitherSideCanAnswerAReport()` | D | F6 journey | Aisyah answers Azman's Customer No Show report |
| `supportConfirmingAProviderNoShowPublishesIt()` | U | REPORT-5, REPORT-6 | → `NoShowConfirmedIE` (Provider) and `ReportResolvedIE`; provider's no-show count +1 |
| `customerNoShowNeedsAPhotoAndLocation()` | D | REPORT-8 | Provider report at 10:10 without photo → refused; with Siti's photo and location → accepted |
| `resolvingAnOtherReportMovesNoMoney()` | U | REPORT-9 | → `ReportResolvedIE` only |
| `suspensionLastsUntilLifted()` | D | REPORT-10 | Suspended → active until `lift()` |
| `supportSeesCancellationsAndNoShowsBeforeSuspending()` | U | REPORT-10, HANDLE-2 | Two no-shows in a month shown on the suspension screen |
| `suspensionCancellationsDoNotCountAsProviderCancellations()` | U | REPORT-10 | Reservations ended by a suspension → not added to the cancellation count |
| `supportCanReadCompletionPhotosAsEvidence()` | I | HANDLE-5 | Console reads the after-photo through Reservation's API |

### Chat

| Test | L | Rules | Case |
| --- | --- | --- | --- |
| `providerCannotStartAChat()` | D | CHAT-1 | → refused |
| `providerCanReplyToAnEnquiry()` | D | CHAT-1 | Azman answers Aisyah's ladder question |
| `reservingOpensANewChatAndLeavesTheEnquiryOpen()` | U | CHAT-1 | Enquiry about a ladder stays open; a new reservation chat opens |
| `reservationChatIsOpenFromRequestedToTheWindowEnd()` | D | CHAT-2 | Fri message accepted; Sun 13:59 accepted |
| `everyChatResponseCarriesTheOffPlatformReminder()` | U | CHAT-3 | Response DTO has the reminder |
| `supportCanReadAReservationChat()` | U | CHAT-4 | Evidence reader returns Saturday's messages |
| `chatIsReadOnlyOnceTheWindowEnds()` | D | CHAT-5 | Sun 14:00 and Mon → read, can't post |
| `chatIsReadOnlyWhenTheReservationEndsBeforeItsStart()` | U | CHAT-5 | Withdrawn Mon 21:00 → read-only |
| `chatStaysOpenAfterACancellationDuringTheJob()` | D | CHAT-5 | Cancelled Sat 10:30 → open until Sun 14:00 |
| `onlyThePartiesAndSupportCanReadAChat()` | I | CHAT-4 | Mei's token → 403; Support → 200 |

### Customer and Feedback

| Test | L | Rules | Case |
| --- | --- | --- | --- |
| `registrationNeedsNameAddressCityArrivalNoteAndTerms()` | D | RES-1 | Missing arrival note → refused; photo optional |
| `registrationAsksForNoPhoneOrId()` | I | RES-1 | Request DTO has no phone or ID field |
| `oneSignInHoldsOneCustomer()` | D | RES-2 | Second customer for the same Google sign-in → refused |
| `googleAndAppleTokensMapToTheCustomer()` | I | RES-2 | Valid token → customer; invalid → 401 |
| `ratingBeforeCompletionIsRefused()` | D | RATE-1 | Reserved → refused |
| `eachPartyRatesHomaOncePerReservation()` | D | RATE-1 | Second rating by Aisyah → refused; Azman can still rate |
| `onlyThePartiesOfACompletedReservationCanRate()` | U | RATE-1 | Mei rating Aisyah's reservation → refused |
| `starsMustBeOneToFive()` | D | RATE-1 | 0 or 6 → refused |
| `onlyHomaStaffCanReadRatings()` | I | RATE-2 | Provider token → 403; staff → 200 |

### Compliance

| Test | L | Duty | Case |
| --- | --- | --- | --- |
| `reservationDataIsAnonymisedTwelveMonthsAfterTheProtectionWindow()` | U | Anonymise after 12 months | 13 Dec 2027 14:00 → address, arrival note, chat and photos cleared; IDs and money kept |
| `anonymiserSkipsAReservationWithAnOpenReport()` | U | Open-case hold | Open report → nothing cleared until resolved |
| `departedHelperIdentityDataIsPurgedAfterTwelveMonths()` | U | Identity retention | Nurul removed, or Kemas Home closed → identity data purged 12 months later, not before |
| `customerDeletionKeepsPaymentRecords()` | U | Delete on request | `CustomerDataErasedIE` → Reservation, Chat, Support, Feedback cleared; Ledger untouched |
| `ledgerHoldsNoAddressOrIdentityNumber()` | I | Payment records | Ledger schema has no such columns |
| `dataExportCollectsEveryContextsPersonalData()` | I | 21-day requests | Export for Aisyah returns data from each context |
| `privacyNoticeExistsInMalayAndEnglish()` | U | Privacy notice | Both versions present and versioned |

### Architecture and delivery

| Test | L | What it guards |
| --- | --- | --- |
| `kernelImportsOnlyTheJdk()` | A | Dependency rule (ArchUnit) |
| `ieImportsOnlyKernel()` | A | Dependency rule |
| `domainImportsOnlyKernel()` | A | Dependency rule |
| `usecaseImportsNoInfraOrFramework()` | A | Dependency rule |
| `noContextImportsAnother()` | A | Encapsulation |
| `controllersDependOnlyOnPortInAndDtos()` | A | Transport boundary |
| `handlerImplementationsLiveInUsecaseIe()` | A | IE layout |
| `interfaceAndImplementationNeverShareAFile()` | A | Separation |
| `eventIsWrittenInTheSameTransactionAsTheChange()` | I | Outbox: a rollback leaves no event |
| `relayRedeliversUndeliveredEvents()` | I | Outbox relay |
| `everyRuleIdHasATaggedTest()` | A | Build step: all 81 IDs from the features page appear in a `@Tag` |
| `noTestTagsAnUnknownRuleId()` | A | Build step: a stale tag such as the old BOOK-3 fails the build |
| `everyRepositoryRoundTripsItsAggregate()` | I | Persistence: one parameterised test per aggregate |
| `listenerDeliversEachEventToItsHandler()` | I | Event wiring: one per event |
| `replayedEventIsIgnoredByEveryHandler()` | I | Idempotency (D10): one per handler |
| `scheduledTriggerCallsItsUsecasePort()` | I | Messaging: expiry, reminders, sync, release, retry and retention |
| `healthEndpointReportsReady()` | I | Deployment discipline |
| `coldStartIsWithinBudget()` | A | Startup gate on the built artifact |

Each slice's exit check in the table above runs as one end-to-end test through the controllers, with Testcontainers and WireMock.

### Rule gaps found by the tests

Writing the tests surfaced four cases the features page doesn't settle. Their tests are proposed only, and join the tables above once the features page decides.

| # | Gap | Proposal | Proposed test |
| --- | --- | --- | --- |
| G1 | A customer can cancel after the job end but before the provider marks it Completed. CHANGE-6 would refund RM150 for a finished job. | A customer can cancel only before the job end. After it, problems go through a report. | `customerCannotCancelAfterTheJobEnd()`: Sat 15:00 → refused |
| G2 | A provider whose active helpers fall below its own minimum (OFFER-9) still appears (FIND-1), but no checkout can pass RES-18. | Such a provider can't be reserved until it has enough active helpers. | `providerWithFewerActiveHelpersThanItsMinimumIsNotReservable()`: minimum 2, 1 active → hidden |
| G3 | A provider can report a Customer No Show on a reservation they already marked Completed. | Support can confirm a Customer No Show only while the reservation is Reserved. | `customerNoShowCannotBeConfirmedOnACompletedReservation()` |
| G4 | PAID-6 covers failed transfers to providers, but not a refund to a customer that fails. | Refunds follow PAID-6: one retry, then Support. | `failedRefundIsRetriedOnceThenGoesToSupport()` |

## Deployment

The plan has one deployable for all contexts: AWS Lambda behind API Gateway, with Postgres on RDS and EventBridge schedules for the scheduled ports. Contexts stay runtime-agnostic, so a different target changes only `app/` and `deploy/`. The same artifact is promoted from test to production.

## What changes from the rules v2.0 plan

| Area | v2.0 plan | This plan | Why |
| --- | --- | --- | --- |
| Source of truth | Homa Business Rule v2.0 (83 rules) | Homa MVP Features v1.0 (81 rules) | Features page owns the MVP |
| Language | Reservation, Customer, Conversation | Reservation, Customer, Chat | Features ubiquitous language |
| Contexts | 9, including Identity and Notification | 7; sign-in in `infra/security`, notifications as ports with one shared push adapter | Simplicity (D1–D3) |
| Payout account | In Payment, with a holder-check event round trip | In Provider; Payment gets a verified reference | D4 |
| Homa-set values | Versioned table read with `asOf` | Snapshots on Checkout and Payout | D7 |
| Kernel | Money, Percentage, TimeInterval, BusinessCalendar | Money, TimeInterval | Kernel admission test |
| No-shows | Separate NoShowClaim aggregate | A Report category | Fewer types |
| Off-platform warning | `ChatMessageFlaggedIE` to Support | A static reminder on every chat | CHAT-3 asks for a reminder only |
| Events | 26 | 16 | Fewer crossings |
| Slices | 7 | 8 (Chat gets its own slice) | Features order |

**Existing code:** treat the current domain code as reference only.

- Rename packages to the new language (customer → customer, conversation → chat; reservation keeps its name).
- Delete anything the features page lists under "Not in the MVP".
- Keep a class only once it passes a test tagged with a v1.0 rule ID.

## Planning questions, now rules

| # | Question | Settled by |
| --- | --- | --- |
| Q1 | How does a provider sign in? RES-2 covers customers only. | SETUP-9. |
| Q2 | Is there a cap on helpers per reservation? | RES-18, which also adds the provider's minimum helpers (OFFER-9). |
| Q3 | When does an Enquiry chat become read-only, and does it carry into the reservation chat? | CHAT-1: the Enquiry stays open and each reservation starts its own chat. This replaces the earlier carry-over answer. |
| Q4 | What status does a reservation end in after a Customer No Show? | REPORT-8. |
| Q5 | RES-9 snapshots terms "when Requested", but the price is paid at checkout. | P3 and RES-9: the terms shown at checkout. |
| Q6 | The compliance list says to delete data "when no longer needed" but sets no schedule. | The compliance list: 12-month anonymisation, identity-data retention and the open-case hold. |
