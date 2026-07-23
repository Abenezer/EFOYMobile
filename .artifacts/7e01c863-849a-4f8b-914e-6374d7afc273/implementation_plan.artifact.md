# Implementation Plan - Transaction Detail Header and New Categories

This plan involves updating the transaction edit bottom sheet to show transaction details instead of a generic title and adding more categories for classification.

## Proposed Changes

### UI Components

#### [MODIFY] [TransactionsScreen.kt](file:///home/dama/AndroidStudioProjects/Efoy/app/src/main/java/com/truwrk/efoy/ui/screens/TransactionsScreen.kt)

1.  **Update `CategoryChips`**:
    *   Add "🏥 Medical" and "🎬 Entertainment" to the expense (OUT) categories.
    *   Add "💼 Salary" and "🤝 Loan" to the income (IN) categories.
    *   Modify layout to support two rows (using `ContextualFlowRow` or similar).
2.  **Update `TransactionEditBottomSheet`**:
    *   Remove the "Edit Transaction" title text.
    *   Add a summary section at the top showing:
        *   Transaction amount and direction (e.g., "Sent 500 ETB").
        *   Date, Fee (if applicable), and Reason (if available)

## Verification Plan

### Manual Verification
*   Open the transaction edit panel (bottom sheet) by clicking on a transaction.
*   Verify that "Edit Transaction" title is gone and replaced by transaction details.
*   Verify that details (Amount, Date, Fee, Reason) are correctly displayed.
*   Verify that the new categories are available in the horizontal chips list for both income and expense transactions.
