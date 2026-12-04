package com.gusgol.homing.feature.searches

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.runComposeUiTest
import com.gusgol.homing.core.designsystem.theme.HomingTheme
import com.gusgol.homing.core.domain.DataError
import com.gusgol.homing.core.domain.listing.Extraction
import com.gusgol.homing.core.domain.listing.ExtractionStatus
import com.gusgol.homing.core.domain.listing.GeoPoint
import com.gusgol.homing.core.domain.listing.ListingFacts
import com.gusgol.homing.core.domain.listing.ListingFeed
import com.gusgol.homing.core.domain.listing.ListingFilter
import com.gusgol.homing.core.domain.listing.ListingStatus
import com.gusgol.homing.core.domain.listing.Money
import com.gusgol.homing.core.domain.listing.filterListings
import com.gusgol.homing.core.domain.listing.listing
import com.gusgol.homing.core.domain.search.search
import com.gusgol.homing.resources.Res
import com.gusgol.homing.resources.common_retry
import com.gusgol.homing.resources.filter_active
import com.gusgol.homing.resources.filter_all
import com.gusgol.homing.resources.filter_apply
import com.gusgol.homing.resources.filter_location
import com.gusgol.homing.resources.filter_min_price
import com.gusgol.homing.resources.filter_reset
import com.gusgol.homing.resources.filter_title
import com.gusgol.homing.resources.filter_yes
import com.gusgol.homing.resources.listing_untitled
import com.gusgol.homing.resources.map_close_preview
import com.gusgol.homing.resources.map_empty_title
import com.gusgol.homing.resources.map_pin_count
import com.gusgol.homing.resources.map_show_list
import com.gusgol.homing.resources.map_unavailable_title
import com.gusgol.homing.resources.map_unlocated
import com.gusgol.homing.resources.search_add_listing
import com.gusgol.homing.resources.search_empty_title
import com.gusgol.homing.resources.search_listings_error
import com.gusgol.homing.resources.search_offline
import com.gusgol.homing.resources.search_view_map
import com.gusgol.homing.ui.LoadState
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

/** The Search list's states (issue #9), rendered with fixed data: no repositories, network or clock. */
@OptIn(ExperimentalTestApi::class)
class SearchWorkspaceContentTest {
    @Test
    fun combinedFiltersExcludeMissingDataAndReset() =
        runComposeUiTest {
            var filter by mutableStateOf(ListingFilter())
            val homes =
                listOf(
                    listing("match", facts = ListingFacts(price = Money(20000), location = GeoPoint(1.0, 2.0))),
                    listing("missing", facts = ListingFacts()),
                )
            setContent {
                HomingTheme {
                    Column {
                        FilterControls(filter) { filter = it }
                        filterListings(homes, filter, emptyMap()).forEach { Text(it.id) }
                    }
                }
            }
            onNodeWithText(getString(Res.string.filter_title)).performClick()
            onNodeWithContentDescription(getString(Res.string.filter_min_price)).performTextInput("100")
            val locationChoice = "${getString(Res.string.filter_location)}: ${getString(Res.string.filter_all)}"
            onNodeWithText(locationChoice).performClick()
            onNodeWithText(getString(Res.string.filter_yes)).performClick()
            onNodeWithText(getString(Res.string.filter_apply)).performClick()
            onNodeWithText("match").assertExists()
            onNodeWithText("missing").assertDoesNotExist()
            onNodeWithText(getString(Res.string.filter_reset)).performClick()
            onNodeWithText("missing").assertExists()
        }

    @Test
    fun filterDialogOpens() =
        runComposeUiTest {
            setContent { HomingTheme { FilterControls(ListingFilter()) {} } }
            onNodeWithText(getString(Res.string.filter_title)).performClick()
            onNodeWithText(getString(Res.string.filter_min_price)).assertIsDisplayed()
        }

    @Test
    fun activeFiltersCanBeReset() =
        runComposeUiTest {
            var filter by mutableStateOf(ListingFilter(status = ListingStatus.Visited))
            setContent { HomingTheme { FilterControls(filter) { filter = it } } }
            onNodeWithText(getString(Res.string.filter_active)).assertIsDisplayed()
            onNodeWithText(getString(Res.string.filter_reset)).performClick()
            assertEquals(ListingFilter(), filter)
        }

    private val aSearch = search("s1", "alice", "bob", name = "Próximo apartamento")
    private val events = mutableListOf<String>()

    private var view by mutableStateOf(WorkspaceViewState())

    private fun androidx.compose.ui.test.ComposeUiTest.show(
        listings: LoadState<ListingFeed>,
        mapAvailable: Boolean = true,
    ) = setContent {
        HomingTheme(darkTheme = false) {
            SearchWorkspaceContent(
                state = LoadState.Ready(aSearch),
                listings = listings,
                view = view,
                onShowMode = { view = view.copy(mode = it) },
                onSelectPin = { view = view.copy(selectedPin = it) },
                onBack = {},
                onEdit = {},
                onMembers = {},
                onAddListing = { events += "add" },
                onOpenListing = { events += "open:$it" },
                onRetry = { events += "retry" },
                mapAvailable = mapAvailable,
                // A stand-in for the platform map: one button per marker.
                map = { pins, selected, onPinClick, modifier ->
                    Column(modifier) {
                        pins.forEach { pin ->
                            Text(
                                text =
                                    "pin:${pin.key}:${pin.listings.size}" +
                                        if (pin.key ==
                                            selected
                                        ) {
                                            ":selected"
                                        } else {
                                            ""
                                        },
                                modifier = Modifier.clickable { onPinClick(pin.key) },
                            )
                        }
                    }
                },
            )
        }
    }

    private fun located(
        id: String,
        title: String,
        lat: Double,
        lon: Double,
    ) = listing(id, facts = ListingFacts(title = title, location = GeoPoint(lat, lon)))

    @Test
    fun switchingToTheMapShowsLocatedListingsAndCountsTheRest() =
        runComposeUiTest {
            val feed =
                ListingFeed(
                    listOf(
                        located("a", "Apartamento A", -23.5614, -46.6559),
                        located("b", "Apartamento B", -23.5615, -46.6559),
                        located("c", "Casa C", -23.5900, -46.6800),
                        listing("x", facts = ListingFacts(title = "Sem endereço")),
                    ),
                )
            show(LoadState.Ready(feed))
            onNodeWithText(getString(Res.string.search_view_map)).performClick()
            // A and B share a building: one marker with two listings.
            onNodeWithText("pin:a:2").assertExists()
            onNodeWithText("pin:c:1").assertExists()
            onNodeWithText(getPluralString(Res.plurals.map_unlocated, 1, 1)).assertIsDisplayed()

            // Back to the list: same Search, same listings, nothing lost.
            onNodeWithText(getString(Res.string.map_show_list)).performClick()
            assertEquals(WorkspaceMode.List, view.mode)
            onNodeWithTag(SearchWorkspaceTags.LIST).performScrollToNode(hasText("Sem endereço"))
            onNodeWithText("Sem endereço").assertIsDisplayed()
        }

    @Test
    fun selectingAMarkerPreviewsItsListingsAndOpensTheDetail() =
        runComposeUiTest {
            view = WorkspaceViewState(mode = WorkspaceMode.Map)
            val feed =
                ListingFeed(
                    listOf(
                        located("a", "Apartamento A", -23.5614, -46.6559),
                        located("b", "Apartamento B", -23.5615, -46.6559),
                        located("c", "Casa C", -23.5900, -46.6800),
                    ),
                )
            show(LoadState.Ready(feed))
            onAllNodesWithTag(SearchWorkspaceTags.PIN_PREVIEW).assertCountEquals(0)

            onNodeWithText("pin:a:2").performClick()
            onNodeWithText("pin:a:2:selected").assertExists()
            onNodeWithTag(SearchWorkspaceTags.PIN_PREVIEW).assertIsDisplayed()
            onNodeWithText(getPluralString(Res.plurals.map_pin_count, 2, 2)).assertIsDisplayed()
            onNodeWithText("Apartamento B").performClick()
            assertEquals(listOf("open:b"), events)

            onNodeWithContentDescription(getString(Res.string.map_close_preview)).performClick()
            onAllNodesWithTag(SearchWorkspaceTags.PIN_PREVIEW).assertCountEquals(0)
        }

    @Test
    fun aMapWithNothingLocatedExplainsWhyAndOffersTheList() =
        runComposeUiTest {
            view = WorkspaceViewState(mode = WorkspaceMode.Map)
            show(LoadState.Ready(ListingFeed(listOf(listing("x")))))
            onNodeWithText(getString(Res.string.map_empty_title)).assertIsDisplayed()
            onAllNodesWithTag(SearchWorkspaceTags.MAP).assertCountEquals(0)
            onNodeWithText(getString(Res.string.map_show_list)).performClick()
            assertEquals(WorkspaceMode.List, view.mode)
        }

    @Test
    fun aBuildWithoutAMapKeepsTheListReachable() =
        runComposeUiTest {
            view = WorkspaceViewState(mode = WorkspaceMode.Map)
            show(
                LoadState.Ready(ListingFeed(listOf(located("a", "Apartamento A", -23.56, -46.65)))),
                mapAvailable = false,
            )
            onNodeWithText(getString(Res.string.map_unavailable_title)).assertIsDisplayed()
            onAllNodesWithTag(SearchWorkspaceTags.MAP).assertCountEquals(0)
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
            onAllNodesWithTag(ListingCardTags.NO_PHOTO, useUnmergedTree = true).assertCountEquals(1)
            // Nothing extracted: still a card, named by its site.
            onNodeWithTag(SearchWorkspaceTags.LIST).assertExists()
            onNodeWithTag(SearchWorkspaceTags.LIST).performScrollToNode(hasText("other.example.test"))
            onNodeWithText("other.example.test").assertExists()
            onAllNodesWithTag(ListingCardTags.NO_PHOTO, useUnmergedTree = true).assertCountEquals(2)

            onNodeWithTag(SearchWorkspaceTags.LIST).performScrollToNode(hasText("Apartamento com varanda"))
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
