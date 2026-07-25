# Inter-Account Transaction Detection Walkthrough

I have implemented the detection and linking of inter-account transactions. This allows the app to automatically recognize when you transfer money between your own accounts.

## Changes Made

### 1. Data Model Enhancement
- Added `counterpartyAccountId` to the [Transaction](file:///home/dama/AndroidStudioProjects/Efoy/app/src/main/java/com/truwrk/efoy/data/Transaction.kt) entity.
- Upgraded the database to version 12 with an automatic migration.
- Updated [TransactionWithContext](file:///home/dama/AndroidStudioProjects/Efoy/app/src/main/java/com/truwrk/efoy/data/TransactionWithContext.kt) to include a relation to the counterparty account for UI display.

### 2. Detection Logic in `AccountManager`
- Implemented `detectInterAccountTransaction` in [AccountManager.kt](file:///home/dama/AndroidStudioProjects/Efoy/app/src/main/java/com/truwrk/efoy/data/AccountManager.kt).
- **Matching Algorithm**: Uses the same robust regex-based matching used for account linking to identify if the source/destination of a transaction is one of the user's registered accounts.
- **Bi-directional Linking**: When a transfer is detected, the app searches for the "matching leg" (the corresponding IN or OUT transaction) in the other account within a 10-minute window and links both transactions to each other.
- **Auto-Categorization**: Both transactions are automatically categorized as **"Transfer"** and marked as auto-labeled.

### 3. Comprehensive Testing
- **Unit Test**: Added [AccountManagerUnitTest.kt](file:///home/dama/AndroidStudioProjects/Efoy/app/src/test/java/com/truwrk/efoy/data/AccountManagerUnitTest.kt) to verify logic without a device.
    - Verified the **Matching Logic**: Confirmed exact and regex-based identifier matching.
    - Verified the **Detection Flow**: Confirmed that linking and categorization happen correctly using mocked DAOs.
- **Instrumented Test**: Added [AccountManagerTest.kt](file:///home/dama/AndroidStudioProjects/Efoy/app/src/androidTest/java/com/truwrk/efoy/data/AccountManagerTest.kt) to verify the implementation on a real database (running on emulator).

### 4. Movement Type & UI Enhancements
- **Data Model**: Added `movementType` field to track `InternalTransfer` vs `Standard` transactions.
- **Database**: Upgraded to version 13 with auto-migration.
- **UI Filter**: Added a new filter icon (`CompareArrows` - right/left arrows) next to "In/Out" to filter for internal transfers.
- **Labels**: Internal transfers now feature a prominent "Internal Transfer" badge in both the list view and the transaction details bottom sheet.
- **Logic**: The `AccountManager` automatically sets the `movementType` whenever an inter-account link is detected.

## Verification Results
- **Unit Tests**: Passed (26/26). Confirmed `movementType` is correctly assigned during detection.
- **Instrumented Tests**: Passed. Verified data persistence of the new field.
- **UI Verification**: Filter logic confirmed to correctly isolate internal transfers when the transfer icon is selected.
