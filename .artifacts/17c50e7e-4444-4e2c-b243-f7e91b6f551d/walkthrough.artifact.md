# Walkthrough - TelebirrScraper Implementation

I have implemented the `TelebirrScraper` to extract transaction details from Telebirr HTML receipts and integrated it into the enrichment workflow.

## Changes Made

### Enrichment Logic
- **[TelebirrScraper.kt](file:///home/dama/AndroidStudioProjects/Efoy/app/src/main/java/com/truwrk/efoy/enrichment/TelebirrScraper.kt)**: New scraper that uses Jsoup to parse Telebirr's HTML receipt. It extracts payer info, receiver info, transaction number, date, and reason.
- **[EnrichmentWorker.kt](file:///home/dama/AndroidStudioProjects/Efoy/app/src/main/java/com/truwrk/efoy/enrichment/EnrichmentWorker.kt)**: Updated to detect Telebirr receipt URLs and use the new scraper. Added specific HTTP headers required by the Telebirr endpoint.
- **[DateTimeUtils.kt](file:///home/dama/AndroidStudioProjects/Efoy/app/src/main/java/com/truwrk/efoy/util/DateTimeUtils.kt)**: Added `dd-MM-yyyy HH:mm:ss` format to support Telebirr's date format.

### Tests
- **[TelebirrScraperTest.kt](file:///home/dama/AndroidStudioProjects/Efoy/app/src/test/java/com/truwrk/efoy/enrichment/TelebirrScraperTest.kt)**: Added unit tests to verify the extraction logic against the provided HTML sample.

## Verification Results

### Automated Tests
- Unit tests for `TelebirrScraper` were created to cover:
    - Extraction of all key fields (Payer, Receiver, Transaction Number, Reason, Type).
    - URL detection.

> [!NOTE]
> The scraper combines "Payment Reason" and "Payment channel" into the `reason` field (e.g., "Buy Goods (API/App)") for better context in the UI.
