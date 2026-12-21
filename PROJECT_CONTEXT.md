# Expenses Log: Project Context

> Single source of truth for what we are building and why. Read this before writing any
> code. Keep it current: when a decision is made, update the relevant section and add it
> to the "Decisions log" at the end.

**Owner:** Rohit
**Status:** v0.3 "Kharcha" built 2026-10-30 from the 25 approved screens (`design/kharcha-screens/`). v0.1/v0.2 on 2026-10-27.: parser, categorization, projection, encrypted DB, SMS listener + backfill, home / transactions / summary / manual entry screens. Waiting on real SMS samples.
**Last updated:** 2026-10-27

---

## 1. What we are building

A personal money tracking app for Android, built for India, that logs spending and income
automatically and in real time. In India almost every bank, card and UPI transaction
triggers an SMS. The app listens for those SMS, detects the transaction, works out what it
was for, and puts it in the right category and subcategory, so daily money flow is
tracked with near-zero manual effort.

### Problem
- Manual expense apps fail because logging every chai, auto ride and grocery run is tedious.
- Transaction SMS already contain amount, payee, account and time, but nobody reads them back.

### Goals
1. Detect every transaction (expense and income) from SMS the moment it arrives.
2. Work out what it was (merchant / payee) and auto-categorize it.
3. Show where the money goes: today, this week, this month, by category.
4. Show how much has been spent this month, the projected spend for the month, and how
   that compares with the last 30 days, right on the home screen.
5. Make correcting a category a one-tap action, and learn from it.

### Primary user
Rohit, on his own phone. If it works well, publishing on the Play Store may come later,
so keep that path open (see section 5), but do not build multi-user features now.

### Non-goals
- Paying bills or moving money
- Reading OTPs or any non-financial SMS
- Investment portfolio tracking (investments are recorded as outflows only)
- Cloud sync / multi-device (for now)

---

## 2. Features

### MVP

#### Home screen (landing page)
The first screen Rohit sees answers three questions at a glance: how much have I spent,
where am I heading, and what needs my attention.

1. **This month so far:** total spent from the 1st of the month until today.
2. **Projected spend for the month:** forecast month-end total (see "Projection" below).
3. **Change vs last 30 days:** increase / decrease of the projected month spend against
   total spend in the **rolling last 30 days** (the 30 days ending yesterday), as an
   amount and a percentage (e.g. "Rs 4,200 (12%) more than the last 30 days").
   Not compared with last calendar month, because months differ through the year
   (festivals, annual bills, travel). Also show the daily average this month vs the
   daily average of the last 30 days, so early-month numbers are fair.
4. **Needs your attention:** transactions the app detected but could not categorize
   confidently, or could not fully parse. Each can be categorized with one tap; a count
   badge shows how many are pending.
5. **Recent transactions:** latest categorized transactions (category icon, payee,
   amount, time), with a link to the full log.

Expenses only are counted in these totals; income and transfers are excluded (income
can appear as a secondary line, e.g. "Income this month").

#### Projection (first version)
Keep it simple and explainable, improve later:
- `projected = spent_so_far + expected_recurring_not_yet_paid + daily_run_rate x days_left`
- `daily_run_rate` = average daily variable (non-recurring) spend so far this month,
  blended with the last 30 days' daily average early in the month (when there is little data).
- `expected_recurring_not_yet_paid` = known monthly payments (rent, EMIs, bills,
  subscriptions) seen in the previous cycle but not yet seen this month. Until recurring detection
  exists, start with rules + payments Rohit marks as "monthly".
- Show "Projected" with a short "how is this calculated" explanation.
- In the first month (no history), show only the run-rate projection and no comparison.

#### Other MVP features
- **Real-time SMS listener:** catch new transaction SMS; parse amount, debit/credit,
  account/card (last 4), merchant/VPA, date-time, reference number, balance if present.
- **Historical import:** on first launch, scan the existing SMS inbox (default: last 6
  months, configurable) to backfill.
- **Expenses and income:** both tracked. Transfers between own accounts are excluded
  from both.
- **Auto-categorization:** category + subcategory from rules; unknowns go to an
  "Uncategorized" inbox.
- **Quick-fix notification** after each transaction: "Rs 250 at Zomato, Food > Food
  delivery. Tap to change." Correcting offers "Always use this for this merchant".
- **Manual entry** for cash spends and cash income.
- **Views:**
  - Home screen (above)
  - Daily log (list of transactions per day)
  - Monthly summary: total spent, total income, net, breakdown by category / subcategory
  - Month-over-month trend chart
- **Edit / split / ignore:** mark as not-an-expense (self transfer, refund), add a note,
  split one transaction across categories.
- **Category management:** add, rename, hide, reorder categories and subcategories.

### Next (after MVP)
- **Better forecasting:** improve the MVP projection (category-level forecasts,
  seasonality, festivals), savings forecast.
- **Recurring payment detection:** spot monthly bills / subscriptions / EMIs automatically
  (feeds the projection).
- **Budgets:** approach still to be decided (Rohit: "budget is a little different, we will
  see"). Likely monthly limits per category with alerts, informed by actual spend history.
- **Insights:** biggest categories, unusual spends, comparisons with previous months.

### Later
- Export (CSV / Excel), encrypted backup and restore
- Play Store release (if the personal version works well)
- Smarter categorization (on-device ML or optional LLM)

---

## 3. Categories

Two levels: **Category > Subcategory**. Rohit's starting six are marked **(given)**.
This list is the default seed; categories and subcategories are user-editable. Every
category also gets an implicit "Other" subcategory.

### Expense categories

| Category | Subcategories |
|---|---|
| Food **(given)** | Groceries, Fruits & vegetables, Dairy & milk, Restaurants, Food delivery, Cafe & coffee, Tea & snacks, Street food, Office meals / canteen, Sweets & bakery, Alcohol |
| Transport **(given)** | Cab, Auto, Bike taxi, Bus, Metro, Local train, Fuel, Parking, Tolls / FASTag, Vehicle service & repair, Vehicle insurance, Bike / car rental |
| Bills **(given)** | Electricity, Internet / broadband, Mobile postpaid, Mobile recharge, Water, Gas / LPG / piped gas, DTH / cable, Society maintenance, Utilities (other) |
| Health **(given)** | Medicines / pharmacy, Doctor consultation, Hospital, Lab tests, Dental, Eye care, Health insurance premium, Gym / fitness, Yoga / sports |
| Gift **(given)** | Gifts, Wedding / shagun, Festivals, Donations / charity, Religious / temple |
| Family **(given)** | Money to parents, Money to siblings / relatives, Household help (maid, cook, driver), Kids, Pets, Elder care |
| Housing | Rent, Home loan EMI, Repairs & maintenance, Furniture & furnishing, Home appliances, Cleaning & laundry, Security deposit |
| Shopping | Clothing, Footwear, Accessories, Electronics & gadgets, Home & kitchen, Online shopping (general), Stationery |
| Entertainment | Movies, OTT subscriptions, Music subscriptions, Events & concerts, Games, Outings / hobbies |
| Personal care | Salon / haircut, Grooming & cosmetics, Spa / massage |
| Education | Courses & certifications, Books, School / college fees, Coaching / tuition, Online learning subscriptions |
| Travel | Flights, Long-distance trains, Intercity bus, Hotels / stays, Holiday packages, Visa & travel docs, Sightseeing |
| EMI & Loans | Personal loan EMI, Vehicle loan EMI, Education loan EMI, Credit card interest / late fee, Buy-now-pay-later |
| Insurance | Life insurance, Term insurance, Other insurance (health and vehicle sit under Health / Transport) |
| Investments (outflow) | SIP / mutual funds, Stocks, FD / RD, PPF / NPS / EPF voluntary, Gold, Crypto |
| Taxes & Fees | Income tax, Property tax, Bank charges, Govt fees / challans, Fines |
| Work / Business | Work expenses (reimbursable), Software & tools, Co-working |
| Miscellaneous | Cash withdrawal (unaccounted), Other |

### Income categories

| Category | Subcategories |
|---|---|
| Salary | Salary, Bonus, Reimbursement |
| Business / Freelance | Client payment, Side income |
| Investments | Interest, Dividends, Maturity / redemption, Capital gains |
| Refunds & Cashback | Refund, Cashback, Reward points redeemed |
| From people | From family, From friends (repayment), Gifts received |
| Other income | Rent received, Sold items, Other |

### System categories (not counted as spending or income)

| Category | Subcategories |
|---|---|
| Transfers | Self transfer between own accounts, Credit card bill payment, Wallet top-up |
| Lent / Borrowed | Lent to someone, Repayment received, Borrowed, Repaid |
| Uncategorized | Inbox for anything not yet classified |

**Cash withdrawals:** an ATM withdrawal is shown as "Cash withdrawal" until cash spends
are logged manually against it. Open point: whether to count it as spent at withdrawal
time or only via manual entries (default: count at withdrawal, editable).

### How auto-categorization works
Priority order, first match wins:
1. **User rules:** Rohit's own corrections (e.g. always map `RAMESH KUMAR` to Transport > Auto).
2. **Merchant / VPA dictionary:** built-in mapping of common Indian merchants, e.g.
   - Zomato, Swiggy -> Food > Food delivery
   - BigBasket, Blinkit, Zepto, Swiggy Instamart -> Food > Groceries
   - Uber, Ola -> Transport > Cab; Rapido -> Transport > Bike taxi
   - DMRC, BMRCL, Mumbai Metro -> Transport > Metro
   - Airtel, Jio, Vi -> Bills > Mobile recharge / postpaid
   - BESCOM, MSEDCL, Tata Power, Adani Electricity -> Bills > Electricity
   - Apollo, PharmEasy, Tata 1mg, Netmeds -> Health > Medicines
   - IRCTC -> Travel > Long-distance trains
   - Netflix, Hotstar, Prime Video -> Entertainment > OTT subscriptions
   - Amazon, Flipkart, Myntra -> Shopping (subcategory needs the user)
   - Zerodha, Groww, mutual fund AMCs -> Investments
3. **Keyword heuristics:** words in the payee name (`MEDICAL`, `PHARMA`, `PETROL`, `FUEL`,
   `RESTAURANT`, `HOSPITAL`, `SALON`).
4. **Patterns (later):** amount + time + frequency (e.g. small morning P2P payments look
   like auto/tea; same amount on the same day each month looks like rent or a bill).
5. Otherwise -> **Uncategorized**, and ask once.

---

## 4. SMS transaction detection (India)

Rohit will provide real sample SMS from his banks and apps. Save them in `samples/` with
account numbers, names, phone numbers and reference numbers masked.

### What transaction SMS look like
Senders are DLT headers like `VM-HDFCBK`, `AD-SBIUPI`, `JD-ICICIT`, `BZ-AXISBK`
(newer headers can carry a suffix such as `-S` or `-T`). The 2-letter prefix varies by
operator/circle, so match on the 6-character sender id, not the full string.

Illustrative examples (formats vary by bank and change over time; use the real samples):

```
Rs.250.00 debited from A/c XX1234 on 27-10-26 to VPA zomato@hdfcbank. UPI Ref 4301XXXXXXXX. Not you? Call 1800...
Sent Rs.40.00 from HDFC Bank A/C *1234 to RAMESH KUMAR on 27/10/26. Ref 4301XXXXXXXX
INR 1,499.00 spent on ICICI Bank Card XX5678 on 27-Oct-26 at AMAZON PAY. Avl Lmt: INR 48,000
Your A/c XX1234 is credited with Rs.5000.00 on 27-10-26 by UPI from PRIYA S. Avl Bal Rs 12,340
```

### Fields to extract
| Field | Notes |
|---|---|
| amount | Handles `Rs`, `Rs.`, `INR`, `₹`, commas, decimals |
| direction | debit (`debited`, `spent`, `sent`, `paid`, `withdrawn`) vs credit (`credited`, `received`, `refund`) |
| instrument | bank account / credit card / debit card / wallet / UPI Lite, plus last 4 digits |
| bank | from sender id and text |
| payee / payer | merchant name, VPA (`name@bank`), or person name |
| datetime | from text; fall back to SMS received time |
| reference | UPI ref / RRN / txn id, used for dedup |
| balance / limit | optional |
| channel | UPI, card, NEFT/IMPS/RTGS, ATM, auto-debit/NACH |

### What to ignore
- **OTPs: never stored**
- Promotional / offer SMS, loan offers
- "Will be debited" reminders, mandate registrations, bill-due alerts (possible input for
  the recurring-payments / forecast feature later, but not transactions)
- Failed / declined transactions
- Balance enquiries, statement-ready notices

### Tricky cases
- **Duplicates:** one payment can produce two SMS (bank + UPI app, or card + bank).
  Dedup by reference number, then by amount + time window + account.
- **Self transfers** between own accounts: Transfers, not expense or income.
- **Refunds / reversals:** link to the original debit where possible.
- **Credit card bill payment:** the spends were already counted on the card, so the bill
  payment is a transfer (avoid double counting).
- **P2P UPI to/from a person:** category can't be inferred from a name; ask once,
  remember per person.
- **Salary credits:** recognise by employer name / NEFT pattern and monthly regularity.
- **Formats change:** keep per-bank patterns data-driven and covered by fixture tests,
  so a format change is a small fix.

### Parsing approach
1. Filter by known bank sender ids + keyword pre-check.
2. Bank-specific patterns first, generic fallback patterns second.
3. Keep the raw SMS body (on device) next to the parsed record, so it can be re-parsed.
4. Anything that looks financial but fails to parse goes to a "Review" list, never
   dropped silently.

---

## 5. Platform and architecture

### Platform: Android only (decided)
- iOS does not allow third-party apps to read SMS, so iOS is out of scope.
- Android allows `RECEIVE_SMS` (real time) and `READ_SMS` (inbox backfill).

### Distribution: personal sideloaded APK (decided)
- Installed directly on Rohit's phone; no Play Store review needed.
- If it goes well, a Play Store release may follow. Google Play restricts SMS
  permissions: it requires the Permissions Declaration Form (SMS-based money management
  is an allowed use case), a privacy policy, and review. Keep code ready for that: request
  only the permissions needed, keep all data on-device, and keep a manual-entry fallback.

### Stack (decided by Claude, 2026-10-27)
**Native Android: Kotlin + Jetpack Compose.** Reasons: Android-only app; SMS broadcast
receivers, background work and notifications are first-class in native Android and
fiddly in cross-platform frameworks; no iOS target to justify Flutter / React Native.

| Concern | Choice |
|---|---|
| Language | Kotlin |
| UI | Jetpack Compose, Material 3 |
| Architecture | MVVM, single-activity, unidirectional data flow (ViewModel + StateFlow) |
| Modules | `app` (includes the Room data layer), `core:sms-parser` (pure Kotlin, no Android deps, heavily unit-tested), `core:categorizer`, `core:insights` (projection maths) |
| Storage | Room (SQLite), encrypted with SQLCipher |
| DI | Manual container in `ExpensesApp` (Hilt not worth it at this size) |
| Background | `BroadcastReceiver` for `SMS_RECEIVED`; WorkManager for backfill, re-parsing and periodic jobs |
| Charts | Hand-drawn Compose Canvas (one line chart, one bar chart) |
| Testing | JUnit + fixture tests for the parser using `samples/`; Compose UI tests for key flows |
| Min SDK | 26 (Android 8.0) |
| Build | Gradle (Kotlin DSL), version catalog |

### Data and privacy (decided: local-only)
- All parsing and storage on the device. No server, no cloud sync for now.
- Encrypted local database; app lock (biometric / PIN) recommended.
- Read and store only bank / financial SMS; never persist OTPs.
- No analytics or third-party SDKs that can see transaction data.
- Export / encrypted backup is a later feature, opt-in only.

### Data model (draft)
- **Transaction:** id, amount, type (expense / income / transfer), datetime,
  instrument_id, counterparty (merchant / person), category_id, subcategory_id,
  source (sms / manual), raw_sms_id, ref_no, note, status (confirmed / needs_review /
  ignored), linked_transaction_id (refunds, splits)
- **Instrument:** bank, type (account / credit card / debit card / wallet / cash), last4, nickname
- **Category / Subcategory:** name, kind (expense / income / system), icon, color,
  is_default, order, hidden
- **CategoryRule:** match type (VPA / name / keyword / sender), pattern, category,
  subcategory, source (built-in / user), priority
- **RawSms:** sender, body, received_at, parse_status
- **(Later) Budget:** category, month, limit
- **(Later) RecurringPayment:** counterparty, expected amount, cadence, next due date

---

## 6. Working principles (for anyone building this)

- **Privacy first.** Financial data stays on the phone.
- **Real time, low friction.** A transaction shows within seconds, already categorized
  when possible; fixing it takes one tap.
- **Learn from corrections.** Every correction can become a rule.
- **Parser is the heart.** Keep it pure Kotlin, data-driven per bank, and test every
  format against real masked samples in `samples/`.
- **Build in small, working steps.** Each milestone should run on Rohit's phone.

---

## 7. Proposed build plan

1. **Parser first:** collect Rohit's sample SMS, build `sms-parser` with fixture tests
   until all samples parse correctly.
2. **Skeleton app:** permissions, SMS receiver, inbox backfill, Room database, plain
   transaction list.
3. **Categorization:** seed categories, merchant dictionary, user rules, quick-fix notification.
4. **Home screen and views:** home screen (spent so far, projection, change vs last
   30 days, needs-attention list, recent transactions), daily log, monthly summary,
   trend chart.
5. **Manual entry, edit / split / ignore, category management.**
6. **Next:** better forecasting, recurring payment detection, budgets.

---

## 8. Open questions

1. **Sample SMS:** Rohit to share masked SMS from his banks, cards and UPI apps.
2. **Budgets:** how budgets should work (Rohit: "a little different, we will see").
3. **Forecasting:** what to forecast beyond month-end spend (e.g. savings, category trends).
4. **Cash withdrawals:** count as spent at withdrawal, or only via manual cash entries?
5. **Backfill window:** default 6 months; confirm.
6. **Category list:** review the extensive list in section 3 and add / remove.

## 9. Decisions log

| Date | Decision | By |
|---|---|---|
| 2026-10-27 | Build a real-time, SMS-based money tracker for India with Category > Subcategory taxonomy | Rohit |
| 2026-10-27 | Set up context in this document before writing production code | Rohit |
| 2026-10-27 | Platform: Android only | Rohit |
| 2026-10-27 | Distribution: personal sideloaded APK first; Play Store maybe later | Rohit |
| 2026-10-27 | Data: local on the phone only, for now | Rohit |
| 2026-10-27 | Scope: track expenses and income; monthly spend tracking and forecasting; budgets TBD | Rohit |
| 2026-10-27 | Categories: build an extensive list (seed in section 3) | Rohit |
| 2026-10-27 | Stack: Kotlin + Jetpack Compose, Room + SQLCipher, Hilt, WorkManager (Rohit delegated the choice) | Claude |
| 2026-10-27 | Home screen shows: spent this month, projected month spend, change vs last 30 days, needs-attention transactions, recent categorized transactions. Monthly projection moves into the MVP | Rohit |
| 2026-10-27 | Home-screen comparison uses a rolling last 30 days, not last calendar month (months differ through the year) | Rohit |
| 2026-10-27 | Built v0.1. Toolchain: Gradle 9.8, AGP 9.4, Kotlin 2.4, compileSdk 37, minSdk 26, using Android Studio's bundled JDK | Claude |
| 2026-10-27 | Manual DI instead of Hilt, Canvas charts instead of Vico, data layer inside `app` (simpler build; revisit if the app grows) | Claude |
| 2026-10-27 | Categories come from the code seed in v1; the DB stores only keys, so a category-management table can be added later without migrating transactions | Claude |
| 2026-10-27 | Home keeps Rohit's framing (this month so far, projection to month end, vs rolling last 30 days) in the UI_STYLE visual style; period switch (Week / 30 days / Year) left out pending Rohit | Claude |
| 2026-10-27 | Tapping a suggestion chip on a Needs-attention row remembers that payee from then on (P2P "ask once") | Claude |
| 2026-10-27 | Release APK is signed with the local debug key for sideloading; make a real release key before any Play Store work | Claude |
| 2026-10-27 | Visual direction changed from minimal (UI_STYLE v1) to modern, colourful and visual (UI_STYLE v2): bright per-category colours, gradient hero card, donut chart. Same layout and flows | Rohit |
| 2026-10-29 | Keep v0.2 as it is: home stays "this month so far + projection to month end vs rolling last 30 days" (no Week / 30 days / Year switch), colourful look kept | Rohit |
| 2026-10-29 | App renamed **Kharcha**; brand kit (category-ring icon, Geist, colours A2) and 25 final screens approved; build the APK from them | Rohit |
| 2026-10-30 | Categories reduced to Kharcha's 8 (Food, Transport, Shopping, Bills, Fun, Health, Home, Personal) + Money in + Transfer; old keys mapped across in a DB migration, so v0.2 data upgrades in place | Claude |
| 2026-10-30 | New SMS spends wait for Approve / Reject ("to verify") unless a user rule matches; the 6-month import is taken as-is so it doesn't flood the review list | Claude |
| 2026-10-30 | Home is now the approved "Today" design (day strip, spent that day, month so far, SMS to verify); the month-end projection is no longer shown | Rohit (approved screens) |
| 2026-10-30 | Geist bundled as a variable font (OFL) instead of downloadable fonts; app lock = 4-digit app PIN, with fingerprint on top when the phone has one; "Set a budget", export and backup show "coming soon" | Claude |
| 2026-10-30 | v0.3.1 polish (Rohit's feedback): text 10% smaller, accent orange for selections and main buttons, solid ink "Spent" card, day strip no longer re-centres, slimmer nav with white selected pill, one transition style, Week/Month/Year/Custom on Spending, pending banner with Approve/Reject on the transaction screen | Rohit / Claude |
| 2026-10-30 | Play Store prep drafted in `docs/play-store/`; release signing reads `keystore.properties` (Rohit creates the upload key). Package name to be decided before first upload (suggested `in.kharcha.app`) | Claude |
| 2026-10-30 | Accounts (Google + email sign-in) requested; waiting on Rohit: login only vs login + cloud sync | Rohit |
| 2026-10-30 | On Rohit's "start": accounts = sign-in only (Google + email via Firebase Auth; spending stays on the phone); package name `in.kharcha.app` (Claude's suggested defaults, changeable before the first Play upload) | Rohit / Claude |
| 2026-10-30 | Approved "Fan" animated splash (900 ms, dotted circles kept) added in v0.4.1; static fallback on Android 11 and below | Rohit |

| 2026-10-31 | Flow 4 approved and built (v0.5.0): every new spend gets a notification with Approve · Not a spend · Change (unknown people get two category guesses + More…); Change opens a small category sheet over the app with "Always use", Saved state and Undo. Home's Detected list replaced by a "N spends to check" row → To check screen; one 9 PM reminder if any are left. Onboarding adds a notification-permission step. Settings › New spends: "Ask for every spend" (default) or "Ask only when unsure" (auto-save after 2/3/5 approvals of the same payee) | Rohit (approved flow) / Claude |
| 2026-11-01 | v0.7.0 test build (near-final): saved 0.6.0 budgets/backup/export + payment modes (picking B "Paid with" sheet, rows B badge, change sheet, Paid with filter, "How you paid" on Spending, Settings › Payment modes), Lucide icons app-wide, A2 icon tiles, Home E, fan-then-wordmark splash, nav A "cream chip" with a breathing + (pulse only), manual-only mode (onboarding choice, denied path, receiver off, 9 PM add reminder, Settings › How you add spends), privacy promise step, in-app privacy/terms/delete-data pages. Firebase sign-in removed entirely (no accounts), so Delete account is replaced by Settings › Delete all my data. Not built yet: Google Drive backup, "Tired of typing?" tip | Rohit / Claude |
| 2026-11-01 | Geist Mono for amounts (from the charts benchmark) tried on Home, Spending, Add and a transaction, then parked by Rohit ("not a fan"). Everything stays in Geist; the mono font file and style names remain in the code, switched off | Rohit |
| 2026-11-02 | v0.8.0 test APK: final screens flow (Home week strip + month sheet, Day view, Spent list, Search, Filters, Calendar, Day-by-day chart, budget sheet 9.3/9.4 with repeat switch, forecast, alerts C, fingerprint-first lock) plus row 12/13: Export (Excel .xlsx restorable / CSV / PDF; save via picker for Drive, straight to Downloads, or share), restore with "Add what's missing" default, Import (Kharcha file by Kharcha ID; other apps' Excel/CSV via smart column matching, category matching, duplicate skip, undo). Automatic Google Drive backup needs a Google Cloud Android OAuth client (package in.kharcha.app, SHA-1 of the signing key); Rohit is setting it up | Rohit / Claude |
| 2026-11-08 | v0.9.0: app renamed Kharcha → Beans, package `com.monkeylabs.beans` (Kotlin package stays `app.expenseslog`). Installs as a new app beside Kharcha. Backup formats unchanged (`.kharcha`, `KHARCHA1`, `kharcha-backup.kharcha`, `kharcha-export`), so old backups restore. Hosted legal URL and Play docs still say Kharcha. | Rohit |
| 2026-11-08 | v0.9.0 motion: predictive back off (`enableOnBackInvokedCallback=false`) so back no longer shrinks the screen; screens and onboarding/Add steps slide horizontally; every sheet slides down on close (SheetHost); in-app toasts slide up (ToastHost). | Rohit |
| 2026-11-08 | Welcome headline is now "Know where your money goes. Automatically." Legal pages live at https://irohitdman.github.io/beans-legal/ (privacy, terms, delete-data). | Rohit |
| 2026-11-09 | Upload key created at `keys/beans-upload.jks` (alias `upload`, SHA-1 F5:CA:C8:DF:82:3B:0C:D9:D9:12:78:EF:33:52:2E:C2:CE:DF:69:A4); password in `keystore.properties`. Neither may be shared or committed. First signed builds: versionCode 20. | Rohit |
| 2026-11-09 | Play developer name is "Monkey.Lab" ("MonkeyLab" was taken); in-app text updated in versionCode 21. | Rohit |
| 2026-11-09 | The 0.8.5 canvas (`design/canvas-0.8.5/`) is now the UI source of truth and is being built in batches; Rohit approved building it, which supersedes "no production code". Gap map and batch plan: `design/canvas-0.8.5/GAP.md`. Batch 1 shipped as v0.9.1 (build 22): two-bean brand on launcher, notification, splash and in-app logos. The adaptive icon mark is scaled 0.688 instead of the canvas 0.72 to stay inside the 66dp safe zone. | Rohit |
| 2026-11-09 | Dropped the 10% text scale-down app-wide; every screen uses the exact canvas sizes. | Rohit |
| 2026-11-09 | Batch 2 of the 0.8.5 canvas shipped as v0.9.2 (build 23): Home, Spending, To check, transaction screen, Add. Old Today/day view, calendar, Spent list and QuickPick removed; Notification Change now opens the transaction screen. Home-Open animation still to build. | Rohit |
| 2026-11-09 | Batch 2 of the 0.8.5 canvas finished as v0.9.3 (build 24): Home opening animation (1.4), Change category, Apply to, Split, Not a spend and How-paid sheets restyled; a past day in Add no longer forces a time. | Rohit |
| 2026-11-09 | Batch 3 shipped as v0.9.4 (build 25, DB v6): Budgets tab with month switch and per-month budgets, Search replaces Activity, new filters, drag reorder. Master lists: Food = Breakfast, Lunch, Dinner, Groceries, Eating out, Cafes, Ordering in, Tea & snacks, Party (Groceries only under Food); money-in types = Salary, Refund, Gift, Interest, Sold, Other. Existing data is migrated. | Rohit (canvas) |
| 2026-11-09 | Batch 4 shipped as v0.9.5 (build 26): one merged Settings screen with logo and version, reminder time, manual/SMS switch sheets, account and new-mode screens, passphrase wording, Backup on layout, PDF preview, import step progress and tabs. Rows Settings order: (Tracking when manual), Sorting, Money, SMS and alerts, Privacy, Data, About. | Claude (Settings merge was an open point) |
| 2026-11-09 | Batch 5 shipped as v0.9.6 (build 27): 7-step onboarding with Your categories and Keep a backup, Welcome back restore, PIN screen with Forgot PIN and lockout (30 s, 1, 5, 15 min), locks after 1 minute in the background, unlock returns to the screen you left. | Rohit (canvas) |
| 2026-11-30 | v0.10.0 (build 28): back to Kharcha, package `com.monkeylabs.expensetracker` (installs beside Beans; data moves over only via a backup). UI moves to the L2 canvas (`design/kharcha-l2/`) in 5 batches. Batch 1: Kharcha icons, Fan splash (white on light phones per 1.1b, ink in dark mode), L2 unlock screens. Backup identifiers still unchanged; exported Excel ID column is now "Kharcha ID" (both read back). | Rohit (BUILD_BRIEF) |
| 2026-12-01 | v0.10.0 batches 2 to 5 built (b2 to b5, final copied to dist/Kharcha-0.10.0.aab / -release.apk): L2 onboarding with honest step counter (8/6/7), L2 Home (month card, day bars, whole month list, receipt stack, Home-Open), L2 Spending and category pages, To check, Check this spend, Add, category sheet, day and time sheets, and the L2 theme on every other screen (Settings, Budgets, Search rebuilt). Category colours show the Bright palette; stored colours unchanged. Board vs app images in dist/compare/b1..b5. | Rohit (BUILD_BRIEF) |
| 2026-12-01 | v0.10.1 (build 29) from design/kharcha-l2-1dec/00-docs/NEXT_BUILD_CHANGES.md plus B12–B14: splash never held past the 900 ms fan and the wordmark/exit start only when Android's splash lifts; light splash for everyone (dark variants removed); fingerprint asked only after the splash, once per trip to the front, every error code handled; drag-and-drop reorder (ui/l2/Reorder.kt); text fields commit as typed, Save hides only while the keyboard is up; amounts never wrap, shrink to fit (T(num = true)), no ₹1.2L short forms; Home rises top to bottom; A1–A10 motion; B1 category rows open the category page; B3 split-bar shades; B4 gliding nav pill and directional tab slides; B5 onboarding middle-only slide; B10 L2Field; B11 "That's {month} so far"; B12 filled option cards and right-side radio mark; B13 Settings 11.1c; B14 compact toast pill. Rebuilt in L2: Categories 10.3, category 10.4, New category 10.5, Rules 10.6. Source before it: ../ExpensesLog-backup-v0.10.0. | Rohit (go, 1 Dec) |
| 2026-12-02 | v0.10.2 (build 30) from design/kharcha-l2-1dec-b NEXT_BUILD_CHANGES section E: E0 back gesture never scales (explicit predictive pop slides in NavHost, Material sheet back-scale off, in-app root Back so no back-to-home shrink, Gradle `checkBackNoScale` check before every build); E5 new fingerprint lock page (plain grey page behind Android's prompt, our floating dialog after Back); E1 radios back to the 0.10.0 ring on the left, outlined option cards, Now chip on How you add spends; E6 tone text fields (L2Field, search, passphrase); E7 Title/Note as real fields on Add, Money in and Transaction (Rename-all switch defaults off per PM-Tx-Rename); E2 only apply-to 7.6 and not-a-spend 7.8. Source before it: ../ExpensesLog-backup-v0.10.1. | Rohit (go, 1 Dec) |
| 2026-12-11 | v0.10.4 (build 32) from the canvas (NEXT F1–F8, P1–P5): category picked over the keypad on Add, title suggestions, optional titles, one New/Edit category form where only the name is needed, simpler Home month card (total, budget bar, day bars), PIN screen always with fingerprint over it, App lock screen, "Every time / Just this once" link instead of the switch, "Rename all" in the Saved toast, Undo last import, dark splash for everyone, money-in Refund renamed Cashback. Icon unchanged; 4.6b/c/d dropped; 4.20 End of Home unchanged. Code lives in the private GitHub repo `irohitdman/expensetracker-android`, one branch per version. | Rohit (canvas, 11 Dec) |
| 2026-12-11 | v0.10.5 (build 33) from NEXT_BUILD_CHANGES F9–F13: a New tile in every category picker that comes back with the new category picked; Home's day chart is now the Spending chart, with the average at its real height; the New/Edit category preview is a large centred icon with the name in its colour; buttons in sheets with text fields no longer rise with the keyboard; Privacy policy, Terms and Delete your data restyled as app pages (same wording). | Rohit (phone test, 11 Dec) |
| 2026-12-12 | v0.10.6 (build 34): the legal links now point to https://irohitdman.github.io/expensetracker-android/ (privacy.html, terms.html, delete-data.html), served by GitHub Pages from docs/ on main. Use these URLs in Play Console. | Rohit |
| 2026-12-20 | v0.11.0 (build 35): launch checklist sections 3 and 4 built from the Final Flow canvas. Square-root day charts with no average line (Home, Spending, category); Where it went ring in the first fold; Pick dates rebuilt (six rows, quick chips, month and year picker, year shown when not this year); history-based Budgets forecast with an (i) explainer and an early estimate; carry-over card for next month; End of Home month seal (4.20); "+ New" subcategory chip; picked tiles ringed in their own colour; Rules, backup and restore on L2. BUG-020 won't fix (no biggest spend). Nav stays icons only. Hidden categories: spends stay where they are (no Other category exists). | Rohit |
