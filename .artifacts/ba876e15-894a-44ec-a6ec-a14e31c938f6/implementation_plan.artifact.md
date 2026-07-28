# Robust Transfer Detection via Owner Name

This plan enhances the inter-account transfer detection to match transactions based on the `ownerName` of your accounts, which is useful when banks use your full legal name as the counterparty.

## Proposed Changes

### Logic Layer

#### [MODIFY] [AccountManager.kt](file:///home/dama/AndroidStudioProjects/Efoy/app/src/main/java/com/truwrk/efoy/data/AccountManager.kt)
- **Enhanced Name Matching**: Update `detectInterAccountTransaction` to extract the counterparty name from `payerName` (for IN) or `receiverName` (for OUT).
- **Secondary Search**: If identifier and normalized bank name matching both fail, attempt to find an account whose `ownerName` matches this extracted name.
- **Self-Linking Prevention**: Filter out the current account from the search pool to ensure a transaction isn't linked to itself.

## Verification Plan

### Automated Tests
- **Unit Test**: Update [AccountManagerUnitTest.kt](file:///home/dama/AndroidStudioProjects/Efoy/app/src/test/java/com/truwrk/efoy/data/AccountManagerUnitTest.kt) with a "Legal Name Match" test case:
    - Account A has `ownerName = "Abenezer Meseret Wondimu"`.
    - Transaction in Account B has `receiverName = "Abenezer Meseret Wondimu"`.
    - Verify they are linked as an internal transfer.

### Manual Verification
- Simulate the provided Awash and Telebirr messages and verify they are correctly linked using the "Abenezer..." name.
