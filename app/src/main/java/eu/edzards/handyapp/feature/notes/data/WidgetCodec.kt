package eu.edzards.handyapp.feature.notes.data

import eu.edzards.handyapp.feature.notes.domain.WidgetContent
import kotlinx.serialization.json.Json

object WidgetCodec {
    private const val TEXT = "text"
    private const val CHECKLIST = "checklist"

    private val json = Json { ignoreUnknownKeys = true }

    /** Returns (type, payload). Type keys are persisted: never rename one. */
    fun encode(content: WidgetContent): Pair<String, String> = when (content) {
        is WidgetContent.Text -> TEXT to json.encodeToString(content)
        is WidgetContent.Checklist -> CHECKLIST to json.encodeToString(content)
        is WidgetContent.Unknown -> content.type to content.payload
    }

    fun decode(type: String, payload: String): WidgetContent = try {
        when (type) {
            TEXT -> json.decodeFromString<WidgetContent.Text>(payload)
            CHECKLIST -> json.decodeFromString<WidgetContent.Checklist>(payload)
            else -> WidgetContent.Unknown(type, payload)
        }
    } catch (_: IllegalArgumentException) {
        WidgetContent.Unknown(type, payload)
    }
}
