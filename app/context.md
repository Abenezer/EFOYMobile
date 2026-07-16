Product Requirements Brief: Efoy Mobile App (MVP)

1. Project Overview

- **Product Name:** Efoy (እፎይ) Mobile App
- **Target Market:** Ethiopia (Individuals and Small/Micro-Merchants)
- **Tech Stack:** Native Android (Kotlin)
- **Distribution Channel:** Direct APK (Distributed via Telegram and local landing pages)
- **Development Paradigm:** Specification-Driven AI Development

---

2. Problem Statement

The digital financial ecosystem in Ethiopia (driven by Telebirr, CBE Birr, and commercial banks) has created severe financial tracking blindness for users due to three core friction points:

- **Contextless Transactions:** Banking and wallet applications provide zero contextual details in their logs. A transaction record typically displays only a generic name and a reference ID (e.g., _"Transfer to Abebe - 450 Br"_). It fails to capture _why_ the money moved.
- **The Velocity Leak:** Users frequently make rapid digital micro-payments (e.g., Ride/Feres transport, quick merchant payments, café bills) while in a hurry. Because entering transaction notes during checkout causes high friction, users omit them, leading to an inability to reconcile balances or trace expenses later.
- **Fragmented Accountability:** Because detailed transactor names are hidden behind SMS confirmation links, and cash transactions leave no digital footprint, users cannot accurately answer the fundamental question: _"Where did my money go?"_

---

3. Value Proposition

**Efoy** is a native Android financial sensor that automatically intercepts, enriches, and applies immediate real-world context to scattered mobile banking logs—requiring zero manual typing from the user.

- **For Individuals:** It eliminates the cognitive load of tracking daily expenditures by automatically identifying merchants and capturing the purpose of a payment right at the moment of impact.
- **For Small Merchants:** It acts as an automated, offline cash flow ledger that captures busy market transactions through quick, frictionless inputs like voice notes and one-tap lock-screen labeling.

---

4. The Three-Stage MVP Core Architecture

The MVP operates as a linear pipeline built entirely inside a native Android application using Kotlin, running **100% offline via local SQLite/Room DB storage** to ensure maximum privacy and offline reliability.

```
┌──────────────────────┐      ┌──────────────────────┐      ┌──────────────────────┐
│  STAGE 1: INGESTION  │ ───► │ STAGE 2: ENRICHMENT  │ ───► │  STAGE 3: CONTEXT    │
│  • SMS Listener      │      │  • JSoup Scraper     │      │  • Lock-Screen PopUp │
│  • Filter CBE/Tele   │      │  • Extract Real Name │      │  • 1-Tap Category    │
│  • Extract URL & Amt │      │  • Local Cache Check │      │  • Voice-to-Text Note│
└──────────────────────┘      └──────────────────────┘      └──────────────────────┘
```

Stage 1: Ingestion (The Sensor)

- **Functional Requirement:** A robust Kotlin `BroadcastReceiver` coupled with an Android `Foreground Service` (utilizing `WorkManager`) that monitors the device's incoming SMS notifications.
- **Triggers:** The service filters specifically for incoming financial text messages originating from Telebirr, CBE, or major commercial banks.
- **Data Extraction:** The ingestion engine runs a localized Regular Expression (Regex) parser to pull the **Transaction Amount**, **Transaction Direction (In/Out)**, and the **Verification/Receipt URL** embedded in the text body.

Stage 2: Enrichment (The Detail Fetcher)

- **Functional Requirement:** A silent background network request system using HTML parsing libraries (such as **JSoup**).
- **Workflow:** The engine extracts the shortened URL from the SMS, follows it programmatically, and scrapes the official transaction landing page.
- **Data Extraction:** It parses the hidden HTML elements to fetch the **True Legal Name** of the merchant/transactor and the **Exact Service Fees**, bypassing the vague or truncated names sent in the initial SMS notification text.

Stage 3: Context (The Frictionless Logger)

- **Functional Requirement:** An interactive Android Notification System that intercepts user attention within 10 seconds of the physical transaction occurring.
- **Interactive Lock-Screen Triggers:** The app pushes an action-based notification directly to the notification shade with quick-tag category buttons (e.g., `🍔 Food`, `🚖 Transport`, `🛒 Shopping`, `💼 Business Supplies`).
- **Voice-to-Text Input:** Right next to unlabelled transactions in the main app interface, a **one-tap microphone button** utilizes Android's native offline Speech-to-Text API. Busy merchants can dictate context (e.g., _"Paid for plastic packing bags"_) without using a keyboard.
- **Auto-Labeling Memory:** A local memory table links specific scraped merchant names to historical categories. If a user previously tagged "Bole Grocery" as `Food`, all future incoming transactions from that entity are auto-labeled.

---

5. MVP Data Model Blueprint (Room DB Entities)

To support specification-driven development, the local database relies on a clean relation schema mapping raw transactions to user context:

- **`TransactionEntity`:** Stores the fundamental numeric and system data (`id`, `amount`, `timestamp`, `direction`, `raw_sms_body`, `scraped_merchant_name`, `platform`).
- **`ContextEntity`:** Stores the user enrichment layers (`transaction_id`, `assigned_category`, `text_note`, `voice_note_path`, `is_auto_labeled`).
- **`MerchantMemoryEntity`:** Stores historical matching rules for the auto-labeling engine (`scraped_name`, `default_category`).

---