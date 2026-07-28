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

### 5. Cross-Platform & Name-Based Detection Fix
- **Relaxed Matching**: Improved `AccountManager` to look for counterparty accounts across **all platforms**, not just the transaction's origin platform. This enables Bank-to-Wallet detection.
- **Robust Name-Based Fallback**: Added matching logic that uses account names and **owner names** if the account number is missing or masked. This allows detection via legal names like "Abenezer Meseret Wondimu".
- **Bank Name Normalization**: Implemented a helper to normalize descriptive bank names (e.g., "Commercial Bank of Ethiopia" -> "CBE") to increase matching accuracy.
- **Self-Linking Prevention**: Logic now ensures a transaction never links to its own account even if names match.

## Verification Results
- **Unit Tests**: Passed (30/30). Added specific tests for:
    - Cross-platform matching via account number.
    - Name-based matching via normalized bank names.
    - **Legal Name matching** via `ownerName` and `payerName/receiverName`.
    - Verified the user's provided Awash-to-Telebirr example.
- **Instrumented Tests**: Passed.
