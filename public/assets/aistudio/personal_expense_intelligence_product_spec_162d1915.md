# Personal Expense Intelligence App
## Full Product Requirements & Build Specification

**Document purpose:** Product and implementation specification to be supplied to Google AI Studio as the source of truth for building a personal Android expense-management application.

**Working product name:** Personal Expense Intelligence  
**Platform:** Android, single-user / personal-use application  
**Primary currency and locale:** INR (₹), India; design for future multi-currency support without making it a first-release requirement  
**Storage model:** Local-first. Financial data remains on the user's device. Gmail access is user-authorised and used only to retrieve relevant transaction-related information.

---

# 1. Product vision

Build a premium, intelligent personal expense application that helps one person understand exactly where their money goes.

The app should automatically identify potential financial transactions from SMS messages and email, extract useful transaction details, categorise spending, and present clear analytics across days, weeks, months and years. It must also support manual transaction entry and extensive manual correction. The user must remain in control of every transaction and category.

This is a private tool for the owner's own Android phone. It is **not being designed as a public multi-user SaaS product**, a social finance app, a bank, a payment app, or a budgeting platform whose central purpose is to enforce budgets. Avoid adding features that distract from expense visibility, transaction accuracy, local storage and analysis.

## 1.1 Core product principles

1. **Automatic collection, manual control:** Detect transactions automatically, but always allow the user to correct, create, recategorise, edit or delete records.
2. **Local-first privacy:** Store the app's transaction database and user-created data locally on the phone. Do not require an app account or cloud backend.
3. **Incremental synchronisation:** After the initial import, each SMS or email sync starts from that source's last successful checkpoint and checks only for changes since then.
4. **No duplicate expenses:** A bank SMS and an email receipt may describe the same purchase. Detect and reconcile duplicates rather than counting both.
5. **Transparent classification:** Keep category, merchant type, purchase channel and payment method as separate properties.
6. **Reliable financial totals:** Income, expenses, refunds, transfers, cash withdrawals and reversals must be treated correctly.
7. **Premium but practical UI:** Use a clean, layered, subtly 3D visual language. Do not sacrifice readability or speed for decoration.
8. **Corrections must persist:** A manual correction must not be overwritten by a later sync or re-processing operation.

## 1.2 What success looks like

The owner opens the app and can quickly answer:
- How much have I spent today, this week, this month and this year?
- Where is my money going?
- How much am I spending online versus offline?
- Which merchants receive the most money?
- Which categories have increased or decreased compared with the previous period?
- Which payment methods am I using?
- Which transactions were detected automatically, and which need review?
- Can I correct an incorrectly detected transaction in a few taps?

---

# 2. Product scope and boundaries

## 2.1 Must-have capabilities

- Import financial transaction information from eligible SMS messages.
- Connect to Gmail with explicit OAuth authorisation and identify relevant transaction emails/receipts.
- Support manual statement/CSV import as a useful fallback and reconciliation source.
- Perform an initial historical import with a user-selectable date range.
- Perform automatic synchronisation, defaulting to approximately every one hour.
- Offer a manual **Sync now** action at any time.
- Keep separate sync checkpoints for SMS and Gmail.
- Process only activity since each source's last successful checkpoint during incremental sync.
- Store financial transaction records locally.
- Automatically identify merchant, amount, date/time, transaction type, category, payment method and online/offline channel when possible.
- Allow full manual editing of transaction data, including amount and expense type.
- Allow the user to create, edit, rename, organise, archive and delete custom categories.
- Provide daily, weekly, monthly, yearly and custom date-range analytics.
- Provide search, filters, merchant analysis, category analysis and online/offline comparisons.
- Detect likely duplicates and recurring payments.
- Provide a sync activity/history screen and a review queue for uncertain detections.
- Provide local export, backup and restore options.

## 2.2 Supporting capabilities (after the core works)

- Category budgets and optional spending limits.
- Subscription and recurring-payment insights.
- Unusual-spending observations based on the owner's own historical data.
- Transaction splitting across multiple categories.
- Optional biometric or PIN app lock.
- Home-screen widget and shareable local reports.

These supporting features must not delay or weaken the core transaction and sync experience.

## 2.3 Explicit non-goals

Do not turn this into:
- A UPI payment application or a money-transfer application.
- A banking application that stores banking credentials or initiates payments.
- An investment, loan, credit-score or tax-advice application.
- A social expense-sharing application.
- A compulsory cloud-sync or multi-device SaaS platform.
- A chatbot-first product where users must talk to AI to see their spending.
- A generic accounting suite with complex bookkeeping workflows.

---

# 3. Transaction model and categorisation

Every transaction must use distinct fields for **what was purchased**, **who received the money**, **where/how the purchase happened**, and **how it was paid**. Do not combine these into one category field.

## 3.1 Required transaction properties

Each transaction should support the following fields:

| Field | Description | Example |
|---|---|---|
| Transaction ID | Unique local identifier | `txn_...` |
| Amount | Signed or direction-aware numeric amount; store in minor units where practical | ₹1,499.00 |
| Currency | ISO currency code | INR |
| Transaction type | Expense, income, refund, transfer, cash withdrawal, fee, reversal or other | Expense |
| Category | User-editable spending category | Shopping |
| Subcategory | Optional child category | Electronics |
| Merchant / payee | Normalised merchant or recipient name | Amazon |
| Merchant type | Store, supermarket, restaurant, utility provider, transport provider, marketplace, individual, bank, unknown, etc. | Marketplace |
| Purchase channel | Online, offline, cash, unknown or not applicable | Online |
| Payment method | UPI, debit card, credit card, net banking, wallet, cash, bank transfer, auto-debit, unknown | UPI |
| Account / source account | Optional account label; do not require bank credentials | HDFC Bank |
| Transaction date/time | Date/time stated by the source where available | 29 Dec, 1:42 PM |
| Detection date/time | When the app first detected the record | 29 Dec, 2:00 PM |
| Source | SMS, Gmail, statement import or manual | SMS |
| Source reference | Local/source identifier for traceability and deduplication | SMS row ID / Gmail message ID |
| Description | Original short transaction description or user-written description | Payment to Amazon |
| Notes | User's private notes | Phone charger |
| Tags | Optional user-defined labels | Family, Work |
| Review status | Confirmed, needs review, ignored, duplicate candidate | Confirmed |
| Field provenance | Whether each value was detected, inferred or manually changed | Amount: manual override |
| Created / updated timestamps | Local record audit timestamps | — |

A transaction may have incomplete or uncertain properties. Do not invent information. Use `Unknown` or `Needs review` where appropriate.

## 3.2 Transaction types

The app must distinguish these transaction types because they affect totals differently:

- **Expense:** Money spent on goods or services. Counts towards expenditure.
- **Income:** Money received. Counts towards income, not expenditure.
- **Refund:** Money returned for a previous purchase. Reduces net spending or appears separately as a refund, depending on the selected report view. It must not be counted as new income by default.
- **Transfer:** Movement between the owner's own accounts. Excluded from income and expense totals by default.
- **Cash withdrawal:** Money withdrawn from an ATM or bank. Track separately. Do not automatically count it as an expense because the cash may later be spent and recorded separately.
- **Bank fee / charge:** A genuine expense. Categorise under Financial / Bank Charges by default.
- **Reversal / failed transaction:** Must reverse or cancel the corresponding transaction where identifiable. Do not count both the original and reversal as two expenses.
- **Other / unclassified:** Visible and editable; excluded from definitive expense totals until resolved unless the user chooses otherwise.

The user must be able to change a transaction from one type to another manually, including changing an automatically detected expense into a transfer, refund, income or another type.

## 3.3 Category structure

Provide sensible editable default categories. The owner must be able to create completely new categories and subcategories, rename them, change their icon/colour, reorder them, archive them, and reassign existing transactions.

Suggested defaults:

| Category | Example subcategories |
|---|---|
| Food & Dining | Restaurants, cafes, food delivery, snacks |
| Groceries | Supermarket, vegetables, fruits, provisions |
| Shopping | Clothing, electronics, home, online marketplaces |
| Transport | Fuel, cab, public transport, vehicle maintenance |
| Bills & Utilities | Electricity, water, mobile, internet |
| Housing | Rent, maintenance, repairs |
| Health & Medical | Pharmacy, hospital, consultations |
| Education | School fees, books, courses |
| Entertainment | Movies, subscriptions, games |
| Travel | Flights, hotels, holidays |
| Personal Care | Salon, grooming, personal products |
| Family & Personal | Family purchases, gifts, personal needs |
| Financial | Bank fees, service charges, interest |
| Miscellaneous | Items not yet classified |

These are starter categories, not a fixed taxonomy. The user must be able to add, modify and remove them.

### Category management requirements

- Create a category with name, optional parent category, icon and colour.
- Create nested subcategories where useful.
- Rename a category without losing its transaction history.
- Move a category or subcategory to a different parent.
- Merge two categories, with all transactions reassigned safely.
- Archive a category so it no longer appears in new-transaction suggestions while historic transactions remain visible.
- Delete a category only after asking where its existing transactions should go (another category or Uncategorized).
- Reorder categories for display.
- Create custom categories such as `Petrol`, `School`, `Household`, or any label the owner prefers.
- Category changes must immediately update all relevant analytics.

## 3.4 Merchant type and purchase channel

These properties must remain independent from the expense category.

Examples:

| Merchant | Expense category | Merchant type | Channel |
|---|---|---|---|
| Amazon | Shopping | Online marketplace | Online |
| D-Mart | Groceries | Supermarket | Offline |
| Swiggy | Food & Dining | Food delivery platform | Online |
| Local restaurant | Food & Dining | Restaurant | Offline |
| Electricity provider | Bills & Utilities | Utility provider | Online / Auto-debit |
| Petrol pump | Transport | Fuel station | Offline |

The user must be able to manually change the category, merchant type and channel independently.

## 3.5 Payment methods

Support at least: UPI, debit card, credit card, net banking, wallet, cash, bank transfer, auto-debit, cheque and unknown. Payment method must be editable. Do not infer a payment method unless the source provides reasonable evidence.

## 3.6 Manual transaction entry

The user must be able to create a transaction without any SMS or email source. Provide a prominent add (`+`) action.

Manual entry fields:
- Amount (required).
- Transaction type (required; default Expense).
- Date/time (default now; editable).
- Category and optional subcategory.
- Merchant/payee.
- Merchant type.
- Purchase channel.
- Payment method.
- Account label (optional).
- Description, notes and tags (optional).

Manual records should be distinguishable from automatically detected records but otherwise work identically in reports and filters.

---

# 4. Manual editing, correction and user control

**This is a core requirement, not an optional convenience.** Automatic detection is only a starting point. The owner must retain complete control over the data.

## 4.1 Edit any transaction

The user must be able to open any transaction and edit:
- Amount, including changing the amount up or down.
- Transaction type (expense, income, refund, transfer, cash withdrawal, fee, reversal or other).
- Category and subcategory.
- Merchant / payee name.
- Merchant type.
- Online/offline/cash/unknown channel.
- Payment method.
- Account label.
- Transaction date and time.
- Description, notes and tags.

Changes must immediately update totals, charts, category reports, merchant reports, search and date-range analytics.

Example: The app detects an SMS for ₹1,499 and categorises it as Shopping. The owner edits the amount to ₹1,299, changes the category to Electronics, and changes the merchant from `AMAZON PAY INDIA` to `Amazon`. All dashboards must now use the corrected values.

## 4.2 Preserve manual changes during future syncs

A later sync or parser update must **never silently overwrite a field manually corrected by the owner**.

Implement field-level correction/provenance tracking:
- Store the originally detected value separately from the current user-visible value where useful.
- Mark each manually changed field as user-overridden.
- When the same source message/email is encountered again, update source metadata if necessary but preserve user-overridden transaction fields.
- If improved parsing produces a different value for a manually overridden field, do not overwrite it. Optionally show a small notice that a new source value differs from the owner's correction.
- Provide an explicit action to `Revert to detected value` for a field or the whole transaction.
- Do not force the owner to re-edit the transaction after every sync.

## 4.3 Edit history and undo

Maintain a local change history for each transaction:
- What field changed.
- Previous value.
- New value.
- When it changed.
- Whether the change came from automatic detection, a parser update or the user.

Provide Undo immediately after a manual edit where practical, and a transaction edit-history view for recovering an earlier value. Avoid making the history interface unnecessarily complicated.

## 4.4 Delete, ignore and restore

The owner must be able to:
- Delete a transaction.
- Undo a recent deletion.
- Restore a deleted transaction from a local trash/recently deleted area for a configurable retention period.
- Mark a detected message/email as `Not a transaction` or `Ignore` so it is not repeatedly offered for review.
- Exclude a transaction from analytics without deleting the underlying record, if needed.

A deleted or ignored source item must not be re-created on every future sync. Keep a local ignore/tombstone record linked to the source identifier.

## 4.5 Split transactions

Allow one transaction to be split across multiple categories while preserving the original total.

Example: One supermarket payment of ₹2,000 may be split into:
- Groceries: ₹1,500
- Household: ₹500

The sum of the split lines must equal the transaction amount. Validate this before saving. Reports should use split-line category values, while merchant and payment reports should continue to treat the purchase as one payment unless a report explicitly analyses split lines.

## 4.6 Learning from corrections

When the owner repeatedly corrects a merchant or category, offer to create a local rule, or learn a rule when the match is unambiguous and the user has enabled this behaviour.

Examples:
- All future `DMART` transactions → Groceries, Supermarket, Offline.
- All future `SWIGGY` transactions → Food & Dining, Food Delivery, Online.
- A particular recurring merchant → a user-selected custom category.

Rules must be editable, viewable and removable. Do not silently generalise one correction to unrelated merchants. A rule should support merchant text patterns and optional source/bank constraints.

---

# 5. Data collection sources

The app should support multiple sources while treating every source as an input to one unified local transaction ledger.

## 5.1 SMS transaction detection

- Request only the Android permissions required for the selected implementation and explain why they are needed.
- Detect likely financial messages from banks, card issuers, UPI/payment services and merchants.
- Extract amount, direction, merchant/payee, transaction date/time, payment instrument hints, account/card suffix if present, reference number and source sender.
- Distinguish transaction alerts from OTPs, promotional messages, balance-only messages and unrelated personal messages.
- Do not create an expense just because a message mentions a currency amount.
- Allow the owner to inspect the source message context when reviewing a detected transaction, subject to local permissions.
- Do not upload SMS content to an external server.

## 5.2 Gmail transaction detection

- Connect using Google's supported OAuth flow. The owner explicitly signs in and grants the required access.
- Search and process likely transaction-related emails: bank alerts, UPI/payment alerts, order confirmations, invoices, receipts, refunds and subscription notices.
- Prefer the narrowest feasible Gmail scope and clearly explain the permission. Do not ask for more access than the implementation requires.
- Do not send Gmail contents to an external AI service.
- Store the Gmail message ID/history reference and extracted transaction details locally. Avoid retaining whole email bodies unless the owner explicitly enables a local diagnostic option.
- Provide a `Disconnect Gmail` action and clearly explain what locally imported transaction records will remain after disconnection.
- If Gmail access becomes invalid or expires, show a clear reconnection state. Do not mark a failed Gmail sync as successful.

## 5.3 Statement / CSV import

- Support importing bank statements or transaction CSV files from Android's document picker.
- Map common date, description, debit, credit, amount and reference columns.
- Provide a preview before import.
- Detect duplicates against existing SMS, email and statement records.
- Allow the owner to choose whether a statement row should be imported, ignored or matched to an existing transaction.
- Keep the original file only if the owner explicitly chooses to retain it; the default should be to extract rows and store transaction records locally.

## 5.4 Source provenance

For each transaction, retain enough local provenance to explain where it came from:
- Source type (SMS, Gmail, statement, manual).
- Source identifier.
- Source timestamp.
- Detection timestamp.
- Extracted raw merchant/description text, preferably limited to the relevant transaction snippet.
- Parse confidence or review reason.

Do not expose full personal message or email content throughout the app. Provide a source-detail view only when useful for verification.

---

# 6. Synchronisation system

**Incremental synchronisation is a fundamental product requirement.** The app must not rescan the entire message history every hour or on every manual refresh.

## 6.1 Sync controls

Provide a visible sync status on the dashboard and a dedicated `Sync & Data Sources` settings screen.

Required settings:
- Automatic sync: On / Off.
- Automatic sync interval: default every 1 hour. Additional choices may include 15 minutes, 30 minutes, 3 hours and 6 hours, subject to Android background-execution limits.
- Manual `Sync now` action.
- Enable/disable SMS scanning independently.
- Enable/disable Gmail scanning independently.
- Initial import date range: last 7 days, 30 days, 90 days, 180 days, 1 year or all available history.
- Last successful sync shown separately for SMS and Gmail.
- Last attempted sync and error state shown separately from successful sync time.
- Optional Wi-Fi-only setting for email processing or larger imports.

The default automatic interval must be one hour. Explain that Android battery restrictions can delay background work; do not promise an exact execution time. Manual sync should start immediately when the app is open and has the necessary access.

## 6.2 Independent per-source checkpoints

Keep independent sync state for each source. Do not use one global timestamp as the only checkpoint.

| Source | Checkpoint strategy |
|---|---|
| SMS | Last successfully processed message timestamp plus a stable message identifier or equivalent cursor |
| Gmail | Gmail history ID / supported incremental-history cursor, with a fallback strategy if the cursor expires |
| Statement import | File/import identifier and row-level references |

For SMS and Gmail, store at least:
- Last successful checkpoint.
- Last attempted sync time.
- Last successful sync time.
- Current sync status.
- Last error, if any.
- Number of items scanned, added, matched, ignored and flagged.

## 6.3 Required incremental sync behaviour

Example required behaviour:

1. A successful sync completes at **1:00 PM**.
2. The app stores the source-specific checkpoint for 1:00 PM (or the equivalent Gmail history cursor).
3. New SMS messages and emails arrive between 1:00 PM and 2:00 PM.
4. At 2:00 PM, automatic sync starts and checks only the new/changed source items since the saved checkpoint.
5. It extracts transaction candidates, matches possible duplicates and saves new/updated local records.
6. Only after the source batch has been successfully processed and committed does the app advance that source's checkpoint.
7. If the owner manually requests sync at 2:20 PM, it checks from the latest successful checkpoint (2:00 PM) up to the current point.
8. The app must not rescan the complete historical inbox or count already-imported transactions again.

## 6.4 Overlap and late-arriving records

Timestamp-based systems can miss messages that arrive late or are inserted with an earlier timestamp. For SMS:
- Query a small configurable overlap window before the last timestamp (for example, a few minutes or a short period).
- Deduplicate using stable source identifiers where available and transaction fingerprints as a fallback.
- Keep the checkpoint monotonic, but do not treat the checkpoint as the only duplicate defence.

For Gmail:
- Prefer Gmail's incremental history mechanism rather than relying only on received timestamps.
- If the history cursor has expired or is invalid, show that a limited resynchronisation is required. Use a configurable overlap/date range and deduplicate; do not silently wipe or duplicate the ledger.

## 6.5 Checkpoint safety and partial failures

- Never advance a source checkpoint before its records have been successfully saved.
- Keep SMS and Gmail success/failure independent. A Gmail failure must not invalidate a successful SMS sync, and vice versa.
- If part of a batch fails, retry the uncommitted part safely.
- A retry must be idempotent: it must not create duplicate expenses.
- Show source-specific error states and a retry action.
- Preserve already imported records when a source temporarily becomes unavailable.
- Never clear manual edits or local categories during a sync.

## 6.6 Duplicate detection and cross-source matching

The same purchase may appear in a bank SMS, a Gmail bank alert and a merchant receipt. Treat these as possible source records for one real-world transaction.

Use a matching score based on:
- Amount and currency.
- Date/time proximity.
- Merchant/payee similarity.
- Payment instrument or account suffix, where available.
- Bank reference / UPI reference / transaction ID.
- Source-specific order or receipt references.

Possible outcomes:
- **Exact match:** attach the new source reference to the existing transaction.
- **Likely match:** show a review suggestion or merge candidate.
- **Not a match:** create a separate transaction.

Never automatically merge two records solely because their amounts are equal. Allow the owner to merge or keep them separate. Keep a record of merged source references so a future sync cannot recreate a second expense.

## 6.7 Sync history screen

Provide a chronological local sync log. Each entry should show:
- Date/time and trigger (automatic or manual).
- Which sources were checked.
- Time range/cursor covered.
- Number of messages/emails/items scanned.
- New transactions created.
- Existing transactions matched/updated.
- Duplicates ignored.
- Items marked for review.
- Errors and retry status.

Example:

> Today, 2:20 PM — Manual sync — SMS: 12 messages checked; Gmail: 8 emails checked; 6 transaction candidates identified; 2 duplicates matched; 4 new transactions saved; 1 item needs review.

A sync log must distinguish `last attempted` from `last successful`. A failed sync must never be displayed as a successful checkpoint.

---

# 7. Dashboard and analytics

The dashboard should answer the owner's most common spending questions immediately, without requiring setup or AI chat.

## 7.1 Dashboard summary

Show:
- Total expenses for the selected period.
- Total income for the selected period.
- Net cash flow (income minus expense, with clearly documented treatment of refunds and transfers).
- Budget remaining only if budgets are enabled.
- Comparison against the previous equivalent period.
- Last sync status and a `Sync now` shortcut.

Default period: current month.

## 7.2 Period selector

Support:
- Today.
- Yesterday.
- This week.
- Last week.
- This month.
- Last month.
- This year.
- Last year.
- Custom date range.

Use the device's local timezone for display and date grouping. Handle month and year boundaries correctly.

## 7.3 Spending visualisations

Include clear, touch-friendly charts:
- Category distribution (donut or ring chart; subtle depth allowed).
- Spending over time (daily bars/line for the selected range).
- Online vs offline comparison.
- Merchant ranking by total amount.
- Payment method distribution.
- Income vs expenditure trend.

All charts must respond to the selected date range and active filters. Tapping a chart segment should open the matching filtered transaction list.

Do not use 3D perspective that distorts chart proportions or makes amounts hard to compare. The 3D aesthetic should primarily come from layered cards, depth, highlights, shadows and subtle motion, not misleading charts.

## 7.4 Spending calendar / heatmap

Provide a calendar view where each day is visually shaded according to its spending amount. Tapping a date opens that day's transaction list and total. Include a legend and a way to distinguish days with no records from days with zero spending.

## 7.5 Merchant analysis

For a selected period, show:
- Merchant name.
- Total spent.
- Number of transactions.
- Average transaction amount.
- Most recent transaction date.
- Category and channel breakdown where relevant.

Tapping a merchant opens all transactions for that merchant. Allow merchant names to be normalised and edited.

## 7.6 Category analysis

Show category totals, share of expenses, period comparisons, and individual transactions. Allow the owner to tap through to subcategories and underlying records.

## 7.7 Online vs offline analysis

Show total online, offline, cash and unknown-channel spending. The user must be able to drill into each channel and see its categories and merchants.

## 7.8 Useful insights

Generate simple evidence-based insights such as:
- `Food & Dining is 18% higher than last month.`
- `You spent ₹3,200 at supermarkets this week.`
- `Online purchases account for 42% of this month's expenses.`
- `Your highest-spend day this month was 12 December.`

Rules:
- Derive all statements from actual local data.
- Show the period and comparison behind the insight.
- Do not claim a trend if there is insufficient history.
- Avoid judgemental wording or unsupported financial advice.
- Let the user tap an insight to see the transactions behind it.

---

# 8. Transaction management screens

## 8.1 All transactions / Activity

Provide a searchable chronological list with:
- Merchant or description.
- Amount.
- Category.
- Date/time.
- Payment method.
- Source indicator (SMS, Gmail, statement or manual).
- Review indicator if uncertain.

Search should support merchant, description, amount, category and notes where appropriate.

Filters:
- Date range.
- Transaction type.
- Category/subcategory.
- Merchant.
- Online/offline/cash/unknown.
- Payment method.
- Account.
- Source.
- Needs review / confirmed / ignored.
- Amount range.

Support sorting by newest, oldest, highest amount and lowest amount.

## 8.2 Transaction detail and edit

A transaction detail screen should show its complete editable information, source information, duplicate/related source references, and change history. Provide clear Edit, Split, Duplicate, Ignore and Delete actions where applicable.

## 8.3 Needs Review inbox

Show records that have low parsing confidence, unclear transaction type, unknown merchant/category, or possible duplicates.

For every review item, display the extracted facts and suggested category with a confidence indicator. Offer:
- Confirm.
- Edit.
- Choose category.
- Change transaction type.
- Mark as not a transaction.
- Merge with an existing transaction.
- Ignore this source pattern where appropriate.

Do not block the rest of the app while review items remain unresolved.

---

# 9. Navigation and screen map

Use a simple bottom navigation with five primary destinations:

1. **Home** — overview, period selector, key charts, insights and sync shortcut.
2. **Activity** — all transactions, filters, search and review inbox.
3. **Insights** — category, merchant, channel, payment-method and calendar analysis.
4. **Budgets** — optional budgets and recurring-payment insights. This screen can be hidden or simplified in the first release if it is not ready.
5. **Settings** — data sources, sync schedule, categories, merchant rules, privacy, export and app preferences.

A prominent `+` action should be available for manual transaction entry. Do not overcrowd the bottom navigation with secondary functions.

---

# 10. Visual design system

## 10.1 Design direction

Create a premium, modern personal-finance interface with:
- Subtle 3D depth and layered surfaces.
- Soft elevation and realistic but restrained shadows.
- Clean typography and strong number hierarchy.
- Rounded cards with consistent corner radii.
- Refined chart styling and clear legends.
- Smooth, short transitions and restrained micro-interactions.
- Clear spacing and uncluttered screens.

The experience should feel polished and tactile, not toy-like, overly glossy or visually noisy.

## 10.2 Themes

- Provide Dark and Light themes.
- Default to Dark theme on first launch, while allowing the user to change it.
- Maintain sufficient contrast in both themes.
- Use colour consistently for expense, income, refunds, transfers, review states and category identities.
- Never communicate status through colour alone; pair it with text or an icon.

## 10.3 UI behaviour

- Use responsive layouts for different Android screen sizes.
- Support system font scaling and accessibility.
- Provide readable touch targets.
- Use haptics sparingly for confirmation actions if enabled.
- Use skeleton/loading states only where necessary.
- Avoid decorative animation that delays access to transaction information.
- Make important values and labels readable without requiring 3D effects or excessive scrolling.

## 10.4 Data visualisation rules

- Charts must be mathematically accurate and labelled.
- Display exact amounts on selection or in adjacent labels.
- Do not use perspective or depth to exaggerate values.
- Always provide a transaction-list alternative to a chart.
- Provide empty states for periods with no data.

---

# 11. Privacy, security and local storage

Privacy is a product requirement because the app may process highly sensitive personal financial messages and emails.

## 11.1 Local-first data policy

- Do not require user registration or a cloud account.
- Store transactions, categories, merchant rules, sync checkpoints, edit history, settings and sync logs in the app's private local storage.
- Do not send raw SMS or email content to a remote AI model or analytics service.
- Do not include advertising or third-party tracking SDKs.
- Do not transmit financial records to a developer-controlled backend.
- Gmail OAuth is a connection to the user's own Google account; the app should process relevant content locally and store only the resulting transaction data and minimum source references.

## 11.2 Encryption and app protection

- Use a local database such as Room/SQLite.
- Encrypt sensitive local database contents using a suitable, maintained database-encryption solution.
- Protect encryption keys using Android Keystore.
- Store OAuth tokens securely using an appropriate Android secure-storage approach.
- Offer optional biometric or PIN app lock.
- Exclude sensitive financial data from logs, crash reports and debug output.
- Do not store bank passwords, UPI PINs, card CVVs, OTPs or online banking credentials.

## 11.3 User data controls

Provide:
- Export transactions to CSV.
- Export a complete encrypted backup of local app data.
- Restore from a backup.
- Delete selected transactions.
- Delete all app data.
- Disconnect Gmail.
- Disable SMS scanning.
- Clear sync history, with a warning that transaction data is separate and will not be deleted unless specifically selected.

Explain what each action deletes and what it leaves intact.

---

# 12. Technical architecture recommendation

The implementation should be native Android-first.

| Layer | Recommended technology / responsibility |
|---|---|
| Android application | Kotlin |
| UI | Jetpack Compose, Material 3 with a custom design system |
| Local database | Room over SQLite |
| Database security | SQLCipher or another actively maintained SQLite encryption solution; keys protected by Android Keystore |
| Background sync | WorkManager for periodic work and retry handling |
| Immediate manual sync | Foreground/in-app operation with visible progress and cancellation where safe |
| Gmail | Google OAuth and Gmail API incremental history mechanism |
| SMS | Android SMS content access/query using permissions appropriate to the installation and distribution approach |
| Charts | Compose-native/custom charts or a maintained chart library |
| App preferences | DataStore |
| Import/export | Android Storage Access Framework / document picker |
| Local classification | Deterministic parsing rules first, with optional on-device intelligence later |

The app must remain useful without network access for viewing, editing, searching and analysing existing local transactions. Network access is needed for Gmail retrieval and any optional external connection, not for core local ledger functionality.

## 12.1 Architecture boundaries

Keep these modules logically separate:

1. **Source connectors:** SMS, Gmail and statement import.
2. **Transaction extraction:** Parse candidate transactions from source content.
3. **Normalisation:** Standardise merchant names, dates, amounts and payment method hints.
4. **Classification:** Determine transaction type, category, merchant type and channel.
5. **Duplicate matching:** Identify the same real-world purchase across sources.
6. **Transaction repository:** Persist and query the local ledger.
7. **Correction/rule engine:** Apply user edits and merchant-specific rules without overwriting manual fields.
8. **Sync coordinator:** Maintain source-specific checkpoints, retries and sync logs.
9. **Analytics engine:** Calculate reports from the local ledger.
10. **UI:** Display and edit data; do not embed business logic directly into screens.

The UI must not be the source of truth for transaction or sync state. Store durable data in the repository/database.

---

# 13. Suggested local data entities

Design the database around these entities. Names can change, but the relationships and behaviour should be preserved.

## 13.1 Transaction

- `id`
- `amountMinorUnits`
- `currencyCode`
- `transactionType`
- `categoryId` (nullable until classified)
- `subcategoryId` (nullable)
- `merchantId` (nullable)
- `merchantDisplayName`
- `merchantType`
- `purchaseChannel`
- `paymentMethod`
- `accountLabel`
- `transactionAt`
- `detectedAt`
- `description`
- `notes`
- `reviewStatus`
- `isExcludedFromAnalytics`
- `isDeleted`
- `createdAt`
- `updatedAt`

For split transactions, store allocation lines in a separate table linked to the parent transaction.

## 13.2 Transaction source

A transaction may have more than one source reference.

- `id`
- `transactionId`
- `sourceType` (SMS, Gmail, statement, manual)
- `sourceItemId`
- `sourceTimestamp`
- `sourceSenderOrLabel`
- `sourceDescriptionSnippet`
- `sourceReferenceNumber`
- `parseConfidence`
- `createdAt`

A manual transaction may have no source record.

## 13.3 Field override / provenance

Track field-level manual overrides. This may be implemented as structured columns or a related table.

- `transactionId`
- `fieldName`
- `detectedValue`
- `currentValue`
- `isUserOverridden`
- `lastChangedAt`
- `changeOrigin`

The implementation must support restoring the detected value and preserving user edits through later syncs.

## 13.4 Category

- `id`
- `name`
- `parentCategoryId`
- `iconKey`
- `colourKey`
- `sortOrder`
- `isArchived`
- `isSystemDefault`
- `createdAt`
- `updatedAt`

System defaults may be edited or archived by the owner. Do not make them immutable.

## 13.5 Merchant and merchant rules

Merchant:
- `id`
- `canonicalName`
- `merchantType`
- `defaultCategoryId`
- `defaultChannel`
- `aliases`

Merchant rule:
- `id`
- `matchPattern`
- `matchType`
- `sourceConstraint` (optional)
- `categoryId`
- `merchantType`
- `purchaseChannel`
- `paymentMethod` (optional)
- `enabled`
- `createdAt`

## 13.6 Sync state and sync log

Sync state, one row per source:
- `sourceType`
- `lastSuccessfulCheckpoint`
- `lastSuccessfulSyncAt`
- `lastAttemptedSyncAt`
- `lastStatus`
- `lastError`
- `isEnabled`

Sync log:
- `id`
- `sourceType`
- `triggerType` (automatic/manual/initial import/retry)
- `startedAt`
- `finishedAt`
- `rangeStart` / cursor start
- `rangeEnd` / cursor end
- `itemsScanned`
- `candidatesFound`
- `transactionsCreated`
- `transactionsMatched`
- `duplicatesIgnored`
- `needsReviewCount`
- `status`
- `errorSummary`

## 13.7 Transaction edit history

- `id`
- `transactionId`
- `fieldName`
- `oldValue`
- `newValue`
- `changedAt`
- `changeOrigin`

## 13.8 Split allocation

- `id`
- `transactionId`
- `categoryId`
- `subcategoryId`
- `amountMinorUnits`
- `notes`

Validate that all allocation amounts add up to the parent transaction amount.

---

# 14. Core business rules and calculation rules

1. Only expense-type transactions contribute to gross expenditure.
2. Refunds must be shown separately and can reduce net expenditure in a clearly labelled net-spend figure.
3. Transfers between the owner's accounts do not count as income or expense by default.
4. Cash withdrawals are tracked separately and do not automatically count as spending.
5. Failed payments and reversals must not remain as completed expenses when the reversal is confirmed.
6. A transaction with an unknown category should remain visible in `Uncategorised`; it must not disappear from total spending.
7. Manually edited amounts must be used in all reports.
8. Manually changed transaction types must immediately affect the correct totals.
9. Split transactions must allocate the complete parent amount without over-allocation or under-allocation.
10. Deleted and ignored records must not be silently recreated during the next sync.
11. Duplicate source records must attach to one transaction where a match is confirmed.
12. All date grouping must use the device's local timezone and handle daylight saving/timezone changes safely.
13. When an amount or type changes, refresh all relevant analytics and cached aggregates.
14. Show whether a displayed amount is gross spending, net spending after refunds, income or cash flow. Never use one ambiguous `Total` label for different calculations.

---

# 15. First-launch and everyday user flows

## 15.1 First launch

1. Show a concise explanation: the app is designed to keep financial records locally and analyse personal spending.
2. Let the owner choose Dark or Light appearance (Dark is the default).
3. Let the owner choose an initial import period: 30 days, 90 days, 180 days, 1 year or all available history. Make the choice editable later.
4. Explain SMS access and request permission only when the owner enables SMS import.
5. Offer Gmail connection separately with a clear permission explanation.
6. Start initial import and show progress by source.
7. Save the initial source checkpoints only after each source's import is successfully committed.
8. Open the dashboard with detected transactions and any items needing review.

Do not request every permission at the first screen without context. Ask when the user enables the related source.

## 15.2 Daily use

1. Automatic sync runs approximately every hour when Android permits.
2. New financial records are detected and classified.
3. High-confidence transactions are added to the ledger.
4. Low-confidence records appear in Needs Review.
5. The owner opens the dashboard and sees up-to-date local analytics and sync status.
6. The owner can press Sync now at any time.
7. The owner can manually add or edit transactions whenever needed.

## 15.3 Correcting a transaction

1. Open Activity.
2. Tap a transaction.
3. Tap Edit.
4. Change any field, including amount or transaction type.
5. Save.
6. Immediately recalculate all related totals and charts.
7. Store an edit-history entry and mark changed fields as user-overridden.
8. Preserve those overrides during future syncs.

## 15.4 Creating a category

1. Open Settings → Categories.
2. Tap Add category.
3. Enter a name; optionally choose a parent, icon and colour.
4. Save.
5. Make the new category available in manual entry, transaction editing, classification rules and analytics.

## 15.5 Manual sync

1. Tap Sync now.
2. Show source-by-source progress.
3. For each enabled source, start from its last successful checkpoint/cursor.
4. Retrieve new/changed items up to the current request point.
5. Parse, classify, deduplicate and save.
6. Commit that source's new checkpoint after successful processing.
7. Show a concise result summary and write a sync-log entry.

---

# 16. Functional acceptance criteria

The first usable release is not complete unless all of the following work.

## Transaction and editing

- [ ] A user can manually create an expense.
- [ ] A user can manually create income, refund, transfer and cash-withdrawal records.
- [ ] A user can change an automatically detected amount.
- [ ] A user can change an automatically detected transaction type.
- [ ] A user can change category, subcategory, merchant, merchant type, purchase channel and payment method.
- [ ] A user can change transaction date/time.
- [ ] A user can add notes and tags.
- [ ] A user can create and manage custom categories and subcategories.
- [ ] Renaming or archiving a category does not lose historical transactions.
- [ ] Merging or deleting categories safely reassigns existing transactions.
- [ ] A user can split a transaction and the split amounts must equal the original amount.
- [ ] All analytics update after a manual edit.
- [ ] Manual edits are not overwritten by a subsequent sync.
- [ ] A user can undo/revert a correction or inspect edit history.
- [ ] A deleted/ignored source item is not re-imported as a new transaction on the next sync.

## Synchronisation

- [ ] Automatic sync is enabled by default with a one-hour interval.
- [ ] A user can turn automatic sync off.
- [ ] A user can trigger manual sync.
- [ ] SMS and Gmail use independent checkpoints.
- [ ] After a successful 1:00 PM sync, a 2:00 PM sync processes only source activity since the 1:00 PM checkpoint.
- [ ] A manual 2:20 PM sync starts from the latest successful source checkpoint, not from the beginning of history.
- [ ] Repeating a sync does not duplicate transactions.
- [ ] An unsuccessful source sync does not advance that source's successful checkpoint.
- [ ] SMS can succeed even if Gmail fails, and vice versa.
- [ ] The app displays last attempted and last successful sync separately.
- [ ] The sync log records source, time range/cursor, scanned count, created count, duplicate count and errors.
- [ ] A first import can scan the selected historical range.
- [ ] An expired Gmail history cursor is handled with a safe recovery/resync strategy.

## Analytics and navigation

- [ ] The owner can view day, week, month, year and custom-period reports.
- [ ] The owner can compare the current period with the previous equivalent period.
- [ ] The owner can filter online versus offline spending.
- [ ] The owner can analyse spending by category, merchant and payment method.
- [ ] The owner can tap chart elements to open the corresponding transaction list.
- [ ] The calendar heatmap opens the selected day's records.
- [ ] Transfers and cash withdrawals are not incorrectly counted as expenses by default.
- [ ] Refunds and reversals are presented with clear calculation rules.

## Local privacy and data control

- [ ] Core records are stored locally.
- [ ] The app works offline for viewing, editing and analysing existing records.
- [ ] Gmail and SMS can be disabled independently.
- [ ] Gmail can be disconnected.
- [ ] The user can export transactions.
- [ ] The user can back up and restore local app data.
- [ ] The user can permanently delete local app data.
- [ ] No raw message/email content is sent to an external AI service.

---

# 17. Recommended build order

Build in this order. Do not attempt every advanced feature in one pass.

### Milestone 1 — Working local expense ledger

- Native Android project structure.
- Premium UI foundation and navigation.
- Local database.
- Dashboard with sample/seed data clearly marked as sample.
- Manual transaction creation and full editing.
- Custom category management.
- Activity list, search and filters.
- Day/week/month/year analytics.

### Milestone 2 — Reliable transaction engine

- Transaction types and correct calculation rules.
- Merchant normalisation.
- Category and merchant rules.
- Manual override/provenance handling.
- Duplicate detection.
- Split transactions.
- Edit history and undo.

### Milestone 3 — SMS import and incremental sync

- Permission and source setup.
- Initial SMS import.
- Financial SMS detection and parsing.
- One-hour WorkManager schedule.
- Manual sync.
- SMS checkpoint, overlap and deduplication.
- Sync log and error/retry states.

### Milestone 4 — Gmail import and incremental sync

- OAuth connection.
- Initial email import.
- Gmail history-based incremental changes.
- Gmail checkpoint handling and expiry recovery.
- Cross-source transaction matching.
- Disconnect/reconnect flow.

### Milestone 5 — Advanced insights and polish

- Calendar heatmap.
- Merchant and payment analysis.
- Recurring payment detection.
- Optional category budgets.
- Export and encrypted backup/restore.
- Final UI refinement, accessibility and performance testing.

---

# 18. Instructions to Google AI Studio

Treat this document as the product source of truth. Follow the instructions below when generating or modifying the application.

1. Build the app for **personal use on Android**. Do not redesign it as a public SaaS, multi-user product or generic web dashboard.
2. Preserve the core requirements: local-first storage, SMS and Gmail transaction detection, one-hour automatic sync, manual sync, independent incremental checkpoints, deduplication, user-editable transactions and categories, and day/week/month/year analytics.
3. **Manual editing is mandatory.** The owner must be able to change the amount, transaction type, category, merchant, channel, payment method, date/time and other transaction fields. The owner must also be able to create, rename, reorganise, archive and delete custom categories safely.
4. Automatic sync must never overwrite manually corrected fields. Implement field-level override tracking and explicit revert-to-detected-value actions.
5. Sync must be incremental. After a successful sync, the next automatic or manual sync begins at that source's last successful checkpoint/cursor. Do not rescan the full history during routine sync.
6. Keep SMS and Gmail checkpoints independent. Commit a checkpoint only after the corresponding source's batch is safely persisted. Support partial failure and idempotent retries.
7. Prevent duplicate transactions across SMS, Gmail and statement imports. Do not merge solely on equal amounts.
8. Store the transaction ledger, categories, corrections, rules, checkpoints and logs locally. Do not introduce a compulsory backend or external AI processing of raw messages/emails.
9. Use native Android architecture and technologies where the build environment supports them: Kotlin, Jetpack Compose, Room/SQLite, WorkManager, Android Keystore and Gmail OAuth/API. If the current generation environment cannot create a complete native Android project, state the limitation clearly and do not silently substitute a web app while claiming it is an Android app.
10. Build in milestones. Start with the local ledger, transaction editing and categories before integrating live SMS/Gmail access. Do not present mock sync controls as working integrations.
11. Use realistic sample data only for UI previews or demo mode. Clearly label it as sample data and keep it separate from the user's real ledger.
12. Do not invent transaction data, merchant identities or analytics. Show unknown values as unknown and provide a correction workflow.
13. Keep the UI premium, clean, subtly 3D and highly readable. Dark theme should be the default, with a light theme option.
14. Before changing existing code, inspect the current project and preserve working screens, navigation and business logic. Make targeted changes rather than unnecessarily rebuilding unrelated functionality.
15. After each milestone, provide a concise implementation summary, list incomplete integrations or platform limitations, and test the acceptance criteria relevant to that milestone.

## Final product priority

When a trade-off is necessary, prioritise in this order:

1. Financial data accuracy and user control.
2. Safe, reliable incremental sync and no data loss.
3. Local privacy and persistence.
4. Correct category and transaction calculations.
5. Clear analytics and fast navigation.
6. Premium visual polish and animation.

A beautiful dashboard with incorrect expenses is a failed product. Build the reliable personal expense ledger first, then make it beautiful.
