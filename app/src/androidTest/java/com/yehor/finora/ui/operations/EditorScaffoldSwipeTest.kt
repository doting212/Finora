package com.yehor.finora.ui.operations

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.yehor.finora.designsystem.gesture.SwipeDirection
import com.yehor.finora.designsystem.gesture.rememberHorizontalSwipeState
import com.yehor.finora.designsystem.theme.PreviewTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** [EditorScaffold]'s kind swipe: on the keypad screen only, never pressing the key it starts on. */
@RunWith(AndroidJUnit4::class)
class EditorScaffoldSwipeTest {

    @get:Rule
    val rule = createComposeRule()

    private val swipes = mutableListOf<SwipeDirection>()
    private var clicks = 0
    private var stage by mutableStateOf(EditorStage.AMOUNT)

    private fun setContent(swipeOn: Boolean = true) {
        rule.setContent {
            PreviewTheme(dark = false) {
                EditorScaffold(
                    stage = stage,
                    onStageChange = { stage = it },
                    topBar = { Box(Modifier.testTag("bar").fillMaxWidth().height(48.dp)) },
                    amount = { Box(Modifier.height(120.dp)) },
                    // As wide as the screen, so a swipe can start and end on the same key.
                    keypad = { Box(Modifier.testTag("key").fillMaxWidth().height(80.dp).clickable { clicks++ }) },
                    shelfScroll = rememberScrollState(),
                    shelfContent = {},
                    shelfFooter = {},
                    kindSwipe = if (swipeOn) {
                        KindSwipe(
                            onSwipe = { swipes += it },
                            hasPrevious = true,
                            hasNext = true,
                            state = rememberHorizontalSwipeState(),
                        )
                    } else {
                        null
                    },
                )
            }
        }
    }

    @Test
    fun swipeLeftOnKeypadIsNext() {
        setContent()
        rule.onRoot().performTouchInput { swipeLeft() }
        assertEquals(listOf(SwipeDirection.NEXT), swipes)
    }

    @Test
    fun swipeRightOnKeypadIsPrevious() {
        setContent()
        rule.onRoot().performTouchInput { swipeRight() }
        assertEquals(listOf(SwipeDirection.PREVIOUS), swipes)
    }

    @Test
    fun swipeOverAKeyDoesNotPressIt() {
        setContent()
        // Starts and ends inside the key: only the claim cancels its click.
        rule.onNodeWithTag("key").performTouchInput { swipe(Offset(width * 0.1f, centerY), Offset(width * 0.6f, centerY)) }
        assertEquals(0, clicks)
        assertEquals(listOf(SwipeDirection.PREVIOUS), swipes)
    }

    @Test
    fun verticalDragDoesNotSwipe() {
        setContent()
        rule.onRoot().performTouchInput { swipeUp() }
        assertTrue(swipes.isEmpty())
    }

    @Test
    fun noSwipeWhileShelfIsUp() {
        setContent()
        stage = EditorStage.DETAILS
        rule.waitForIdle()
        // The top bar band is not covered by the shelf, so only the stage check stops this swipe.
        rule.onNodeWithTag("bar").performTouchInput { swipeLeft() }
        assertTrue(swipes.isEmpty())
    }

    @Test
    fun nullKindSwipeLeavesKeysClickable() {
        setContent(swipeOn = false)
        rule.onNodeWithTag("bar").performTouchInput { swipeLeft() }
        rule.onNodeWithTag("key").performTouchInput { click() }
        assertTrue(swipes.isEmpty())
        assertEquals(1, clicks)
    }
}
