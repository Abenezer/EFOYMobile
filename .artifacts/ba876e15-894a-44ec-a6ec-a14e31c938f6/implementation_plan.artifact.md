# Movement Type & Transfer UI Enhancements

This plan extends the inter-account detection feature by adding a `movementType` field to track internal transfers and updating the UI to display and filter these transactions.

## Proposed Changes

### Data Model & Database

#### [MODIFY] [Transaction.kt](file:///home/dama/AndroidStudioProjects/Efoy/app/src/main/java/com/truwrk/efoy/data/Transaction.kt)
- Add `val movementType: String = "Standard"` to the `Transaction` data class.

#### [MODIFY] [AppDatabase.kt](file:///home/dama/AndroidStudioProjects/Efoy/app/src/main/java/com/truwrk/efoy/data/AppDatabase.kt)
- Increment version from `12` to `13`.
- Add an `AutoMigration(from = 12, to = 13)`.

### Logic & DAO

#### [MODIFY] [AccountManager.kt](file:///home/dama/AndroidStudioProjects/Efoy/app/src/main/java/com/truwrk/efoy/data/AccountManager.kt)
- Update `detectInterAccountTransaction` to set `movementType = "InternalTransfer"` when an inter-account transfer is detected (for both legs).

#### [MODIFY] [TransactionDao.kt](file:///home/dama/AndroidStudioProjects/Efoy/app/src/main/java/com/truwrk/efoy/data/TransactionDao.kt)
- Update `getFilteredTransactionsPagedFull` to accept `movementType: String?` and filter the query accordingly.

### UI Enhancements

#### [MODIFY] [MainActivity.kt](file:///home/dama/AndroidStudioProjects/Efoy/app/src/main/java/com/truwrk/efoy/MainActivity.kt)
- Update the `Pager` logic to pass the appropriate `movementType` filter when "Transfer" is selected in the UI.

#### [MODIFY] [TransactionsScreen.kt](file:///home/dama/AndroidStudioProjects/Efoy/app/src/main/java/com/truwrk/efoy/ui/screens/TransactionsScreen.kt)
- **Filters**: In `TransactionsHeaderPanel`, add a "Transfer" filter chip using `Icons.Default.SyncAlt`.
- **Labels**:
    - In `TransactionCard`, add a badge/label "Internal Transfer" when `movementType == "InternalTransfer"`.
    - In `TransactionEditBottomSheet`, display the "Internal Transfer" status prominently.

## Verification Plan

### Automated Tests
- **Unit Test**: Update `AccountManagerUnitTest.kt` to verify `movementType` is set to "InternalTransfer" on both transactions.
- **Instrumented Test**: Update `AccountManagerTest.kt` to verify database persistence of the new field.

### Manual Verification
- Verify that selecting the "Transfer" icon in the filter bar correctly filters for internal transfers.
- Verify that inter-account transfers show the "Internal Transfer" label in the list and details view.
