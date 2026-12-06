# 🏠 Homa MVP Features

> Source: [Homa MVP Features](https://app.notion.com/p/42d8436ade40812297fee81db079b576) in Notion, fetched 6 December 2026 at 13:24 UTC, after F13 Provider Gallery was added. Notion is the source of truth; this file is a copy.

Homa is a marketplace that helps busy customers get their homecare chores done by local providers. This page is the single source for what the MVP does: its principles, its features, and the journey and rules of each feature.

**Version 1.0** · 5 December 2026 · Every change is recorded in the [Homa MVP Features Log](https://app.notion.com/p/42d8436ade40817db4d1d30654fab34c).

---

## Principles

### MVP principles

Every feature and every rule must serve at least one of these.

| # | Principle | What it means |
| --- | --- | --- |
| M1 | **Chores done fast and safe.** | A busy customer finds a provider, reserves and gets the job done quickly, with people they can trust in their home. |
| M2 | **More jobs for providers.** | Providers get reservations with little effort and are paid reliably. |
| M3 | **Learn and ship fast.** | Homa ships the smallest set of features that works, and learns from real use before adding more. |

### Reservation principles

| # | Principle | What it means |
| --- | --- | --- |
| P1 | **Paid is committed.** | Nothing changes until the money is confirmed. The first confirmed payment wins, and any other payment is refunded at once. |
| P2 | **A change is a new reservation.** | Reservations can't be edited. To change one, the customer withdraws or cancels it and reserves again. |
| P3 | **A reservation keeps what it was made with.** | A reservation keeps the provider's terms and Homa's values shown at checkout. |

### Writing principles

| # | Principle | What it means |
| --- | --- | --- |
| W1 | **State what's true.** | A rule describes how Homa works now, never a change or an exception to another rule. |
| W2 | **One rule, one idea.** | If a rule needs "unless", "except" or a list of special cases, split it or rethink it. |
| W3 | **Say it once.** | Each rule lives in one feature. Other features point to it by ID. |
| W4 | **What, not how.** | Rules say what must be true. How it's built belongs in the spec. |
| W5 | **Every rule has a case.** | Cases use the example setup, and every number in them adds up. |

---

## What a feature is

A **feature** is a value proposition for a user: what they get from Homa, and why it matters to them. Each feature has:

| Part | What it says |
| --- | --- |
| **For** | The user it serves: customer, provider, Support, or customer and provider. |
| **Serves** | The MVP principles it serves. |
| **Value** | What the user gets, in one line. |
| **Comes from · Leads to** | The features the user arrives from and goes to next. |
| **Journey** | The steps the user takes within this feature, from arriving to getting its value, including offline moments. Steps that belong to another feature aren't repeated. |
| **Rules** | What must be true along the journey. Each rule has an ID made from the feature's code, such as RES-1, and a case. |

## The bullshit test

A feature or rule is **bullshit for the MVP** when it doesn't serve M1, M2 or M3 right now. It isn't wrong; it's not now. It goes to **Not in the MVP**, with why it's out and what would bring it back.

---

## Shared

### Definitions

| Term | Definition |
| --- | --- |
| **Customer** | A registered homeowner who makes reservations. |
| **Address** | A customer's home address, including its city. |
| **Provider** | A homecare provider on Homa, run by one owner. |
| **Owner** | The identity-verified person who runs a provider and does everything in the app for it. |
| **Helper** | An identity-verified person in a provider's team who does the jobs. Billed per hour. Helpers don't have Homa accounts. |
| **Active** | A helper who is verified and not deactivated by the provider. |
| **Support** | Homa's support team, which verifies, confirms and resolves reports. Homa emails every Support case to Support (see Support cases). |
| **Requested** | The customer has paid and Homa holds the payment. |
| **Reserved** | The reservation is confirmed, instantly or by the provider accepting it. |
| **Reservation statuses** | Requested → Reserved → Completed. A reservation can also end as Withdrawn, Declined, Expired or Cancelled. |
| **Live media** | Photos or videos taken in the Homa app, with their location and time attached. |
| **Enquiry** | A chat a customer starts with a provider before reserving. |
| **Job time** | The period of the reservation, from job start to job end. |
| **Notice** | The time from making the reservation to the job start. |
| **Until** | Up to, but not at, that time. A time limit has ended at its cut-off: free cancellation until Friday 10:00 has ended at 10:00 exactly. |
| **Protection Window** | From the job start until 24 hours after the job end. |
| **Hours Fee** | Hourly rate × hours × helpers. |
| **Total** | Hours Fee + travel fee. |
| **Base Cancellation Fee** | Hourly rate × helpers × 1 hour. |

### Example setup

All cases use these people and numbers unless the case says otherwise. Names are fictional.

|  |  |
| --- | --- |
| **Customer** | Aisyah, a working mother whose address is in Salak Tinggi. |
| **Provider** | Kemas Home, run by its owner Azman, covering Salak Tinggi, Cyberjaya and Putrajaya. |
| **Helpers** | Siti and Nurul. |
| **Rate** | RM25 per helper per hour. |
| **Travel fee** | RM20 flat. |
| **Minimum notice** | 2 hours. |
| **Acceptance policy** | Request. |
| **Standard reservation** | Saturday 10:00–14:00 (4 hours), 2 helpers, requested Monday 20:00. |

| Item | Calculation | Amount |
| --- | --- | --- |
| Hours Fee | 25 × 4 hours × 2 helpers | RM200 |
| Total | 200 + 20 | **RM220** |
| Base Cancellation Fee | 25 × 2 helpers × 1 hour | **RM50** |
| Acceptance deadline | Monday 20:00 + 24 hours (earlier than Saturday 9:00) | Tuesday 20:00 |
| Free cancellation until | 24 hours before the job start | Friday 10:00 |
| Protection Window |  | Saturday 10:00 → Sunday 14:00 |

### External services

Homa uses a **payment provider** for payments, refunds and payouts, and an **identity verification service** for identity checks and face photos. Homa decides every outcome; these services only confirm facts, such as a confirmed payment or a passed check. The rules stay the same whichever service is used. Support uses these services' own consoles for what they already handle, such as retrying refunds and transfers, verifying payout accounts and checking identities. The Support Console (F12) covers only what they can't.

### App

Customers and providers use one app, in Bahasa Malaysia and English. A user with a provider account switches between the customer and provider sides (PRV-2). Support uses a separate web console (F12).

### Support cases

Each case opens in the Support Console (F12), and Homa emails it to Support at [homa.helpsupport@gmail.com](mailto:homa.helpsupport@gmail.com).

| Case | What Support does | Rules |
| --- | --- | --- |
| A report is opened | Checks the evidence and resolves it | RPT-5, RPT-9, RPT-11 |
| A customer's report on a provider is resolved | Decides on suspension | RPT-12, RPT-13 |
| A refund fails | Retries it in the payment provider's console | CNL-9 |
| A transfer fails twice | Retries it in the payment provider's console | RES-27 |
| A customer requests their data in the app, or asks to correct it | Handles it within 21 days | CUS-6, Compliance list |

### Notifications

Every notification, in one place.

| When | Who's told | Rules |
| --- | --- | --- |
| A reservation is Requested from a Request provider, with its acceptance deadline | Provider | RES-13, RES-14 |
| A reservation is Reserved | Customer | RES-12, RES-13 |
| A reservation is Declined or Expired, with the refund | Customer | RES-15, RES-16 |
| A payment is refunded because another payment came first | Customer | RES-10, RES-11 |
| The customer withdraws or cancels, including when they delete their account | Provider | CNL-2, CNL-4 to CNL-6, CUS-7 |
| The provider cancels, with the refund | Customer | CNL-10 |
| A reservation is Completed, with its completion media | Customer | RES-20 |
| A reservation isn't marked Completed yet | Provider | RES-21 |
| A payout is sent | Provider | RES-23, ERN-2 |
| The payout account changes | Provider | PRV-9 |
| Calendar sync fails | Provider | CAL-4 |
| A report is opened | The other side | RPT-1 |
| A report is resolved, with any refund or fee | Customer and provider | RPT-6, RPT-10, RPT-11 |
| A provider is suspended, and its reservations are cancelled | Provider and its customers | RPT-12, RPT-13 |

---

## Features

| # | Feature | For | Serves |
| --- | --- | --- | --- |
| F1 | Customer Account | Customer | M1 |
| F2 | Provider Account | Provider | M1, M2 |
| F3 | Provider Offerings | Provider | M1, M2 |
| F4 | Provider Calendar | Provider | M1, M2 |
| F5 | Search Providers | Customer | M1 |
| F6 | Reservation Booking | Customer and provider | M1, M2 |
| F7 | Chat | Customer and provider | M1, M2 |
| F8 | Reservation Cancellation | Customer and provider | M1, M2 |
| F9 | Reservation Report | Customer and provider | M1 |
| F10 | Rate to Homa | Customer and provider | M3 |
| F11 | Provider Earnings | Provider | M2 |
| F12 | Support Console | Support | M1, M2 |
| F13 | Provider Gallery | Provider | M1, M2 |

### F1 · Customer Account

**For:** Customer · **Serves:** M1

**Value:** Get started fast, with only my phone number to verify.

**Comes from:** F6, F7 · **Leads to:** back to F6 or F7

**Journey**

1. Aisyah taps Reserve or Ask on a provider's page and is asked to sign in.
2. She signs in with Google or Apple in one tap.
3. She enters her name, phone number, address and arrival note, and agrees to the Terms of Service.
4. She verifies her phone number with a one-time code.
5. She's taken back to where she was. Next time, she signs in with one tap.
6. Later, she changes her details in My account.
7. In My account, she can also request a copy of her data or delete her account.

| ID | Rule | Serves | Case |
| --- | --- | --- | --- |
| CUS-1 | A customer registers with a name, a phone number, an address (including its city) and an arrival note, and agrees to the Terms of Service. A profile photo is optional. | M1 | Aisyah enters her name, 012-345 6789, her address with the city Salak Tinggi, and "Guardhouse: say unit B-12-3". No ID is asked for. |
| CUS-2 | A customer signs in through Google or Apple. One Google or Apple account holds one customer account. | M1, M3 | Aisyah signs in with Google in one tap. |
| CUS-3 | A customer's phone number is verified with a one-time code whenever it's added or changed. | M1 | Aisyah enters the code sent by SMS to 012-345 6789. When she changes her number, the old one stays until the new one is verified. |
| CUS-4 | A customer has one address. | M3 | To reserve cleaning for her sister's home in Cyberjaya, Aisyah's sister uses her own account. |
| CUS-5 | A customer can change their name, photo, phone number, address and arrival note in My account (CUS-3, RES-8). | M1 | Aisyah moves to Cyberjaya on Thursday and changes her address. Her Saturday reservation still goes to Salak Tinggi. |
| CUS-6 | A customer can request their personal data in the app. The request opens a Support case. | M1 | Aisyah taps Request my data on Monday. A case opens, and Support sends her data the following Monday. |
| CUS-7 | A customer can delete their account in the app. Their reservations that haven't ended are withdrawn or cancelled first, under CNL-2 and CNL-4 to CNL-6. Payment records are kept. | M1 | Aisyah deletes her account on Friday 22:00. Her Saturday reservation is cancelled: she pays RM50 and gets RM170 back, and then her account is deleted. |

### F2 · Provider Account

**For:** Provider · **Serves:** M1, M2

**Value:** Get my business and team verified and ready to take reservations, fast.

**Comes from:** — · **Leads to:** F3, F4

**Journey**

1. Azman signs in with Google and verifies himself with his MyKad and a face photo.
2. He adds his payout account, which is verified.
3. He adds his helpers. On his phone, each one scans their MyKad, takes a face photo and agrees to the privacy notice.
4. Once his payout account and a helper are verified, Kemas Home can be reserved.
5. As his team changes, he deactivates a helper on leave and removes one who leaves. The change applies to new reservations; jobs already reserved stay as they are.

| ID | Rule | Serves | Case |
| --- | --- | --- | --- |
| PRV-1 | Every provider has one owner: a Malaysian citizen or permanent resident, aged 18 or above, verified with their MyKad or MyPR. | M1 | Azman verifies with his MyKad and opens Kemas Home. |
| PRV-2 | An owner signs in through Google or Apple. One Google or Apple account holds one provider account, alongside its customer account (CUS-2). | M3 | Azman signs in with the same Google account he uses to reserve cleaning for his own home, and switches to Kemas Home. |
| PRV-3 | Every owner and helper has a verified profile photo of their face. A new photo replaces the old one only once it's verified. | M1 | Siti's photo is checked during her verification. When Azman uploads a new one, the old photo stays until the new one is verified. |
| PRV-4 | For each owner and helper, Homa stores their name, profile photo, verification result and MyKad or MyPR number. Copies of identity documents and face-scan data stay with the verification service. | M1 | Homa holds Siti's name, photo, "passed, 4 December" and her MyKad number, but not a picture of her card. |
| PRV-5 | The identity number is used only to recognise a person and to check payout accounts. | M1 | Homa checks that Azman's bank account is in the name on his MyKad. |
| PRV-6 | No one sees an identity number in Homa. Support checks identities in the verification service's console. | M1 | Aisyah never sees Siti's MyKad number. Support looks up Siti's check in the verification service's console. |
| PRV-7 | The owner does everything in the app for the provider: chat, accepting, marking reservations Completed, reports and settings. | M3 | Siti finishes the job; Azman uploads the completion media and marks the reservation Completed. |
| PRV-8 | A provider can be reserved only when it has a verified payout account in the owner's name and at least one active helper. | M1, M2 | Kemas Home goes live once Azman's bank account is verified and Siti is added. |
| PRV-9 | A provider can change its payout account. Payouts wait until the new account is verified, and the provider is told of every change. | M2 | Kemas Home changes banks on Thursday. Its Sunday payout is paid after the new account is verified on Monday. |
| PRV-10 | A provider can't close its account while it has Requested or Reserved reservations. | M1 | Kemas Home must cancel Aisyah's Saturday reservation before it can close. |
| PRV-11 | The provider adds each helper in the provider app. The helper is verified there with their MyKad or MyPR, must be aged 18 or above, and agrees to Homa's privacy notice themselves during the check. | M1 | Azman adds Siti. On Azman's phone, Siti scans her MyKad, takes a face photo and ticks the privacy notice. |
| PRV-12 | The owner can also work as a helper in their own team. | M2 | Azman sometimes joins jobs as a helper when Nurul is on leave. |
| PRV-13 | The provider can deactivate a helper and reactivate them. Only active helpers can be reserved. | M2 | Nurul is deactivated for two weeks' leave and reactivated when she's back. |
| PRV-14 | The provider removes a helper who no longer works for it. A removed helper can only come back by being added and verified again. | M1 | Nurul resigns and Azman removes her the same day. |
| PRV-15 | The provider can deactivate or remove a helper only if its active helpers stay at or above its minimum helpers (OFR-7). | M1 | If Kemas Home's minimum were 2 helpers, Azman couldn't deactivate Nurul until he lowered it to 1. |
| PRV-16 | A deactivation or removal applies to new reservations at once. Reservations already made keep the helpers they hold (CAL-3). | M1, M2 | Kemas Home has two overlapping 1-helper jobs on Saturday morning. Azman deactivates Nurul on Wednesday. Both jobs stay as they are, and from Wednesday customers can reserve only 1 helper from Kemas Home at a time. |

### F3 · Provider Offerings

**For:** Provider · **Serves:** M1, M2

**Value:** Show what I do and what it costs, so customers can choose me.

**Comes from:** F2 · **Leads to:** F5

**Journey**

1. Azman picks Kemas Home's jobs, tools and cities.
2. He sets the hourly rate per helper and the travel fee.
3. He chooses Instant or Request, and sets the minimum notice, helpers and duration.
4. He sees Kemas Home's page as customers will see it.
5. He can change any of these later. Reservations already made keep their terms.

| ID | Rule | Serves | Case |
| --- | --- | --- | --- |
| OFR-1 | A provider chooses its jobs, tools and cities from Homa's presets. | M1, M3 | Kemas Home picks kitchen cleaning, laundry folding and bathroom cleaning, and Salak Tinggi, Cyberjaya and Putrajaya. |
| OFR-2 | A provider's page shows its jobs, tools, hourly rate per helper, travel fee, acceptance policy and gallery (F13). | M1 | Aisyah sees "RM25 per helper per hour, RM20 travel, Request" on Kemas Home's page. |
| OFR-3 | A provider sets one hourly rate per helper. | M2 | Kemas Home sets RM25. A 2-hour, 2-helper job is RM100 before travel. |
| OFR-4 | A provider can set one flat travel fee. | M2 | Kemas Home sets RM20 for every job. |
| OFR-5 | A provider chooses one acceptance policy: Instant or Request (RES-12, RES-13). | M1, M2 | Kemas Home chooses Request. |
| OFR-6 | A provider sets a minimum notice: by default 2 hours, and at least 1 hour for Instant or 2 hours for Request. | M1, M2 | Kemas Home keeps 2 hours. An Instant provider sets 1 hour. |
| OFR-7 | A provider sets a minimum number of helpers and a minimum duration for its reservations: by default 1 helper and 1 hour. The minimum duration can't be less than 1 hour. | M2 | A provider that only takes deep-cleaning jobs sets at least 2 helpers and 3 hours. Aisyah can't reserve it for 1 helper or 2 hours. |
| OFR-8 | A provider can set its minimum helpers only up to its number of active helpers. | M1 | With Siti and Nurul active, Kemas Home can set a minimum of 1 or 2 helpers, not 3. |

### F4 · Provider Calendar

**For:** Provider · **Serves:** M1, M2

**Value:** Only get reservations my team is free to do, and take as many as my helpers allow.

**Comes from:** F2 · **Leads to:** F5

**Journey**

1. Azman sets Kemas Home's working days and hours.
2. He syncs his external calendar, so his other appointments block that time.
3. He sets a buffer between jobs.
4. Each new reservation holds its number of helpers for its time. Other customers can still reserve the helpers left free. A decline, expiry or cancellation frees them.
5. If the sync fails, he's told, and he sorts out any clash it causes.

| ID | Rule | Serves | Case |
| --- | --- | --- | --- |
| CAL-1 | A provider sets its working days and hours, and can sync its Google Calendar or any calendar with an iCal link. Synced events make that time unavailable. | M1, M2 | Kemas Home works Monday–Saturday 8:00–18:00. A synced Tuesday 14:00–16:00 appointment blocks that time. |
| CAL-2 | A provider sets a buffer between jobs: by default 30 minutes. | M2 | Kemas Home keeps 30 minutes. |
| CAL-3 | A Requested or Reserved reservation holds its number of helpers from the job start until the job end plus buffer. A provider can take reservations that overlap, as long as the helpers they hold at any moment don't exceed its active helpers. | M1, M2 | Aisyah's 2-helper reservation holds both of Kemas Home's helpers on Saturday 10:00–14:30, so no one else can reserve it then. If she'd reserved 1 helper, Mei could reserve the other for 11:00–13:00. A decline or expiry frees the helpers. |
| CAL-4 | If calendar sync fails, Homa uses the last synced calendar and tells the provider. A clash it causes is the provider's to resolve. | M2 | A new private appointment doesn't sync, and Aisyah reserves that time. Kemas Home declines; an Instant provider would cancel (CNL-10). |

### F5 · Search Providers

**For:** Customer · **Serves:** M1

**Value:** Find a provider who does the jobs I need and is free when I need them, without opening every page.

**Comes from:** — · **Leads to:** F6, F7

**Journey**

1. Aisyah opens Homa and chooses her city, without signing in.
2. She picks the jobs she needs.
3. She picks the date, start time, hours and helpers.
4. She sees only the providers who can take that job, cheapest first, and opens one to see its page.

| ID | Rule | Serves | Case |
| --- | --- | --- | --- |
| SRCH-1 | A customer must choose a city to search. Only providers that cover that city and can be reserved (PRV-8) are shown. | M1 | Aisyah chooses Salak Tinggi and sees Kemas Home. Her sister chooses Shah Alam and doesn't. |
| SRCH-2 | A customer can filter providers by job. Only providers that offer every chosen job are shown. | M1 | Aisyah picks kitchen cleaning and laundry folding. Kemas Home offers both, so it's shown; a provider that only does laundry isn't. |
| SRCH-3 | A customer can filter providers by time: date, start time, hours and helpers. Only providers that could take that reservation are shown (RES-2 to RES-5). | M1 | Aisyah picks Saturday 10:00, 4 hours, 2 helpers. A 3-helper provider with 2 helpers on another job until 11:00 isn't shown; Kemas Home is. |
| SRCH-4 | Results are sorted cheapest first: by total when hours and helpers are chosen, otherwise by hourly rate. Providers that tie are shuffled for each search. | M1, M2 | For 4 hours and 2 helpers, a provider at RM200 is above Kemas Home at RM220. Two providers at RM220 swap places between searches. |

### F6 · Reservation Booking

**For:** Customer and provider · **Serves:** M1, M2

**Value:** For the customer: reserve and pay once, and get the job done. For the provider: get reservations I can take, and get paid reliably.

**Comes from:** F5 · **Leads to:** F7, F8, F9, F10, F11

**Journey**

1. On a provider's page, Aisyah picks the jobs, date, start time, hours and helpers.
2. She sees the total and pays.
3. She follows it in My reservations. With an Instant provider, it's Reserved at once. With a Request provider, Azman sees it in his request inbox and accepts or declines by the deadline. If he declines or doesn't answer, Aisyah is refunded in full.
4. On the day, the helpers arrive by the job start and work the reserved hours.
5. After the job end, Azman marks it Completed with completion media, and Aisyah is told.
6. When the Protection Window ends with no open report, Kemas Home is paid.

| ID | Rule | Serves | Case |
| --- | --- | --- | --- |
| RES-1 | A reservation has at least one of the provider's jobs, a date, a start time, hours, helpers and the customer's address, in a city the provider covers. | M1 | Aisyah picks kitchen cleaning and laundry folding, Saturday 10:00, 4 hours and 2 helpers, for her Salak Tinggi address. If she lived in Shah Alam, she couldn't reserve Kemas Home. |
| RES-2 | The job time falls within the provider's working hours and outside its synced events (CAL-1). | M1, M2 | Kemas Home works until 18:00 and has a synced appointment on Tuesday 14:00–16:00. Aisyah can't reserve Tuesday 15:00, or Saturday 16:00 for 4 hours. |
| RES-3 | A reservation's Notice is at least the provider's minimum notice (OFR-6). | M2 | At Saturday 7:00, with 2 hours' notice, the earliest start is 9:00. |
| RES-4 | A reservation lasts at least the provider's minimum duration (OFR-7), in 15-minute steps. | M1 | With a 1-hour minimum, Aisyah can reserve 1h 15m but not 1h 10m. |
| RES-5 | A customer chooses at least the provider's minimum helpers (OFR-7) and no more than the helpers free for the whole job time (CAL-2, CAL-3). | M1, M2 | Kemas Home's minimum is 1 helper. One helper is on a job elsewhere until 10:00, plus a 30-minute buffer. At 10:00 Aisyah can choose 1 helper, not 2; from 10:30 she can choose 2. |
| RES-6 | Total = rate × hours × helpers + travel fee. | M1 | 25 × 4 × 2 + 20 = RM220. |
| RES-7 | When the payment provider confirms payment, the reservation is Requested and Homa holds the payment. | M1, M2 | Aisyah pays RM220 by FPX on Monday 20:00. Her reservation is Requested and Homa holds the RM220. |
| RES-8 | A reservation keeps the provider's terms, Homa's values and the customer's address shown at checkout (P3). | M1 | Aisyah starts checkout at 19:58 at RM25 an hour. Kemas Home raises its rate to RM30 at 19:59. She pays at 20:00, and her reservation stays RM220. |
| RES-9 | A customer can't have two Requested or Reserved reservations whose job times overlap. | M1 | Aisyah can't also reserve another provider for Saturday 12:00. |
| RES-10 | When several customers pay for the same provider time and there aren't enough free helpers for all of them, payments count in the order Homa records their confirmations. A payment that no longer fits is refunded in full. | M1 | Aisyah and Mei both pay for 2 helpers on Saturday 10:00. Aisyah's payment confirms at 20:01 and Mei's at 20:02. Mei gets RM220 back straight away. |
| RES-11 | When one checkout is paid twice, the first confirmed payment counts and the other is refunded in full. | M1 | Aisyah's card retry confirms at 20:04 and her bank payment at 20:06. The 20:06 payment is refunded. |
| RES-12 | **Instant:** a reservation is Reserved as soon as it's Requested. | M1 | With an Instant provider, Aisyah's reservation is Reserved the moment she pays. |
| RES-13 | **Request:** a reservation is Reserved when the provider accepts it by the acceptance deadline. | M2 | Kemas Home accepts on Monday 22:00, and Aisyah's reservation is Reserved. |
| RES-14 | The acceptance deadline is 24 hours after the request or 1 hour before the job start, whichever is first. | M1 | A Monday 20:00 request has until Tuesday 20:00. A Saturday 7:00 request for 10:00 has until 9:00. |
| RES-15 | A request not accepted by its deadline expires, and the customer is refunded in full. | M1 | Kemas Home doesn't respond by Tuesday 20:00. Aisyah gets RM220 back. |
| RES-16 | A provider can decline a Requested reservation. The customer is refunded in full. | M2 | Kemas Home declines because two helpers are on leave. Aisyah gets RM220 back. |
| RES-17 | The provider sends the number of helpers in the reservation, who arrive by the job start. | M1 | Siti and Nurul arrive at 9:55 and start at 10:00. |
| RES-18 | The customer pays for the hours in the reservation, even if the team finishes early. | M2 | The team finishes at 13:30. Aisyah pays for 4 hours. |
| RES-19 | The provider marks the reservation Completed after the job end, with at least one item of live media as completion media. No customer confirmation is needed. | M2 | At 14:00 Azman uploads a photo of the kitchen and marks the reservation Completed. |
| RES-20 | The customer is told when the reservation is Completed, with the completion media. | M1 | Aisyah gets a notification at 14:01 with a photo of her kitchen. |
| RES-21 | A reservation not yet marked Completed triggers reminders to the provider at the job end and 2 hours later. | M2 | Kemas Home is reminded at 14:00 and 16:00, marks it on Monday, and is paid after that (RES-23). |
| RES-22 | Completion media is evidence for reports. | M1 | Support checks the completion media when Aisyah reports the bathroom wasn't cleaned. |
| RES-23 | A reservation's payout is released when it's Completed, the Protection Window has ended and every report is resolved. | M2 | With no report, Kemas Home is paid at Sunday 14:00. If Aisyah's report is still open then, the payout waits. |
| RES-24 | Homa's platform fee is 15.5% of every payout to a provider, including fee payouts. | M3 | A RM220 payout pays Kemas Home RM185.90 after a RM34.10 fee. A RM50 cancellation fee pays it RM42.25. |
| RES-25 | Fees owed to the provider are paid out like a reservation's payout: when the reservation's Protection Window ends and every report is resolved. | M2 | Aisyah's RM50 Friday cancellation fee pays Kemas Home RM42.25 at Sunday 14:00. |
| RES-26 | Each money line is rounded once to the nearest sen, half up. | M3 | A 1h 15m, 1-helper job totals 25 × 1.25 + 20 = RM51.25. Its platform fee of 7.94375 is rounded to RM7.94. |
| RES-27 | A failed transfer is retried once. If it fails again, Support takes over. | M2 | A payout to Kemas Home bounces, fails again on the retry, and Support contacts Azman. |
| RES-28 | A job starts no more than 30 days after the reservation is made. | M1, M3 | Reserving on 1 December, Aisyah can pick a job start up to 31 December. |
| RES-29 | A customer sees their reservations in My reservations, upcoming first, each with its status, provider, job time and total. | M1 | Aisyah sees her Saturday reservation as Requested on Monday, and as Reserved after Kemas Home accepts. |
| RES-30 | A provider sees its Requested reservations in a request inbox, soonest acceptance deadline first. | M2 | Azman sees Aisyah's request at the top, marked "Accept by Tuesday 20:00". |
| RES-31 | A provider sees the customer's name and city from Requested, and the full address and arrival note from Reserved. It never sees the customer's phone number; they talk in the reservation's chat. | M1 | On Monday 20:00 Azman sees "Aisyah, Salak Tinggi". After he accepts, he sees her address and "Guardhouse: say unit B-12-3". He never sees 012-345 6789. |

### F7 · Chat

**For:** Customer and provider · **Serves:** M1, M2

**Value:** Ask questions and sort out details, without leaving Homa.

**Comes from:** F5, F6 · **Leads to:** F6

**Journey**

1. Aisyah starts an Enquiry from a provider's page, or opens the chat on her reservation.
2. Azman replies from the provider app.
3. They sort out details, such as a ladder or the guardhouse. The chat reminds them that anything agreed outside Homa isn't protected.
4. When the Protection Window ends, the reservation's chat becomes read-only.

| ID | Rule | Serves | Case |
| --- | --- | --- | --- |
| CHAT-1 | Only a customer can start a chat: as an Enquiry, or from a reservation. An Enquiry stays open, and each reservation starts its own chat. | M1 | Aisyah asks Kemas Home about a ladder before reserving. When she reserves, a new chat opens for that reservation; the Enquiry stays as it is. |
| CHAT-2 | A reservation's chat is open from Requested until the Protection Window ends. | M1, M2 | Azman sends a photo of Siti and Nurul on Friday. Aisyah messages about a missed corner on Sunday morning. |
| CHAT-3 | Every chat shows that payments and arrangements outside Homa aren't protected. | M2 | Kemas Home offers a cash discount, and the reminder shows a cash job wouldn't be covered. |
| CHAT-4 | Support can read a reservation's chat as evidence for a report. | M1 | Support reads Saturday's messages to check when the team arrived. |
| CHAT-5 | A reservation's chat becomes read-only when its Protection Window ends, or when the reservation ends before its job start. | M3 | Aisyah can read Saturday's chat on Monday but not reply. |

### F8 · Reservation Cancellation

**For:** Customer and provider · **Serves:** M1, M2

**Value:** Change plans without surprises: both sides know what cancelling costs.

**Comes from:** F6 · **Leads to:** F6, to reserve again

**Journey**

1. Aisyah opens her reservation and sees what cancelling would cost now.
2. She withdraws a Requested reservation, or cancels a Reserved one.
3. Her refund is sent at once.
4. If Kemas Home can't do a job, Azman cancels it, and Aisyah is refunded in full.

| ID | Rule | Serves | Case |
| --- | --- | --- | --- |
| CNL-1 | Reservations can't be edited (P2). | M3 | Aisyah wants 3 hours instead of 4. She withdraws and reserves 3 hours (RM170) as a new reservation. |
| CNL-2 | A customer can withdraw a Requested reservation for free. It becomes Withdrawn and the payment is refunded in full. | M1 | Aisyah withdraws on Monday 21:00 and gets RM220 back. |
| CNL-3 | When a withdrawal and an acceptance happen together, the first one recorded wins. | M1 | Kemas Home accepts at 21:02:10 and Aisyah withdraws at 21:02:12. The reservation is Reserved, and she can still cancel for free (CNL-4). |
| CNL-4 | A customer can cancel a Reserved reservation for free until 24 hours before the job start. | M1 | Aisyah cancels on Wednesday and gets RM220 back. At Friday 10:00 exactly, cancelling is no longer free (CNL-5). |
| CNL-5 | A customer who cancels within 24 hours of the job start pays the provider the Base Cancellation Fee. | M2 | Aisyah cancels on Friday 22:00, pays RM50 and gets RM170 back. |
| CNL-6 | A customer who cancels after the job start pays the provider the Base Cancellation Fee + the travel fee. | M2 | Aisyah stops the job at 10:30, pays 50 + 20 = RM70 and gets RM150 back. |
| CNL-7 | A refund is sent as soon as it's decided. | M1 | Aisyah's RM170 refund is sent at Friday 22:00, when she cancels. |
| CNL-8 | A customer can't cancel a reservation after its job end. | M2 | At Saturday 15:00 Aisyah can no longer cancel. If something went wrong, she reports it (F9). |
| CNL-9 | A refund is sent once. If it fails, Support handles it manually. | M1, M3 | Aisyah's RM170 refund fails because her card has expired. Support contacts her and sends it manually. |
| CNL-10 | When a provider cancels a Reserved reservation, the customer is refunded in full. | M1 | Kemas Home cancels on Friday 20:00. Aisyah gets RM220 back. |

### F9 · Reservation Report

**For:** Customer and provider · **Serves:** M1

**Value:** When something goes wrong, Support sorts it out fairly.

**Comes from:** F6 · **Leads to:** —

**Journey**

1. During the Protection Window, Aisyah or Azman reports a problem, with a category, a description and optional media.
2. The other side can answer.
3. Support checks the chat and media, and resolves it.
4. Both sides see the outcome, including any refund or fee.

| ID | Rule | Serves | Case |
| --- | --- | --- | --- |
| RPT-1 | Reports can be made during the Protection Window. | M1 | Aisyah can report from Saturday 10:00 until Sunday 14:00. A report at Sunday 14:00 exactly is too late. |
| RPT-2 | Report categories: Provider No Show (customer), Customer No Show (provider), and Property Damage, Safety & Misconduct and Other (both). | M1 | Aisyah reports a cracked vase as Property Damage. |
| RPT-3 | A report has one category and a description. Media is optional. | M1 | Aisyah writes "Vase cracked during cleaning" and adds a photo. |
| RPT-4 | **Provider No Show:** the team doesn't arrive by the job start, or leaves before the job end without the provider cancelling. | M1 | No one arrives by 10:00, or the team leaves at 12:00. Both are a Provider No Show. |
| RPT-5 | Support confirms a Provider No Show from the customer's report, made after the job start. The provider can answer with live media taken at the address. | M1 | Aisyah reports at 10:10. Kemas Home has no arrival photo, so Support confirms. |
| RPT-6 | For a Provider No Show, the customer is refunded in full. | M1 | Aisyah gets RM220 back. |
| RPT-7 | A Provider No Show reported in the Protection Window can be confirmed even after the reservation was marked Completed. The reservation becomes Cancelled. | M1 | Kemas Home never came but marked the reservation Completed. Aisyah reports on Sunday, and Support confirms: she gets RM220 back. |
| RPT-8 | **Customer No Show:** the team arrives by the job start but can't get in to do the job. | M2 | Siti and Nurul arrive at 9:55, and no one answers the door or the chat. |
| RPT-9 | Support confirms a Customer No Show from the provider's report, made after the job start, with live media taken at the address. | M2 | At 10:10 Azman reports with Siti's photo of the door. Support confirms. |
| RPT-10 | For a Customer No Show, the reservation becomes Cancelled, and the customer pays the provider the Base Cancellation Fee + the travel fee. | M2 | Aisyah pays RM70 and gets RM150 back. |
| RPT-11 | Other reports are resolved by Support case by case. Homa doesn't pay for property damage; Support helps the customer and provider settle it. | M1, M3 | Support helps Aisyah and Azman agree on the vase. |
| RPT-12 | Support can suspend a provider only after a customer reports it and Support resolves the report. Support can lift it at any time, and the provider can be reserved again at once. | M1 | Aisyah reports Kemas Home for Safety & Misconduct. Support resolves the report and suspends Kemas Home on Thursday. Azman explains on Friday, Support lifts it, and Kemas Home shows in search again straight away. |
| RPT-13 | When a provider is suspended, its reservations that haven't started are cancelled with a full refund. A job in progress stops, and the customer is refunded in full. | M1 | Kemas Home is suspended on Thursday. Aisyah's Saturday reservation is cancelled and she gets RM220 back. |

### F10 · Rate to Homa

**For:** Customer and provider · **Serves:** M3

**Value:** Tell Homa how it went, so it gets better.

**Comes from:** F6 · **Leads to:** —

**Journey**

1. After a reservation is Completed, Aisyah and Azman are each asked to rate Homa.
2. They give 1–5 stars and an optional comment.

| ID | Rule | Serves | Case |
| --- | --- | --- | --- |
| RATE-1 | After a reservation is Completed, the customer and the provider can each rate Homa once for that reservation: 1–5 stars and an optional comment. | M3 | Aisyah gives Homa 4 stars: "Easy to reserve, but I wanted to see the helpers first." Azman gives 5 stars. |
| RATE-2 | Homa ratings are seen only by Homa. | M3 | Kemas Home never sees Aisyah's rating of Homa. |

### F11 · Provider Earnings

**For:** Provider · **Serves:** M2

**Value:** See what I've earned and when I'll be paid.

**Comes from:** F6 · **Leads to:** —

**Journey**

1. Azman opens Earnings.
2. He sees each reservation's payout: the amount, Homa's fee, what he gets, and whether it's waiting or paid.
3. He checks how much was paid to his bank account this month.

| ID | Rule | Serves | Case |
| --- | --- | --- | --- |
| ERN-1 | For each reservation with a payout, the provider sees the amount, Homa's fee and what it gets (RES-24). | M2 | Azman sees Aisyah's reservation: RM220, fee RM34.10, he gets RM185.90. |
| ERN-2 | Each payout shows Waiting, with the reason, or Paid, with the date. | M2 | On Saturday it shows "Waiting: Protection Window ends Sunday 14:00". After Sunday 14:00 it shows "Paid, Sunday". |
| ERN-3 | The provider sees the total paid to it for each month. | M2 | Ten reservations like Aisyah's in December show 10 × RM185.90 = RM1,859.00. |

### F12 · Support Console

**For:** Support · **Serves:** M1, M2

**Value:** Handle every case in one place and settle it fairly, without touching the database.

**Comes from:** a Support case email · **Leads to:** —

**Journey**

1. A case opens, and Homa emails Support a link to it.
2. Support signs in to the console and sees the open cases, oldest first.
3. Support opens a case and sees the reservation, chat, media and payments.
4. Support decides, and Homa carries out the outcome: a refund, a fee, a payout or a suspension.
5. Support closes the case with a note, and both sides are told.

| ID | Rule | Serves | Case |
| --- | --- | --- | --- |
| SUP-1 | Only people Homa adds as Support can sign in to the console. | M1 | Support signs in with [homa.helpsupport@gmail.com](mailto:homa.helpsupport@gmail.com). Azman's account can't open the console. |
| SUP-2 | Every Support case opens in the console and is emailed to Support. | M1, M3 | Aisyah reports a Provider No Show at 10:10. A case opens, and an email arrives at [homa.helpsupport@gmail.com](mailto:homa.helpsupport@gmail.com). |
| SUP-3 | Open cases are listed oldest first, each with its type, reservation and how long it's been open. | M1 | Aisyah's 10:10 report is above a refund that failed at 11:00. |
| SUP-4 | A case shows its reservation, both sides' details, the chat, completion and live media, any report, and the status of its payments and refunds. | M1 | Support reads Saturday's chat and sees Kemas Home has no live media from 10:00. |
| SUP-5 | Support resolves a report by choosing its outcome. Homa then applies the refund or fee it sets (Money outcomes). | M1 | Support confirms the Provider No Show, and Homa refunds Aisyah RM220. |
| SUP-6 | Support suspends a provider and lifts a suspension (RPT-12, RPT-13). | M1 | Support suspends Kemas Home on Thursday and lifts it a week later. |
| SUP-7 | Support closes a case with a note. A closed case's outcome and note can't be changed. | M1 | Support closes Aisyah's case: "No live media at 10:00; full refund." |
| SUP-8 | Support can remove a photo from any provider's gallery (GAL-4). | M1 | Support removes a Kemas Home photo that shows a customer's house number. |

### F13 · Provider Gallery

**For:** Provider · **Serves:** M1, M2

**Value:** Show customers the quality of my work before they reserve.

**Comes from:** F2 · **Leads to:** F5

**Journey**

1. Azman takes or picks photos of Kemas Home's past work on his phone.
2. He adds up to 15 to Kemas Home's gallery and puts the best one first.
3. Customers see the gallery on Kemas Home's page.
4. As Kemas Home does more jobs, he swaps old photos for new ones.

| ID | Rule | Serves | Case |
| --- | --- | --- | --- |
| GAL-1 | A provider can show up to 15 photos in its gallery. | M1, M2 | Kemas Home has 12 photos of kitchens and bathrooms it has cleaned. Azman can add 3 more, but not a 16th. |
| GAL-2 | The provider sets the order of its photos. The first one is shown first on its page. | M2 | Azman moves his best kitchen photo to the front. |
| GAL-3 | A provider can add, remove or replace a photo at any time. | M2 | Azman replaces an old bathroom photo with one from last Saturday. |
| GAL-4 | Gallery photos must follow Homa's Terms of Service, and must not show a customer's face, home address or personal details. | M1 | Azman blurs the house number in a photo before adding it. |

---

## Money outcomes

Amounts use the standard reservation (Total RM220, Base RM50).

| Case | Customer pays | Customer receives | Example |
| --- | --- | --- | --- |
| Another payment for the same time confirmed first | — | Full refund | Gets RM220 |
| Customer withdraws a request | — | Full refund | Gets RM220 |
| Provider declines, or request expires | — | Full refund | Gets RM220 |
| Customer cancels more than 24h before the job start | — | Full refund | Gets RM220 |
| Customer cancels within 24h of the job start | Base | Refund minus fee | Pays RM50, gets RM170 |
| Customer cancels after the job start, before the job end | Base + travel | Refund minus fee | Pays RM70, gets RM150 |
| Customer no show | Base + travel | Refund minus fee | Pays RM70, gets RM150 |
| Provider cancels, or provider no show | — | Full refund | Gets RM220 |
| Provider suspended | — | Full refund | Gets RM220 |

## Homa-set values

Every value Homa sets, in one place. A reservation keeps the values shown at checkout (P3).

| Value | Amount | Rules |
| --- | --- | --- |
| Minimum age | 18 | PRV-1, PRV-11 |
| Minimum notice | Default 2 hours; lowest 1 hour (Instant), 2 hours (Request) | OFR-6, RES-3 |
| Buffer between jobs | Default 30 minutes | CAL-2, CAL-3 |
| Minimum helpers | Default 1 | OFR-7, RES-5 |
| Duration | Default minimum 1 hour, never less; in 15-minute steps | OFR-7, RES-4 |
| Booking horizon | Job starts at most 30 days after the reservation is made | RES-28 |
| Acceptance deadline | 24 hours after the request, or 1 hour before the job start, whichever is first | RES-14 |
| Free cancellation | Until 24 hours before the job start | CNL-4, CNL-5 |
| Customer fees | Base Cancellation Fee; + travel fee after the job start or for a no-show | CNL-5, CNL-6, RPT-10 |
| Protection Window | Until 24 hours after the job end | Definitions, RPT-1, RES-23, RES-25 |
| Completion reminders | At the job end and 2 hours later | RES-21 |
| Platform fee | 15.5% of every payout | RES-24 |
| Rounding | Once per line, to the nearest sen, half up | RES-26 |
| Transfer retries | 1, then Support | RES-27 |
| Homa rating | 1–5 stars, optional comment | RATE-1 |
| Gallery photos | Up to 15 per provider | GAL-1 |

---

## Not in the MVP

These failed the bullshit test for now. Each comes back as a new version of this page, rewritten for the time it returns.

| Not in the MVP | Why | Bring back when |
| --- | --- | --- |
| Country-specific policy | Malaysia only for now | Homa launches in a second country |
| Customer identity and age verification | A verified phone number is enough for now | Misuse by customers becomes a real problem |
| Several addresses per customer | One address is enough to test the idea | Customers ask to reserve for other homes |
| Support roles and case assignment | One Support person is enough | Support grows beyond one person |
| Foreign helpers and company providers | Not needed to test the idea | Providers need foreign staff or company payouts |
| Identity monitoring and re-verification | One check at onboarding is enough for now | Homa has enough helpers that stale verifications are a risk |
| Customer and helper suspension | Only provider suspension is needed now | Abusive customers or individual helpers become a problem |
| Discounts and travel fee by city | One rate and a flat travel fee are enough | Providers ask for pricing tools |
| Supervisors | Helpers only | Providers run larger teams |
| Check-in period and roster deadline | Everything is measured from the job start | Late arrivals or roster disputes become common |
| Showing helpers before arrival | Providers already share this in chat | Customers ask for it in the app |
| Provider blocking a customer | Request providers can decline; any provider can report a customer | Providers report repeat problem customers |
| Separate helper accounts | The owner does everything in the app | Teams grow beyond what one owner can manage |
| One provider at a time for helpers | Hard to enforce without helper accounts | Helper accounts return |
| Cancellation tiers and grace period | One 24-hour policy is simpler | Providers ask for stricter or looser policies |
| Provider fines, compensation and debt | Suspension after a report is enough | Provider cancellations hurt customers often |
| Detailed last-minute and no-show fees | Two simple fees are enough | Providers lose real money on short cancellations |
| Chargeback rules | Support handles them case by case | Chargebacks become frequent |
| Smaller roster offers and helpers leaving mid-job | Rare at MVP scale; Support handles it | Partial teams happen often |
| Customer and provider ratings | Homa rating teaches us more at this stage | There are enough providers that customers need help choosing |
| Insurance Covered tag | Not needed to test the idea | Customers ask about insurance |
| Minimum rate and maximum hours | Settings providers won't miss yet | Providers ask for them |
| Detailed external service rules | How it's built, not a feature rule | — |
| Data retention schedule | Handled through the compliance list | Homa needs a full data policy |

## Compliance list

Legal duties that apply even though they aren't features. They can't be skipped.

| Duty | Source |
| --- | --- |
| Keep payment records for 7 years, with only the identity details they need. | Malaysian tax and company law |
| Answer requests to see or correct personal data within 21 days. | Personal Data Protection Act 2010 |
| Anonymise a reservation's personal data (address, arrival note, chat and media) 12 months after its Protection Window ends. | Personal Data Protection Act 2010 |
| Keep anything in an open report or Support case until the case closes. | Personal Data Protection Act 2010 |
| Keep an owner's or helper's identity data while they're on the team or the provider is open, then for 12 months after they're removed or it closes. | Personal Data Protection Act 2010 |
| Delete a customer's account when they ask, except their payment records. | Personal Data Protection Act 2010 |
| Show the privacy notice in Bahasa Malaysia and English. | Personal Data Protection Act 2010 |
| Check that the verification service's flow includes each helper's own privacy consent. | Personal Data Protection Act 2010 |
