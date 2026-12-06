# Where the build differs from the plan

The backend follows [`homa-mvp-backend-development-plan.md`](homa-mvp-backend-development-plan.md) and
[`homa-mvp-features.md`](homa-mvp-features.md). This page records every place the code goes beyond the plan, differs from
it, or doesn't yet do what it says, with the reason for each. If the plan changes to absorb an item, remove it from here. The [post-development audit](homa-mvp-post-development-audit.md) checks the whole build against the plan and the features, and lists every open finding.

Domain types the plan does not name, such as IDs, statuses and exceptions, are not repeated here. Each one is declared with
its reason in [`quality/plan-additions.json`](../quality/plan-additions.json) (62 entries), and `tools/plan_check.py`
fails on any domain type that is in neither the plan nor that file.

## 1. Business rules built beyond the plan

| What is built | Where | Why |
| --- | --- | --- |
| **G1: no cancelling after the job end.** Neither the customer nor the provider can cancel a Reserved reservation once its job end has passed. After the job end, the provider marks it Completed and problems go through a report. | `Reservation.requireCancellable` | The plan lists G1 as a proposal only. Without it, CHANGE-6 would refund a customer for a job that was already done, for example RM150 on Saturday at 15:00 for a 10:00 to 14:00 job. A report already covers a job that went wrong, so cancelling isn't needed there. |
| **G3: a Customer No Show only while Reserved.** Support cannot confirm a Customer No Show on a reservation the provider already marked Completed. | `Reservation.confirmCustomerNoShow`, test `aCustomerNoShowCannotBeConfirmedOnACompletedReservation` | The plan lists G3 as a proposal only. A provider who marked the job done has said the customer was there, so charging the customer a no-show fee as well would contradict that. A Provider No Show still counts after Completed, as REPORT-7 says. |
| **A suspension also stops a Reserved job whose end has passed but which isn't Completed yet.** | `Reservation.stopForSuspension` | REPORT-11 cancels and refunds every Requested or Reserved reservation of a suspended provider. A job that has ended but is not yet marked Completed is still Reserved, so it is stopped too. The alternative would be to let a suspended provider mark it Completed and be paid. |

| **A photo is a JPEG, PNG, WebP or HEIC image of at most 10 MB.** | `shared/media/S3Files` | The plan says photos are kept in S3 but not what a photo is. A limit on type and size is what stops the storage being used for other files. It is a technical limit of the storage, so it is not in a domain. |
| **A photo can be quoted only if it was uploaded for that reservation, chat, person or account.** | `ProviderCompleteJob`, `PartyFileReport`, `PartyAnswerReport`, `PartyPostMessage`, `CustomerRegister`, `PersonReplaceProfilePhoto` (throw `PhotoNotUploaded`) | Photos go straight to storage, so the app has only a key. Without the check, a key made up or taken from another reservation could be quoted as the after-photo that HANDLE-3 requires. A domain cannot ask whether a file exists, so the use case asks the `MediaStore` port. |

The provider's name is not an extra. A provider is an individual, not a business. Its name is the verified name of the
person who runs it, from the MyKad or MyPR check, as decision D4 says ("the provider's name and identity number are
there"). There is no separate business name. `V14__provider_without_name.sql` drops the column an earlier slice had added.

## 2. Use cases the plan does not name

| Use case (interface → implementation) | Why |
| --- | --- |
| `ReservationViewer` → `ViewReservation` | The customer and the provider each need to see one reservation and where it stands. The F4 journey quotes a cancellation from that screen, and RES-8 and RES-9 say what it shows. Without this use case, the app could list reservations but never show one. |
| `PrivacyNoticeReader` → `VisitorReadPrivacyNotice` | The plan requires a versioned notice in Bahasa Malaysia and English that is accepted with the Terms of Service. A person must be able to read it before signing in, so anyone can read it without signing in. |
| `CompletionPhotoReader` → `SupportReadCompletionPhotos` | The plan describes this but does not name it: "completion photos, read through Reservation's API in the console (HANDLE-5)". |
| `ProviderReviewer` → `SupportReviewProvider` | The plan describes this but does not name it. REPORT-10 says a suspension is "made with the provider's cancellations and confirmed no-shows shown", and this use case shows them. |
| `AfterPhotoUploader` → `ProviderRequestAfterPhotoUpload` (Reservation), `ReportPhotoUploader` → `PartyRequestReportPhotoUpload` (Support), `ChatPhotoUploader` → `PartyRequestChatPhotoUpload` (Chat), `ProfilePhotoUploader` → `CustomerRequestProfilePhotoUpload` (Customer) and `PersonRequestProfilePhotoUpload` (Provider) | The plan puts a `MediaStore` in `infra/persistent` but names no use case that gives a person a place to upload. A photo must go straight to S3 on a link the app signs. A photo sent through the app would pass through Lambda, which accepts at most 6 MB. Each use case is open only to the parties who may add a photo there, and the file is kept under that reservation, chat, person or account. |
| `PersonalDataExporter` → `SupportExport…Data` in Customer, Reservation, Chat, Support, Feedback and Payment | The plan names the port but not its implementations. The one export endpoint, `GET /support/customers/{id}/personal-data`, is in `app/` because it is the only place that sees every context. |
| `HomaRatingReader` → `StaffReadHomaRatings` | The plan names only the interface. |

Some classes in the `usecase` layers hold steps that two or more use cases of the same context share. They are not use
cases: they have no `port/in` interface and are never called from outside their context.

| Class | Shared step |
| --- | --- |
| `ReservationLookup`, `ChatLookup` | Find a reservation or a chat for the signed-in person, only if they are its customer or its provider. |
| `ReservationEnding` | Free both schedules, store the ending and announce the money outcome. |
| `ReservationNotices` | Decide who is told what when a reservation is requested or answered. |
| `PersonVerifier` | Turn a finished identity check into a verified person, recognising a person Homa already knows. |
| `SignedInProviders` | Find the provider the signed-in user is. |
| `ProviderAnnouncer` | Publish a provider's changed terms. |
| `TeamDepartures` | Start a person's 12-month identity retention once they are on no open team. |
| `PayoutTransfer` | Send a payout and record how it went (PAID-2, PAID-6). |
| `PhotoEvidence` | Read a request's optional photo and location into evidence. |

The rules these steps apply stay in the domain objects they call. They exist so that each step is written once instead of
in every use case that needs it.

## 3. Integration events

The 16 events and their publishers match the plan. Two things differ.

**Account fields.** Some events carry the Google or Apple account of a party, which the plan's event table does not list:

| Event | Field added | Why |
| --- | --- | --- |
| `CustomerProfileChangedIE` | `account` | Reservation and Chat must recognise the customer when they sign in, to start a checkout or a chat (RES-2, CHAT-1). |
| `CheckoutStartedIE` | `customerAccount` | Payment lets only the signed-in customer who started a checkout pay for it. |
| `ProviderTermsChangedIE` | `providerAccount` | Reservation and Chat must recognise the provider when they sign in, to accept, decline, cancel or reply (RES-15, HANDLE-1, CHAT-1). |
| `ReservationRequestedIE` | `customerAccount`, `providerAccount` | Support lets only the reservation's two parties file and answer its reports (REPORT-1, REPORT-5). |
| `ReservationCompletedIE` | `customerAccount`, `providerAccount` | Feedback must tell which side is rating Homa, and let each side rate once (RATE-1). |

These are opaque sign-in subjects, not personal details such as names or addresses. They let a context check who is
signed in without asking another context, which would break the rule that contexts never import each other.

**`ProviderSuspensionLiftedIE` is consumed by Provider only, not by Reservation.** When a suspension is lifted, Provider
publishes `ProviderTermsChangedIE` with the provider reservable again. Reservation already learns whether a provider is
reservable from that event, so a second handler would duplicate it.

## 4. Structure

| Difference | Why |
| --- | --- |
| **More shared modules than `shared/push`.** There is also `shared/outbox` (the outbox store, publisher and processed-message store), `shared/gateway` (HTTP calls to outside services, with one failure type), `shared/persistence` (retrying after a concurrent change, and row mapping) and `shared/security` (checking a Google or Apple sign-in token). | Each is used by two or more contexts' `infra`, and the plan's ArchUnit allowlist already lets `infra` import `shared`. Checking a sign-in token is the same for every context. Each context's own `infra/security` still decides what the signed-in account is in its own terms: a customer, a provider, a party or Support staff. No domain and no usecase imports `shared`, and ArchUnit checks this. |
| **One more shared module, `shared/media`**: `S3Files`, which issues upload and view links and checks and removes files. Each context that keeps photos has its own `MediaStore` port in `usecase/port/out` and its own `S3MediaStore` in `infra/persistent`, under its own prefix (`reservation/`, `report/`, `chat/`, `customer/`, `person/`). | The plan names the `MediaStore` but not where S3 itself is called. Five contexts need the same few S3 calls, and none may import another. Each adapter adds only the prefix and the rule for which key belongs to whom. |
| **The Feedback aggregate is `CompletedReservation`, which holds the `HomaRating`s.** | RATE-1 says one rating per party per Completed reservation. Only an object that knows the Completed reservation and both of its parties can enforce "one per party", so it is the aggregate root and each `HomaRating` sits inside it. Declared in `plan-additions.json`. |
| **Provider status is not an Onboarding, Live or Closed field.** `Provider` has `closed` and `suspended` flags, and `reservable()` works out "Live" from the facts. | Whether a provider can be reserved follows from facts the provider already holds: a payout account that is verified and in the provider's own name, at least one active helper, not suspended and not closed (SETUP-2, REPORT-10). A stored Live status could disagree with those facts. Working it out from them keeps a single source of truth. |

## 5. Infrastructure and delivery

| Difference | Why |
| --- | --- |
| **No `deploy/aws`.** The app runs as one Spring Boot deployable. Lambda, API Gateway, RDS and EventBridge are not set up. | No slice in the build table produces deployment code. Every slice's exit check runs against the app and a Postgres in Testcontainers. Moving to AWS changes only `app/` and `deploy/`, as the plan says. |
| **Scheduled work runs on Spring `@Scheduled` for now. EventBridge is still needed and is not built.** | Each schedule is an `infra/transport/messaging` class that calls an ordinary use case port, as the plan requires. On AWS, an EventBridge rule replaces the timer and the port stays the same. The timers only run while the process stays up, so they cannot stand in for EventBridge on Lambda. |
| **Payment, identity and calendar are reached through a vendor-neutral HTTP gateway contract, not Stripe Connect, Kenal or Persona, or Google Calendar or Outlook directly.** The plan names the vendors. The adapters exist in `infra/transport/client` (`PaymentGatewayClient`, `IdentityVerificationClient`, `CalendarGatewayClient`) but speak a small JSON contract defined in this repository. | No vendor was chosen in the work so far, and each port needed a defined contract to be built and tested ("the vendors are not chosen yet" in the config). The contract has not been checked against a real vendor's API. A vendor needs a thin gateway service in front of it, or a new adapter behind the same port. |
| **Photos are read through short-lived links, so what the API returns for a photo is a link, not a key.** After-photos, report and answer photos, chat photos and the photos in a data export come back as links that work for 15 minutes. Upload links work for 10 minutes. | A key alone cannot be opened, and a link that never expired would be a permanent address for a customer's home or a person's face. |
| **S3 is stood in for by S3Mock (`adobe/s3mock`) in a Testcontainer.** The AWS SDK for Java v2 is a new dependency, with only the `url-connection-client` HTTP client. | S3Mock lets the tests upload through a real signed link and read the file back. It does not check signatures, so the refusal of a file whose size differs from the one asked for is shown by the signed headers in `S3FilesTest`, not end to end. The other HTTP clients are excluded to keep the cold start short. |
| **Outside services are faked in tests by `StubGateway`, a small local HTTP server, not WireMock.** | WireMock is not in the offline Maven repository the build runs from. `StubGateway` does what the tests need: it answers each path as the test says and records what it was sent, over real HTTP. |

## 6. Plan tests built at a different layer

Each of the plan's 200 tests exists under its exact name (`tools/plan_tests.py`). Eleven of them run at a different layer
than the plan's L column says:

| Test | Plan → built | Why |
| --- | --- | --- |
| `oneSignInHoldsOneProvider`, `oneSignInHoldsOneCustomer` | D → U | Uniqueness across all providers or all customers can't be checked inside one aggregate. It needs the repository, so the use case checks it. |
| `providerCannotStartAChat`, `providerCanReplyToAnEnquiry` | D → U | `Chat.enquiry` takes only a `CustomerId`, so the domain cannot be asked to let a provider start a chat. The refusal happens when the use case finds that the signed-in account is not a registered customer. A reply is the same: the use case works out that the account is the provider before the chat takes the message. `ChatTest` proves each side's own rules at D. |
| `ratingBeforeCompletionIsRefused` | D → U | Feedback has no aggregate for a reservation until `ReservationCompletedIE` arrives, so the refusal is "not found" in the use case. |
| `reservationDataIsAnonymisedTwelveMonthsAfterTheProtectionWindow`, `anonymiserSkipsAReservationWithAnOpenReport` | U → D | The 12-month rule and the open-report hold are enforced by `Reservation.anonymise`, and the plan says a rule is proven at D, in the aggregate that enforces it. The use case is tested separately. |
| `privacyNoticeExistsInMalayAndEnglish` | U → D | The notice is a domain value, `PrivacyNotice`, which refuses to exist without both languages and a version. |
| `customerDeletionKeepsPaymentRecords` | U → I | Deletion reaches every context through `CustomerDataErasedIE`. Only the running app shows that Payment's records stay while the others are cleared. |
| `eventIsWrittenInTheSameTransactionAsTheChange` | I (as planned), in `shared/outbox` | It runs against Postgres in Testcontainers, as the plan says. It lives with the shared outbox code rather than one context's `infra/event`. |
| `coldStartIsWithinBudget` | A → I | A start-up time can only be measured by starting the app. |

## 6a. Decisions that change or settle the plan

Taken by the product owner after the audit (6 December 2026).

| Decision | Plan says | Now |
| --- | --- | --- |
| Identity verification vendor | Kenal or Persona | **Innov8tif** |
| External calendars | "Calendar providers", not named | **Google Calendar only** |
| Infrastructure as code | `deploy/aws`, tool not named | **AWS SAM / CloudFormation** |
| How EventBridge reaches the app | "EventBridge schedules for the scheduled ports" | A **second Lambda function from the same jar** runs the named job; only EventBridge can invoke it |
| G4: a failed refund to a customer | Proposal: one retry, then Support | **Decided**: retried once, then Support releases it manually |
| Personal data export for providers and helpers | One export per context that holds personal data | Decided: it **includes the actual identity number**, and each export is audited |
| Consent version for providers and helpers | A versioned notice accepted with the terms | **Accepted as it is**: the time of agreement is kept, not the version |

## 7. What the plan says that is not built yet

| Gap | Effect | Why it is still open |
| --- | --- | --- |
| **The face photo from the identity check is not copied into Homa's storage.** A person's first photo is `facePhotoKey` from the verification service, which refers to a file the vendor holds. | Retention and the identity purge delete a person's photo file in S3, but a photo that has not been replaced is not in S3, so there is nothing to delete there. | The photo has to be read from the vendor's own storage, so it belongs with the real Innov8tif adapter. The face-match call also sends the key, not the image, until that adapter reads the image from S3. |
| **A provider's or helper's privacy consent is stored as a time with no version.** `Person.privacyNoticeAgreedAt` records when they agreed. | It doesn't say which notice version they agreed to. A customer's agreement does name its version. | The identity verification service reports only "agreed" or "not agreed". Recording the version needs that service to say which notice it showed. |
| **EventBridge schedules.** | Scheduled work (expiry, reminders, calendar sync, payout release, transfer retry, anonymiser, purge) runs on in-app Spring timers, which a Lambda deployment would not run. | The plan wants EventBridge rules calling the same use case ports. It belongs with the `deploy/aws` work, which no slice covers yet. |
| **Providers' and helpers' personal data cannot be exported.** | The Provider context holds their name, encrypted identity number and face photo, but has no `PersonalDataExporter`, and the export endpoint is `/support/customers/{id}/personal-data` only. | The plan says each context that holds personal data gets one, but its only test is for a customer, and slice 7 was built to that test. |
| **G2** (a provider with fewer active helpers than its own minimum). | Not handled: such a provider is listed but no checkout can pass RES-18. | The plan lists it as a proposal for the features page to decide. Unlike G1 and G3, the right behaviour isn't clear yet. |
| **G4** (a failed refund to a customer). | Partly handled: a failed refund rolls back and the outbox relay retries it every minute, for as long as it fails. There is no limit and no hand-off to Support, and no test fails a refund end to end. | The plan proposes one retry, then Support, and asks the features page to decide. |

Nothing in the plan's "Not in the MVP" list is built.
