package com.gusgol.homing.feature.listings

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import com.gusgol.homing.core.domain.DataError
import com.gusgol.homing.core.domain.FieldError
import com.gusgol.homing.core.domain.auth.alice
import com.gusgol.homing.core.domain.listing.Extraction
import com.gusgol.homing.core.domain.listing.ExtractionStatus
import com.gusgol.homing.core.domain.listing.FactField
import com.gusgol.homing.core.domain.listing.FakeListingRepository
import com.gusgol.homing.core.domain.listing.ListingFacts
import com.gusgol.homing.core.domain.listing.ListingType
import com.gusgol.homing.core.domain.listing.Money
import com.gusgol.homing.core.domain.listing.listing
import com.gusgol.homing.core.domain.search.FakeSearchRepository
import com.gusgol.homing.core.domain.search.search
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class ListingsViewModelsTest {
    private lateinit var dispatcher: TestDispatcher
    private val searches = FakeSearchRepository()
    private val listings = FakeListingRepository()

    @BeforeTest
    fun setUp() {
        dispatcher = StandardTestDispatcher()
        Dispatchers.setMain(dispatcher)
    }

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun captureInsideASearchSavesTheLinkFoundInText() =
        runTest(dispatcher) {
            val vm = CaptureViewModel(alice, "s1", "Veja https://imoveis.example.test/a/1 !", searches, listings)
            vm.submit()
            advanceUntilIdle()
            assertEquals(
                listOf("s1" to "https://imoveis.example.test/a/1"),
                listings.captured.map {
                    it.first to
                        it.second.url
                },
            )
            assertEquals(
                "s1",
                vm.state.value.saved
                    ?.searchId,
            )
        }

    @Test
    fun captureRejectsAnUnsupportedLinkWithoutSaving() =
        runTest(dispatcher) {
            val vm = CaptureViewModel(alice, "s1", "http://192.168.0.1/admin", searches, listings)
            vm.submit()
            advanceUntilIdle()
            assertEquals(FieldError.UnsupportedUrl, vm.state.value.linkError)
            assertTrue(listings.captured.isEmpty())
        }

    @Test
    fun sharedCaptureAsksForASearchWhenThereAreSeveral() =
        runTest(dispatcher) {
            searches.seed(search("s1", "alice"), search("s2", "alice"))
            val vm = CaptureViewModel(alice, null, "https://example.test/x", searches, listings)
            vm.searches.launchIn(backgroundScope)
            advanceUntilIdle()
            vm.submit()
            assertEquals(FieldError.Required, vm.state.value.searchError)

            vm.select("s2")
            vm.submit()
            advanceUntilIdle()
            assertEquals(
                "s2",
                vm.state.value.saved
                    ?.searchId,
            )
        }

    @Test
    fun sharedCaptureUsesTheOnlySearch() =
        runTest(dispatcher) {
            searches.seed(search("only", "alice"), search("other", "bob"))
            val vm = CaptureViewModel(alice, null, "https://example.test/x", searches, listings)
            vm.searches.launchIn(backgroundScope)
            advanceUntilIdle()
            vm.submit()
            advanceUntilIdle()
            assertEquals(
                "only",
                vm.state.value.saved
                    ?.searchId,
            )
        }

    @Test
    fun captureFailureKeepsTheFormAndReportsTheError() =
        runTest(dispatcher) {
            listings.writeError = DataError.PermissionDenied
            val vm = CaptureViewModel(alice, "s1", "https://example.test/x", searches, listings)
            vm.submit()
            advanceUntilIdle()
            assertEquals(DataError.PermissionDenied, vm.state.value.error)
            assertNull(vm.state.value.saved)
            assertEquals("https://example.test/x", vm.link.text.toString())
        }

    @Test
    fun reviewFillsExtractedFactsButNeverOverwritesTyping() =
        runTest(dispatcher) {
            listings.seed(listing("l1"))
            val vm = ListingReviewViewModel("s1", "l1", listings)
            vm.listing.launchIn(backgroundScope)
            advanceUntilIdle()

            vm.fields.getValue(ReviewField.Title).setTextAndPlaceCursorAtEnd("Meu título")
            vm.onEdited(ReviewField.Title)
            listings.update("l1") {
                it.copy(
                    facts = ListingFacts(title = "Título extraído", price = Money(125_000_000), areaM2 = 112.5),
                    extraction = it.extraction.copy(status = ExtractionStatus.Done),
                )
            }
            advanceUntilIdle()

            assertEquals(
                "Meu título",
                vm.fields
                    .getValue(ReviewField.Title)
                    .text
                    .toString(),
            )
            assertEquals(
                "1.250.000",
                vm.fields
                    .getValue(ReviewField.Price)
                    .text
                    .toString(),
            )
            assertEquals(
                "112,5",
                vm.fields
                    .getValue(ReviewField.Area)
                    .text
                    .toString(),
            )
        }

    @Test
    fun reviewSavesParsedFactsAndMarksTouchedFieldsAsEdited() =
        runTest(dispatcher) {
            listings.seed(
                listing("l1", facts = ListingFacts(title = "Apto", bedrooms = 2), edited = setOf(FactField.City)),
            )
            val vm = ListingReviewViewModel("s1", "l1", listings)
            vm.listing.launchIn(backgroundScope)
            advanceUntilIdle()

            vm.fields.getValue(ReviewField.Price).setTextAndPlaceCursorAtEnd("R$ 850.000")
            vm.onEdited(ReviewField.Price)
            vm.setListingType(ListingType.Sale)
            vm.save()
            advanceUntilIdle()

            assertTrue(vm.state.value.saved)
            assertEquals(setOf(FactField.City, FactField.Price, FactField.ListingType), listings.savedEdits.single())
            val saved = (vm.listing.value as com.gusgol.homing.ui.LoadState.Ready).value!!.facts
            assertEquals(Money(85_000_000), saved.price)
            assertEquals(2, saved.bedrooms)
            assertEquals("Apto", saved.title)
        }

    @Test
    fun reviewRejectsInvalidNumbersWithoutSaving() =
        runTest(dispatcher) {
            listings.seed(listing("l1"))
            val vm = ListingReviewViewModel("s1", "l1", listings)
            vm.listing.launchIn(backgroundScope)
            advanceUntilIdle()

            vm.fields.getValue(ReviewField.Area).setTextAndPlaceCursorAtEnd("muito")
            vm.fields.getValue(ReviewField.Bedrooms).setTextAndPlaceCursorAtEnd("300")
            vm.save()
            advanceUntilIdle()

            assertEquals(
                mapOf(ReviewField.Area to FieldError.InvalidNumber, ReviewField.Bedrooms to FieldError.InvalidNumber),
                vm.state.value.errors,
            )
            assertTrue(listings.savedEdits.isEmpty())
        }

    @Test
    fun retryAsksForAnotherAttempt() =
        runTest(dispatcher) {
            listings.seed(listing("l1", extraction = Extraction(ExtractionStatus.Failed, 1, null, null)))
            val vm = ListingReviewViewModel("s1", "l1", listings)
            vm.listing.launchIn(backgroundScope)
            advanceUntilIdle()
            vm.retryExtraction()
            advanceUntilIdle()
            assertEquals(1, listings.retries)
            val listing = (vm.listing.value as com.gusgol.homing.ui.LoadState.Ready).value!!
            assertEquals(2, listing.extraction.attempt)
        }
}
