package com.gusgol.homing.feature.searches

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import com.gusgol.homing.core.domain.DataError
import com.gusgol.homing.core.domain.FieldError
import com.gusgol.homing.core.domain.auth.alice
import com.gusgol.homing.core.domain.listing.FakeListingRepository
import com.gusgol.homing.core.domain.search.FakeSearchRepository
import com.gusgol.homing.core.domain.search.search
import com.gusgol.homing.ui.LoadState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class SearchesViewModelsTest {
    private lateinit var dispatcher: TestDispatcher
    private val repository = FakeSearchRepository()

    @BeforeTest
    fun setUp() {
        dispatcher = StandardTestDispatcher()
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.observe(flow: kotlinx.coroutines.flow.Flow<*>) = flow.launchIn(backgroundScope)

    @Test
    fun listsOnlyTheUsersSearchesNewestFirst() =
        runTest(dispatcher) {
            repository.seed(
                search("old", "alice", updatedAt = Instant.fromEpochSeconds(1)),
                search("new", "bob", "alice", updatedAt = Instant.fromEpochSeconds(2)),
                search("other", "carol"),
            )
            val vm = SearchesViewModel(alice, repository)
            observe(vm.state)
            advanceUntilIdle()

            val ready = assertIs<LoadState.Ready<List<com.gusgol.homing.core.domain.search.Search>>>(vm.state.value)
            assertEquals(listOf("new", "old"), ready.value.map { it.id })
        }

    @Test
    fun aFailedLoadCanBeRetried() =
        runTest(dispatcher) {
            repository.readError = DataError.Offline
            val vm = SearchesViewModel(alice, repository)
            observe(vm.state)
            advanceUntilIdle()
            assertEquals(LoadState.Failed(DataError.Offline), vm.state.value)

            repository.readError = null
            vm.retry()
            advanceUntilIdle()
            assertIs<LoadState.Ready<*>>(vm.state.value)
        }

    @Test
    fun createValidatesThenSavesAndReportsTheNewId() =
        runTest(dispatcher) {
            val vm = SearchEditorViewModel(alice, repository, searchId = null)
            vm.submit()
            advanceUntilIdle()
            assertEquals(FieldError.Required, vm.state.value.nameError)
            assertTrue(repository.writes.isEmpty())

            vm.name.setTextAndPlaceCursorAtEnd("  Next apartment ")
            vm.onNameEdited()
            assertNull(vm.state.value.nameError)
            vm.submit()
            advanceUntilIdle()

            assertEquals(listOf("create:Next apartment"), repository.writes)
            assertEquals("s1", vm.state.value.savedSearchId)
            assertTrue(vm.state.value.isNew)
        }

    @Test
    fun editLoadsStoredValuesAndSavesChanges() =
        runTest(dispatcher) {
            repository.seed(search("s9", "alice", name = "Old name"))
            val vm = SearchEditorViewModel(alice, repository, searchId = "s9")
            advanceUntilIdle()
            assertEquals("Old name", vm.name.text.toString())

            vm.name.setTextAndPlaceCursorAtEnd("New name")
            vm.description.setTextAndPlaceCursorAtEnd("Near the park")
            vm.submit()
            advanceUntilIdle()

            assertEquals("s9", vm.state.value.savedSearchId)
            assertEquals(listOf("update:s9:New name"), repository.writes)
        }

    @Test
    fun aFailedSaveKeepsTheFormAndShowsTheError() =
        runTest(dispatcher) {
            repository.writeError = DataError.PermissionDenied
            val vm = SearchEditorViewModel(alice, repository, searchId = null)
            vm.name.setTextAndPlaceCursorAtEnd("Beach house")
            vm.submit()
            advanceUntilIdle()

            assertEquals(DataError.PermissionDenied, vm.state.value.error)
            assertNull(vm.state.value.savedSearchId)
            assertEquals("Beach house", vm.name.text.toString())
        }

    @Test
    fun editingASearchThatIsGoneShowsMissing() =
        runTest(dispatcher) {
            val vm = SearchEditorViewModel(alice, repository, searchId = "gone")
            advanceUntilIdle()
            assertTrue(vm.state.value.missing)
        }

    @Test
    fun workspaceReportsAMissingSearchAsNull() =
        runTest(dispatcher) {
            val vm = SearchWorkspaceViewModel("gone", repository, FakeListingRepository())
            observe(vm.state)
            advanceUntilIdle()
            assertEquals(LoadState.Ready(null), vm.state.value)
        }
}
