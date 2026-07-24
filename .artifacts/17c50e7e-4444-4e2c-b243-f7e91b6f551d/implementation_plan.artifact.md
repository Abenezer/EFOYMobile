# Implement TelebirrScraper

This plan involves adding support for scraping Telebirr transaction receipts from HTML pages. It includes updating date parsing utilities, creating the scraper logic, and integrating it into the existing enrichment workflow.

## Proposed Changes

### [Component: Enrichment]

#### [MODIFY] [DateTimeUtils.kt](file:///home/dama/AndroidStudioProjects/Efoy/app/src/main/java/com/truwrk/efoy/util/DateTimeUtils.kt)
- Add `dd-MM-yyyy HH:mm:ss` to the list of supported parse formats to handle Telebirr's date format.

#### [NEW] [TelebirrScraper.kt](file:///home/dama/AndroidStudioProjects/Efoy/app/src/main/java/com/truwrk/efoy/enrichment/TelebirrScraper.kt)
- Implement `isTelebirrUrl(url: String)` to identify Telebirr receipt URLs.
- Implement `parseHtmlReceipt(html: String)` using Jsoup to extract:
    - Payer Name
    - Payer Telebirr Number (Source Account)
    - Credited Party Name (Receiver Name)
    - Credited Party Account No (Destination Account)
    - Transaction Status
    - Invoice Number (Transaction Number)
    - Payment Date (Transaction Date)
    - Payment Reason (Reason)
    - Payment Mode (Transaction Type)

#### [MODIFY] [EnrichmentWorker.kt](file:///home/dama/AndroidStudioProjects/Efoy/app/src/main/java/com/truwrk/efoy/enrichment/EnrichmentWorker.kt)
- Add logic to detect Telebirr URLs and use `TelebirrScraper` for enrichment.
- Update the HTTP request logic if specific headers are needed for Telebirr (based on the provided `curl` command).

#### [NEW] [TelebirrScraperTest.kt](file:///home/dama/AndroidStudioProjects/Efoy/app/src/test/java/com/truwrk/efoy/enrichment/TelebirrScraperTest.kt)
- Unit tests for `TelebirrScraper` using the provided sample HTML.

## Verification Plan

### Automated Tests
- Run `TelebirrScraperTest` to verify extraction logic.
- Run `DateTimeUtilsTest` (if exists) or verify date parsing manually via a scratch script.

### Manual Verification
- Deploy to a device and trigger a Telebirr transaction enrichment if a real URL is available (or use a mock response).
