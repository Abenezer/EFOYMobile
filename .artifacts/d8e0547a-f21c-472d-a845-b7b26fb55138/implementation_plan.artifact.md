# Implementation Plan - Infinite Scroll for Transactions

Implement infinite scrolling for the transaction list to improve performance. We will load 20 transactions initially and load more automatically as the user scrolls down.

## User Review Required

> [!IMPORTANT]
> I recommend using the **Paging 3 library** for this. It provides a robust framework for handling both database paging and fetching more data from the system SMS provider (acting as a remote data source). This involves adding new dependencies to the project.

Alternatively, I can implement a simpler **manual paging** approach if you prefer to avoid adding new libraries, but Paging 3 is more performant for very long lists as it handles memory management better.

## Proposed Changes

### 1. Dependencies [Optional but recommended]
Add Paging 3 dependencies to `gradle/libs.versions.toml` and `app/build.gradle.kts`.

### 2. Data Layer
#### [MODIFY] [TransactionDao.kt](file:///home/dama/AndroidStudioProjects/Efoy/app/src/main/java/com/truwrk/efoy/data/TransactionDao.kt)
- Add a new query method that supports paging.
- If using Paging 3: `fun getTransactionsPaged(...): PagingSource<Int, TransactionWithContext>`
- If manual: `fun getTransactionsWithLimit(limit: Int, ...): Flow<List<TransactionWithContext>>`

### 3. Repository Layer
#### [MODIFY] [SmsRepository.kt](file:///home/dama/AndroidStudioProjects/Efoy/app/src/main/java/com/truwrk/efoy/sms/SmsRepository.kt)
- Ensure `syncRecentSms` and `loadMoreSms` work well with the requested 20-item page size.

### 4. UI Layer
#### [MODIFY] [MainActivity.kt](file:///home/dama/AndroidStudioProjects/Efoy/app/src/main/java/com/truwrk/efoy/MainActivity.kt)
- Manage the paging state (either using `Pager` for Paging 3 or a `limit` state for manual paging).
- Handle the logic to trigger more SMS fetches when the end of the database results is reached.

#### [MODIFY] [TransactionsScreen.kt](file:///home/dama/AndroidStudioProjects/Efoy/app/src/main/java/com/truwrk/efoy/ui/screens/TransactionsScreen.kt)
- Update `TransactionList` to automatically trigger `onLoadMore` when the user scrolls near the bottom of the list.
- Remove the manual "Fetch More" button.

## Verification Plan

### Automated Tests
- N/A (UI-centric change, manual verification preferred)

### Manual Verification
1. Launch the app and verify that exactly 20 transactions are loaded initially (if available in DB/SMS).
2. Scroll to the bottom of the list and verify that more transactions are loaded automatically without clicking a button.
3. Verify that filters (Direction, Provider) still work correctly with the infinite scroll.
