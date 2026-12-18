package eu.edzards.handyapp.feature.notes.ui

import androidx.compose.runtime.snapshots.Snapshot
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import eu.edzards.handyapp.feature.notes.domain.Folder
import eu.edzards.handyapp.feature.notes.domain.Note
import eu.edzards.handyapp.feature.notes.domain.NoteRepository
import eu.edzards.handyapp.feature.notes.domain.NoteSummary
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

    override fun observeFolders(parentId: String?) = folders.map { l -> l.filter { it.parentId == parentId } }
    override fun observeNotes(folderId: String?) = notes.map { l ->
        l.filter { it.folderId == folderId }.map { NoteSummary(it.id, it.folderId, it.body, "") }
    }
    override fun observeNote(id: String): Flow<Note?> = notes.map { l -> l.firstOrNull { it.id == id } }
    override suspend fun saveFolder(folder: Folder) { folders.value = folders.value.filter { it.id != folder.id } + folder }
    override suspend fun deleteFolder(id: String) { folders.value = folders.value.filter { it.id != id } }
    override suspend fun createNote(note: Note) { notes.value = notes.value + note }
    override suspend fun saveBody(id: String, body: String) { notes.value = notes.value.map { if (it.id == id) it.copy(body = body) else it } }
    override suspend fun moveNote(id: String, folderId: String?) { notes.value = notes.value.map { if (it.id == id) it.copy(folderId = folderId) else it } }
    override suspend fun deleteNote(id: String) { notes.value = notes.value.filter { it.id != id } }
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

    private fun editor(note: Note, debounceMillis: Long, store: ViewModelStore = ViewModelStore()) = ViewModelProvider(
        store,
        viewModelFactory { initializer { NoteEditorViewModel(repo, SavedStateHandle(mapOf("noteId" to note.id)), debounceMillis) } },
    )[NoteEditorViewModel::class.java]

    @Test
    fun editorSavesTypedText() = runTest {
        val note = Note(body = "a", createdAt = Instant.EPOCH)
        repo.notes.value = listOf(note)
        val vm = editor(note, debounceMillis = 0)
        val loaded = vm.note.value!!
        assertFalse(loaded.startEditing)
        loaded.state.edit { append("b") }
        Snapshot.sendApplyNotifications()
        advanceUntilIdle()
        assertEquals("ab", repo.notes.value.single().body)
    }

    @Test
    fun editorSavesPendingTextWhenCleared() = runTest {
        val note = Note(createdAt = Instant.EPOCH)
        repo.notes.value = listOf(note)
        val store = ViewModelStore()
        val vm = editor(note, debounceMillis = 60_000, store)
        assertTrue(vm.note.value!!.startEditing)
        vm.note.value!!.state.edit { append("pending") }
        store.clear()
        withContext(Dispatchers.Default) { withTimeout(5_000) { repo.notes.first { it.single().body == "pending" } } }
    }

    @Test
    fun editorDeletesBlankNoteWhenCleared() = runTest {
        val note = Note(body = "x", createdAt = Instant.EPOCH)
        repo.notes.value = listOf(note)
        val store = ViewModelStore()
        val vm = editor(note, debounceMillis = 60_000, store)
        vm.note.value!!.state.edit { replace(0, length, "  \n") }
        store.clear()
        withContext(Dispatchers.Default) { withTimeout(5_000) { repo.notes.first { it.isEmpty() } } }
    }

    @Test
    fun editorDeleteIsNotUndoneByPendingEdits() = runTest {
        val note = Note(createdAt = Instant.EPOCH)
        repo.notes.value = listOf(note)
        val store = ViewModelStore()
        val vm = editor(note, debounceMillis = 60_000, store)
        vm.note.value!!.state.edit { append("pending") }
        vm.delete()
        store.clear()
        withContext(Dispatchers.Default) {
            withTimeout(5_000) { repo.notes.first { it.isEmpty() } }
            delay(200)
        }
        assertTrue(repo.notes.value.isEmpty())
    }
}
