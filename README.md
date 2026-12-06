# Homa

> Everyone deserves a well-cared home.

Homa is a marketplace that helps busy customers get their homecare chores done by local providers. A **user** is anyone
who signs in with Google or Apple; a user can be a **customer**, a **provider**, or both. This repository holds the MVP
backend.

What the MVP does is in [`docs/homa-mvp-features.md`](docs/homa-mvp-features.md) (v1.0, 81 rules). How it is built is in
[`docs/homa-mvp-backend-development-plan.md`](docs/homa-mvp-backend-development-plan.md): 7 bounded contexts, 16
integration events and 8 build slices. Both are snapshots of pages that are edited in Notion.
Where the code goes beyond the plan, differs from it or doesn't yet do what it says, the reason is in
[`docs/homa-mvp-plan-deviations.md`](docs/homa-mvp-plan-deviations.md).
The audit of the finished build, with its findings, is in
[`docs/homa-mvp-post-development-audit.md`](docs/homa-mvp-post-development-audit.md).

The earlier domain code is not on this branch. It is in git history up to `ec2fd24`, as reference only.

## Layout

```text
pom.xml                      one Maven project: Java 21, JUnit 5, AssertJ, ArchUnit, JaCoCo, PIT
src/main/java/com/homa/
  kernel/                    Money, TimeInterval (JDK only)
  ie/port/                   IntegrationEvent: every event's ID and time (events themselves come with the contexts)
  shared/outbox/             the outbox, in-process delivery after the commit, and the processed-message store
  shared/media/              S3Files: upload and view links for photos, and checking and removing files (S3)
  shared/push/               PushSender: tells a person something on their phone (logs only, until a service is chosen)
  provider/                  the Provider context (slice 1): domain, usecase and infra, with its own ie/events
  customer/                  the Customer context (slice 2): a customer's profile, home address, photo and terms acceptance
  reservation/               the Reservation context (slices 2 and 3): checkout, reservation, completing a job, and the provider and customer schedules
  payment/                   the Payment context (slices 2 and 3): the payment held for a checkout, its refunds, and the provider's payout
  chat/                      the Chat context (slice 5): Enquiry and reservation chats, read-only after the Protection Window
  support/                   the Support context (slice 6): reports, Support's decisions, suspending a provider
  feedback/                  the Feedback context (slice 7): the customer's and the provider's rating of Homa
  app/                       composition root: HomaApplication, wiring, the outbox relay, GET /health
src/main/resources/db/migration/   Flyway migrations: V1 outbox, V2 provider, V3 and V4 customer, V5 reservation, V6 payment, V7 reservation completion, V8 payout, V9 cancellation, V10 provider closing, V11 chat, V12 report and suspension, V13 feedback and compliance, V14 provider without a business name
src/test/java/com/homa/
  testsupport/               a shared Postgres (Testcontainers), a settable clock, stand-in gateways and sign-in, the app running
  architecture/              the dependency allowlist (DependencyRules) and the ArchUnit rules that apply it
  sample/, other/            deliberately good and bad classes that prove the rules flag what they should
tools/quality_gates.py       CRAP, mutation score per layer, ratchet
tools/rule_tags.py           every rule is tested under its ID; the slices cover the features page
tools/plan_tests.py          every test the plan's Test cases section names exists, or waits for its slice
tools/plan_check.py          contexts, integration events and domain types are the plan's
quality/ratchet.json         last passing mutation score per layer
quality/slices.json          the plan's build slices, with the rules each delivers
quality/plan-tests-pending.json  the plan tests that wait for a later slice, each with its reason
quality/plan-additions.json  the domain types the plan does not name, each with its reason (tools/plan_check.py)
docs/                        the features, the backend development plan, where the build differs from it, and the post-development audit
```

## Running the gates

```bash
mvn verify                                       # tests, ArchUnit dependency rules, mutation floor (PIT)
python3 tools/quality_gates.py                   # CRAP < 6 per method; mutation >= 90% kernel and domain, >= 80% usecase; ratchet
python3 tools/quality_gates.py --update          # after a pass: raise the ratchet
python3 tools/plan_check.py                      # contexts, integration events and domain types are the plan's
python3 tools/rule_tags.py                       # rule tags are real; finished slices are fully tagged
python3 tools/rule_tags.py --all                 # every one of the 81 rules is tagged: the gate for the finished MVP
python3 tools/plan_tests.py                      # every test the plan names exists, or waits for its slice
python3 -m unittest discover -s tools -p 'test_*.py'
```

Reports: `target/site/jacoco/` (coverage) and `target/pit-reports/` (mutation).

`mvn verify` needs Docker: the stores, the relay and the whole application run against a real Postgres through
Testcontainers. The database is configured from outside the application with `SPRING_DATASOURCE_URL`,
`SPRING_DATASOURCE_USERNAME` and `SPRING_DATASOURCE_PASSWORD`, and Flyway migrates it at startup.

When a context gets its first class, add its package to PIT's `targetClasses` and `targetTests` in `pom.xml`. The gate
script fails if one is missing.

## Running it

The application starts only when it has the key that protects MyKad and MyPR numbers. Everything else is optional until
the feature that needs it is used. Settings are read from the environment (Spring's relaxed names, so
`HOMA_PROVIDER_IDENTITY_NUMBER_KEY` is `homa.provider.identity-number-key`).

| Setting | What it is |
|---|---|
| `homa.provider.identity-number-key` | Required. Base64, at least 32 bytes. Encrypts the identity numbers and makes the hash that recognises a person. Losing it makes every stored number unreadable. |
| `homa.provider.support-agents` | Support agents' emails, comma separated. Only they can read an identity number, and each read is recorded. |
| `homa.signin.google.audience`, `homa.signin.apple.audience` | Homa's client ID with Google and with Apple. A sign-in with none configured is not accepted. |
| `homa.gateway.identity.*`, `homa.gateway.payments.*`, `homa.gateway.calendar.*` | `url` and `api-key` of the gateway in front of each external service. The vendors are not chosen, so each gateway speaks a small JSON contract, described in the client's class comment under `provider/infra/transport/client` and `payment/infra/transport/client`. |
| `homa.provider.calendar-sync-delay`, `homa.provider.calendar-horizon` | How often calendars are read (default 15 minutes) and how far ahead (default 60 days). |
| `homa.payment.webhook-secret` | Required to take payments. The payment gateway signs every confirmation with it: HMAC-SHA256 of the exact request body, in hex, in the `X-Homa-Signature` header as `sha256=<hex>`. With none set, every confirmation is refused. |
| `homa.reservation.expiry-delay` | How often requests no provider answered are looked for (default 1 minute). |
| `homa.reservation.reminder-delay` | How often jobs that ended without being marked Completed are looked for, to remind their provider (default 1 minute). A provider is reminded at the job end and 2 hours later. |
| `homa.payment.release-delay` | How often payouts whose Protection Window has ended are sent to their provider (default 1 minute). |
| `homa.payment.retry-delay` | How often a payout whose transfer failed is tried again (default 15 minutes). A second failure leaves the payout for Support. |
| `homa.customer.terms-version` | Required once customers register. The version of the Terms of Service a customer agrees to; there is no default. |

Every `usecase/port/in` bean is wrapped in a transaction in `app/` (`TransactionalUsecases`), because the usecase layer
knows no framework. One call to a port is one transaction.

## Events

A context publishes an event through `shared.outbox.OutboxPublisher` from its `infra/event` publisher, inside the
transaction that changed the state. The event is written to the outbox with the change, and delivered in-process
once the transaction commits. The relay in `app/` retries anything still undelivered every minute. A context's
listener, also in `infra/event`, calls `ProcessedMessageStore.firstTime(eventId, consumer)` before it calls the handler,
in the handler's transaction, so a replay changes nothing.

## Payment confirmations

The customer pays on a page the payment gateway opens (`POST /payments/checkouts/{checkoutId}` returns its URL). When the
payment provider confirms, the gateway tells Homa with `POST /payments/confirmations`, body
`{"paymentReference": "...", "checkoutId": "...", "confirmedAt": "2026-12-12T02:00:00Z"}`, signed as `homa.payment.webhook-secret`
describes. The first confirmed payment of a checkout is held and makes the reservation Requested. Any other payment of the
same checkout, or of a time another customer paid for first, is refunded in full at once. Telling Homa the same payment
again changes nothing. The gateway refunds with `POST /payments/refund` and does not send the money twice for the same
payment reference.

## Jobs and payouts

After the job end the provider marks the job Completed with `POST /reservations/{reservationId}/complete`, body
`{"afterPhotos": ["photos/kitchen-after.jpg"]}` (at least one key; the photos themselves are stored elsewhere). The customer
pays for the hours booked, so the provider earns the whole Total. The Protection Window runs from the job start until 24 hours
after the job end; the payout waits until it ends and no report is open, then Homa keeps 15.5% and sends the rest to the
provider's verified payout account with `POST /payments/transfer`, body
`{"payoutReference": "...", "accountReference": "...", "amountSen": 18590}`, answered `{"transferred": true}`. The gateway
sends the same payout reference only once. A failed transfer is tried again once; a second failure needs Support.

## Cancelling and closing

Only a Reserved reservation can be cancelled; a Requested one is withdrawn by the customer or declined by the provider. The
customer sees what cancelling costs before doing it with `GET /reservations/{reservationId}/cancellation`, answered
`{"customerPaysSen": 5000, "customerRefundSen": 17000}`, and cancels with `POST /reservations/{reservationId}/cancel` (same
answer, plus the status). More than 24 hours before the job start (the free cancellation cut-off in `HomaValues`) it is free
and the customer gets the whole Total back. Inside that window the customer pays the Base Cancellation Fee (one hour of the
rate). After the job start the customer pays the fee plus the travel cost. Whatever the customer pays goes to the provider as
a payout, taxed like any other and held until the Protection Window ends. The refund is sent at once with
`POST /payments/refund`. A provider cancels with `POST /reservations/{reservationId}/provider-cancel` any time before the job
end, and the customer always gets the whole Total back. Either way the time becomes free in the calendar again.

A provider closes the account with `POST /provider/close` (204). It is refused with 422 while any reservation is Requested or
Reserved (`Open now: N`); once closed the provider leaves the city listing and the page answers 404. The provider context
keeps its own read model of open reservations, fed by `ReservationRequestedIE`, `ReservationEndedIE` (which now says the
`cause`) and `ReservationCompletedIE`.

## Chat

A customer starts an Enquiry with a provider with `POST /chats/enquiries`, body `{"providerId": "..."}`. A customer has one
Enquiry with a provider and it stays open, so asking again returns it. Every reservation also has its own chat, opened
when it is Requested and named after it, so its chat ID is the reservation ID. Both sides list their chats with
`GET /chats` (the latest message first), read one with `GET /chats/{chatId}` and write with
`POST /chats/{chatId}/messages`, body `{"text": "...", "photo": "chat/door.jpg"}` (words, a photo key or both). A reservation chat
is open until the Protection Window ends, or stops at once when the reservation ends before its job start; after that it
can be read but a message answers 422. Every chat response carries `reminder`, that payments and arrangements outside Homa
are not protected. Support reads a reservation's chat as evidence with `GET /support/reservations/{reservationId}/chat`,
open or read-only; its agents are the emails in `homa.chat.support-agents`, or Provider's `homa.provider.support-agents` when that
is not set. Chat learns who is who from `CustomerProfileChangedIE` and `ProviderTermsChangedIE`, and an Enquiry can only be
started with a provider that can be reserved.

### Reports and suspension

The customer or the provider of a reservation reports it with `POST /reservations/{reservationId}/reports`, body
`{"category": "DAMAGE", "description": "...", "photo": "...", "latitude": 2.9, "longitude": 101.7}` (the photo and location are
optional, except for a Customer No Show). The categories are `DAMAGE`, `MISCONDUCT`, `OTHER`, `PROVIDER_NO_SHOW` (customer only)
and `CUSTOMER_NO_SHOW` (provider only). A report can be made from the job start until the Protection Window ends; it holds the
payout while it is open. The other side answers with `POST /reports/{reportId}/answers`.

Support agents (emails in `homa.support.support-agents` (and `homa.reservation.support-agents` for the completion photos), or Provider's `homa.provider.support-agents` when that is not set) decide:
`POST /support/reports/{reportId}/resolution` closes a report and frees the payout (an `OTHER` report moves no money);
`POST /support/reports/{reportId}/no-show` confirms a no-show (a confirmed Provider No Show refunds the customer in full, even
after the job was marked Completed; a confirmed Customer No Show pays the provider RM70 and refunds RM150 of RM220);
`GET /support/providers/{providerId}` shows the provider's cancellations and no-shows;
`PUT` and `DELETE /support/providers/{providerId}/suspension` suspend and lift. A suspended provider cannot be reserved, and its
open reservations are stopped with a full refund. `GET /support/reservations/{reservationId}/completion-photos` reads the
after-photos as evidence. A payout that was already released cannot be cancelled.

## Rating Homa

After a job is marked Completed, the customer and the provider each rate Homa once for that reservation with
`POST /reservations/{reservationId}/homa-rating`, body `{"stars": 4, "comment": "..."}` (1 to 5 stars; the comment is
optional). Rating twice answers 422; a reservation that is not Completed, or is not yours, answers 404. Only Homa staff read the
ratings, with `GET /support/homa-ratings` (agents are the emails in `homa.feedback.support-agents`, or Provider's
`homa.provider.support-agents` when that is not set). Feedback learns of a Completed job from `ReservationCompletedIE`.

## Compliance

- **Privacy notice**: `GET /privacy-notice` (no sign-in) returns its `version`, `malay` and `english` text. The text under
  `src/main/resources/privacy-notice/` is a draft that needs legal review before launch. A customer's consent is the terms
  version they agreed to when they registered; a helper's is the consent recorded with their identity check.
- **Data request** (answered within 21 days): `GET /support/customers/{customerId}/personal-data`, for Homa staff
  (`homa.customer.support-agents`), asks each context for what it holds about the customer (customer, reservation, chat,
  support, feedback and payment) and returns the sections side by side.
- **Delete on request**: `DELETE /support/customers/{customerId}` (staff) deletes the customer and announces
  `CustomerDataErasedIE`. Reservation, Chat, Support and Feedback clear what they hold about the customer; Payment's records
  and the Ledger stay, because they are kept for 7 years.
- **Retention**: twelve months after the Protection Window ends, a reservation's address, arrival note and photos, its chat's
  messages and a resolved report's words and photos are removed, unless the reservation is in an open report. A provider's
  helper who left every team has their identity number, name and photos removed twelve months later. These run as schedules:
  `homa.reservation.anonymise-delay`, `homa.chat.anonymise-delay`, `homa.support.anonymise-delay` and
  `homa.provider.purge-delay` (default 24 hours between runs).
- **Ledger**: Payment keeps an append-only line for each payment held, refund sent and payout sent, with IDs and an amount only.
  Postgres refuses to change or delete a line.

## Rules and tests

Every rule ID on the features page is tested by at least one test tagged with it, such as `@Tag("CHANGE-5")`.

Test method names are camelCase sentences in the language of the features page: the roles (`theProviderAddsAHelper…`, never the
example setup's people), the words of the domain (customer, provider, helper, payout account, reservable) and what should happen, not how it is built.
They name behaviour, such as `aForeignerCannotOpenAProviderAndNothingIsKept`, never `testOnboard` or `returns422`.
Write amounts and acronyms as words (`Rm25`, not `RM25`). `tools/rule_tags.py` fails a name that is not camelCase, starts
with `test`, has such a capital run, or names one of the example setup's people. Anything under "Not in the MVP" stays out of the code completely.

## Following the plan

The plan is the contract. Before a slice starts, read its sections of
[`docs/homa-mvp-backend-development-plan.md`](docs/homa-mvp-backend-development-plan.md): the aggregates and value
objects of each context's domain, the use cases, the integration events and the rules the slice delivers. Build what the
plan names, in the layer it names, applying the module discipline. Both the plan and the discipline are skills in
[`.github/skills/`](.github/skills/). Before the slice is called done, run `python3 tools/plan_check.py`; CI runs it on
every push.

The check fails when the code has a context, an integration event or a domain type that the plan does not name. A type
the plan does not spell out, such as an ID, a status or an exception, is allowed only when it is declared in
[`quality/plan-additions.json`](quality/plan-additions.json) with the reason it is needed, so every departure is written
down and reviewed. A helper class that holds no rule of the business has no reason that passes: it does not belong in a
domain.

## Build slices

| Slice | Delivers | Status |
|---|---|---|
| 0 | Skeleton: Maven build, kernel, ArchUnit, PIT, CRAP gate, rule-tag check, CI, outbox and relay, health endpoint | Done |
| 1 | Provider ready: sign-in, verified providers and helpers, offering, payout account, calendars, find and page | Done |
| 2 | Reserve and pay: customer registers, checkout, payment held, provider accepts, declines or expires, customer withdraws | Done |
| 3 | Job done and paid: provider marks the job Completed with an after-photo, reminders, payout after the Protection Window with the 15.5% fee | Done |
| 4 | Change or cancel: cancellation quote, customer and provider cancellation with the Money outcomes, provider closes the account | Done |
| 5 | Chat: Enquiry and reservation chats, read-only rules, Support reads chats as evidence | Done |
| 6 | Report and suspension: either party reports, Support resolves, confirms a no-show or suspends a provider; a report holds the payout, a no-show refunds, a suspension refunds and cancels | Done |
| 7 | Rate Homa and compliance: both parties rate Homa; data request export, delete on request, retention jobs, privacy notice and the Ledger | Done |
| 8 | Photos in S3 (audit finding F-01): upload links, view links, only uploaded photos can be quoted, files deleted on retention and on deletion | Done |
| 9 | Real vendor adapters (audit finding F-02): Stripe Connect, Innov8tif, Google Calendar | Planned |
| 10 | AWS deployment (audit finding F-03): SAM template, Lambda, API Gateway, RDS, EventBridge | Planned |
