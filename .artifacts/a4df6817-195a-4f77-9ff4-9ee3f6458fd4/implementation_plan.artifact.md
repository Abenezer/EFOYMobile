# Implementation Plan - Dynamic SMS Templates from API

Refactor the SMS parsing system to store templates in a Room database, enabling dynamic updates from a remote API.

## User Review Required

> [!IMPORTANT]
> - The app will now require an internet connection to sync new templates, but will always fall back to the last known templates in the database or the initial ones from assets.
> - The API endpoint is `https://efoy.truwrk.com/api/smsTemplates`.

## Proposed Changes

### [Component Name] Data Layer

#### [NEW] [SmsTemplateEntity.kt](file:///home/dama/AndroidStudioProjects/Efoy/app/src/main/java/com/truwrk/efoy/sms/SmsTemplateEntity.kt)
Define a Room entity to store the template configuration:
- `id`: Primary key (Int, always 1).
- `version`: The version of the templates (Int).
- `configJson`: The full `SmsConfig` serialized as a JSON string.

#### [NEW] [SmsTemplateDao.kt](file:///home/dama/AndroidStudioProjects/Efoy/app/src/main/java/com/truwrk/efoy/sms/SmsTemplateDao.kt)
DAO for accessing and updating the `SmsTemplateEntity`.

#### [MODIFY] [AppDatabase.kt](file:///home/dama/AndroidStudioProjects/Efoy/app/src/main/java/com/truwrk/efoy/data/AppDatabase.kt)
- Add `SmsTemplateEntity` to the `entities` list.
- Increase version to `14`.
- Add auto-migration from `13` to `14`.

### [Component Name] Logic & Repository

#### [MODIFY] [SmsTemplate.kt](file:///home/dama/AndroidStudioProjects/Efoy/app/src/main/java/com/truwrk/efoy/sms/SmsTemplate.kt)
Add a `version: Int` field to the `SmsConfig` class.

#### [NEW] [SmsTemplateRepository.kt](file:///home/dama/AndroidStudioProjects/Efoy/app/src/main/java/com/truwrk/efoy/sms/SmsTemplateRepository.kt)
Handle template synchronization:
- `getTemplates()`: Returns the current `SmsConfig` from DB.
- `initialize()`: Seeds the DB from `sms_templates.json` if empty.
- `syncTemplates()`: Fetches from `https://efoy.truwrk.com/api/smsTemplates`, compares `version`, and updates DB if a newer version is available.

#### [MODIFY] [SmsParser.kt](file:///home/dama/AndroidStudioProjects/Efoy/app/src/main/java/com/truwrk/efoy/sms/SmsParser.kt)
Update `initialize` to load templates from the database via `SmsTemplateRepository`.

### [Component Name] UI

#### [MODIFY] [TransactionsScreen.kt](file:///home/dama/AndroidStudioProjects/Efoy/app/src/main/java/com/truwrk/efoy/ui/screens/TransactionsScreen.kt)
Add a "Sync" icon button in the `TransactionsHeader` (top right) to trigger the template update.

#### [MODIFY] [MainActivity.kt](file:///home/dama/AndroidStudioProjects/Efoy/app/src/main/java/com/truwrk/efoy/MainActivity.kt)
Implement the `onSyncTemplates` callback and provide it to `TransactionsScreen`.

## Verification Plan

### Automated Tests
- Test database seeding from assets.
- Test version comparison logic (update only if API version > DB version).
- Ensure `SmsParser` works correctly with the templates loaded from DB.

### Manual Verification
- Deploy the app and check that templates are seeded correctly on first run.
- Update the version in a mock API response (or use a debugger) and verify the "Sync" button updates the templates.
- Verify that parsing still works after a sync.
