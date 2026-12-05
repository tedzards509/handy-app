package eu.edzards.handyapp.core.ui

import android.content.Context
import android.provider.Settings
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalTime

@RunWith(AndroidJUnit4::class)
class DateFormatsTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun timePickerButtonFollowsThe24HourSetting() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        Settings.System.putString(context.contentResolver, Settings.System.TIME_12_24, "24")
        rule.setContent { TimePickerButton(LocalTime.of(13, 5), {}) }
        rule.onNodeWithText("13:05").assertExists()
    }
}
