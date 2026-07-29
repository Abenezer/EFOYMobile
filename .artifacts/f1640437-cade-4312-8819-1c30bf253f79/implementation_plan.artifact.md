# Fix Date Filter in Transactions Screen

The date filter on the Transactions Screen is currently non-functional because the Paging 3 `Pager` used for the main list does not include date range parameters in its database query. While a separate in-memory search filter handles dates, it is only active when a text search query is entered.

## Proposed Changes

### [Component] Database Layer

#### [MODIFY] [TransactionDao.kt](file:///home/dama/AndroidStudioProjects/Efoy/app/src/main/java/com/truwrk/efoy/data/TransactionDao.kt)

- Update `getFilteredTransactionsPagedFull` to include `dateFrom` and `dateTo` parameters.
- Update the SQL query to apply filters on `COALESCE(transactionDate, timestamp)` to match the logic used in other parts of the app.

### [Component] UI Layer

#### [MODIFY] [MainActivity.kt](file:///home/dama/AndroidStudioProjects/Efoy/app/src/main/java/com/truwrk/efoy/MainActivity.kt)

- Pass `dateFrom` and `dateTo` from the state to the `getFilteredTransactionsPagedFull` call within the `Pager`'s `pagingSourceFactory`.
- Ensure the `Pager` is correctly re-created when these date filters change.

## Verification Plan

### Automated Tests
- I will check if there are existing tests for `TransactionDao` and add/update them if possible.

### Manual Verification
1.  Open the Transactions screen.
2.  Select a date range using the date picker.
3.  Verify that the list is filtered according to the selected range even when no search query is present.
4.  Clear the date range and verify the list returns to normal.
5.  Combine a date range with other filters (e.g., category, tags) and verify they work together.
