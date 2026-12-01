# Swipe between Expense / Income / Transfer in the new-transaction editor

Size: small change.

## Intent

The main tabs can be switched with a horizontal swipe. The new-transaction editor should work the same way:
a swipe on the keypad screen moves between Expense, Income and Transfer, so the kind can be changed without
reaching for the pill at the top. An open calculator must survive the switch.

## Goals

- On the keypad screen ([EditorStage.AMOUNT]) of a **new** operation, a finger moving left goes
  Expense → Income → Transfer, a finger moving right goes back. No wrap at either end.
- Same gesture rules as the tab swipe (quarter-width or fling, horizontal-dominant, acts on release, a drag
  claimed past 2× touch slop cancels a key press underneath).
- A swipe does exactly what a pill tap does: `EditorController.changeMode` (values carry over), the pill
  indicator moves, plus the tab-swipe haptic (`GestureThresholdActivate`) when the kind actually changed.
- An open calculator stays open with the same expression, caret and "amount before" across **every** kind
  switch, by swipe or by pill tap (today it resets on any switch to or from Transfer).

## Non-goals

- No swipe on the Details shelf (its chip rows scroll horizontally; an accidental kind change mid-form is worse
  than reaching for the pill).
- No swipe when editing an existing operation (kind is locked there).
- No pager / finger-following animation; the content switches on release like the pill does today.

## Approaches (calculator)

1. **One shared calculator, hoisted to `ScaffoldedEditor`** — *chosen.* One `AmountCalculatorState` is created
   above the Expense/Income vs Transfer branch and passed into both editors. Expense, Income and Transfer's
   *sent* amount share it. Small change, nothing to copy, nothing to drift.
2. Copy on switch — each editor keeps its own calculator and `changeMode` copies the fields across. More code
   untouched, but a copy step that must track every calculator field.
3. Pager of three pages following the finger — big rework (Transfer's screen is built differently) and would
   not match the tabs, which switch on release.

## Design

### Shared swipe gesture (DRY move)

`Modifier.tabSwipe` is already generic (`onPrevious`, `onNext`, `enabled`) but lives in `ui/navigation`, and
`ui/operations` should not depend on navigation for a gesture. Move the gesture into the design system:

- New `designsystem/gesture/HorizontalSwipe.kt`: `SwipeDirection`, `swipeDecision(...)`, the distance/fling
  constants (renamed from `TAB_SWIPE_*` to `SWIPE_*`) and `Modifier.horizontalSwipe(onPrevious, onNext, enabled)`
  (the current `tabSwipe` body, unchanged in behaviour).
- `ui/navigation/TabSwipe.kt` keeps only `Tab.neighbour(direction)`; `FinoraShell`, `FinoraNavigator`,
  `NavTransitions` import from the new place.
- Tests move with it: `TabSwipeTest` (pure decision) → `designsystem/gesture/HorizontalSwipeTest`; the
  `Tab.neighbour` cases stay in navigation. `TabSwipeModifierTest` → `HorizontalSwipeModifierTest`.
- `docs/ui-design-system.md` package map gets a `gesture/` row; the `component/navigation/` row drops the
  `tabSwipe` mention. It is a modifier, not a visual component, so no catalog entry (same as `pressScale`).

### Editor

- `EditorMode.neighbour(direction)` (no wrap), next to `EditorMode`.
- `KeypadScreen`'s root (in `EditorScaffold`) gets `horizontalSwipe(enabled = stage == AMOUNT && swipe allowed)`.
  `EditorScaffold` takes an optional `onSwipe: ((SwipeDirection) -> Unit)?`; null means off (edit mode,
  `RecurringEditScreen`, `EditOverlay`).
- `ScaffoldedEditor` passes `onSwipe` only when `!isEdit`: neighbour → `controller.changeMode` → haptic.

### Calculator

- `ScaffoldedEditor` creates the calculator:
  `rememberAmountCalculator(if (controller.isTransfer) controller.transferTarget else TransferTarget.SENT)`,
  so the key is SENT for Expense, Income and Transfer-sent, and changes only when Transfer moves to RECEIVED
  (fresh calculator there, as today).
- `ExpenseIncomeEditor` and `TransferEditor` take `calculator: AmountCalculatorState` as a parameter instead of
  remembering their own. Previews pass `AmountCalculatorState.initial()`.
- `changeMode` already prefills the amount from the other tab; the calculator expression is unchanged, so the
  amount shown and the expression stay consistent. An expression in error carries over in error (CTA stays
  disabled; Next or `=` behaves as today).

## Left to the builder

- Exact placement of `horizontalSwipe` so the top bar's pill and ✕ stay tappable (applying it to the keypad
  screen root is fine: children's taps still win unless the drag is claimed).
- Test names and the split of instrumented vs JVM tests.
