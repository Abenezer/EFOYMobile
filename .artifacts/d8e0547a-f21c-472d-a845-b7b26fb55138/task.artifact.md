# Tasks - Infinite Scroll implementation

- [x] Add Paging 3 dependencies to `gradle/libs.versions.toml` and `app/build.gradle.kts`
- [x] Add `PagingSource` query to `TransactionDao.kt`
- [x] Update `MainActivity.kt` to use Paging 3 `Pager`
- [x] Update `TransactionsScreen.kt` to use `LazyPagingItems`
- [x] Implement automatic "Load More" from SMS when reaching the end of database
- [x] Verify functionality and remove manual "Fetch More" button
