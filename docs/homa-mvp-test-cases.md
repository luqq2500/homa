# Homa MVP Test Cases: Domain and Use Case

**Status:** Draft for founder confirmation · 6 December 2026
**Built on:** [Homa MVP Features v1.0](homa-mvp-features.md) · **Plan:** [homa-mvp-development-plan.md](homa-mvp-development-plan.md)

These are the intent-focused tests for the **domain** and **usecase** layers of every bounded context. Each test states one business intent, in the ubiquitous language, and checks the outcome, not how the code gets there.

## How to read and write these tests

- **Method names** are camelCase and read as a sentence: `reservationExpiresWhenProviderDoesNotRespond`.
- **Tags:** every test carries `@Tag("<RULE-ID>")` for each rule it proves. The build fails if any of the 87 rule IDs has no tagged test. Tests that guard a plan interpretation (I1–I8) or a confirm item (C1–C18) carry that tag too, for example `@Tag("C4")`.
- **Example setup** (Features page) unless a test says otherwise: homeowner **Aisyah**, address in **Salak Tinggi**. Provider **Kemas Home** is run by owner **Azman** and covers Salak Tinggi, Cyberjaya and Putrajaya. Helpers are **Siti** and **Nurul**. Rate is **RM25** per helper per hour, travel **RM20**, policy **Request**, 2 h notice, 30 min buffer, minimum 1 helper and 1 hour. Working hours are Mon–Sat 08:00–18:00. The **standard reservation** is Saturday 10:00–14:00 with 2 helpers, requested Monday 20:00. Total **RM220**, Base **RM50**, deadline **Tuesday 20:00**, free cancellation until **Friday 10:00**, Protection Window **Saturday 10:00 → Sunday 14:00**.
- **Fixtures:** shared builders per context (`aProvider()`, `kemasHome()`, `aisyah()`, `standardReservation()`, `atMonday2000()`), in `src/test/java/com/homa/<context>/fixtures`. No inline magic numbers beyond the example setup.
- **Domain tests** use no framework and no mocks: they build objects, call behaviour with an explicit `now`, and assert state, returned values and raised domain exceptions.
- **Use-case tests** use in-memory fakes of every `port/out` (repository, IE publisher, clock, vendor clients), never Mockito on domain objects. They check the response DTO, what was saved, which integration events were published and which exception was raised.
- "→ refused" means a domain exception named for the broken rule is raised and nothing changes.

---

## kernel

| Test | Rule | Intent |
| --- | --- | --- |
| `moneyIsCountedInWholeSen` | PAID-5 | RM220.00 is 22,000 sen; equality is by value |
| `moneyAddsAndSubtractsExactly` | RES-7 | RM200 + RM20 = RM220; RM220 − RM50 = RM170 |
| `moneyNeverGoesBelowZero` | — | RM50 − RM70 → refused |
| `moneyTimesFractionRoundsOnceHalfUpToTheSen` | PAID-5 | RM51.25 × 0.155 = 7.94375 → RM7.94; RM0.10 × 0.05 = 0.005 → RM0.01 |
| `moneyTimesQuarterHoursIsExact` | RES-6, RES-7 | RM25 × 1.25 h = RM31.25 |
| `timeIntervalNeedsEndAfterStart` | — | 14:00–10:00 → refused; 10:00–10:00 → refused |
| `intervalsThatOnlyTouchDoNotOverlap` | RES-10 | 08:00–10:00 and 10:00–12:00 don't overlap |
| `intervalsThatShareAMinuteOverlap` | RES-10 | 08:00–10:01 and 10:00–12:00 overlap |
| `extendingAnIntervalAddsTheBufferToItsEnd` | RES-10 | 10:00–14:00 extended by 30 min is 10:00–14:30 |

---

## homeowner

### Domain: `Homeowner`, `Address`, `ArrivalNote`

| Test | Rule | Intent |
| --- | --- | --- |
| `homeownerRegistersWithNameAddressAndArrivalNote` | RES-1 | Aisyah, Salak Tinggi address, "Guardhouse: say unit B-12-3", terms accepted → registered |
| `registrationNeedsTermsOfServiceAccepted` | RES-1 | Terms not accepted → refused |
| `registrationNeedsAName` | RES-1 | Blank name → refused |
| `addressMustIncludeACity` | RES-1 | Address without a city → refused |
| `addressCityMustBeAHomaPresetCity` | RES-1, OFFER-1 | City "Atlantis" → refused; "Salak Tinggi" accepted |
| `registrationNeedsAnArrivalNote` | RES-1 | Blank arrival note → refused |
| `profilePhotoIsOptional` | RES-1 | Registered without photo; adding one later is accepted |
| `homeownerHoldsNoPhoneNumberOrIdentityNumber` | RES-1 | A registered homeowner's profile exposes only name, address, arrival note and optional photo |
| `homeownerUpdatesAddressWithTheSameChecks` | RES-1, C9 | New Cyberjaya address accepted; address without city → refused |

### Use cases

| Use case | Test | Rule | Intent |
| --- | --- | --- | --- |
| `HomeownerRegister` | `signedInPersonBecomesHomeowner` | RES-1, RES-2 | Google sign-in `sub` + valid profile → homeowner saved for that sign-in; response has the profile |
| | `oneSignInHoldsOneHomeownerAccount` | RES-2 | Second registration with the same `sub` → refused (`HomeownerAlreadyRegistered`), first account unchanged |
| | `appleSignInRegistersTheSameWay` | RES-2 | Apple `sub` registers as its own homeowner |
| | `registrationPublishesTheProfileForReservations` | RES-3 | `HomeownerProfileIE` published with city and arrival note |
| | `invalidProfileSavesNothing` | RES-1 | Missing arrival note → refused, nothing saved, no event |
| `HomeownerViewProfile` | `homeownerSeesOwnProfileOnly` | RES-1 | Returns Aisyah's profile for her `sub`; another `sub` without registration → `HomeownerNotRegistered` |
| `HomeownerUpdateProfile` | `updatedAddressIsPublished` | C9, RES-3 | New address saved and `HomeownerProfileIE` published |
| | `updatedAddressLeavesExistingReservationsAlone` | RES-9 | Reservation context replica updates; reservation made before keeps old address (see reservation tests) |
| `SupportExportHomeownerData` | `exportHoldsEveryPersonalFieldWeKeep` | Compliance | Export contains name, address, arrival note, photo ref and reservation ids |
| | `onlySupportCanExport` | Compliance | Non-Support actor → `NotAuthorised` |
| `SupportDeleteHomeowner` | `deletionRemovesProfileAndPublishes` | Compliance | Profile anonymised, `HomeownerDeletedIE` published |
| | `deletionWaitsWhileReservationsAreOpen` | C17 | Aisyah has a Reserved reservation → refused with the reservation ids |

---

## provider

### Domain: identity and people

| Test | Rule | Intent |
| --- | --- | --- |
| `ownerVerifiedWithMyKadPasses` | SETUP-1 | Passed check, MyKad, age 34 → owner verified |
| `ownerVerifiedWithMyPrPasses` | SETUP-1 | Passed check, MyPR → owner verified |
| `ownerWithOtherDocumentIsRefused` | SETUP-1 | Passport → verification fails |
| `ownerMustBeEighteenOnTheDayOfVerification` | SETUP-1 | 18th birthday today → passes; birthday tomorrow → fails |
| `failedIdentityCheckLeavesOwnerUnverified` | SETUP-1 | Vendor result "failed" → owner unverified, provider not reservable |
| `providerHasExactlyOneOwner` | SETUP-1 | A provider is created with its owner; there's no operation that adds or swaps an owner |
| `verificationKeepsOnlyNamePhotoResultAndNumber` | SETUP-5 | Recorded person = name, photo, "passed, 4 December", MyKad number; nothing else |
| `identityNumberIsNotPartOfAnyPublicProfile` | SETUP-6 | Owner and helper public profiles contain name and photo, never the number |
| `identityNumberRecognisesAPerson` | SETUP-6, TEAM-4 | Two people with the same number are the same person; a re-added removed helper matches her old number |
| `identityRevealIsRecordedWithAgentCaseAndTime` | SETUP-6 | Reveal by Support agent for case R-12 at 11:00 → returns number and an `IdentityReveal` record |

### Domain: profile photo

| Test | Rule | Intent |
| --- | --- | --- |
| `everyPersonHasAVerifiedFacePhoto` | SETUP-4 | Siti becomes active only with the photo from her verification |
| `newPhotoWaitsUntilVerified` | SETUP-4 | Azman uploads a new photo → public photo is still the old one, new one pending |
| `verifiedNewPhotoReplacesTheOld` | SETUP-4 | Pending photo verified → becomes the public photo |
| `rejectedNewPhotoKeepsTheOld` | SETUP-4 | Pending photo rejected → old photo stays, pending cleared |

### Domain: payout account and being reservable

| Test | Rule | Intent |
| --- | --- | --- |
| `payoutAccountMustBeInTheOwnersName` | SETUP-2 | Account holder "Azman bin Ali" = verified owner name → verified; "Kemas Enterprise" → rejected |
| `providerIsReservableWithVerifiedPayoutAccountAndOneActiveHelper` | SETUP-2 | Verified account + Siti active + offering set → reservable |
| `providerWithoutVerifiedPayoutAccountIsNotReservable` | SETUP-2 | Account pending → not reservable |
| `providerWithoutActiveHelperIsNotReservable` | SETUP-2 | Siti still checking → not reservable |
| `providerWithoutOfferingIsNotLive` | I3 | Verified account + Siti active, no offering → not reservable |
| `changingPayoutAccountUnverifiesItUntilChecked` | SETUP-7 | New bank Thursday → account pending; payouts flagged to wait |
| `changingPayoutAccountKeepsProviderReservable` | SETUP-7 | Reservations still possible while the new account is checked (only payouts wait) |
| `suspendedProviderIsNotReservable` | REPORT-10 | Suspended → not reservable; lifted → reservable again |
| `closedProviderIsNotReservable` | SETUP-8 | Closed → not reservable |
| `providerCannotCloseWithOpenReservations` | SETUP-8 | One Reserved reservation → close refused; zero → closed |

### Domain: team

| Test | Rule | Intent |
| --- | --- | --- |
| `addedHelperIsCheckingUntilVerified` | TEAM-1 | Azman adds Siti → Siti checking, not active |
| `helperBecomesActiveWhenHerCheckPasses` | TEAM-1 | Passed MyKad check with her own consent → active |
| `helperUnderEighteenIsNotActivated` | TEAM-1 | Age 17 → check failed |
| `helperWithMyPrIsAccepted` | TEAM-1 | MyPR → active |
| `helperMustGiveHerOwnPrivacyConsent` | TEAM-1 | Passed check without consent flag → not activated |
| `ownerCanJoinOwnTeamAsHelper` | TEAM-2, I4 | Azman joins → counted as an active helper without a second check |
| `deactivatedHelperIsNotActive` | TEAM-3 | Nurul deactivated → active helpers 1 |
| `reactivatedHelperIsActiveAgain` | TEAM-3 | Nurul reactivated → active helpers 2 |
| `removedHelperCannotBeReactivated` | TEAM-4 | Nurul removed → reactivate refused |
| `removedHelperReturnsOnlyByANewCheck` | TEAM-4 | Nurul added again → checking, needs a new passed check |
| `helperCannotBeDeactivatedBelowMinimumHelpers` | TEAM-5 | Minimum 2, two active → deactivating Nurul refused |
| `helperCannotBeRemovedBelowMinimumHelpers` | TEAM-5 | Minimum 2, two active → removing Nurul refused |
| `lastActiveHelperCannotBeDeactivated` | TEAM-5, SETUP-2 | Minimum 1, only Siti active → refused |
| `helperCanBeDeactivatedWhenMinimumStillMet` | TEAM-5 | Minimum 1, two active → deactivating Nurul accepted |

### Domain: offering and reservation settings

| Test | Rule | Intent |
| --- | --- | --- |
| `offeringUsesOnlyHomaPresets` | OFFER-1 | Kitchen cleaning, laundry folding, bathroom cleaning; Salak Tinggi, Cyberjaya, Putrajaya → accepted; unknown job → refused |
| `offeringNeedsAtLeastOneJobAndOneCity` | OFFER-1, RES-3 | No job or no city → refused |
| `providerSetsOneHourlyRatePerHelper` | OFFER-2 | RM25 → a 2-hour 2-helper job is RM100 before travel |
| `hourlyRateMustBeAboveZero` | OFFER-2 | RM0 → refused |
| `travelFeeIsOneFlatAmountAndMayBeZero` | OFFER-3 | RM20 accepted; RM0 accepted |
| `workingHoursAreSetPerWeekday` | OFFER-4 | Mon–Sat 08:00–18:00, Sunday off |
| `workingHoursNeedStartBeforeEnd` | OFFER-4 | Saturday 18:00–08:00 → refused |
| `providerChoosesInstantOrRequest` | OFFER-6 | Request chosen; Instant chosen |
| `minimumNoticeDefaultsToTwoHours` | OFFER-7 | New provider → 2 h |
| `instantProviderMaySetNoticeDownToOneHour` | OFFER-7 | Instant + 1 h → accepted; Instant + 45 min → refused |
| `requestProviderNeedsAtLeastTwoHoursNotice` | OFFER-7 | Request + 1 h → refused |
| `switchingToRequestWithOneHourNoticeIsRefused` | OFFER-7 | Instant with 1 h switches to Request → refused until notice ≥ 2 h |
| `bufferDefaultsToThirtyMinutes` | OFFER-8 | New provider → 30 min |
| `minimumHelpersAndDurationDefaultToOneAndOneHour` | OFFER-9 | New provider → 1 helper, 1 h |
| `minimumDurationIsNeverBelowOneHour` | OFFER-9 | 45 min → refused |
| `minimumDurationMovesInQuarterHours` | OFFER-9, RES-6 | 3 h accepted; 1 h 10 min → refused |
| `minimumHelpersCannotExceedActiveHelpers` | OFFER-10 | Siti and Nurul active → minimum 2 accepted, 3 refused |

### Domain: calendar

| Test | Rule | Intent |
| --- | --- | --- |
| `syncedEventsBecomeBusyTimes` | OFFER-4 | Tuesday 14:00–16:00 event → busy interval published |
| `failedSyncKeepsTheLastSyncedBusyTimes` | OFFER-5 | Sync fails → busy times stay as last synced; failure recorded for the owner |
| `successfulSyncReplacesBusyTimes` | OFFER-4 | Cancelled event disappears on next sync |

### Use cases

| Use case | Test | Rule | Intent |
| --- | --- | --- | --- |
| `OwnerOpenProvider` | `signedInPersonOpensAProvider` | SETUP-9 | Azman's `sub` → provider saved with an unverified owner |
| | `oneSignInHoldsOneProvider` | SETUP-9 | Second provider for the same `sub` → refused |
| | `sameSignInMayAlsoBeAHomeowner` | SETUP-9 | `sub` already a homeowner → provider still opened |
| `OwnerViewOnboarding` | `checklistShowsStepsLeft` | SETUP-2, F8 | New provider → owner check, payout account, helper, offering, working hours left |
| | `checklistShowsLiveWhenReservable` | SETUP-2 | All steps done → "live" |
| `OwnerStartIdentityCheck` | `ownerGetsAVendorSessionForHerOwnCheck` | SETUP-1 | Returns the vendor session; person marked checking |
| `OwnerAddHelper` | `helperIsAddedAndCheckStartsOnOwnersPhone` | TEAM-1 | Siti saved checking; vendor session returned for Azman's phone |
| `HandleIdentityCheckResult` | `passedOwnerCheckVerifiesOwner` | SETUP-1 | Webhook passed → owner verified; onboarding advances |
| | `underageOrWrongDocumentFails` | SETUP-1, TEAM-1 | Age 17 or passport → failed; reason stored |
| | `resultStoresNoDocumentImages` | SETUP-5 | Saved record has name, photo ref, result, number only, even if the vendor payload has image URLs |
| | `helperWithoutOwnConsentIsNotActivated` | TEAM-1 | Consent flag missing → helper failed |
| | `helperActivationPublishesNewTerms` | SETUP-2, RES-18 | Siti active → `ProviderTermsPublishedIE` with active helpers 1 and reservable true |
| | `duplicateWebhookChangesNothing` | — | Same vendor event twice → second ignored |
| | `ownerCanOwnOnlyOneOpenProvider` | C16 | Passed check with a MyKad that already owns an open provider → refused |
| `OwnerJoinTeamAsHelper` | `ownerJoinsAndActiveCountRises` | TEAM-2 | Active helpers 2 → 3; terms published |
| `OwnerDeactivateHelper` | `deactivationPublishesFewerHelpers` | TEAM-3, RES-18 | Nurul off → terms published with active helpers 1 |
| | `deactivationBelowMinimumIsRefused` | TEAM-5 | Minimum 2 → refused, nothing published |
| `OwnerReactivateHelper` | `reactivationPublishesMoreHelpers` | TEAM-3 | Nurul back → active helpers 2 |
| `OwnerRemoveHelper` | `removedHelperIsGoneFromTheTeam` | TEAM-4 | Nurul removed, removal date kept for retention |
| | `removalBelowMinimumIsRefused` | TEAM-5 | Minimum 2 → refused |
| `OwnerReplaceProfilePhoto` | `newPhotoIsSentForVerificationAndOldStays` | SETUP-4 | Public profile unchanged until vendor verifies |
| `OwnerSetPayoutAccount` | `newAccountStartsVerification` | SETUP-2 | Account saved pending; verifier called |
| | `changingAccountTellsOwnerAndPausesPayouts` | SETUP-7 | `PayoutAccountChangedIE(verified=false)` published |
| `HandlePayoutAccountVerification` | `verifiedAccountInOwnersNameIsAccepted` | SETUP-2, SETUP-7 | `PayoutAccountChangedIE(verified=true)`; terms published reservable |
| | `accountInAnotherNameIsRejected` | SETUP-2 | Rejected; owner told why |
| `OwnerSetOffering` | `offeringIsSavedAndPublished` | OFFER-1–3, FIND-2 | Terms published with jobs, tools, cities, RM25, RM20 |
| | `nonPresetJobIsRefused` | OFFER-1 | Refused, nothing published |
| | `newRateDoesNotTouchExistingReservations` | RES-9 | Published terms change; reservation tests prove old ones keep RM25 |
| `OwnerSetReservationSettings` | `settingsAreSavedAndPublished` | OFFER-6–9 | Request, 2 h, 30 min, 1 helper, 1 h published |
| | `minimumHelpersAboveActiveIsRefused` | OFFER-10 | Minimum 3 with 2 active → refused |
| `OwnerSetWorkingHours` | `workingHoursArePublished` | OFFER-4 | Mon–Sat 08:00–18:00 published |
| `OwnerConnectCalendar` | `connectingCalendarStartsFirstSync` | OFFER-4 | Connection saved; busy times published |
| `SyncProviderCalendars` | `everyConnectedCalendarIsSynced` | OFFER-4 | Two providers → two `ProviderBusyTimesSyncedIE` |
| | `failedSyncTellsOwnerAndKeepsLastBusyTimes` | OFFER-5 | Reader error → `CalendarSyncFailedIE`; no busy-times event |
| | `oneFailureDoesNotStopTheOthers` | OFFER-5 | Provider A fails, B syncs |
| `OwnerCloseProvider` | `providerClosesWithNoOpenReservations` | SETUP-8 | Closed; terms published not reservable |
| | `closingWithOpenReservationsIsRefused` | SETUP-8 | Aisyah's Saturday reservation open → refused with its id |
| `HandleReservationRequested` / `HandleReservationEnded` | `openReservationCountFollowsReservations` | SETUP-8 | Requested +1; Withdrawn, Declined, Expired, Cancelled, Completed −1 |
| `SupportRevealIdentityNumber` | `supportSeesNumberAndRevealIsRecorded` | SETUP-6 | Number returned; audit row with agent, case and time saved before returning |
| | `nonSupportCannotReveal` | SETUP-6 | Owner or homeowner → `NotAuthorised`, no audit row |
| `HandleProviderSuspended` | `suspendedProviderIsUnpublished` | REPORT-10 | Terms published reservable false |
| `HandleProviderSuspensionLifted` | `liftedProviderIsReservableAgain` | REPORT-10 | Terms published reservable true |
| `RetireLeftIdentityData` | `identityDataIsDeletedTwelveMonthsAfterRemoval` | Compliance | Nurul removed 13 months ago → name, photo, number erased; 11 months → kept |
| | `identityDataStaysWhileACaseIsOpen` | Compliance | Open report naming the provider → kept |

---

## reservation

### Domain: finding providers (`ProviderTerms`, `ProviderSearch`)

| Test | Rule | Intent |
| --- | --- | --- |
| `providerIsShownInCitiesItCovers` | FIND-1 | Salak Tinggi → Kemas Home shown; Shah Alam → not shown |
| `unreservableProviderIsNeverShown` | FIND-1, SETUP-2 | Kemas Home with reservable false → not shown in Salak Tinggi |
| `searchNeedsACity` | FIND-1 | No city → refused |
| `providerIsShownOnlyWhenItOffersEveryChosenJob` | FIND-3 | Kitchen + laundry → Kemas Home shown; laundry-only provider not shown |
| `noJobFilterShowsEveryCoveringProvider` | FIND-3 | No jobs chosen → both shown |
| `timeFilterHidesProvidersBusyAtThatTime` | FIND-4, RES-4 | Saturday 10:00, 4 h, 2 helpers: provider with a job until 11:00 hidden; Kemas Home shown |
| `timeFilterRespectsNotice` | FIND-4, RES-5 | Saturday 07:00 searching 08:30 → Kemas Home (2 h notice) hidden |
| `timeFilterRespectsMinimumDuration` | FIND-4, RES-6 | 2 h search → deep-clean provider (3 h minimum) hidden |
| `timeFilterRespectsHelperLimits` | FIND-4, RES-18 | 3 helpers → Kemas Home (2 active) hidden; deep-clean provider (min 2) hidden for 1 helper |
| `providerPageShowsJobsToolsRateTravelAndPolicy` | FIND-2 | View has kitchen cleaning…, tools, "RM25 per helper per hour", RM20, Request |

### Domain: availability (`AvailabilityPolicy`)

| Test | Rule | Intent |
| --- | --- | --- |
| `jobTimeMustFitWorkingHours` | RES-4 | Saturday 15:00 for 4 h (ends 19:00) → refused; 14:00 for 4 h → fits |
| `jobCannotStartOnADayOff` | RES-4 | Sunday 10:00 → refused |
| `jobStartsNoEarlierThanBufferAfterAnotherReservation` | RES-4, RES-10 | Job elsewhere 08:00–10:00 → 10:00 refused; 10:30 earliest |
| `jobMustLeaveBufferBeforeTheNextReservation` | RES-10 | Reservation at 14:00 → 10:00–13:45 refused; 10:00–13:30 fits |
| `syncedBusyTimeBlocksJobTime` | OFFER-4 | Tuesday 14:00–16:00 busy → Tuesday 13:00 for 2 h refused |
| `noticeMustMeetTheProvidersMinimum` | RES-5 | Now Saturday 07:00, 2 h → 09:00 fits, 08:45 refused |
| `durationMustMeetTheProvidersMinimum` | RES-6 | Minimum 1 h → 45 min refused |
| `durationMovesInQuarterHours` | RES-6 | 1 h 15 min fits; 1 h 10 min refused |
| `helpersMustBeAtLeastTheMinimum` | RES-18 | Minimum 2 → 1 helper refused |
| `helpersCannotExceedActiveHelpers` | RES-18 | 2 active → 3 helpers refused; 2 fits |
| `startTimesAreOfferedEveryQuarterHour` | C5 | Saturday 4 h, 2 helpers → 08:00, 08:15 … 14:00 |
| `onlyFittingStartTimesAreOffered` | RES-4–6 | Job 08:00–10:00 elsewhere → first offered start is 10:30 |
| `reservationsAreOfferedUpToTheHorizon` | C6 | Day 61 ahead → no start times |

### Domain: checkout and price (`Checkout`, `Quote`)

| Test | Rule | Intent |
| --- | --- | --- |
| `checkoutNeedsAtLeastOneOfTheProvidersJobs` | RES-3 | No jobs → refused; window cleaning (not offered) → refused |
| `checkoutAddressMustBeInACoveredCity` | RES-3 | Salak Tinggi accepted; sister's Shah Alam address → refused |
| `checkoutNeedsDateStartHoursAndHelpers` | RES-3 | Any missing → refused |
| `checkoutAppliesEveryAvailabilityRule` | RES-4–6, RES-18 | Each violation above → refused at checkout |
| `checkoutOnUnreservableProviderIsRefused` | SETUP-2 | Reservable false → refused |
| `totalIsRateTimesHoursTimesHelpersPlusTravel` | RES-7 | 25 × 4 × 2 + 20 = RM220; Hours Fee RM200 |
| `totalForQuarterHoursIsExact` | RES-7, PAID-5 | 1 h 15 min, 1 helper → RM51.25 |
| `baseCancellationFeeIsRateTimesHelpersForOneHour` | Definitions | 25 × 2 × 1 = RM50 |
| `checkoutKeepsTheTermsShownAtCheckout` | RES-9, P3 | Started 19:58 at RM25; rate changes to RM30 at 19:59 → checkout still RM220 |
| `checkoutKeepsTheAddressShownAtCheckout` | RES-9 | Address changes after checkout → checkout keeps the old one |
| `checkoutKeepsHomaValuesShownAtCheckout` | RES-9, P3 | Free-cancellation period and fee rules travel with the checkout |
| `checkoutCanBePaidForFifteenMinutes` | C3 | Paid at +14 min → accepted; +16 min → expired |
| `firstConfirmedPaymentPaysTheCheckout` | RES-13 | Card retry confirms 20:04 → checkout paid by it |
| `secondConfirmedPaymentIsRejected` | RES-13 | Bank payment confirms 20:06 → rejected as "already paid" |

### Domain: slot claim (`SlotClaim`)

| Test | Rule | Intent |
| --- | --- | --- |
| `paidCheckoutClaimsAFreeSlot` | RES-8, RES-10 | No other reservations → claimed |
| `laterPaymentForTheSameSlotLoses` | RES-12 | Aisyah's claim at 20:01 holds; Mei's at 20:02 → rejected "slot taken" |
| `claimBlocksJobTimePlusBuffer` | RES-10 | Aisyah holds 10:00–14:30; a 14:15 claim loses; 14:30 claim wins |
| `providerHoldsOneReservationAtATimeWhateverTheTeamSize` | RES-10, I1 | Two 1-helper claims at 10:00 with 2 active helpers → second loses |
| `declinedOrExpiredReservationFreesTheSlot` | RES-10 | Aisyah's declined → Mei's claim for 10:00 wins |
| `withdrawnOrCancelledReservationFreesTheSlot` | RES-10 | Withdrawn → slot free |
| `homeownerCannotHoldTwoOverlappingReservations` | RES-11 | Aisyah holds Saturday 10:00–14:00 → another provider at 12:00 → rejected |
| `homeownerMayHoldReservationsThatDoNotOverlap` | RES-11 | Saturday 15:00 elsewhere → claimed |
| `busyTimeSyncedAfterCheckoutDoesNotBlockThePayment` | OFFER-5, I8 | New busy event after checkout → claim still wins; clash is the provider's to decline |

### Domain: reservation lifecycle (`Reservation`)

| Test | Rule | Intent |
| --- | --- | --- |
| `confirmedPaymentMakesReservationRequested` | RES-8, PAID-1 | Paid Monday 20:00 → Requested, payment held |
| `instantReservationIsReservedWhenRequested` | RES-14 | Instant provider → Reserved immediately |
| `requestReservationWaitsForTheProvider` | RES-15 | Request provider → Requested with a deadline |
| `acceptanceBeforeDeadlineReserves` | RES-15 | Accept Monday 22:00 → Reserved |
| `acceptanceAtOrAfterDeadlineIsRefused` | RES-15, RES-16, C4 | Accept Tuesday 20:00 → refused |
| `deadlineIsTwentyFourHoursAfterTheRequest` | RES-16 | Monday 20:00 → Tuesday 20:00 |
| `deadlineIsOneHourBeforeStartWhenThatIsEarlier` | RES-16 | Saturday 07:00 for 10:00 → 09:00 |
| `unacceptedRequestExpiresAtTheDeadlineWithFullRefund` | RES-17 | At Tuesday 20:00 → Expired; settlement refund RM220, fee RM0 |
| `requestBeforeTheDeadlineDoesNotExpire` | RES-17 | At Tuesday 19:59 → still Requested |
| `instantReservationNeverExpires` | RES-14, RES-17 | Reserved at once → expiry does nothing |
| `providerDeclinesARequestWithFullRefund` | HANDLE-1 | Decline → Declined; refund RM220 |
| `providerCannotDeclineAReservedReservation` | HANDLE-1 | Reserved → decline refused (cancel instead) |
| `homeownerWithdrawsARequestForFree` | CHANGE-2 | Withdraw Monday 21:00 → Withdrawn; refund RM220 |
| `firstRecordedOfAcceptAndWithdrawWins` | CHANGE-3 | Accepted 21:02:10 → withdraw at 21:02:12 refused; Reserved |
| `withdrawnRequestCannotBeAccepted` | CHANGE-3 | Withdrawn first → accept refused |
| `reservationOffersNoWayToEditItsTerms` | CHANGE-1, P2 | Reservation exposes no change of time, hours, helpers, jobs or address |
| `homeownerCancelsForFreeUntilTwentyFourHoursBefore` | CHANGE-4 | Cancel Wednesday → Cancelled; refund RM220, fee RM0 |
| `cancellingExactlyTwentyFourHoursBeforeCostsTheBaseFee` | CHANGE-4, CHANGE-5, C4 | Cancel Friday 10:00 → fee RM50 |
| `homeownerCancellingWithinTwentyFourHoursPaysTheBaseFee` | CHANGE-5 | Cancel Friday 22:00 → fee RM50, refund RM170 |
| `homeownerCancellingAfterStartPaysBasePlusTravel` | CHANGE-6 | Stop at 10:30 → fee RM70, refund RM150 |
| `homeownerCannotCancelAfterTheJobEnd` | CHANGE-8 | Saturday 15:00 → refused |
| `homeownerCannotCancelARequest` | CHANGE-2 | Requested → cancel refused (withdraw instead) |
| `cancellationCostIsShownBeforeCancelling` | F4, CHANGE-4–6 | Cost query Wednesday: free, next cut-off Friday 10:00; Friday 22:00: RM50, next cut-off Saturday 10:00; Saturday 10:30: RM70 |
| `providerCancelsAReservedReservationWithFullRefund` | HANDLE-2 | Cancel Friday 20:00 → Cancelled; refund RM220; counted as a provider cancellation |
| `providerCannotCancelFromTheJobStart` | C7, REPORT-4 | Cancel Saturday 10:05 → refused |
| `ownerMarksCompletedAfterTheJobEndWithAPhoto` | HANDLE-3 | 14:00 with kitchen photo → Completed |
| `completionNeedsAtLeastOneAfterPhoto` | HANDLE-3 | No photo → refused |
| `completionBeforeTheJobEndIsRefused` | HANDLE-3, JOB-2 | 13:30 → refused (the homeowner pays for the hours reserved) |
| `completionNeedsNoHomeownerConfirmation` | HANDLE-3 | Marked → Completed with no homeowner step |
| `onlyAReservedReservationCanBeCompleted` | HANDLE-3 | Requested or Cancelled → refused |
| `completedReservationOwesTheProviderTheFullTotal` | JOB-2 | Completed → provider amount RM220 |
| `remindersAreDueAtJobEndAndTwoHoursLater` | HANDLE-4 | Due 14:00 and 16:00; none at 15:00 |
| `noReminderOnceCompleted` | HANDLE-4 | Completed at 14:00 → 16:00 reminder not due |
| `protectionWindowRunsFromStartToTwentyFourHoursAfterEnd` | Definitions | Saturday 10:00 → Sunday 14:00 |
| `reservationTellsTheOwnerHowManyHelpersToSend` | JOB-1 | Owner's view of the standard reservation: 2 helpers, arrive by Saturday 10:00, arrival note |
| `teamNotArrivingByTheJobStartIsAProviderNoShow` | JOB-1, REPORT-4 | No helper by 10:00, or the team leaving at 12:00 without a provider cancellation → Provider No Show can be confirmed |
| `providerNoShowCancelsWithFullRefund` | REPORT-4, REPORT-6 | Confirmed at 10:20 on Reserved → Cancelled; refund RM220; counted as a no-show |
| `providerNoShowCanBeConfirmedAfterCompletedWithinTheWindow` | REPORT-7 | Completed, confirmed Sunday 12:00 → Cancelled; refund RM220; provider amount RM0 |
| `providerNoShowCannotBeConfirmedAfterTheWindow` | REPORT-7 | Monday 09:00 → refused |
| `customerNoShowCancelsWithBasePlusTravel` | REPORT-8 | Confirmed 10:20 on Reserved → Cancelled; fee RM70, refund RM150 |
| `customerNoShowCannotBeConfirmedAfterCompleted` | REPORT-8, I2 | Completed → refused |
| `noShowCannotBeConfirmedBeforeTheJobStart` | REPORT-5, REPORT-8 | 09:50 → refused |
| `suspensionCancelsUnstartedReservationsWithFullRefund` | REPORT-11 | Suspended Thursday: Requested and Reserved for Saturday → Cancelled; refund RM220 each |
| `suspensionStopsAJobInProgressWithFullRefund` | REPORT-11 | Suspended Saturday 11:00 → Cancelled; refund RM220 |
| `suspensionLeavesCompletedReservationsAlone` | REPORT-11 | Completed last week → unchanged |
| `endedReservationsAreFinal` | Definitions | Withdrawn, Declined, Expired, Cancelled → every action refused |
| `reservationKeepsTermsAndAddressFromItsCheckout` | RES-9, P3 | Provider raises rate and homeowner moves after paying → reservation still RM220 at the Salak Tinggi address |

### Domain: settlement (`Settlement`)

Parameterised over the Features page's **Money outcomes** table (standard reservation).

| Test | Rule | Intent |
| --- | --- | --- |
| `settlementMatchesTheMoneyOutcomes` | CHANGE-2, CHANGE-4–6, RES-12, RES-17, HANDLE-1, HANDLE-2, REPORT-6, REPORT-8, REPORT-11 | Each row: slot lost RM220/0; withdraw 220/0; decline or expire 220/0; cancel > 24 h 220/0; cancel < 24 h 170/50; cancel after start 150/70; customer no-show 150/70; provider cancel or no-show 220/0; suspension 220/0 (refund / provider fee) |
| `refundAndFeeAlwaysAddUpToWhatWasPaid` | P1 | For every row, refund + fee = RM220 |

### Use cases

| Use case | Test | Rule | Intent |
| --- | --- | --- | --- |
| `HomeownerFindProviders` | `findsReservableProvidersCoveringTheCity` | FIND-1 | Replica has Kemas Home and a Shah Alam provider → Salak Tinggi returns Kemas Home only |
| | `filtersByJobsAndTime` | FIND-3, FIND-4 | Kitchen + laundry, Saturday 10:00, 4 h, 2 helpers → Kemas Home only |
| | `worksWithoutSignIn` | FIND-1, F1 | Anonymous caller → results |
| `HomeownerViewProvider` | `showsWhatTheHomeownerNeedsToDecide` | FIND-2 | Jobs, tools, RM25, RM20, Request, minimums, free cancellation 24 h |
| | `unreservableProviderPageIsNotFound` | FIND-1 | Suspended → `ProviderNotFound` |
| `HomeownerViewAvailability` | `returnsOnlyFittingStartTimes` | RES-4–6, RES-18 | With 08:00–10:00 taken → starts from 10:30; helper choices 1–2 |
| | `blocksSyncedBusyTimes` | OFFER-4 | Busy Saturday 12:00–13:00 → 10:00 for 4 h not offered |
| `HomeownerStartCheckout` | `createsACheckoutWithTheTotalAndTheTermsShown` | RES-3, RES-7, RES-9 | Response: Hours Fee RM200, travel RM20, Total RM220, deadline rule, free cancellation until Friday 10:00, Base RM50 |
| | `usesTheHomeownersSavedAddress` | RES-3, RES-9 | Address comes from the homeowner replica, not the request body |
| | `refusesAnAddressOutsideTheProvidersCities` | RES-3 | Shah Alam → refused |
| | `refusesAnUnregisteredHomeowner` | RES-1 | No homeowner replica for `sub` → `HomeownerNotRegistered` |
| | `refusesWhenHomeownerAlreadyHoldsAnOverlappingReservation` | RES-11 | Refused before payment |
| | `refusesAnyAvailabilityViolation` | RES-4–6, RES-18 | Each → refused; nothing saved |
| `HandlePaymentConfirmed` | `firstPaymentMakesARequestedReservation` | RES-8 | Saved Requested; `ReservationRequestedIE` with deadline Tuesday 20:00 |
| | `instantProviderReservationIsReservedAtOnce` | RES-14 | `ReservationRequestedIE` then `ReservationReservedIE` |
| | `paymentForATakenSlotIsRejected` | RES-12 | Mei's payment → `CheckoutPaymentRejectedIE(slot taken)`; no reservation |
| | `secondPaymentForAPaidCheckoutIsRejected` | RES-13 | → `CheckoutPaymentRejectedIE(already paid)` |
| | `paymentForAnExpiredCheckoutIsRejected` | C3 | → `CheckoutPaymentRejectedIE(checkout expired)` |
| | `concurrentPaymentsForOneSlotLeaveExactlyOneReservation` | RES-12 | 50 parallel confirmations (infra test with Postgres) → 1 reservation, 49 rejections |
| | `duplicateConfirmationChangesNothing` | P1 | Same payment event twice → one reservation |
| `OwnerAcceptReservation` | `ownerAcceptsBeforeTheDeadline` | RES-15 | Reserved; `ReservationReservedIE` |
| | `ownerCannotAcceptAnotherProvidersReservation` | SETUP-3 | Other owner → `NotYourReservation` |
| | `lateAcceptanceIsRefused` | RES-16 | After deadline → refused |
| | `acceptanceLosingTheRaceToWithdrawalIsRefused` | CHANGE-3 | Concurrent: withdraw committed first → accept refused (infra test proves optimistic locking) |
| `OwnerDeclineReservation` | `declineEndsTheRequestWithFullRefund` | HANDLE-1 | `ReservationEndedIE(Declined, refund 220, fee 0)` |
| `ExpireUnacceptedRequests` | `expiresEveryRequestPastItsDeadline` | RES-17 | Two past, one not → two `ReservationEndedIE(Expired)` |
| | `runningTwiceExpiresNothingTwice` | RES-17 | Second run → no events |
| `HomeownerWithdrawReservation` | `withdrawalRefundsInFull` | CHANGE-2 | `ReservationEndedIE(Withdrawn, 220, 0)` |
| | `withdrawingAReservedReservationIsRefused` | CHANGE-3 | → refused, with "cancel" suggested in the error |
| | `homeownerCanWithdrawOnlyHerOwn` | — | Other homeowner → `NotYourReservation` |
| `HomeownerViewCancellationCost` | `showsTheExactCostAndNextCutOff` | CHANGE-4–6 | Friday 22:00 → "pay RM50, get RM170 back", next cut-off Saturday 10:00 |
| | `showsNoCancellationAfterJobEnd` | CHANGE-8 | Saturday 15:00 → not cancellable, report instead |
| `HomeownerCancelReservation` | `cancellationPublishesTheSettlement` | CHANGE-4–6 | Friday 22:00 → `ReservationEndedIE(Cancelled, refund 170, fee 50, cause homeowner)` |
| | `cancellationAfterTheJobEndIsRefused` | CHANGE-8 | Refused; no event |
| `OwnerCancelReservation` | `providerCancellationRefundsInFullAndIsCounted` | HANDLE-2 | `ReservationEndedIE(Cancelled, 220, 0, cause provider)` |
| `OwnerMarkCompleted` | `completionWithPhotoIsPublished` | HANDLE-3, JOB-3 | `ReservationCompletedIE` with photo refs and window end Sunday 14:00 |
| | `completionWithoutPhotoIsRefused` | HANDLE-3 | Refused |
| `RemindUncompletedJobs` | `remindsAtJobEndAndTwoHoursLater` | HANDLE-4 | Runs at 14:00 and 16:00 → two `CompletionReminderDueIE`; each sent once |
| `SupportConfirmNoShow` | `providerNoShowIsApplied` | REPORT-5, REPORT-6 | `ReservationEndedIE(Cancelled, 220, 0, cause provider no-show, report R-1)` |
| | `providerNoShowAfterCompletedIsApplied` | REPORT-7 | Completed → `ReservationEndedIE(Cancelled…)` voiding the provider amount |
| | `customerNoShowIsApplied` | REPORT-8 | `ReservationEndedIE(Cancelled, 150, 70, cause customer no-show)` |
| | `customerNoShowAfterCompletedIsRefused` | I2 | Refused; report stays open |
| | `onlySupportCanConfirm` | REPORT-5 | Owner or homeowner → `NotAuthorised` |
| `HandleProviderSuspended` | `cancelsUnstartedAndStopsInProgress` | REPORT-11 | Three reservations (Requested, Reserved, in progress) → three `ReservationEndedIE(Cancelled, 220, 0, cause suspension)` |
| `HandleProviderTermsPublished` | `replicaKeepsTheLatestTerms` | FIND-1, RES-9 | Older event after newer → ignored by version |
| `HandleHomeownerProfile` | `replicaKeepsTheLatestAddress` | RES-3 | Latest address used for the next checkout |
| `OwnerViewReservation` | `ownerSeesTotalAndHisPayoutAfterFee` | PAID-3, F11 | Request inbox item shows RM220 and payout RM185.90, deadline Tuesday 20:00, arrival note |
| `HomeownerViewReservation` | `homeownerSeesWhoMustActAndByWhen` | F2 | Requested → "Kemas Home has until Tuesday 20:00", money held, Withdraw available |
| `SupportViewReservation` | `supportSeesCompletionPhotosAsEvidence` | HANDLE-5 | Photo refs returned with signed URLs |
| `AnonymiseOldReservations` | `anonymisesTwelveMonthsAfterTheWindow` | Compliance | Window ended 12 months + 1 day ago → address, arrival note, photos erased; amounts kept |
| | `keepsDataWhileAReportIsOpen` | Compliance | Open report → kept |

---

## payment

### Domain: `Payment`, `Refund`

| Test | Rule | Intent |
| --- | --- | --- |
| `confirmedPaymentIsHeld` | PAID-1 | Confirmed Monday 20:00 → held RM220 |
| `confirmingTwiceChangesNothing` | P1 | Same confirmation again → still one held payment |
| `rejectedPaymentIsRefundedInFull` | RES-12, RES-13 | Rejected → refund RM220 |
| `refundIsRequestedAsSoonAsDecided` | CHANGE-7 | Settlement at Friday 22:00 → refund RM170 requested at 22:00 |
| `partialRefundKeepsTheProviderFee` | CHANGE-5 | Refund RM170 of RM220; RM50 kept for the provider |
| `refundCannotExceedWhatWasPaid` | P1 | Refund RM230 → refused |
| `refundIsSentOnce` | CHANGE-9 | A second send of the same refund → refused |
| `failedRefundNeedsSupportWithoutRetry` | CHANGE-9 | Refund fails (card expired) → NeedsSupport; no retry scheduled |
| `supportRecordsAManualRefund` | CHANGE-9 | NeedsSupport → RefundedManually with agent and reference |

### Domain: `Payout`, `PlatformFee`

| Test | Rule | Intent |
| --- | --- | --- |
| `platformFeeIsFifteenPointFivePercentOfThePayout` | PAID-3 | RM220 → fee RM34.10, paid RM185.90 |
| `feePayoutsAlsoPayThePlatformFee` | PAID-3 | RM50 → RM42.25; RM70 → RM59.15 |
| `platformFeeIsRoundedOnceHalfUp` | PAID-5 | RM51.25 → fee RM7.94, paid RM43.31 |
| `jobPayoutWaitsForCompletion` | PAID-2, HANDLE-4 | Not Completed → not due, even after window end |
| `jobPayoutWaitsForTheWindowToEnd` | PAID-2 | Completed; Sunday 13:59 → not due; Sunday 14:00 → due |
| `payoutWaitsWhileAnyReportIsOpen` | PAID-2 | Report open at Sunday 14:00 → not due |
| `payoutIsDueWhenTheLastReportIsResolved` | PAID-2 | Two reports; one resolved → waits; both → due |
| `cancellationFeePayoutIsDueAtTheWindowEnd` | PAID-4, I5 | RM50 fee decided Friday 22:00 → due Sunday 14:00, RM42.25 |
| `payoutWaitsForAVerifiedPayoutAccount` | SETUP-7 | Account changed Thursday → not due Sunday; due after verified Monday |
| `providerNoShowVoidsTheJobPayout` | REPORT-7, I6 | Completed payout waiting; no-show confirmed Sunday → voided, never sent |
| `fullRefundEndsCreateNoPayout` | HANDLE-1, HANDLE-2, REPORT-6 | Fee RM0 → no payout |
| `failedTransferIsRetriedOnce` | PAID-6 | First failure → Retrying |
| `secondTransferFailureNeedsSupport` | PAID-6 | Retry fails → NeedsSupport; no third attempt |
| `payoutIsSentOnlyOnce` | PAID-2 | Sent → release again refused |

### Use cases

| Use case | Test | Rule | Intent |
| --- | --- | --- | --- |
| `HomeownerPayCheckout` | `startsAPaymentForTheCheckoutTotal` | RES-8 | Gateway intent for RM220 with idempotency key = checkout id; client secret returned |
| | `payingAnExpiredCheckoutIsRefused` | C3 | Refused before calling the gateway |
| `HandlePaymentWebhook` | `confirmedPaymentIsHeldAndPublished` | RES-8, PAID-1 | `PaymentConfirmedIE(checkout, RM220)` |
| | `confirmationNeverComesFromTheApp` | RES-8 | Only the signed webhook path confirms; client call has no confirm port |
| | `duplicateWebhookIsIgnored` | P1 | Same vendor event id → no second event |
| | `refundFailureGoesToSupport` | CHANGE-9 | → NeedsSupport; `RefundFailedIE` |
| | `transferFailureIsRetriedThenGoesToSupport` | PAID-6 | First → Retrying; second → `PayoutNeedsSupportIE` |
| `HandleCheckoutPaymentRejected` | `rejectedPaymentIsRefundedAtOnce` | RES-12, RES-13 | Gateway refund RM220 requested immediately |
| `HandleReservationEnded` | `refundsTheSettlementAtOnce` | CHANGE-7 | Cancelled 170/50 → refund RM170 requested now |
| | `createsAFeePayoutForTheProvider` | PAID-4 | Fee RM50 → payout RM42.25 due at window end |
| | `fullRefundCreatesNoPayout` | HANDLE-1 | 220/0 → refund only |
| | `providerNoShowAfterCompletedVoidsThePayout` | REPORT-7 | Existing job payout → voided; refund RM220 |
| `HandleReservationCompleted` | `createsAJobPayoutDueAtTheWindowEnd` | PAID-2, PAID-3 | RM185.90 due Sunday 14:00 |
| `HandleReportOpened` / `HandleReportResolved` | `reportsHoldAndReleaseThePayout` | PAID-2 | Opened → held count 1; resolved → 0 |
| `HandlePayoutAccountChanged` | `payoutsWaitForTheNewAccount` | SETUP-7 | Unverified → payouts paused; verified → resumed |
| `ReleaseDuePayouts` | `sendsEveryDuePayoutOnce` | PAID-2, PAID-4 | Two due, one waiting → two transfers; second run sends none |
| | `transferUsesTheVerifiedAccount` | SETUP-2 | Transfer goes to the account verified in the owner's name |
| | `sentPayoutIsPublished` | F12 | `PayoutSentIE(RM185.90)` |
| `OwnerViewPayouts` | `ownerSeesEachLineAndWhyItWaits` | F12, PAID-3 | RM220 − RM34.10 = RM185.90, "waiting: report open" or "paid Sunday 14:00" |
| `SupportListMoneyNeedingSupport` | `listsFailedRefundsAndPayouts` | CHANGE-9, PAID-6 | Both appear; non-Support → `NotAuthorised` |
| `SupportRecordManualRefund` / `SupportRecordManualPayout` | `manualSettlementClosesTheItem` | CHANGE-9, PAID-6 | Marked done with agent and reference |

---

## support

### Domain: `Report`, `Suspension`

| Test | Rule | Intent |
| --- | --- | --- |
| `reportCanBeMadeDuringTheProtectionWindow` | REPORT-1 | Saturday 10:00 and Sunday 13:59 → accepted |
| `reportBeforeTheJobStartIsRefused` | REPORT-1 | Saturday 09:59 → refused |
| `reportAfterTheWindowIsRefused` | REPORT-1, C4 | Sunday 14:00 → refused |
| `homeownerCategoriesAreProviderNoShowDamageSafetyAndOther` | REPORT-2 | Each accepted from the homeowner; Customer No Show refused |
| `providerCategoriesAreCustomerNoShowDamageSafetyAndOther` | REPORT-2 | Each accepted from the owner; Provider No Show refused |
| `reportHasOneCategoryAndADescription` | REPORT-3 | Blank description → refused |
| `reportMediaIsOptional` | REPORT-3 | Without photo → accepted; with photo → kept |
| `noShowReportMustBeMadeAfterTheJobStart` | REPORT-5, REPORT-8 | Provider No Show at 10:00 exactly → accepted; equal to start counts as after (C4) |
| `customerNoShowNeedsAPhotoAtTheAddressAndItsLocation` | REPORT-8 | No photo or no location → refused |
| `otherSideCanAnswer` | F6 | Azman answers Aisyah's report → answer attached |
| `ownerAnswerToProviderNoShowCarriesPhotoAndLocation` | REPORT-5 | Answer with photo + location + time kept as evidence |
| `reporterCannotAnswerOwnReport` | F6 | Aisyah answering her own → refused |
| `supportResolvesAReportOnce` | REPORT-9 | Resolved with outcome → second resolve refused |
| `suspensionRecordsItsBasis` | REPORT-10 | Confirmed Safety report, or repeated cancellations/no-shows with the cases listed |
| `suspensionWithoutABasisIsRefused` | REPORT-10 | No report and no listed cases → refused |
| `suspensionLastsUntilSupportLiftsIt` | REPORT-10 | Active until lifted; lifting records agent and reason |
| `providerCannotBeSuspendedTwice` | REPORT-10 | Already suspended → refused |

### Use cases

| Use case | Test | Rule | Intent |
| --- | --- | --- | --- |
| `HomeownerReportProblem` | `homeownerReportsOnHerReservation` | REPORT-1–3 | Cracked vase, Property Damage, photo → saved; `ReportOpenedIE` |
| | `homeownerCannotReportSomeoneElsesReservation` | REPORT-1 | → `NotYourReservation` |
| `OwnerReportProblem` | `ownerReportsCustomerNoShowWithEvidence` | REPORT-8 | 10:10 with Siti's door photo and location → saved |
| `AnswerReport` | `otherSideAnswersAndReporterIsTold` | F6 | Answer saved; notification event |
| `SupportResolveReport` | `resolvingPublishesAndReleasesThePayoutHold` | REPORT-9, PAID-2 | `ReportResolvedIE` |
| | `noShowReportsAreResolvedThroughConfirmation` | REPORT-5, REPORT-8 | Resolving a no-show report as "confirmed" directly → refused; must go through `SupportConfirmNoShow` |
| `HandleReservationEnded` | `confirmedNoShowResolvesItsReport` | REPORT-5–8 | Ended with report R-1 → R-1 resolved with outcome; `ReportResolvedIE` |
| | `providerCancellationsAndNoShowsAreCounted` | REPORT-10, HANDLE-2, REPORT-6 | Record counts go up per provider |
| `HandleReservationRequested` | `windowReplicaIsKept` | REPORT-1 | Window Saturday 10:00 → Sunday 14:00 stored |
| `SupportSuspendProvider` | `suspensionIsPublished` | REPORT-10 | `ProviderSuspendedIE` |
| | `onlySupportCanSuspend` | REPORT-10 | Others → `NotAuthorised` |
| `SupportLiftSuspension` | `liftIsPublished` | REPORT-10 | `ProviderSuspensionLiftedIE` |
| `SupportViewProviderRecord` | `showsCancellationsNoShowsAndSuspensions` | REPORT-10, I7 | Twice no-show this month → counts 2, suspension history |
| `SupportListReports` | `openReportsComeFirstOldestFirst` | REPORT-9 | Queue order |

---

## chat

### Domain: `Chat`, `Message`

| Test | Rule | Intent |
| --- | --- | --- |
| `onlyAHomeownerStartsAChat` | CHAT-1 | Aisyah starts an Enquiry → open; provider starting → refused |
| `enquiryStaysOpen` | CHAT-1 | Enquiry accepts messages weeks later |
| `eachReservationHasItsOwnChat` | CHAT-1 | Reserving opens a new chat; the ladder Enquiry is unchanged |
| `reservationChatOpensAtRequested` | CHAT-2 | Requested → open |
| `reservationChatAcceptsMessagesUntilTheWindowEnds` | CHAT-2 | Azman's photo on Friday and Aisyah's message Sunday 09:00 → accepted |
| `reservationChatIsReadOnlyAfterTheWindow` | CHAT-5, C4 | Sunday 14:00 or Monday → posting refused; reading allowed |
| `reservationChatIsReadOnlyWhenItEndsBeforeTheJobStart` | CHAT-5 | Withdrawn Monday 21:00 → read-only |
| `chatCancelledAfterStartStaysOpenUntilTheWindowEnds` | CHAT-2, CHAT-5 | Stopped at 10:30 → still open until Sunday 14:00 |
| `onlyTheTwoParticipantsCanPost` | CHAT-1 | Another homeowner → refused |
| `messageHasTextOrAPhoto` | CHAT-2 | Empty message → refused |
| `everyChatCarriesTheOffPlatformReminder` | CHAT-3 | Chat view includes the "payments and arrangements outside Homa aren't protected" notice |

### Use cases

| Use case | Test | Rule | Intent |
| --- | --- | --- | --- |
| `HomeownerStartEnquiry` | `signedInHomeownerStartsAnEnquiry` | CHAT-1, C15 | Enquiry created with Kemas Home; reminder in the response |
| | `anonymousVisitorCannotEnquire` | CHAT-1 | No sign-in → `NotSignedIn` |
| | `secondEnquiryToTheSameProviderReturnsTheOpenOne` | CHAT-1 | Same Enquiry returned, not a duplicate |
| `SendMessage` | `messageIsSavedAndRecipientTold` | CHAT-2 | Saved; `MessageSentIE` to Azman |
| | `postingToAReadOnlyChatIsRefused` | CHAT-5 | Monday → refused |
| `HandleReservationRequested` | `opensTheReservationChat` | CHAT-1, CHAT-2 | Chat created with window end Sunday 14:00 |
| `HandleReservationEnded` | `endsChatBeforeTheJobStart` | CHAT-5 | Declined → read-only |
| `SupportReadReservationChat` | `supportReadsTheChatAsEvidence` | CHAT-4 | Messages returned with times; non-Support → `NotAuthorised` |
| | `supportCannotReadEnquiries` | CHAT-4 | Enquiry → refused (rule covers reservation chats only) |
| `AnonymiseOldChats` | `chatsAreAnonymisedTwelveMonthsAfterTheWindow` | Compliance | Text and photos erased; open report → kept |

---

## feedback

### Domain: `HomaRating`

| Test | Rule | Intent |
| --- | --- | --- |
| `ratingIsOneToFiveStars` | RATE-1 | 0 or 6 → refused; 4 accepted |
| `commentIsOptional` | RATE-1 | No comment accepted; "Easy to reserve…" kept |
| `eachSideRatesOncePerReservation` | RATE-1 | Aisyah's second rating → refused; Azman's first → accepted |

### Use cases

| Use case | Test | Rule | Intent |
| --- | --- | --- | --- |
| `HandleReservationCompleted` | `bothSidesAreInvitedToRate` | RATE-1 | Two invitations recorded |
| `RateHoma` | `partyRatesACompletedReservation` | RATE-1 | Aisyah 4 stars → saved |
| | `cannotRateBeforeCompletion` | RATE-1 | No invitation → refused |
| | `outsiderCannotRate` | RATE-1 | Another homeowner → refused |
| `SupportListRatings` | `onlyHomaSeesRatings` | RATE-2 | Support → list; owner or homeowner → `NotAuthorised`; no provider or homeowner port returns ratings |

---

## notification

### Use cases

| Use case | Test | Rule | Intent |
| --- | --- | --- | --- |
| `RegisterDevice` | `deviceIsRegisteredForTheSignedInPerson` | — | Token saved; same token twice → one row |
| `HandleReservationRequested` | `ownerIsToldOfANewRequestWithDeadlineAndPayout` | RES-15, PAID-3 | Push to Azman: Saturday 10:00, RM185.90, by Tuesday 20:00 |
| `HandleReservationReserved` | `homeownerIsToldItIsConfirmed` | RES-14, RES-15 | Push to Aisyah |
| `HandleReservationEnded` | `homeownerIsToldOfDeclineExpiryOrCancellationWithRefund` | HANDLE-1, RES-17, HANDLE-2, REPORT-11 | Push with refund amount |
| | `ownerIsToldOfHomeownerCancellationAndFee` | CHANGE-5 | Push to Azman: RM50 fee, paid Sunday 14:00 |
| `HandleCheckoutPaymentRejected` | `homeownerIsToldTheSlotWasTaken` | RES-12 | Push: refunded RM220 |
| `HandleReservationCompleted` | `homeownerIsToldWithTheAfterPhoto` | JOB-3 | Push with photo link at 14:01 |
| `HandleCompletionReminderDue` | `ownerIsReminded` | HANDLE-4 | Push at 14:00 and 16:00 |
| `HandleCalendarSyncFailed` | `ownerIsToldSyncFailed` | OFFER-5 | Push |
| `HandlePayoutAccountChanged` | `ownerIsToldOfEveryAccountChange` | SETUP-7 | Push on change and on verification |
| `HandleRefundFailed` | `homeownerIsToldSupportWillContactHer` | CHANGE-9 | Push |
| `HandlePayoutSent` / `HandlePayoutNeedsSupport` | `ownerIsToldOfPayout` | PAID-6 | Push |
| `HandleMessageSent` | `recipientIsToldOfANewMessage` | CHAT-2 | Push |
| `HandleReportOpened` | `otherSideIsToldOfAReport` | F6 | Push |
| `HandleProviderSuspended` | `ownerIsToldOfSuspension` | REPORT-10 | Push |
| any | `failedPushNeverFailsTheEvent` | — | Sender error → logged; event marked handled |

---

## Rule coverage check

Every rule ID appears in at least one domain or use-case test above. The `RuleCoverageTest` build step reads the IDs from `docs/homa-mvp-features.md` and fails if any ID has no `@Tag` in `backend/src/test`.

| Code | IDs | Covered |
| --- | --- | --- |
| FIND | 1–4 | ✓ |
| RES | 1–18 | ✓ |
| CHAT | 1–5 | ✓ |
| CHANGE | 1–9 | ✓ |
| JOB | 1–3 | ✓ |
| REPORT | 1–11 | ✓ |
| RATE | 1–2 | ✓ |
| SETUP | 1–9 | ✓ |
| TEAM | 1–5 | ✓ |
| OFFER | 1–10 | ✓ |
| HANDLE | 1–5 | ✓ |
| PAID | 1–6 | ✓ |
