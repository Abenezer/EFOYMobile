# Implementation Plan - Refine Selection UI

Move the selection count and clear action from the `ContextualHeaderBar` to the `TransactionsHeader` (top summary bar).

## Proposed Changes

### [UI Components]

#### [MODIFY] [TransactionsScreen.kt](file:///home/dama/AndroidStudioProjects/Efoy/app/src/main/java/com/truwrk/efoy/ui/screens/TransactionsScreen.kt)

- **`TransactionsHeader`**:
    - Add `selectedCount: Int` and `onClearSelection: () -> Unit` parameters.
    - If `selectedCount > 0`:
        - Display `(${selectedCount}) Selected` instead of the total transaction count.
        - Use `primaryContainer` for the badge background to highlight selection mode.
        - Add a clickable `Close` icon next to the selection text to trigger `onClearSelection`.
- **`TransactionsScreen` (Main Composable)**:
    - Pass `selectedTransactionIds.size` and `onClearSelection` to `TransactionsHeader`.

#### [MODIFY] [ContextualHeaderBar.kt](file:///home/dama/AndroidStudioProjects/Efoy/app/src/main/java/com/truwrk/efoy/ui/screens/ContextualHeaderBar.kt)

- Remove the `isSelectionMode` specific UI elements (selection count text and the `Close` button).
- Keep the summary logic (`In`, `Out`, `Bal`) but the bar will now strictly focus on financial totals.

## Verification Plan

### Manual Verification
- **Selection Mode**:
    - Long-press a transaction. Verify the top header badge changes from the total count to `(1) Selected`.
    - Select more items. Verify the count updates.
    - Click the `X` icon in the top header badge. Verify selection is cleared and it reverts to the total transaction count.
- **Contextual Summary**:
    - Verify that `ContextualHeaderBar` still appears when items are selected or filtered, but only shows the financial sums.
