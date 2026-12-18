package eu.edzards.handyapp.feature.notes.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import eu.edzards.handyapp.feature.notes.domain.Folder
import eu.edzards.handyapp.feature.notes.domain.Note
import eu.edzards.handyapp.feature.notes.domain.NoteRepository
import eu.edzards.handyapp.feature.notes.domain.NoteWidget
import eu.edzards.handyapp.feature.notes.domain.WidgetContent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant

private class FakeNoteRepository : NoteRepository {
    val folders = MutableStateFlow<List<Folder>>(emptyList())
    val notes = MutableStateFlow<List<Note>>(emptyList())
    val widgets = MutableStateFlow<Map<String, List<NoteWidget>>>(emptyMap())

    override fun observeFolders(parentId: String?) = folders.map { l -> l.filter { it.parentId == parentId } }
    override fun observeNotes(folderId: String?) = notes.map { l -> l.filter { it.folderId == folderId } }
    override fun observeNote(id: String): Flow<Note?> = notes.map { l -> l.firstOrNull { it.id == id } }
    override fun observeWidgets(noteId: String) = widgets.map { it[noteId].orEmpty() }
    override suspend fun saveFolder(folder: Folder) { folders.value = folders.value.filter { it.id != folder.id } + folder }
    override suspend fun deleteFolder(id: String) { folders.value = folders.value.filter { it.id != id } }
    override suspend fun saveNote(note: Note) { notes.value = notes.value.filter { it.id != note.id } + note }
    override suspend fun deleteNote(id: String) { notes.value = notes.value.filter { it.id != id } }
    override suspend fun saveWidgets(noteId: String, widgets: List<NoteWidget>) {
        this.widgets.value = this.widgets.value + (noteId to widgets)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class NotesViewModelTest {
    private val repo = FakeNoteRepository()

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun browsingCreatesInCurrentFolderAndNavigatesUp() = runTest {
        val vm = NotesViewModel(repo, Clock.systemUTC())
        backgroundScope.launch { vm.state.collect {} }
        vm.createFolder("a")
        vm.openFolder(repo.folders.value.single())
        vm.createNote {}
        assertEquals(repo.folders.value.single().id, repo.notes.value.single().folderId)
        advanceUntilIdle()
        assertEquals(1, vm.state.value.notes.size)
        assertTrue(vm.navigateUp())
        assertFalse(vm.navigateUp())
        advanceUntilIdle()
        assertEquals(0, vm.state.value.notes.size)
    }

    @Test
    fun editorSavesChangesAndKeepsDefaultWidget() = runTest {
        val note = Note(title = "", createdAt = Instant.EPOCH)
        repo.notes.value = listOf(note)
        val vm = NoteEditorViewModel(repo, SavedStateHandle(mapOf("noteId" to note.id)), debounceMillis = 0)
        val widget = vm.state.value.widgets.single()
        vm.setContent(widget.id) { WidgetContent.Text("hi") }
        vm.setTitle("t")
        advanceUntilIdle()
        assertEquals("t", repo.notes.value.single().title)
        assertEquals(WidgetContent.Text("hi"), repo.widgets.value.getValue(note.id).single().content)
        vm.removeWidget(widget.id)
        assertEquals(WidgetContent.Text(), vm.state.value.widgets.single().content)
        vm.addChecklist()
        assertTrue(vm.state.value.widgets.single().content is WidgetContent.Checklist)
    }

    @Test
    fun editorAppliesSuccessiveEditsToLatestContent() = runTest {
        val note = Note(createdAt = Instant.EPOCH)
        repo.notes.value = listOf(note)
        val vm = NoteEditorViewModel(repo, SavedStateHandle(mapOf("noteId" to note.id)), debounceMillis = 0)
        val widget = vm.state.value.widgets.single()
        vm.setContent(widget.id) { WidgetContent.Text((it as WidgetContent.Text).text + "a") }
        vm.setContent(widget.id) { WidgetContent.Text((it as WidgetContent.Text).text + "b") }
        assertEquals(WidgetContent.Text("ab"), vm.state.value.widgets.single().content)
    }

    @Test
    fun editorSavesPendingEditsWhenCleared() = runTest {
        val note = Note(createdAt = Instant.EPOCH)
        repo.notes.value = listOf(note)
        val store = ViewModelStore()
        val vm = ViewModelProvider(
            store,
            viewModelFactory { initializer { NoteEditorViewModel(repo, SavedStateHandle(mapOf("noteId" to note.id)), debounceMillis = 60_000) } },
        )[NoteEditorViewModel::class.java]
        vm.setTitle("pending")
        store.clear()
        withContext(Dispatchers.Default) { withTimeout(5_000) { repo.notes.first { it.single().title == "pending" } } }
    }

    @Test
    fun editorDeleteIsNotUndoneByPendingEdits() = runTest {
        val note = Note(createdAt = Instant.EPOCH)
        repo.notes.value = listOf(note)
        val store = ViewModelStore()
        val vm = ViewModelProvider(
            store,
            viewModelFactory { initializer { NoteEditorViewModel(repo, SavedStateHandle(mapOf("noteId" to note.id)), debounceMillis = 60_000) } },
        )[NoteEditorViewModel::class.java]
        vm.setTitle("pending")
        vm.delete()
        store.clear()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { repo.notes.first { it.isEmpty() } }
            delay(200)
        }
        assertTrue(repo.notes.value.isEmpty())
        assertTrue(repo.widgets.value.isEmpty())
    }
}
