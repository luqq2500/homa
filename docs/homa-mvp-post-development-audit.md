# Homa MVP backend: post-development audit

| | |
| --- | --- |
| **Scope** | Build slices 0 to 7, the whole MVP backend as planned |
| **Audited** | Branch `claude/loving-ritchie-ctpf6l`, commit `d58dfca`, 6 December 2026 |
| **Measured against** | [`homa-mvp-features.md`](homa-mvp-features.md) v1.0 (81 rules) and [`homa-mvp-backend-development-plan.md`](homa-mvp-backend-development-plan.md) |
| **Deviations already recorded** | [`homa-mvp-plan-deviations.md`](homa-mvp-plan-deviations.md) |

**Who wrote this.** The code, the tests and this audit were all produced by Claude in one working session. This is a self-audit.
It is strong on what can be measured (every number below comes from a run, not from memory) and weak on one thing a
self-audit cannot catch: a rule that was misread in the code and misread the same way in its test. Section 9 says what that
means for the next reviewer.

## 1. Verdict

**The MVP backend conforms to the plan and to all 81 rules, and every automated gate passes.** It is **not ready to go
live**: it has no deployment, no real vendor integrations and no file storage. Ten findings are open (section 8): three High, four Medium
and three Low. The three that matter most inside the scope of slices 0 to 7 are F-01 (file storage), F-04 (provider data export)
and F-06 (consent version).

| Question | Answer | Evidence |
| --- | --- | --- |
| Is every rule built and tested? | Yes. 81 of 81 rules have a tagged test. | `tools/rule_tags.py`; Appendix A |
| Does the build match the plan's design? | Yes, with the differences in the deviations doc. | Section 3 |
| Do the plan's 200 named tests exist? | Yes, 200 of 200, none waiting. | `tools/plan_tests.py` |
| Does each slice's exit check pass over real HTTP? | Yes, all seven. | Section 4 |
| Do the quality gates pass? | Yes. CRAP at most 5.3 against a limit of 6; every mutation score is 100%. | Section 5 |
| Is the architecture enforced? | Yes, by 93 ArchUnit checks that run in every build. | Section 3.3 |
| Is CI green? | Yes on the audited commit. | Section 2 |
| Can it be deployed and used by real people? | **No.** | Findings F-01 to F-03 |

## 2. What was run

All of these were run fresh on the audited commit, in a clean build (`target/classes` and `target/test-classes` removed first).

| Check | Result |
| --- | --- |
| `python3 tools/plan_check.py` | Passed: contexts, 16 integration events and domain types follow the plan (62 declared additions) |
| `python3 tools/rule_tags.py` | Passed: 81 of 81 rules tagged; no stale tag |
| `python3 tools/plan_tests.py` | Passed: 200 in the plan, 200 built, 0 waiting |
| `python3 -m unittest discover -s tools -p 'test_*.py'` | Passed: 53 tool tests |
| `mvn verify` | `BUILD SUCCESS`: 1,381 tests, 0 failures, 0 errors, 0 skipped |
| `python3 tools/quality_gates.py` | Passed (section 5) |
| CI (`verify` workflow) on `d58dfca` | Success |

**CI history.** Of the 30 most recent runs on the branch, 19 passed and 11 failed. All 11 failures were intermediate
commits inside slices 2, 3 and 5, each fixed by a later commit. The last failure was on a Slice 5 commit; the 9 runs since
then, including Slices 6 and 7 and every commit after them, all passed.

## 3. Conformance to the plan

### 3.1 Structure

| Plan item | Built | Match |
| --- | --- | --- |
| 7 bounded contexts: Reservation, Provider, Payment, Support, Chat, Customer, Feedback | All 7, each with `domain`, `usecase` and `infra` | Yes |
| Kernel holds only `Money` and `TimeInterval` | Exactly those two (105 lines) | Yes |
| 16 integration events | 16 in `ie/events`, matching the plan's table of publishers | Yes |
| Every use case named in the plan's table | Every interface and implementation name exists as a class | Yes |
| Every aggregate and value object named in the domain model | All exist (`Helpers` is the `Helper` entity inside `Provider`) | Yes |
| Outbox in the same transaction, relay every minute, idempotent handlers | `OutboxPublisher`, `OutboxRelay`, `ProcessedMessageStore` | Yes |
| Scheduled work enters through `infra/transport/messaging` and calls ordinary ports | 9 schedule classes plus the relay | Yes, on in-app timers (F-03) |
| `deploy/aws`: Lambda, API Gateway, RDS, EventBridge | Not built | **No** (F-03) |

Size of the build:

| Context | Main files | Main lines | Test files |
| --- | --- | --- | --- |
| provider | 135 | 4,021 | 43 |
| reservation | 127 | 4,334 | 43 |
| support | 79 | 2,225 | 17 |
| payment | 74 | 2,293 | 33 |
| chat | 69 | 1,847 | 18 |
| customer | 38 | 812 | 9 |
| feedback | 31 | 777 | 8 |
| app (composition root) | 16 | 2,400 | 19 |
| shared | 17 | 537 | 6 |
| ie | 22 | 283 | 0 (contracts only) |
| kernel | 2 | 105 | 2 |

There are 92 use case interfaces in `port/in` across the seven contexts (this count includes each integration event
handler interface), 46 HTTP endpoints, and 14 Flyway migrations (V1 to V14).

### 3.2 Differences from the plan

The build differs from the plan in the places listed in the deviations doc. In short: three business rules beyond the plan
(G1, G3 and suspension of a finished job), six use cases or ports the plan does not name, account fields on five events,
four shared modules, a different aggregate shape in two places, and 11 plan tests at another layer. Each has a reason there.

This audit adds two things the deviations doc did not yet say. Both are now in it (sections 5 and 7):

- The plan names Stripe Connect and Kenal or Persona. The code talks to a vendor-neutral HTTP gateway contract that this
  repository defines, so no real vendor adapter exists (F-02).
- The Provider context has no `PersonalDataExporter`, so providers' and helpers' data cannot be exported (F-04).

### 3.3 Architecture enforcement

ArchUnit runs in every build: `ArchitectureTest` (10 checks), `ArchitectureRulesTest` (8) and `DependencyRulesTest` (75). They
enforce what the plan lists: kernel imports only the JDK; `ie` imports only kernel; domain imports only kernel and its own
domain; usecase imports no infra or framework; no context imports another; controllers depend only on `port/in` and DTOs;
handler implementations live in `usecase/ie`; an interface and its implementation never share a file. All passed.

### 3.4 Vocabulary

| Check | Result |
| --- | --- |
| Test methods named after an example person (Aisyah, Azman, Kemas Home, Siti, Nurul, Mei, Farid, Zainab) | 0 of the test methods |
| Helper methods named after an example person | 1: `azmanCompletesTheJob` in `ReportAndSuspensionTest` (F-09) |
| "owner" or "homeowner" in main code | 0 in Java (test code was not scanned). The words remain in SQL files: `V3__homeowner.sql` (the table is renamed in V4) and a comment in `V14` (F-09) |

## 4. Conformance to the features page

### 4.1 Rules

All 81 rules are tagged and tested; Appendix A lists each rule with its slice, its number of tests and the layers they run at
(D domain, U use case, I infra or running app, A architecture).

The plan says a rule is proven in the domain, and that a rule tested only at the use case layer is a gap. Eight rules have no
domain-layer test: CHANGE-7, CHAT-4, FIND-2, HANDLE-5, JOB-3, RATE-2, RES-2 and SETUP-3. Each was read against its text.
All eight are access, read-model, notification or timing rules ("Support can read a chat", "the customer is told", "a
refund is sent as soon as it's decided", "one account holds one customer"). They belong to a use case or a controller, so
this is expected and not a gap. One rule, REPORT-4 (Provider No Show), has a single test, at the domain layer. Its
confirmation is covered more widely by REPORT-5, REPORT-6 and REPORT-7.

### 4.2 Exit check of each slice

Each runs against the real app over HTTP, with Postgres in Testcontainers.

| Slice | Exit check in the plan | Test | Result |
| --- | --- | --- | --- |
| 0 Skeleton | All gates green on an empty context | The gates and `HealthControllerTest` | Pass |
| 1 Provider ready | Kemas Home is live and found by a Salak Tinggi customer | `ProviderReadyTest.theProviderIsLiveAndFoundByACustomerInSalakTinggi` | Pass |
| 2 Reserve and pay | Requested → Reserved; race tests for RES-12, RES-13, CHANGE-3 | `ReserveAndPayTest`, including `concurrentClaimsForTheSameTimeLetOnlyOneWin`, `whenOneCheckoutIsPaidTwiceTogetherOneCountsAndTheOtherIsRefundedOnce` and `concurrentAcceptAndWithdrawLetTheFirstCommitWin`) | Pass |
| 3 Job done and paid | RM220 job pays out RM185.90 after Sunday 14:00 | `JobDoneAndPaidTest.rm220JobPaysOutRm185Point90AfterSundayAt14` | Pass |
| 4 Change or cancel | Every row of the Money outcomes table passes | `CancelAndRefundTest` and the others in the table below | Pass |
| 5 Chat | Saturday chat is read-only on Monday | `SaturdayChatTest.saturdaysChatIsOpenThroughTheWeekendAndReadOnlyOnMonday` | Pass |
| 6 Report and suspension | Payout waits on an open report; no-show after Completed refunds RM220 | `ReportAndSuspensionTest.anOpenReportHoldsThePayoutAndANoShowAfterCompletedRefundsRm220` | Pass |
| 7 Rate Homa and compliance | A data request is answered from the export endpoint | `ComplianceApiTest.dataExportCollectsEveryContextsPersonalData` | Pass, for customers only (F-04) |

**Money outcomes table** (features page, nine rows), each checked end to end:

| Case | Test |
| --- | --- |
| Another payment for the same time confirmed first → full refund | `ReserveAndPayTest.aSecondCustomerPayingForTheSameSaturdayTimeIsRefundedInFullAtOnce` |
| Customer withdraws a request → full refund | `ReserveAndPayTest.theCustomerWithdrawsARequestedReservationAndIsRefundedInFullAndTheTimeIsFreeAgain` |
| Provider declines, or request expires → full refund | `ReserveAndPayTest.theProviderDeclinesARequestedReservation…` and `aRequestTheProviderNeverAnswersExpires…` |
| Customer cancels more than 24 h before → full refund | `CancelAndRefundTest.theCustomerCancelsMoreThanADayBeforeTheJobAndGetsRm220Back…` |
| Cancels within 24 h → pays RM50, gets RM170 | `CancelAndRefundTest.theCustomerCancelsOnFridayAt22AndPaysRm50GetsRm170Back…` |
| Cancels after the job start → pays RM70, gets RM150 | `CancelAndRefundTest.theCustomerStopsTheJobAt1030AndPaysRm70GetsRm150Back…` |
| Customer no show → pays RM70, gets RM150 | `ReportAndSuspensionTest.aConfirmedCustomerNoShowPaysTheProviderRm70AndRefundsRm150` |
| Provider cancels, or provider no show → full refund | `CancelAndRefundTest.theProviderCancelsOnFridayAt20…` and `ReportAndSuspensionTest.anOpenReportHoldsThePayoutAndANoShowAfterCompletedRefundsRm220` |
| Provider suspended → full refund | `ReportAndSuspensionTest.suspendingTheProviderCancelsItsReservationWithAFullRefund…` |

### 4.3 "Not in the MVP"

The features page lists 17 items as not in the MVP (country policy, customer verification, foreign helpers and companies,
re-verification, customer and helper suspension, discounts and travel fee by city, supervisors, check-in and roster deadline,
showing helpers before arrival, provider blocking a customer, separate helper accounts, one provider at a time for helpers,
cancellation tiers and grace period, provider fines and rejoining, detailed fees, chargebacks, smaller roster offers). A
keyword scan of the main code (supervisor, roster, check-in, chargeback, grace, tier, blocking a customer, fines,
compensation, debt, rejoining, re-verification, country) found nothing relevant. The one match, "grace", is the outbox
relay's retry delay, which is unrelated to the cancellation grace period. The earlier plan-conformance check reached the same
conclusion: nothing from the list is built.

## 5. Quality

### 5.1 Gates (measured)

Limits: CRAP below 6; mutation score at least 90% for kernel and domain, at least 80% for usecase; the ratchet never drops.

| Layer | Worst CRAP | Mutants | Mutation score | Test strength | Limit | Ratchet |
| --- | --- | --- | --- | --- | --- | --- |
| kernel | 3.0 | 32 | 100% | 100% | 90% | 100% |
| customer.domain | 5.0 | 26 | 100% | 100% | 90% | 100% |
| customer.usecase | 4.0 | 16 | 100% | 100% | 80% | 100% |
| provider.domain | 5.0 | 177 | 100% | 100% | 90% | 100% |
| provider.usecase | 4.0 | 131 | 100% | 100% | 80% | 100% |
| reservation.domain | 5.0 | 260 | 100% | 100% | 90% | 100% |
| reservation.usecase | 3.0 | 129 | 100% | 100% | 80% | 100% |
| payment.domain | 5.0 | 100 | 100% | 100% | 90% | 100% |
| payment.usecase | 3.0 | 88 | 100% | 100% | 80% | 100% |
| support.domain | 5.3 | 114 | 100% | 100% | 90% | 100% |
| support.usecase | 5.0 | 85 | 100% | 100% | 80% | 100% |
| chat.domain | 4.0 | 73 | 100% | 100% | 90% | 100% |
| chat.usecase | 3.0 | 54 | 100% | 100% | 80% | 100% |
| feedback.domain | 5.0 | 41 | 100% | 100% | 90% | 100% |
| feedback.usecase | 4.0 | 16 | 100% | 100% | 80% | 100% |
| infra, shared, app, ie | 1.0 to 5.0 | none | no gate | | | |

That is **1,342 mutants in total, all killed**. The mutation gate covers kernel, domain and usecase only, as the plan says; infra,
shared and app are checked by CRAP and by the tests, not by mutation.

### 5.2 Test inventory

1,381 tests ran in `mvn verify` with no failure or skip. They include the 200 plan tests, 1,145 rule-to-test links
(listed per rule in Appendix A; a test tagged with two rules counts for each), 93 architecture checks, and 19 end-to-end test classes in `app` that start the whole system.
Persistence is tested against a real Postgres in Testcontainers. External services are faked by a local HTTP server
(`StubGateway`), not WireMock (deviations doc, section 5).

**Startup.** `ColdStartTest` measured 3,952 ms for the whole application, migrated and wired, against a budget of 10 s. That
was on the build machine, not on Lambda, so the plan's "within the Lambda budget" is not yet proven.

## 6. Security and privacy review

Reviewed by reading the code and running the tests that cover each point.

| Area | What was found | Result |
| --- | --- | --- |
| Sign-in | `SignInTokenVerifier` checks the signature against the provider's keys, the issuer, Homa's audience and the expiry. A provider with no client ID is refused | Sound |
| Staff access | Only emails in `homa.provider.support-agents` count as Homa staff. Export, deletion, identity-number reveal, chat evidence, reports and ratings all refuse anyone else; tests: `onlyHomaStaffCanExportOrDeleteACustomersData`, `onlyThePartiesFileAReportAndOnlySupportDecides`, `onlyThePartiesAndSupportCanReadAChat` | Sound |
| Payment webhook | Signed with HMAC-SHA256 in `X-Homa-Signature`; an unsigned or wrongly signed confirmation is refused; a replayed confirmation changes nothing | Sound |
| MyKad and MyPR numbers | Stored encrypted with AES-GCM and a fresh nonce each time. Found again by a keyed HMAC-SHA256 hash, so the hash cannot be brute-forced from the 12-digit space without the key. One master key from outside the app; the app refuses to start without it. Revealed only to staff, and the reveal is audited | Sound. Losing the key loses every number, which the config says |
| Identity documents | The verification service's document images are not kept (SETUP-5, `verificationResultKeepsNoDocumentImages`) | Sound |
| SQL | All values are bound parameters. The only concatenation is of literals written in the same repository class | No injection path found |
| Secrets | None in the repository. The config documents the environment variables to set | Sound |
| Error responses | A failing outside service gives a plain message; tests assert that internal text and credentials do not leak | Sound |
| Optimistic concurrency | Aggregates carry a version; concurrent changes are rejected and retried; three race tests pass | Sound |
| Push notifications | The only sender logs the recipient and the full message at INFO, including account IDs, reservation IDs and a photo key | **F-05** |
| Personal data export | Customers only | **F-04** |
| Stored photo files | Not stored or deleted by Homa | **F-01** |

### Compliance duties

| Duty (plan) | Built as | Test | Result |
| --- | --- | --- | --- |
| Keep payment records 7 years, with only the identity details they need | Append-only Ledger: IDs, names and amounts; no address or identity number; no deletion path | `ledgerHoldsNoAddressOrIdentityNumber`, `customerDeletionKeepsPaymentRecords` | Met |
| Answer access or correction requests within 21 days | One staff-only export endpoint over six contexts | `dataExportCollectsEveryContextsPersonalData` | **Partly: customers only (F-04)** |
| Anonymise reservation data 12 months after the Protection Window | Scheduled anonymiser in Reservation, Chat and Support | `reservationDataIsAnonymisedTwelveMonthsAfterTheProtectionWindow` | Met for stored data; photo files not deleted (F-01) |
| Keep anything in an open report until it closes | The anonymiser skips such reservations | `anonymiserSkipsAReservationWithAnOpenReport` | Met |
| Keep provider and helper identity data while on the team, then 12 months | Scheduled `PurgeDepartedIdentityData` | `departedHelperIdentityDataIsPurgedAfterTwelveMonths` and the leap-year and other-team cases | Met |
| Delete a customer's account on request, except payment records | `CustomerDataErasedIE` clears Reservation, Chat, Support and Feedback; the stars of a rating stay | `customerDeletionKeepsPaymentRecords` | Met for stored data; photo files not deleted (F-01) |
| Privacy notice in Malay and English, versioned, accepted with the Terms | `PrivacyNotice`, served at `/privacy-notice`; a customer's agreement names its version | `privacyNoticeExistsInMalayAndEnglish`, `anyoneCanReadThePrivacyNoticeInMalayAndEnglish` | **Customers only: no version for providers and helpers (F-06)** |
| Each helper gives their own consent | Recorded from the verification flow; no activation without it | `helperCannotBeActivatedWithoutOwnConsent` | Met (timestamp only, F-06) |

## 7. Operations

| Item | State |
| --- | --- |
| Configuration | All from environment variables. Must be set for production: identity-number key and terms version (the app will not start without them), sign-in audiences, gateway URLs and keys (empty by default, so nothing is accepted or reachable until set) |
| Database | Flyway migrates at startup (V1 to V14). `V14` drops `provider.name` |
| Health | `GET /health` answers 200 (`HealthControllerTest`) |
| Logs | Structured (ECS format) on stdout |
| Event delivery | In-process after commit; the relay retries anything undelivered every minute; every handler is idempotent (`replayedEventIsIgnoredByEveryHandler`) |
| Scheduled work | 9 schedule classes and the relay on Spring timers. They run only while the process stays up, so they would not run on Lambda (F-03) |
| Backups, monitoring and alerting | Not in the plan; not built |

## 8. Findings register

Severity: **High** blocks go-live; **Medium** should be fixed before go-live; **Low** can wait. "In scope" says whether the plan
gives the item to slices 0 to 7.

| ID | Severity | Finding | Evidence | In scope | Recommendation |
| --- | --- | --- | --- | --- | --- |
| F-01 | High | **No file storage.** Photos reach the app only as keys. Nothing uploads or stores a file, and nothing deletes one, so the plan's `MediaStore` per context does not exist. After-photos, report media, profile photos and customer photos have no storage path, and the anonymiser and customer deletion clear only the keys, so the files, wherever they are, would stay | No `MediaStore` or upload code in `src/main`; plan, "External services" | Yes: slices 1, 3, 6 and 7 | Add a `MediaStore` port to Reservation, Support, Provider and Customer with an S3 adapter: a way to upload, and deletion on anonymise and on erasure. Best done with F-03, since both need S3 |
| F-02 | High | **No real vendor integrations.** The plan names Stripe Connect and Kenal or Persona. The adapters talk to a generic HTTP gateway contract that this repository defines, tested only against `StubGateway`. The contract has not been checked against any vendor's real API, so a real vendor needs either a thin gateway in front of it or new adapters | `homa.gateway.*` config; `*Client` classes; no vendor SDK in the pom | Partly: the plan puts the adapters in the slices | Choose the vendors, then write adapters (or the gateway service) and test them against each vendor's sandbox |
| F-03 | High | **No deployment.** `deploy/aws`, Lambda, API Gateway, RDS and EventBridge are not built. Scheduled work runs on in-app timers that Lambda would not run. Cold start on Lambda is not measured | No `deploy/` folder; `@Scheduled` in 10 classes | No: the plan has no slice for it | The next slice: infrastructure as code, EventBridge schedules calling the same ports, and a Lambda start-up measurement. Decisions needed first: IaC tool, and how schedules reach the app |
| F-04 | Medium | **Providers' and helpers' data cannot be exported.** The Provider context holds their name, encrypted identity number and face photo, but has no `PersonalDataExporter`, and the export endpoint is `/support/customers/{id}/…` only. A provider or helper who asks for their data cannot be answered from the app | `ls provider/usecase` has no export; `PersonalDataExportController` | Yes: plan says "each context that holds personal data" | Add `SupportExportProviderData` and an endpoint for a provider and its helpers, with a test in the style of the customer one |
| F-05 | Medium | **Push notifications are only logged, and the log holds personal identifiers.** `LoggingPushSender` writes the recipient's account and the whole message at INFO. Until a vendor is chosen, nobody is told anything, and the log fills with account IDs, reservation IDs and a photo key | `LoggingPushSender` line 16; `PushReservationNotifier` and `PushProviderNotifier` | No: the plan says "vendor not chosen" | Choose a push vendor. Until then, log only the kind of notification and a hashed recipient |
| F-06 | Medium | **Providers' and helpers' consent has no notice version.** Only the time they agreed is stored. The plan wants a versioned notice accepted with the terms. A customer's agreement does name its version | `Person.privacyNoticeAgreedAt`; `IdentityCheck.agreedToPrivacyNotice` is a boolean | Yes: slice 7 "consent record" | Have the verification contract return the notice version it showed, and store it |
| F-07 | Medium | **Two rule gaps the plan left open.** G2: a provider with fewer active helpers than its own minimum is listed but cannot pass any checkout. G4: a failed refund to a customer is not handled as the plan proposes (one retry, then Support). In the build, the refund runs inside the event handler's transaction, so a gateway failure rolls it back and the outbox relay retries it every minute, for as long as it fails. There is no limit and no hand-off to Support. The gateway contract says a repeated refund of the same reference never pays twice. No test fails a refund end to end and watches it recover | Plan, "Rule gaps found by the tests"; `HeldPaymentRefund`; `PaymentGatewayClientTest` (a 500 is a failure); `OutboxRelayTest` | No: the plan asks the features page to decide | Decide both on the features page, then build. For G4, add a test that fails a refund and watches it recover, and add a retry limit with a hand-off to Support, so a refund that keeps failing is seen by a person |
| F-08 | Low | **Plan tests at another layer, and WireMock not used.** 11 of the plan's 200 tests run at a different layer than its L column; client tests use `StubGateway`. WireMock could now be added, since Maven Central is reachable | Deviations doc, sections 5 and 6 | Yes | Optional. Switch client tests to WireMock if the plan's wording matters |
| F-09 | Low | **Vocabulary slips.** `V14__provider_without_name.sql` has a comment that says "owner". `ReportAndSuspensionTest` has a helper named `azmanCompletesTheJob`. `V3__homeowner.sql` still has the old word, because Flyway forbids changing a migration that has been applied | Section 3.4 | Yes | Reword the `V14` comment (safe while nothing has applied it outside tests) and rename the helper. Leave `V3` as history |
| F-10 | Low | **Two aggregates differ in shape from the plan.** Provider status is two flags, not Onboarding, Live and Closed; Feedback's aggregate is `CompletedReservation` holding the ratings, not `HomaRating` alone | Deviations doc, section 4 | Yes | None needed; the reasons hold |

## 9. What this audit did not verify

- **Real services.** Payment, identity, calendar and push were exercised only through fakes written for this repository. Nothing was run against Stripe, a verification vendor, Google or Apple, or any push service.
- **AWS.** Nothing was deployed or validated on Lambda, API Gateway, RDS or EventBridge.
- **Load and performance.** No load, soak or concurrency test beyond the three race tests. No query plans were checked.
- **Penetration test and dependency scan.** No security scanner and no vulnerability check of the libraries was run. The review in section 6 was by reading the code and running its tests.
- **Independence.** The author of the code is the author of the tests and of this audit. Mutation testing shows the tests catch changes to the code, but it cannot show that a rule was read correctly in the first place. The three rule decisions beyond the plan (G1, G3 and suspension of a finished job) are the likeliest place for a misreading. **A reviewer who did not write the code should read those three, and the money rows of the features page, against their own reading.**
- **The source pages.** The features page and the plan are snapshots of Notion pages. They were not re-checked against Notion.
- **Clients.** There is no mobile or web client, so no usability or accessibility check.

## 10. Decisions taken after the audit

Recorded on 6 December 2026, after the audit was read. The findings register above is left as it was found.

| Finding | Decision |
| --- | --- |
| F-01, F-02, F-03 | To be resolved first, as slices 8 (media storage), 9 (vendor adapters) and 10 (AWS deployment). **F-01 is resolved** (slice 8): every context keeps its photos in S3 through its own `MediaStore`, with upload slots, uploaded-only quoting, view links, and deletion on retention, erasure and replacement. The vendor-held face photo from identity verification is not yet copied into S3; that comes with F-02 |
| F-04 | A provider's and a helper's data can be exported, **including their actual identity number**. Each export is audited, as a reveal of the number is (SETUP-6) |
| F-05 | Suggestions requested. Until a push vendor is chosen, notifications are logged by kind only, with no message text and no account |
| F-06 | Accepted as it is: a provider's or helper's consent keeps its time but not a notice version |
| F-07 | G4 is decided: a failed refund is **retried once, then Support releases it manually**, as a failed transfer is under PAID-6 |
| Tooling | Infrastructure as code is AWS SAM / CloudFormation. The ten scheduled jobs run from a second Lambda function built from the same jar |
| Vendors | Payment: Stripe Connect, as the plan says. Identity: **Innov8tif** (the plan says Kenal or Persona). Calendar: Google Calendar only |

## Appendix A: rule traceability

Every rule of the features page: its slice, how many tagged tests prove it, and the layers they run at.

| Rule | Slice | Tests | Layers | Rule (features page) |
| --- | --- | --- | --- | --- |
| CHANGE-1 | 2 | 3 | DI | Reservations can't be edited (P2). |
| CHANGE-2 | 2 | 14 | DIU | A customer can withdraw a Requested reservation for free. It becomes Withdrawn and the payment … |
| CHANGE-3 | 2 | 16 | DIU | When a withdrawal and an acceptance happen together, the first one recorded wins. |
| CHANGE-4 | 4 | 21 | DIU | A customer can cancel a Reserved reservation for free until 24 hours before the job start. |
| CHANGE-5 | 4 | 11 | DIU | A customer who cancels within 24 hours of the job start pays the provider the Base Cancellation… |
| CHANGE-6 | 4 | 7 | DIU | A customer who cancels after the job start pays the provider the Base Cancellation Fee + the tr… |
| CHANGE-7 | 4 | 9 | IU | A refund is sent as soon as it's decided. |
| CHAT-1 | 5 | 54 | DIU | Only a customer can start a chat: as an Enquiry, or from a reservation. An Enquiry stays open, … |
| CHAT-2 | 5 | 21 | DIU | A reservation's chat is open from Requested until the Protection Window ends. |
| CHAT-3 | 5 | 8 | DIU | Every chat shows that payments and arrangements outside Homa aren't protected. |
| CHAT-4 | 5 | 6 | IU | Support can read a reservation's chat as evidence for a report. |
| CHAT-5 | 5 | 27 | DIU | A reservation's chat becomes read-only when its Protection Window ends, or when the reservation… |
| FIND-1 | 1 | 15 | DIU | A customer can find and reserve only providers that cover the city of their address and can be … |
| FIND-2 | 1 | 5 | IU | A provider's page shows its jobs, tools, hourly rate per helper, travel fee and acceptance poli… |
| HANDLE-1 | 2 | 12 | DIU | A provider can decline a Requested reservation. The customer is refunded in full. |
| HANDLE-2 | 4 | 14 | DIU | When a provider cancels a Reserved reservation, the customer is refunded in full. Provider canc… |
| HANDLE-3 | 3 | 24 | DIU | The provider marks the job Completed after the job end, with at least one after-photo. No custo… |
| HANDLE-4 | 3 | 26 | DIU | A job not yet marked Completed triggers reminders at the job end and 2 hours later. The payout … |
| HANDLE-5 | 6 | 2 | IU | Completion photos are evidence for reports. |
| JOB-1 | 3 | 2 | D | The provider sends the number of active helpers in the reservation, who arrive by the job start… |
| JOB-2 | 3 | 5 | DIU | The customer pays for the hours in the reservation, even if the team finishes early. |
| JOB-3 | 3 | 3 | IU | The customer is told when the job is Completed, with the after-photo. |
| OFFER-1 | 1 | 16 | DIU | A provider chooses its jobs, tools and cities from Homa's presets. |
| OFFER-2 | 1 | 7 | DIU | A provider sets one hourly rate per helper. |
| OFFER-3 | 1 | 5 | DIU | A provider can set one flat travel fee. |
| OFFER-4 | 1 | 30 | DIU | A provider sets its working days and hours, and can sync its external calendars. Synced events … |
| OFFER-5 | 1 | 10 | DIU | If calendar sync fails, Homa uses the last synced calendar and tells the provider. A clash it c… |
| OFFER-6 | 1 | 4 | DIU | A provider chooses one acceptance policy: Instant or Request (RES-14, RES-15). |
| OFFER-7 | 1 | 8 | DIU | A provider sets a minimum notice: by default 2 hours, and at least 1 hour for Instant or 2 hour… |
| OFFER-8 | 1 | 4 | DIU | A provider sets a buffer between jobs: by default 30 minutes. |
| OFFER-9 | 1 | 10 | DIU | A provider sets a minimum number of helpers and a minimum duration for its reservations: by def… |
| PAID-1 | 2 | 44 | DIU | The customer's payment is held from the moment the reservation is Requested. |
| PAID-2 | 3 | 49 | DIU | A job's payout is released when the job is Completed, the Protection Window has ended and every… |
| PAID-3 | 3 | 15 | DIU | Homa's platform fee is 15.5% of every payout to a provider, including fee payouts. |
| PAID-4 | 3 | 14 | DIU | Fees owed to the provider are paid out like a job's payout: when the reservation's Protection W… |
| PAID-5 | 3 | 11 | DU | Each money line is rounded once to the nearest sen, half up. |
| PAID-6 | 3 | 18 | DIU | A failed transfer is retried once. If it fails again, Support takes over. |
| RATE-1 | 7 | 26 | DIU | After a job is Completed, the customer and the provider can each rate Homa once for that reserv… |
| RATE-2 | 7 | 3 | IU | Homa ratings are seen only by Homa. |
| REPORT-1 | 6 | 14 | DIU | Reports can be made during the Protection Window. |
| REPORT-2 | 6 | 9 | DIU | Report categories: Provider No Show (customer), Customer No Show (provider), and Property Damag… |
| REPORT-3 | 6 | 3 | DU | A report has one category and a description. Media is optional. |
| REPORT-4 | 6 | 1 | D | Provider No Show: the team doesn't arrive by the job start, or leaves before the job end withou… |
| REPORT-5 | 6 | 10 | DU | Support confirms a Provider No Show from the customer's report, made after the job start. The p… |
| REPORT-6 | 6 | 6 | DIU | For a Provider No Show, the customer is refunded in full. It counts toward suspension (REPORT-1… |
| REPORT-7 | 6 | 7 | DIU | A Provider No Show reported in the Protection Window can be confirmed even after the job was ma… |
| REPORT-8 | 6 | 9 | DIU | Customer No Show: Support confirms it from the provider's report, made after the job start, wit… |
| REPORT-9 | 6 | 6 | DIU | Other reports are resolved by Support case by case. Homa doesn't pay for property damage; Suppo… |
| REPORT-10 | 6 | 21 | DIU | Support can suspend a provider after a confirmed Safety & Misconduct report, or after repeated … |
| REPORT-11 | 6 | 8 | DIU | When a provider is suspended, its reservations that haven't started are cancelled with a full r… |
| RES-1 | 2 | 33 | DIU | A customer registers with a name, a home address with its city and an arrival note, and agrees … |
| RES-2 | 2 | 9 | IU | A customer signs in through Google or Apple. One Google or Apple account holds one customer acc… |
| RES-3 | 2 | 18 | DIU | A reservation has at least one of the provider's jobs, a date, a start time, hours, helpers and… |
| RES-4 | 2 | 20 | DIU | The job time falls within the provider's working hours and free time (OFFER-4, OFFER-8). |
| RES-5 | 2 | 5 | DU | A reservation's Notice is at least the provider's minimum notice (OFFER-7). |
| RES-6 | 2 | 7 | DIU | A reservation lasts at least the provider's minimum duration (OFFER-9), in 15-minute steps. |
| RES-7 | 2 | 10 | DIU | Total = rate × hours × helpers + travel fee. |
| RES-8 | 2 | 21 | DIU | When the payment provider confirms payment, the reservation is Requested and the payment is hel… |
| RES-9 | 2 | 20 | DIU | A reservation keeps the provider's terms, Homa's values and the customer's address shown at che… |
| RES-10 | 2 | 20 | DIU | A provider has one reservation at a time. A Requested or Reserved reservation blocks the provid… |
| RES-11 | 2 | 13 | DIU | A customer can't have two Requested or Reserved reservations whose job times overlap. |
| RES-12 | 2 | 27 | DIU | When several customers pay for the same provider time, the first confirmed payment wins. Every … |
| RES-13 | 2 | 14 | DIU | When one checkout is paid twice, the first confirmed payment counts and the other is refunded i… |
| RES-14 | 2 | 7 | DIU | Instant: a reservation is Reserved as soon as it's Requested. |
| RES-15 | 2 | 18 | DIU | Request: a reservation is Reserved when the provider accepts it by the acceptance deadline. |
| RES-16 | 2 | 11 | DIU | The acceptance deadline is 24 hours after the request or 1 hour before the job start, whichever… |
| RES-17 | 2 | 19 | DIU | A request not accepted by its deadline expires, and the customer is refunded in full. |
| RES-18 | 2 | 6 | DIU | A customer chooses at least the provider's minimum helpers (OFFER-9) and no more than its activ… |
| SETUP-1 | 1 | 19 | DIU | Every provider is a Malaysian citizen or permanent resident, aged 18 or above, verified with th… |
| SETUP-2 | 1 | 20 | DIU | A provider can be reserved only when it has a verified payout account in the provider's own nam… |
| SETUP-3 | 1 | 6 | IU | The provider does everything in the app: chat, accepting, marking jobs Completed, reports and s… |
| SETUP-4 | 1 | 16 | DIU | Every provider and helper has a verified profile photo of their face. A new photo replaces the … |
| SETUP-5 | 1 | 6 | DIU | For each provider and helper, Homa stores their name, profile photo, verification result and My… |
| SETUP-6 | 1 | 21 | DIU | The identity number is used only to recognise a person and to check payout accounts. Customers … |
| SETUP-7 | 1 | 28 | DIU | A provider can change its payout account. Payouts wait until the new account is verified, and t… |
| SETUP-8 | 4 | 30 | DIU | A provider can't close its account while it has Requested or Reserved reservations. |
| SETUP-9 | 1 | 11 | DIU | A provider signs in through Google or Apple. One Google or Apple account can hold one customer … |
| TEAM-1 | 1 | 14 | DIU | The provider adds each helper in the provider app. The helper is verified there with their MyKa… |
| TEAM-2 | 1 | 5 | DIU | The provider can also work as a helper in their own team. |
| TEAM-3 | 1 | 7 | DIU | The provider can deactivate a helper and reactivate them. Only active helpers can be sent to jo… |
| TEAM-4 | 1 | 11 | DIU | The provider removes a helper who no longer works for the provider. A removed helper can only c… |

Layers: D domain or kernel, U use case, I infra or the running app, A architecture. A rule with no D is an access, read-model, notification or timing rule (section 4.1).
