# Wallet Account Editing and Enriched Account Number Accuracy

This plan addresses the requirement to allow manual editing of the `accountNumber` in the wallet account edit dialog and ensuring that account numbers are updated with "more accurate" data from the bank during the enrichment process.

## Proposed Changes

### UI Components

#### [MODIFY] [WalletScreen.kt](file:///home/dama/AndroidStudioProjects/Efoy/app/src/main/java/com/truwrk/efoy/ui/screens/WalletScreen.kt)
- Update `EditAccountDialog` to:
    - Include a new state variable `accountNumber` initialized with the current account's number.
    - Add an `OutlinedTextField` for the account number.
    - Pass the updated `accountNumber` to the `onSave` callback when the user clicks "Save".

### Data Management

#### [MODIFY] [AccountManager.kt](file:///home/dama/AndroidStudioProjects/Efoy/app/src/main/java/com/truwrk/efoy/data/AccountManager.kt)
- Update `matchAndLinkTransaction` to be more aggressive in updating the `accountNumber`.
- If `ownerName` (customer name from enrichment) is provided and differs from the current `ownerName`, it will be updated.
- If a full (unmasked) `accountIdentifier` is present and differs from the current account number, it will be updated.

## Verification Plan

### Manual Verification
1.  **Edit Account Dialog**:
    - Open the wallet screen.
    - Click the edit icon on an account.
    - Verify that the "Account Number" field is visible and editable.
    - Change the account number and save.
    - Verify the updated account number is displayed on the card.
2.  **Enrichment Accuracy**:
    - Simulate or trigger an enrichment worker for a transaction linked to an account with a masked or slightly different account number.
    - Verify that the `AccountManager` updates the account number with the one provided in the enrichment data.
    - Use logs in `AccountManager` to confirm the "Upgraded account" message.
