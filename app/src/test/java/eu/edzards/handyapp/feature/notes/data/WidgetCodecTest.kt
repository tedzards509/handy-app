package eu.edzards.handyapp.feature.notes.data

import eu.edzards.handyapp.feature.notes.domain.ChecklistItem
import eu.edzards.handyapp.feature.notes.domain.WidgetContent
import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetCodecTest {
    @Test
    fun roundTripsKnownTypes() {
        listOf(
            WidgetContent.Text("hello"),
            WidgetContent.Checklist(listOf(ChecklistItem(text = "milk"), ChecklistItem(text = "eggs", checked = true))),
        ).forEach { content ->
            val (type, payload) = WidgetCodec.encode(content)
            assertEquals(content, WidgetCodec.decode(type, payload))
        }
    }

    @Test
    fun unknownOrCorruptWidgetsArePreserved() {
        val future = WidgetCodec.decode("gps_track", """{"points":[]}""")
        assertEquals(WidgetContent.Unknown("gps_track", """{"points":[]}"""), future)
        assertEquals("gps_track" to """{"points":[]}""", WidgetCodec.encode(future))
        assertEquals(WidgetContent.Unknown("text", "not json"), WidgetCodec.decode("text", "not json"))
    }
}
