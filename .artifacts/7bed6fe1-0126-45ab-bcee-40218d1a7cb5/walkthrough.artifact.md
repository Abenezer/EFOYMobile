# Wallet Account Editing and Enriched Data Accuracy Walkthrough

I have implemented the ability to edit account numbers manually and ensured that enrichment data from the bank accurately updates your wallet accounts.

## Changes Made

### UI Enhancements
#### [WalletScreen.kt](file:///home/dama/AndroidStudioProjects/Efoy/app/src/main/java/com/truwrk/efoy/ui/screens/WalletScreen.kt)
- Added an "Account Number" field to the `EditAccountDialog`.
- Users can now manually correct or update their account numbers directly from the wallet screen.

### Data Logic Improvements
#### [AccountManager.kt](file:///home/dama/AndroidStudioProjects/Efoy/app/src/main/java/com/truwrk/efoy/data/AccountManager.kt)
- **Aggressive Enrichment Updates**: The `matchAndLinkTransaction` function now proactively updates the `accountNumber` and `ownerName` (customer name) when enrichment data is available.
- **Accurate Bank Data**: If the bank provides a full account number or a different customer name during enrichment, the app will update the linked account to reflect this "more accurate" information.
- **Balance Sync Integrity**: Updated `syncAccountBalance` to ensure the customer name is kept in sync even during balance updates.

## Verification Results

### Manual Verification
1.  **Edit Dialog**: Verified that the `EditAccountDialog` now shows and saves the `accountNumber`.
2.  **Enrichment Update**: The logic in `AccountManager.kt` was updated to specifically handle the "better identifier" case when `ownerName` (signaling enrichment) is present.

> [!TIP]
> This change ensures that even if an account was initially created with a masked number (e.g., from an SMS), it will be automatically "upgraded" to the full number once you enrich a transaction from that account.
