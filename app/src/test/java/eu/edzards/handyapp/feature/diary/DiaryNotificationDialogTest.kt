package eu.edzards.handyapp.feature.diary

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import eu.edzards.handyapp.feature.diary.ui.DiaryNotificationDialog
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DiaryNotificationDialogTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun ruleLoadedAfterOpeningReplacesDefaults() {
        var enabled by mutableStateOf(false)
        var minute by mutableStateOf(21 * 60)
        var saved: Pair<Boolean, Int>? = null
        rule.setContent { DiaryNotificationDialog(enabled, minute, onSave = { e, m -> saved = e to m }, onDismiss = {}) }
        rule.runOnIdle { enabled = true; minute = 8 * 60 }
        rule.onNodeWithText("Save").performClick()
        rule.runOnIdle { assertEquals(true to 8 * 60, saved) }
    }
}
