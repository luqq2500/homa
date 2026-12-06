# 🏠 Homa MVP Features

> Source: [Homa MVP Features](https://app.notion.com/p/42d8436ade40812297fee81db079b576) in Notion, fetched 6 December 2026. Notion is the source of truth; this file is a copy.

Homa is a marketplace that helps busy homeowners get their homecare chores done by local providers. This page is the single source for what the MVP does: its principles, its features, and the journey and rules of each feature.

**Version 1.0** · 5 December 2026 · Every change is recorded in the [Homa MVP Features Log](https://app.notion.com/p/42d8436ade40817db4d1d30654fab34c).

---

## Principles

### MVP principles

Every feature and every rule must serve at least one of these.

| # | Principle | What it means |
| --- | --- | --- |
| M1 | **Chores done fast and safe.** | A busy homeowner finds a provider, reserves and gets the job done quickly, with people they can trust in their home. |
| M2 | **More jobs for providers.** | Providers get reservations with little effort and are paid reliably. |
| M3 | **Learn and ship fast.** | Homa ships the smallest set of features that works, and learns from real use before adding more. |

### Reservation principles

| # | Principle | What it means |
| --- | --- | --- |
| P1 | **Paid is committed.** | Nothing changes until the money is confirmed. The first confirmed payment wins, and any other payment is refunded at once. |
| P2 | **A change is a new reservation.** | Reservations can't be edited. To change one, the homeowner withdraws or cancels it and reserves again. |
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
| **For** | The user it serves: homeowner, provider, or both. |
| **Serves** | The MVP principles it serves. |
| **Value** | What the user gets, in one line. |
| **Journey** | The steps the user takes, start to finish, including offline moments. |
| **Rules** | What must be true along the journey. Each rule has an ID made from the feature's code, such as RES-3, and a case. |

## The bullshit test

A feature or rule is **bullshit for the MVP** when it doesn't serve M1, M2 or M3 right now. It isn't wrong; it's not now. It goes to **Not in the MVP**, with why it's out and what would bring it back.

---

## Shared

### Definitions

| Term | Definition |
| --- | --- |
| **Homeowner** | A registered customer who makes reservations. |
| **Address** | A homeowner's home address, including its city. |
| **Provider** | A homecare provider on Homa, run by one owner. |
| **Owner** | The identity-verified person who runs a provider and does everything in the app for it. |
| **Helper** | An identity-verified person in a provider's team who does the jobs. Billed per hour. Helpers don't have Homa accounts. |
| **Active** | A helper who is verified and not deactivated by the owner. |
| **Support** | Homa's support team, which verifies, confirms and resolves reports. |
| **Requested** | The homeowner has paid and the payment is held. |
| **Reserved** | The reservation is confirmed, instantly or by the provider accepting it. |
| **Reservation statuses** | Requested → Reserved → Completed. A reservation can also end as Withdrawn, Declined, Expired or Cancelled. |
| **Enquiry** | A chat a homeowner starts with a provider before reserving. |
| **Job time** | The period of the reservation, from job start to job end. |
| **Notice** | The time from making the reservation to the job start. |
| **Protection Window** | From the job start until 24 hours after the job end. |
| **Hours Fee** | Hourly rate × hours × helpers. |
| **Total** | Hours Fee + travel fee. |
| **Base Cancellation Fee** | Hourly rate × helpers × 1 hour. |

### Example setup

All cases use these people and numbers unless the case says otherwise. Names are fictional.

|  |  |
| --- | --- |
| **Homeowner** | Aisyah, a working mother whose address is in Salak Tinggi. |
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

Homa uses a **payment provider** for payments, refunds and payouts, and an **identity verification service** for identity checks and face photos. Homa decides every outcome; these services only confirm facts, such as a confirmed payment or a passed check. The rules stay the same whichever service is used.

---

## Features for homeowners

### F1 · Find a provider

**For:** Homeowner · **Serves:** M1

**Value:** See which local providers can do my chores, and what it costs, before I commit.

**Journey**

1. Aisyah opens Homa, chooses her city and sees the providers that cover it.
2. She narrows the list by the jobs she needs and the time she wants.
3. She opens Kemas Home's page and sees its jobs, tools, rate, travel fee and acceptance policy.
4. She reserves (F2), or asks a question first (F3).

| ID | Rule | Serves | Case |
| --- | --- | --- | --- |
| FIND-1 | A homeowner must choose a city to search. Only providers that cover that city and can be reserved (SETUP-2) are shown. | M1 | Aisyah chooses Salak Tinggi and sees Kemas Home. Her sister chooses Shah Alam and doesn't. |
| FIND-2 | A provider's page shows its jobs, tools, hourly rate per helper, travel fee and acceptance policy. | M1 | Aisyah sees "RM25 per helper per hour, RM20 travel, Request" on Kemas Home's page. |
| FIND-3 | A homeowner can filter providers by job. Only providers that offer every chosen job are shown. | M1 | Aisyah picks kitchen cleaning and laundry folding. Kemas Home offers both, so it's shown; a provider that only does laundry isn't. |
| FIND-4 | A homeowner can filter providers by time: date, start time, hours and helpers. Only providers that could take that reservation are shown (RES-4, RES-5, RES-6, RES-18). | M1 | Aisyah picks Saturday 10:00, 4 hours, 2 helpers. A provider with another job until 11:00 isn't shown; Kemas Home is. |

### F2 · Reserve a job

**For:** Homeowner · **Serves:** M1, M2

**Value:** Reserve a team for a time that suits me, pay once, and know when it's confirmed.

**Journey**

1. Aisyah picks the jobs, date, start time, hours and number of helpers.
2. If it's her first reservation, she signs in with Google or Apple and registers.
3. She sees the total and pays.
4. With an Instant provider, the reservation is confirmed at once. With a Request provider, she waits for the provider to accept.
5. She's told when it's confirmed, declined or expired.

| ID | Rule | Serves | Case |
| --- | --- | --- | --- |
| RES-1 | A homeowner registers with a name, an address (including its city) and an arrival note, and agrees to the Terms of Service. A profile photo is optional. | M1 | Aisyah enters her name, her address with the city Salak Tinggi, and "Guardhouse: say unit B-12-3". No phone number or ID is asked for. |
| RES-2 | A homeowner signs in through Google or Apple. One Google or Apple account holds one homeowner account. | M1, M3 | Aisyah signs in with Google in one tap. |
| RES-3 | A reservation has at least one of the provider's jobs, a date, a start time, hours, helpers and the homeowner's address, in a city the provider covers. | M1 | Aisyah picks kitchen cleaning and laundry folding, Saturday 10:00, 4 hours, 2 helpers and her saved Salak Tinggi address. Her sister's Shah Alam address can't be used to reserve Kemas Home. |
| RES-4 | The job time falls within the provider's working hours and free time (OFFER-4, OFFER-8). | M1, M2 | With a job elsewhere 8:00–10:00 and a 30-minute buffer, Aisyah's earliest start is 10:30. |
| RES-5 | A reservation's Notice is at least the provider's minimum notice (OFFER-7). | M2 | At Saturday 7:00, with 2 hours' notice, the earliest start is 9:00. |
| RES-6 | A reservation lasts at least the provider's minimum duration (OFFER-9), in 15-minute steps. | M1 | With a 1-hour minimum, Aisyah can reserve 1h 15m but not 1h 10m. |
| RES-7 | Total = rate × hours × helpers + travel fee. | M1 | 25 × 4 × 2 + 20 = RM220. |
| RES-8 | When the payment provider confirms payment, the reservation is Requested and the payment is held. | M1, M2 | Aisyah pays RM220 on Monday 20:00. Her reservation is Requested. |
| RES-9 | A reservation keeps the provider's terms, Homa's values and the homeowner's address shown at checkout (P3). | M1 | Aisyah starts checkout at 19:58 at RM25 an hour. Kemas Home raises its rate to RM30 at 19:59. She pays at 20:00, and her reservation stays RM220. |
| RES-10 | A provider has one reservation at a time. A Requested or Reserved reservation blocks the provider from the job start until the job end plus buffer. | M1, M2 | Aisyah's reservation blocks Kemas Home on Saturday 10:00–14:30. A decline or expiry frees the time. |
| RES-11 | A homeowner can't have two Requested or Reserved reservations whose job times overlap. | M1 | Aisyah can't also reserve another provider for Saturday 12:00. |
| RES-12 | When several homeowners pay for the same provider time, the first confirmed payment wins. Every other payment is refunded in full at once. | M1 | Aisyah's payment confirms at 20:01 and Mei's at 20:02. Mei gets RM220 back straight away. |
| RES-13 | When one checkout is paid twice, the first confirmed payment counts and the other is refunded in full at once. | M1 | Aisyah's card retry confirms at 20:04 and her bank payment at 20:06. The 20:06 payment is refunded. |
| RES-14 | **Instant:** a reservation is Reserved as soon as it's Requested. | M1 | With an Instant provider, Aisyah's reservation is Reserved the moment she pays. |
| RES-15 | **Request:** a reservation is Reserved when the provider accepts it by the acceptance deadline. | M2 | Kemas Home accepts on Monday 22:00, and Aisyah's reservation is Reserved. |
| RES-16 | The acceptance deadline is 24 hours after the request or 1 hour before the job start, whichever is first. | M1 | A Monday 20:00 request has until Tuesday 20:00. A Saturday 7:00 request for 10:00 has until 9:00. |
| RES-17 | A request not accepted by its deadline expires, and the homeowner is refunded in full. | M1 | Kemas Home doesn't respond by Tuesday 20:00. Aisyah gets RM220 back. |
| RES-18 | A homeowner chooses at least the provider's minimum helpers (OFFER-9) and no more than its active helpers at checkout. | M1 | Kemas Home has a minimum of 1 helper and 2 active helpers, so Aisyah can choose 1 or 2, not 3. |

### F3 · Chat with my provider

**For:** Homeowner and provider · **Serves:** M1, M2

**Value:** Ask questions and sort out details with my provider, without leaving Homa.

**Journey**

1. Aisyah starts an Enquiry from Kemas Home's page, signing in with Google or Apple first if she hasn't yet, or chats from her reservation.
2. Azman replies from the provider app.
3. The chat stays open until the Protection Window ends, then becomes read-only.

| ID | Rule | Serves | Case |
| --- | --- | --- | --- |
| CHAT-1 | Only a homeowner can start a chat: as an Enquiry, or from a reservation. An Enquiry stays open, and each reservation starts its own chat. | M1 | Aisyah asks Kemas Home about a ladder before reserving. When she reserves, a new chat opens for that reservation; the Enquiry stays as it is. |
| CHAT-2 | A reservation's chat is open from Requested until the Protection Window ends. | M1, M2 | Azman sends a photo of Siti and Nurul on Friday. Aisyah messages about a missed corner on Sunday morning. |
| CHAT-3 | Every chat shows that payments and arrangements outside Homa aren't protected. | M2 | Kemas Home offers a cash discount, and the reminder shows a cash job wouldn't be covered. |
| CHAT-4 | Support can read a reservation's chat as evidence for a report. | M1 | Support reads Saturday's messages to check when the team arrived. |
| CHAT-5 | A reservation's chat becomes read-only when its Protection Window ends, or when the reservation ends before its job start. | M3 | Aisyah can read Saturday's chat on Monday but not reply. |

### F4 · Change or cancel

**For:** Homeowner · **Serves:** M1

**Value:** Change my plans without surprises: I know what I'll pay before I cancel.

**Journey**

1. Aisyah opens her reservation and sees what cancelling would cost now.
2. She withdraws a Requested reservation, or cancels a Reserved one.
3. Her refund is sent at once.
4. To change the time or hours, she reserves again (F2).

| ID | Rule | Serves | Case |
| --- | --- | --- | --- |
| CHANGE-1 | Reservations can't be edited (P2). | M3 | Aisyah wants 3 hours instead of 4. She withdraws and reserves 3 hours (RM170) as a new reservation. |
| CHANGE-2 | A homeowner can withdraw a Requested reservation for free. It becomes Withdrawn and the payment is refunded in full. | M1 | Aisyah withdraws on Monday 21:00 and gets RM220 back. |
| CHANGE-3 | When a withdrawal and an acceptance happen together, the first one recorded wins. | M1 | Kemas Home accepts at 21:02:10 and Aisyah withdraws at 21:02:12. The reservation is Reserved, and she can still cancel for free (CHANGE-4). |
| CHANGE-4 | A homeowner can cancel a Reserved reservation for free until 24 hours before the job start. | M1 | Aisyah cancels on Wednesday and gets RM220 back. |
| CHANGE-5 | A homeowner who cancels within 24 hours of the job start pays the provider the Base Cancellation Fee. | M2 | Aisyah cancels on Friday 22:00, pays RM50 and gets RM170 back. |
| CHANGE-6 | A homeowner who cancels after the job start pays the provider the Base Cancellation Fee + the travel fee. | M2 | Aisyah stops the job at 10:30, pays 50 + 20 = RM70 and gets RM150 back. |
| CHANGE-7 | A refund is sent as soon as it's decided. | M1 | Aisyah's RM170 refund is sent at Friday 22:00, when she cancels. |
| CHANGE-8 | A homeowner can't cancel a reservation after its job end. | M2 | At Saturday 15:00 Aisyah can no longer cancel. If something went wrong, she reports it (F6). |
| CHANGE-9 | A refund is sent once. If it fails, Support handles it manually. | M1, M3 | Aisyah's RM170 refund fails because her card has expired. Support contacts her and sends it manually. |

### F5 · Get the job done

**For:** Homeowner · **Serves:** M1

**Value:** The team turns up on time, does the job, and I know when it's done.

**Journey**

1. The number of helpers in the reservation arrives by the job start.
2. They work the hours in the reservation.
3. The owner marks the job Completed with an after-photo (HANDLE-3).
4. Aisyah is told, with the photo.

| ID | Rule | Serves | Case |
| --- | --- | --- | --- |
| JOB-1 | The provider sends the number of active helpers in the reservation, who arrive by the job start. | M1 | Siti and Nurul arrive at 9:55 and start at 10:00. |
| JOB-2 | The homeowner pays for the hours in the reservation, even if the team finishes early. | M2 | The team finishes at 13:30. Aisyah pays for 4 hours. |
| JOB-3 | The homeowner is told when the job is Completed, with the after-photo. | M1 | Aisyah gets a notification at 14:01 with a photo of her kitchen. |

### F6 · Report a problem

**For:** Homeowner and provider · **Serves:** M1

**Value:** When something goes wrong, Support sorts it out fairly.

**Journey**

1. Aisyah or Azman reports a problem during the Protection Window, with a category, a description and optional photos.
2. The other side can answer.
3. Support resolves it. The provider's payout waits until it does (PAID-2).

| ID | Rule | Serves | Case |
| --- | --- | --- | --- |
| REPORT-1 | Reports can be made during the Protection Window. | M1 | Aisyah can report from Saturday 10:00 to Sunday 14:00. |
| REPORT-2 | Report categories: Provider No Show (homeowner), Customer No Show (provider), and Property Damage, Safety & Misconduct and Other (both). | M1 | Aisyah reports a cracked vase as Property Damage. |
| REPORT-3 | A report has one category and a description. Media is optional. | M1 | Aisyah writes "Vase cracked during cleaning" and adds a photo. |
| REPORT-4 | **Provider No Show:** the team doesn't arrive by the job start, or leaves before the job end without the provider cancelling. | M1 | No one arrives by 10:00, or the team leaves at 12:00. Both are a Provider No Show. |
| REPORT-5 | Support confirms a Provider No Show from the homeowner's report, made after the job start. The owner can answer with a photo taken at the address and its location at the time. | M1 | Aisyah reports at 10:10. Kemas Home has no arrival photo, so Support confirms. |
| REPORT-6 | For a Provider No Show, the homeowner is refunded in full. It counts toward suspension (REPORT-10). | M1 | Aisyah gets RM220 back. |
| REPORT-7 | A Provider No Show reported in the Protection Window can be confirmed even after the job was marked Completed. The reservation becomes Cancelled. | M1 | Kemas Home never came but marked the job Completed. Aisyah reports on Sunday, and Support confirms: she gets RM220 back. |
| REPORT-8 | **Customer No Show:** Support confirms it from the owner's report, made after the job start, with a photo at the address and its location. The reservation becomes Cancelled, and the homeowner pays the provider the Base Cancellation Fee + the travel fee. | M2 | No one answers at 9:55. At 10:10 Azman reports with Siti's photo of the door. Aisyah pays RM70 and gets RM150 back. |
| REPORT-9 | Other reports are resolved by Support case by case. Homa doesn't pay for property damage; Support helps the homeowner and provider settle it. | M1, M3 | Support helps Aisyah and Azman agree on the vase. |
| REPORT-10 | Support can suspend a provider after a confirmed Safety & Misconduct report, or after repeated provider cancellations or no-shows. The suspension lasts until Support lifts it. | M1 | Kemas Home doesn't show up twice in a month. Support suspends it until it explains and commits to fixing it. |
| REPORT-11 | When a provider is suspended, its reservations that haven't started are cancelled with a full refund. A job in progress stops, and the homeowner is refunded in full. | M1 | Kemas Home is suspended on Thursday. Aisyah's Saturday reservation is cancelled and she gets RM220 back. |

### F7 · Rate Homa

**For:** Homeowner and provider · **Serves:** M3

**Value:** Tell Homa how it went, so it gets better.

**Journey**

1. After a job is Completed, Aisyah and Azman are each asked to rate Homa.
2. They give 1–5 stars and an optional comment.

| ID | Rule | Serves | Case |
| --- | --- | --- | --- |
| RATE-1 | After a job is Completed, the homeowner and the provider can each rate Homa once for that reservation: 1–5 stars and an optional comment. | M3 | Aisyah gives Homa 4 stars: "Easy to reserve, but I wanted to see the helpers first." Azman gives 5 stars. |
| RATE-2 | Homa ratings are seen only by Homa. | M3 | Kemas Home never sees Aisyah's rating of Homa. |

---

## Features for providers

### F8 · Set up my business

**For:** Provider · **Serves:** M1, M2

**Value:** Get verified and ready to take reservations, fast.

**Journey**

1. Azman signs in with Google and verifies himself with his MyKad and a face photo.
2. He adds his payout account, which is verified.
3. He adds at least one helper (F9) and sets his offering (F10).
4. Kemas Home goes live.

| ID | Rule | Serves | Case |
| --- | --- | --- | --- |
| SETUP-1 | Every provider has one owner: a Malaysian citizen or permanent resident, aged 18 or above, verified with their MyKad or MyPR. | M1 | Azman verifies with his MyKad and opens Kemas Home. |
| SETUP-2 | A provider can be reserved only when it has a verified payout account in the owner's name and at least one active helper. | M1, M2 | Kemas Home goes live once Azman's bank account is verified and Siti is added. |
| SETUP-3 | The owner does everything in the app for the provider: chat, accepting, marking jobs Completed, reports and settings. | M3 | Siti finishes the job; Azman uploads the after-photo and marks it Completed. |
| SETUP-4 | Every owner and helper has a verified profile photo of their face. A new photo replaces the old one only once it's verified. | M1 | Siti's photo is checked during her verification. When Azman uploads a new one, the old photo stays until the new one is verified. |
| SETUP-5 | For each owner and helper, Homa stores their name, profile photo, verification result and MyKad or MyPR number. Copies of identity documents and face-scan data stay with the verification service. | M1 | Homa holds Siti's name, photo, "passed, 4 December" and her MyKad number, but not a picture of her card. |
| SETUP-6 | The identity number is used only to recognise a person and to check payout accounts. Homeowners and providers never see it. In Homa, only Support can view it, and every view is recorded. | M1 | Aisyah never sees Siti's MyKad number. A Support agent who opens it for a case is recorded. |
| SETUP-7 | A provider can change its payout account. Payouts wait until the new account is verified, and the owner is told of every change. | M2 | Kemas Home changes banks on Thursday. Its Sunday payout is paid after the new account is verified on Monday. |
| SETUP-8 | A provider can't close its account while it has Requested or Reserved reservations. | M1 | Kemas Home must cancel Aisyah's Saturday reservation before it can close. |
| SETUP-9 | An owner signs in through Google or Apple. One Google or Apple account can hold one homeowner account and one provider account. | M3 | Azman signs in with the same Google account he uses to reserve cleaning for his own home, and switches to Kemas Home. |

### F9 · Build my team

**For:** Provider · **Serves:** M1, M2

**Value:** Add my helpers once, and send them to jobs.

**Journey**

1. Azman adds Siti in the provider app.
2. On Azman's phone, Siti scans her MyKad, takes a face photo and agrees to the privacy notice.
3. Once verified, Siti is active and can be sent to jobs.
4. Azman deactivates a helper on leave, and removes one who leaves.

| ID | Rule | Serves | Case |
| --- | --- | --- | --- |
| TEAM-1 | The owner adds each helper in the provider app. The helper is verified there with their MyKad or MyPR, must be aged 18 or above, and agrees to Homa's privacy notice themselves during the check. | M1 | Azman adds Siti. On Azman's phone, Siti scans her MyKad, takes a face photo and ticks the privacy notice. |
| TEAM-2 | The owner can also work as a helper in their own team. | M2 | Azman sometimes joins jobs as a helper when Nurul is on leave. |
| TEAM-3 | The owner can deactivate a helper and reactivate them. Only active helpers can be sent to jobs. | M2 | Nurul is deactivated for two weeks' leave and reactivated when she's back. |
| TEAM-4 | The owner removes a helper who no longer works for the provider. A removed helper can only come back by being added and verified again. | M1 | Nurul resigns and Azman removes her the same day. |
| TEAM-5 | The owner can deactivate or remove a helper only if the active helpers stay at or above the provider's minimum helpers (OFFER-9). | M1 | If Kemas Home's minimum were 2 helpers, Azman couldn't deactivate Nurul until he lowered it to 1. |

### F10 · Set my offering and availability

**For:** Provider · **Serves:** M2

**Value:** Show what I do and when I'm free, so I only get jobs I can take.

**Journey**

1. Azman picks Kemas Home's jobs, tools and cities.
2. He sets the rate, travel fee, acceptance policy, minimum notice, buffer, and minimum helpers and duration.
3. He sets working hours and syncs his calendar, so busy times are blocked.

| ID | Rule | Serves | Case |
| --- | --- | --- | --- |
| OFFER-1 | A provider chooses its jobs, tools and cities from Homa's presets. | M1, M3 | Kemas Home picks kitchen cleaning, laundry folding and bathroom cleaning, and Salak Tinggi, Cyberjaya and Putrajaya. |
| OFFER-2 | A provider sets one hourly rate per helper. | M2 | Kemas Home sets RM25. A 2-hour, 2-helper job is RM100 before travel. |
| OFFER-3 | A provider can set one flat travel fee. | M2 | Kemas Home sets RM20 for every job. |
| OFFER-4 | A provider sets its working days and hours, and can sync its external calendars. Synced events make that time unavailable. | M1, M2 | Kemas Home works Monday–Saturday 8:00–18:00. A synced Tuesday 14:00–16:00 appointment blocks that time. |
| OFFER-5 | If calendar sync fails, Homa uses the last synced calendar and tells the owner. A clash it causes is the provider's to resolve. | M2 | A new private appointment doesn't sync, Aisyah reserves that time, and Kemas Home declines. |
| OFFER-6 | A provider chooses one acceptance policy: Instant or Request (RES-14, RES-15). | M1, M2 | Kemas Home chooses Request. |
| OFFER-7 | A provider sets a minimum notice: by default 2 hours, and at least 1 hour for Instant or 2 hours for Request. | M1, M2 | Kemas Home keeps 2 hours. An Instant provider sets 1 hour. |
| OFFER-8 | A provider sets a buffer between jobs: by default 30 minutes. | M2 | Kemas Home keeps 30 minutes. |
| OFFER-9 | A provider sets a minimum number of helpers and a minimum duration for its reservations: by default 1 helper and 1 hour. The minimum duration can't be less than 1 hour. | M2 | A provider that only takes deep-cleaning jobs sets at least 2 helpers and 3 hours. Aisyah can't reserve it for 1 helper or 2 hours. |
| OFFER-10 | A provider can set its minimum helpers only up to its number of active helpers. | M1 | With Siti and Nurul active, Kemas Home can set a minimum of 1 or 2 helpers, not 3. |

### F11 · Handle my reservations

**For:** Provider · **Serves:** M2

**Value:** Stay in control of my jobs: accept, decline, cancel and close them out.

**Journey**

1. A new reservation arrives. With Request, Azman accepts or declines it by the deadline.
2. If he can't do a job, he cancels it.
3. After the job end, he marks it Completed with an after-photo.
4. If the homeowner isn't there, he reports a Customer No Show (REPORT-8).

| ID | Rule | Serves | Case |
| --- | --- | --- | --- |
| HANDLE-1 | A provider can decline a Requested reservation. The homeowner is refunded in full. | M2 | Kemas Home declines because two helpers are on leave. Aisyah gets RM220 back. |
| HANDLE-2 | When a provider cancels a Reserved reservation, the homeowner is refunded in full. Provider cancellations count toward suspension (REPORT-10). | M1 | Kemas Home cancels on Friday 20:00. Aisyah gets RM220 back. |
| HANDLE-3 | The owner marks the job Completed after the job end, with at least one after-photo. No homeowner confirmation is needed. | M2 | At 14:00 Azman uploads a photo of the kitchen and marks the job Completed. |
| HANDLE-4 | A job not yet marked Completed triggers reminders at the job end and 2 hours later. The payout waits until it's marked. | M2 | Kemas Home is reminded at 14:00 and 16:00, marks it on Monday, and is paid after that. |
| HANDLE-5 | Completion photos are evidence for reports. | M1 | Support checks the after-photo when Aisyah reports the bathroom wasn't cleaned. |

### F12 · Get paid

**For:** Provider · **Serves:** M2

**Value:** Get paid reliably for every job, and for late cancellations.

**Journey**

1. The job is Completed.
2. The Protection Window ends with no open report.
3. Kemas Home's payout is sent, less Homa's platform fee.
4. Fees from late cancellations and customer no-shows are paid the same way.

| ID | Rule | Serves | Case |
| --- | --- | --- | --- |
| PAID-1 | The homeowner's payment is held from the moment the reservation is Requested. | M1, M2 | Aisyah's RM220 is held from Monday 20:00. |
| PAID-2 | A job's payout is released when the job is Completed, the Protection Window has ended and every report is resolved. | M2 | With no report, Kemas Home is paid at Sunday 14:00. If Aisyah's report is still open then, the payout waits. |
| PAID-3 | Homa's platform fee is 15.5% of every payout to a provider, including fee payouts. | M3 | A RM220 payout pays Kemas Home RM185.90 after a RM34.10 fee. A RM50 cancellation fee pays it RM42.25. |
| PAID-4 | Fees owed to the provider are paid out like a job's payout: when the reservation's Protection Window ends and every report is resolved. | M2 | Aisyah's RM50 Friday cancellation fee pays Kemas Home RM42.25 at Sunday 14:00. |
| PAID-5 | Each money line is rounded once to the nearest sen, half up. | M3 | A 1h 15m, 1-helper job totals 25 × 1.25 + 20 = RM51.25. Its platform fee of 7.94375 is rounded to RM7.94. |
| PAID-6 | A failed transfer is retried once. If it fails again, Support takes over. | M2 | A payout to Kemas Home bounces, fails again on the retry, and Support contacts Azman. |

---

## Money outcomes

Amounts use the standard reservation (Total RM220, Base RM50).

| Case | Homeowner pays | Homeowner receives | Example |
| --- | --- | --- | --- |
| Another payment for the same time confirmed first | — | Full refund | Gets RM220 |
| Homeowner withdraws a request | — | Full refund | Gets RM220 |
| Provider declines, or request expires | — | Full refund | Gets RM220 |
| Homeowner cancels more than 24h before the job start | — | Full refund | Gets RM220 |
| Homeowner cancels within 24h of the job start | Base | Refund minus fee | Pays RM50, gets RM170 |
| Homeowner cancels after the job start, before the job end | Base + travel | Refund minus fee | Pays RM70, gets RM150 |
| Customer no show | Base + travel | Refund minus fee | Pays RM70, gets RM150 |
| Provider cancels, or provider no show | — | Full refund | Gets RM220 |
| Provider suspended | — | Full refund | Gets RM220 |

## Homa-set values

Every value Homa sets, in one place. A reservation keeps the values shown at checkout (P3).

| Value | Amount | Rules |
| --- | --- | --- |
| Minimum age | 18 | SETUP-1, TEAM-1 |
| Minimum notice | Default 2 hours; lowest 1 hour (Instant), 2 hours (Request) | OFFER-7, RES-5 |
| Buffer between jobs | Default 30 minutes | OFFER-8, RES-10 |
| Minimum helpers | Default 1 | OFFER-9, RES-18 |
| Duration | Default minimum 1 hour, never less; in 15-minute steps | OFFER-9, RES-6 |
| Acceptance deadline | 24 hours after the request, or 1 hour before the job start, whichever is first | RES-16 |
| Free cancellation | Until 24 hours before the job start | CHANGE-4, CHANGE-5 |
| Homeowner fees | Base Cancellation Fee; + travel fee after the job start or for a no-show | CHANGE-5, CHANGE-6, REPORT-8 |
| Protection Window | Until 24 hours after the job end | Definitions, REPORT-1, PAID-2, PAID-4 |
| Completion reminders | At the job end and 2 hours later | HANDLE-4 |
| Platform fee | 15.5% of every payout | PAID-3 |
| Rounding | Once per line, to the nearest sen, half up | PAID-5 |
| Transfer retries | 1, then Support | PAID-6 |
| Homa rating | 1–5 stars, optional comment | RATE-1 |

---

## Not in the MVP

These failed the bullshit test for now. Each comes back as a new version of this page, rewritten for the time it returns.

| Not in the MVP | Why | Bring back when |
| --- | --- | --- |
| Country-specific policy | Malaysia only for now | Homa launches in a second country |
| Homeowner identity and age verification | Slows homeowners before their first reservation | Misuse by homeowners becomes a real problem |
| Foreign helpers and company providers | Not needed to test the idea | Providers need foreign staff or company payouts |
| Identity monitoring and re-verification | One check at onboarding is enough for now | Homa has enough helpers that stale verifications are a risk |
| Homeowner and helper suspension | Only provider suspension is needed now | Abusive homeowners or individual helpers become a problem |
| Discounts and travel fee by city | One rate and a flat travel fee are enough | Providers ask for pricing tools |
| Supervisors | Helpers only | Providers run larger teams |
| Check-in period and roster deadline | Everything is measured from the job start | Late arrivals or roster disputes become common |
| Showing helpers before arrival | Providers already share this in chat | Homeowners ask for it in the app |
| Provider blocking a homeowner | Request providers can decline | Providers report repeat problem homeowners |
| Separate helper accounts | The owner does everything in the app | Teams grow beyond what one owner can manage |
| One provider at a time for helpers | Hard to enforce without helper accounts | Helper accounts return |
| Cancellation tiers and grace period | One 24-hour policy is simpler | Providers ask for stricter or looser policies |
| Provider fines, compensation, debt and rejoining | Suspension after repeated cases is enough | Provider cancellations hurt homeowners often |
| Detailed last-minute and no-show fees | One fee is simpler | Providers lose real money on short cancellations |
| Chargeback rules | Support handles them case by case | Chargebacks become frequent |
| Smaller roster offers and helpers leaving mid-job | Rare at MVP scale; Support handles it | Partial teams happen often |
| Homeowner and provider ratings | Homa rating teaches us more at this stage | There are enough providers that homeowners need help choosing |
| Insurance Covered tag | Not needed to test the idea | Homeowners ask about insurance |
| Proof-of-work photos, minimum rate and maximum hours | Settings providers won't miss yet | Providers ask for them |
| Detailed external service rules | How it's built, not a feature rule | — |
| Data retention schedule | Handled through the compliance list | Homa needs a full data policy |
| Homeowner account deactivation and data deletion in the app | Handled as Support requests | Requests become frequent |

## Compliance list

Legal duties that apply even though they aren't features. They can't be skipped.

| Duty | Source |
| --- | --- |
| Keep payment records for 7 years, with only the identity details they need. | Malaysian tax and company law |
| Answer requests to see or correct personal data within 21 days. | Personal Data Protection Act 2010 |
| Anonymise a reservation's personal data (address, arrival note, chat and photos) 12 months after its Protection Window ends. | Personal Data Protection Act 2010 |
| Keep anything in an open report or Support case until the case closes. | Personal Data Protection Act 2010 |
| Keep an owner's or helper's identity data while they're on the team or the provider is open, then for 12 months after they're removed or it closes. | Personal Data Protection Act 2010 |
| Delete a homeowner's account when they ask, except their payment records. | Personal Data Protection Act 2010 |
| Show the privacy notice in Bahasa Malaysia and English. | Personal Data Protection Act 2010 |
| Check that the verification service's flow includes each helper's own privacy consent. | Personal Data Protection Act 2010 |
