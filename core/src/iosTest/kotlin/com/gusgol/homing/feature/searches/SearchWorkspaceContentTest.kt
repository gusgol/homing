package com.gusgol.homing.feature.searches

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import com.gusgol.homing.core.designsystem.theme.HomingTheme
import com.gusgol.homing.core.domain.DataError
import com.gusgol.homing.core.domain.listing.Extraction
import com.gusgol.homing.core.domain.listing.ExtractionStatus
import com.gusgol.homing.core.domain.listing.ListingFacts
import com.gusgol.homing.core.domain.listing.ListingFeed
import com.gusgol.homing.core.domain.listing.Money
import com.gusgol.homing.core.domain.listing.listing
import com.gusgol.homing.core.domain.search.search
import com.gusgol.homing.resources.Res
import com.gusgol.homing.resources.common_retry
import com.gusgol.homing.resources.listing_untitled
import com.gusgol.homing.resources.search_add_listing
import com.gusgol.homing.resources.search_empty_title
import com.gusgol.homing.resources.search_listings_error
import com.gusgol.homing.resources.search_offline
import com.gusgol.homing.ui.LoadState
import org.jetbrains.compose.resources.getString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

/** The Search list's states (issue #9), rendered with fixed data: no repositories, network or clock. */
@OptIn(ExperimentalTestApi::class)
class SearchWorkspaceContentTest {
    private val aSearch = search("s1", "alice", "bob", name = "Próximo apartamento")
    private val events = mutableListOf<String>()

    private fun androidx.compose.ui.test.ComposeUiTest.show(listings: LoadState<ListingFeed>) =
        setContent {
            HomingTheme(darkTheme = false) {
                SearchWorkspaceContent(
                    state = LoadState.Ready(aSearch),
                    listings = listings,
                    onBack = {},
                    onEdit = {},
                    onMembers = {},
                    onAddListing = { events += "add" },
                    onOpenListing = { events += "open:$it" },
                    onRetry = { events += "retry" },
                )
            }
        }

    @Test
    fun loadingShowsAProgressIndicator() =
        runComposeUiTest {
            show(LoadState.Loading)
            onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.ProgressBarRangeInfo)).assertCountEquals(1)
            onAllNodesWithTag(SearchWorkspaceTags.LIST).assertCountEquals(0)
        }

    @Test
    fun anEmptySearchInvitesToCaptureTheFirstListing() =
        runComposeUiTest {
            show(LoadState.Ready(ListingFeed(emptyList())))
            onNodeWithText(getString(Res.string.search_empty_title)).assertIsDisplayed()
            // One call to action: the floating button gives way to the one in the message.
            onAllNodesWithText(getString(Res.string.search_add_listing)).assertCountEquals(1)
            onNodeWithText(getString(Res.string.search_add_listing)).performClick()
            assertEquals(listOf("add"), events)
        }

    @Test
    fun populatedListShowsUsefulCardsEvenWhenExtractionIsPartial() =
        runComposeUiTest {
            val complete =
                listing(
                    "full",
                    facts =
                        ListingFacts(
                            title = "Apartamento com varanda",
                            price = Money(125_000_000),
                            areaM2 = 112.0,
                            bedrooms = 3,
                            neighborhood = "Pinheiros",
                            city = "São Paulo",
                            imageUrls = listOf("https://images.example.test/1.jpg"),
                        ),
                )
            val partial =
                listing(
                    "partial",
                    url = "https://portal.example.test/anuncio/9",
                    facts = ListingFacts(address = "Rua das Flores, 10"),
                    extraction = Extraction(ExtractionStatus.Partial, 1, null, Instant.fromEpochSeconds(0)),
                )
            val nothing =
                listing(
                    "nothing",
                    url = "https://other.example.test/x",
                    extraction = Extraction(ExtractionStatus.Failed, 1, null, Instant.fromEpochSeconds(0)),
                )
            show(LoadState.Ready(ListingFeed(listOf(complete, partial, nothing))))

            onNodeWithText("Apartamento com varanda").assertIsDisplayed()
            onNodeWithText("Pinheiros, São Paulo").assertIsDisplayed()
            onNodeWithText("R$ 1.250.000").assertIsDisplayed()
            // Partial: the address stands in for the missing title; no photo is a placeholder, not a gap.
            onNodeWithText("Rua das Flores, 10").assertExists()
            onAllNodesWithTag(ListingCardTags.COVER, useUnmergedTree = true).assertCountEquals(1)
            onAllNodesWithTag(ListingCardTags.NO_PHOTO, useUnmergedTree = true).assertCountEquals(2)
            // Nothing extracted: still a card, named by its site.
            onNodeWithTag(SearchWorkspaceTags.LIST).assertExists()
            onNodeWithText("other.example.test").assertExists()

            onNodeWithText("Apartamento com varanda").performClick()
            assertEquals(listOf("open:full"), events)
        }

    @Test
    fun aListingWithNoFactsAndNoSiteIsUntitled() =
        runComposeUiTest {
            val bare = listing("bare").let { it.copy(source = it.source.copy(host = null)) }
            show(LoadState.Ready(ListingFeed(listOf(bare))))
            onNodeWithText(getString(Res.string.listing_untitled)).assertIsDisplayed()
        }

    @Test
    fun errorOffersRetry() =
        runComposeUiTest {
            show(LoadState.Failed(DataError.Unknown))
            onNodeWithText(getString(Res.string.search_listings_error)).assertIsDisplayed()
            onAllNodesWithTag(SearchWorkspaceTags.LIST).assertCountEquals(0)
            onNodeWithText(getString(Res.string.common_retry)).performClick()
            assertEquals(listOf("retry"), events)
        }

    @Test
    fun offlineKeepsTheCachedListAndSaysSo() =
        runComposeUiTest {
            show(
                LoadState.Ready(
                    ListingFeed(listOf(listing("a", facts = ListingFacts(title = "Casa térrea"))), fromCache = true),
                ),
            )
            onNodeWithText(getString(Res.string.search_offline)).assertIsDisplayed()
            onNodeWithText("Casa térrea").assertIsDisplayed()
        }
}
