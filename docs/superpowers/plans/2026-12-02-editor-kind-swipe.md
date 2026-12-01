# Editor Kind Swipe Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Swipe left/right on the new-transaction keypad screen to move between Expense, Income and Transfer, with an open calculator surviving every kind switch.

**Architecture:** The tab-swipe gesture moves from `ui/navigation` into `designsystem/gesture` as a generic `Modifier.horizontalSwipe`, used by both the shell and the editor. `EditorScaffold` gains an optional `onSwipe` that it applies to the keypad screen while the stage is AMOUNT. `ScaffoldedEditor` owns one `AmountCalculatorState` and hands it to whichever editor is showing.

**Tech Stack:** Kotlin, Jetpack Compose, JUnit4 (JVM unit tests), Compose UI tests (androidTest).

**Spec:** `docs/superpowers/specs/2026-12-02-editor-kind-swipe-design.md`

## Global Constraints

- Gesture behaviour is unchanged by the move: distance fraction `0.25f`, min fling distance `24.dp`, claim at `> 2 × touchSlop` and `|dx| > 2|dy|`, acts on release only.
- Swipe only on `EditorStage.AMOUNT` of a **new** operation; never on the Details shelf, `EditOverlay` or `RecurringEditScreen`.
- Finger moving left (`SwipeDirection.NEXT`) = Expense → Income → Transfer; no wrap.
- Haptic on a successful switch: `HapticFeedbackType.GestureThresholdActivate` (same as tabs), through `LocalHapticFeedback` (which already respects the system setting via `SystemHaptics`).
- `designsystem` never imports `ui.*` (`DesignSystemBoundaryTest` must stay green).
- Run Gradle as `./gradlew` from the repo root (Git Bash) or `.\gradlew.bat` (PowerShell).

## Review Focus

1. A swipe that starts on a keypad key must not also type that key — pinned in Task 4's `swipeOverAKeyDoesNotPressIt`.
2. A swipe with the Details shelf raised must do nothing — pinned in Task 4's `noSwipeWhileShelfIsUp`.
3. Swiping right on Expense or left on Transfer must do nothing and give no haptic — pinned in Task 2's end-of-row tests; the handler returns early on `null`.
4. A mostly vertical drag on the keypad screen must not switch kind — pinned in Task 4's `verticalDragDoesNotSwipe`.
5. Switching Transfer to the received amount must still start a fresh calculator, and coming back to Expense/Income keeps the sent one — pinned in Task 3's `calculatorKey` tests.

---

### Task 1: Move the swipe gesture into the design system

**Files:**
- Create: `app/src/main/java/com/yehor/finora/designsystem/gesture/HorizontalSwipe.kt`
- Modify: `app/src/main/java/com/yehor/finora/ui/navigation/TabSwipe.kt` (keep only `Tab.neighbour`)
- Modify: `app/src/main/java/com/yehor/finora/ui/navigation/FinoraShell.kt:117` (`tabSwipe` → `horizontalSwipe`), `FinoraNavigator.kt`, `NavTransitions.kt` (imports of `SwipeDirection`)
- Create: `app/src/test/java/com/yehor/finora/designsystem/gesture/HorizontalSwipeTest.kt` (decision cases moved from `TabSwipeTest`)
- Modify: `app/src/test/java/com/yehor/finora/ui/navigation/TabSwipeTest.kt` (keep only the two `neighbour` tests), `FinoraNavigatorTest.kt`, `NavTransitionsTest.kt` (imports)
- Move: `app/src/androidTest/java/com/yehor/finora/ui/navigation/TabSwipeModifierTest.kt` → `app/src/androidTest/java/com/yehor/finora/designsystem/gesture/HorizontalSwipeModifierTest.kt` (rename class, call `horizontalSwipe`)
- Modify: `docs/ui-design-system.md` §2 package map

**Interfaces:**
- Produces (package `com.yehor.finora.designsystem.gesture`):
  - `enum class SwipeDirection { PREVIOUS, NEXT }`
  - `internal const val SWIPE_DISTANCE_FRACTION = 0.25f`, `internal val SWIPE_MIN_FLING_DISTANCE = 24.dp`
  - `internal fun swipeDecision(dx: Float, dy: Float, velocityX: Float, width: Float, minFlingVelocity: Float, minFlingDistance: Float): SwipeDirection?`
  - `fun Modifier.horizontalSwipe(onPrevious: () -> Unit, onNext: () -> Unit, enabled: Boolean): Modifier`
- `ui/navigation` keeps `fun Tab.neighbour(direction: SwipeDirection): Tab?`.

- [ ] **Step 1: Move the decision tests.** Create `HorizontalSwipeTest` in `designsystem/gesture` with the 11 decision tests from `TabSwipeTest` unchanged (same values, same names); leave only `neighbours follow bar order` and `no wrap around at the ends` in `TabSwipeTest`, importing `SwipeDirection` from the new package.
- [ ] **Step 2: Run to see it fail.** `./gradlew :app:testDebugUnitTest --tests "com.yehor.finora.designsystem.gesture.HorizontalSwipeTest"` → compile error, `swipeDecision` unresolved.
- [ ] **Step 3: Move the code.** Cut `SwipeDirection`, the constants, `swipeDecision` and the modifier (renamed `horizontalSwipe`, KDoc reworded from "tab swipe" to "horizontal swipe") into `HorizontalSwipe.kt`. Fix imports in shell/navigator/transitions and their tests. Move and rename the androidTest file. In `docs/ui-design-system.md` add the row `| \`gesture/\` | \`HorizontalSwipe.kt\`: \`Modifier.horizontalSwipe\`, \`SwipeDirection\`, pure \`swipeDecision\` | the shared left/right swipe (tabs, editor kinds); a modifier, so no catalog entry |` after `motion/`, and in the `component/navigation/` row replace "and `tabSwipe` in `ui/navigation/TabSwipe.kt`" with "(tab order for the swipe: `Tab.neighbour` in `ui/navigation/TabSwipe.kt`)".
- [ ] **Step 4: Run unit tests.** `./gradlew :app:testDebugUnitTest --tests "com.yehor.finora.designsystem.*" --tests "com.yehor.finora.ui.navigation.*"` → all PASS (includes `DesignSystemBoundaryTest`). Also `./gradlew :app:compileDebugAndroidTestKotlin` → BUILD SUCCESSFUL.
- [ ] **Step 5: Commit.** `git add -A app/src docs/ui-design-system.md && git commit -m "Move the tab swipe gesture into the design system as horizontalSwipe"`

### Task 2: Kind order for the swipe

**Files:**
- Modify: `app/src/main/java/com/yehor/finora/ui/operations/EditorMode.kt`
- Test: `app/src/test/java/com/yehor/finora/ui/operations/EditorModeTest.kt`

**Interfaces:**
- Consumes: `SwipeDirection` (Task 1).
- Produces: `fun EditorMode.neighbour(direction: SwipeDirection): EditorMode?` — one step in enum order, `null` at either end.

- [ ] **Step 1: Write the failing tests** in `EditorModeTest`:
  - `swipeNextFollowsPillOrder`: `EXPENSE.neighbour(NEXT) == INCOME`, `INCOME.neighbour(NEXT) == TRANSFER`, `TRANSFER.neighbour(PREVIOUS) == INCOME`, `INCOME.neighbour(PREVIOUS) == EXPENSE`.
  - `noSwipePastExpense`: `assertNull(EXPENSE.neighbour(PREVIOUS))`.
  - `noSwipePastTransfer`: `assertNull(TRANSFER.neighbour(NEXT))`.
- [ ] **Step 2: Run to see it fail.** `./gradlew :app:testDebugUnitTest --tests "com.yehor.finora.ui.operations.EditorModeTest"` → unresolved `neighbour`.
- [ ] **Step 3: Implement** `EditorMode.neighbour` in `EditorMode.kt`, same shape as `Tab.neighbour` (`entries.getOrNull(ordinal ± 1)`).
- [ ] **Step 4: Run tests** (same command) → PASS.
- [ ] **Step 5: Commit.** `git commit -am "Add EditorMode.neighbour for swiping between kinds"`

### Task 3: One calculator shared across kinds

**Files:**
- Modify: `app/src/main/java/com/yehor/finora/ui/operations/AmountCalculatorState.kt` (add `calculatorKey`)
- Modify: `app/src/main/java/com/yehor/finora/ui/operations/TransactionEditScreen.kt` (`ScaffoldedEditor`, `ExpenseIncomeEditor`, preview at ~350)
- Modify: `app/src/main/java/com/yehor/finora/ui/operations/TransferForm.kt` (`TransferEditor`, preview at ~372)
- Test: `app/src/test/java/com/yehor/finora/ui/operations/AmountCalculatorStateTest.kt`

**Interfaces:**
- Produces:
  - `internal fun calculatorKey(isTransfer: Boolean, target: TransferTarget): TransferTarget` — `TransferTarget.SENT` unless `isTransfer && target == RECEIVED`.
  - `ExpenseIncomeEditor(..., calculator: AmountCalculatorState, ...)` and `TransferEditor(..., calculator: AmountCalculatorState, ...)` — new required parameter placed right after `actions`; both drop their own `rememberAmountCalculator`.

- [ ] **Step 1: Write the failing tests** in `AmountCalculatorStateTest`:
  - `expenseAndIncomeShareTheSentCalculator`: `calculatorKey(false, SENT) == SENT` and `calculatorKey(false, RECEIVED) == SENT` (a stale target from an earlier transfer visit must not split it).
  - `transferSentSharesWithExpenseIncome`: `calculatorKey(true, SENT) == SENT`.
  - `transferReceivedGetsItsOwn`: `calculatorKey(true, RECEIVED) == RECEIVED`.
- [ ] **Step 2: Run to see it fail.** `./gradlew :app:testDebugUnitTest --tests "com.yehor.finora.ui.operations.AmountCalculatorStateTest"` → unresolved `calculatorKey`.
- [ ] **Step 3: Implement.** Add `calculatorKey`. In `ScaffoldedEditor` create `val calculator = rememberAmountCalculator(calculatorKey(controller.isTransfer, controller.transferTarget))` above the `if (controller.isTransfer)` and pass it to both editors. Previews pass `AmountCalculatorState.initial()`. Update `ScaffoldedEditor`'s KDoc to say it owns the calculator so it survives a kind switch.
- [ ] **Step 4: Run tests.** `./gradlew :app:testDebugUnitTest --tests "com.yehor.finora.ui.operations.*"` → PASS.
- [ ] **Step 5: Commit.** `git commit -am "Share one keypad calculator across Expense, Income and Transfer"`

### Task 4: Swipe on the keypad screen

**Files:**
- Modify: `app/src/main/java/com/yehor/finora/ui/operations/EditorShelf.kt` (`EditorScaffold`)
- Modify: `app/src/main/java/com/yehor/finora/ui/operations/TransactionEditScreen.kt` (`ScaffoldedEditor`, `ExpenseIncomeEditor`), `TransferForm.kt` (`TransferEditor`) — thread `onSwipe` through
- Test: `app/src/androidTest/java/com/yehor/finora/ui/operations/EditorScaffoldSwipeTest.kt` (new)

**Interfaces:**
- Consumes: `Modifier.horizontalSwipe`, `SwipeDirection` (Task 1); `EditorMode.neighbour` (Task 2).
- Produces: `EditorScaffold(..., onSwipe: ((SwipeDirection) -> Unit)? = null)`; `ExpenseIncomeEditor` / `TransferEditor` gain the same optional parameter and pass it through. `null` = swipe off.

- [ ] **Step 1: Write the failing instrumented test** `EditorScaffoldSwipeTest`: set `EditorScaffold` inside `PreviewTheme(dark = false)` with a `topBar` of empty `Box`, an `amount` slot of a tagged `Box(height 120.dp)`, a `keypad` slot holding a `Box(Modifier.testTag("key").size(80.dp).clickable { clicks++ })`, empty shelf slots, a `mutableStateOf` stage and `onSwipe = { swipes += it }` (list). Tests:
  - `swipeLeftOnKeypadIsNext`: `onRoot().performTouchInput { swipeLeft() }` → `swipes == listOf(NEXT)`.
  - `swipeRightOnKeypadIsPrevious` → `listOf(PREVIOUS)`.
  - `swipeOverAKeyDoesNotPressIt`: `onNodeWithTag("key").performTouchInput { swipe(centerLeft + Offset(10f, 0f), centerRight + Offset(400f, 0f)) }` → `clicks == 0`, `swipes == listOf(PREVIOUS)`.
  - `verticalDragDoesNotSwipe`: `swipeUp()` → `swipes` empty.
  - `noSwipeWhileShelfIsUp`: stage = `DETAILS`, `rule.waitForIdle()`, `swipeLeft()` on root → `swipes` empty.
  - `nullOnSwipeIsOff`: content set with `onSwipe = null`, `swipeLeft()` → no crash, stage unchanged.
- [ ] **Step 2: Run to see it fail.** `./gradlew :app:compileDebugAndroidTestKotlin` → unresolved parameter `onSwipe`.
- [ ] **Step 3: Implement.** In `EditorScaffold`, pass `Modifier.horizontalSwipe(onPrevious = { onSwipe?.invoke(PREVIOUS) }, onNext = { onSwipe?.invoke(NEXT) }, enabled = onSwipe != null && stage == EditorStage.AMOUNT)` as `KeypadScreen`'s `modifier`. Thread `onSwipe` through both editors. In `ScaffoldedEditor`, when `!isEdit`, build the handler: `controller.mode.neighbour(direction) ?: return`, `controller.changeMode(it)`, then `haptics.performHapticFeedback(HapticFeedbackType.GestureThresholdActivate)` with `haptics = LocalHapticFeedback.current`; when `isEdit`, pass `null`. Note in `EditorScaffold`'s KDoc: "a left/right swipe on the keypad screen calls [onSwipe] (stage AMOUNT only)".
- [ ] **Step 4: Run tests.** With a device or emulator connected: `./gradlew :app:connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=com.yehor.finora.ui.operations.EditorScaffoldSwipeTest"` → 6 PASS. Without one: `./gradlew :app:compileDebugAndroidTestKotlin :app:testDebugUnitTest` → BUILD SUCCESSFUL, and report that the instrumented tests were not run.
- [ ] **Step 5: Commit.** `git commit -am "Swipe between Expense, Income and Transfer on the editor keypad"`

### Task 5: Whole-app check

- [ ] **Step 1:** `./gradlew :app:testDebugUnitTest :app:lintDebug` → BUILD SUCCESSFUL.
- [ ] **Step 2 (device, if available):** on a new transaction: swipe through all three kinds and back; type `12+` in the calculator, swipe Expense → Transfer → Income, the calculator stays open showing `12+`; raise the shelf and swipe — nothing changes; open an existing transaction — swiping on its keypad does nothing; main-tab swipe still works. Report anything not checked.
