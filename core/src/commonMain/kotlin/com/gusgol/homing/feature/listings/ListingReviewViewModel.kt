package com.gusgol.homing.feature.listings

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gusgol.homing.core.domain.DataError
import com.gusgol.homing.core.domain.FieldError
import com.gusgol.homing.core.domain.Outcome
import com.gusgol.homing.core.domain.listing.BrNumbers
import com.gusgol.homing.core.domain.listing.FactField
import com.gusgol.homing.core.domain.listing.FactSource
import com.gusgol.homing.core.domain.listing.IptuPeriod
import com.gusgol.homing.core.domain.listing.Listing
import com.gusgol.homing.core.domain.listing.ListingFacts
import com.gusgol.homing.core.domain.listing.ListingRepository
import com.gusgol.homing.core.domain.listing.ListingType
import com.gusgol.homing.core.domain.listing.Money
import com.gusgol.homing.core.domain.listing.SourceType
import com.gusgol.homing.ui.LoadState
import com.gusgol.homing.ui.retryableState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Clock
import kotlin.time.Instant

/** The typed fields of the review form, in display order. */
enum class ReviewField(
    val fact: FactField,
    val kind: Kind,
    val maxLength: Int = 0,
) {
    Title(FactField.Title, Kind.Text, 200),
    Price(FactField.Price, Kind.Money),
    CondoFee(FactField.CondoFee, Kind.Money),
    Iptu(FactField.Iptu, Kind.Money),
    Area(FactField.Area, Kind.Decimal),
    Bedrooms(FactField.Bedrooms, Kind.Count),
    Suites(FactField.Suites, Kind.Count),
    Bathrooms(FactField.Bathrooms, Kind.Count),
    Parking(FactField.Parking, Kind.Count),
    Address(FactField.Address, Kind.Text, 300),
    Neighborhood(FactField.Neighborhood, Kind.Text, 120),
    City(FactField.City, Kind.Text, 120),
    State(FactField.State, Kind.Text, 60),
    Description(FactField.Description, Kind.Text, 5000),
    ;

    enum class Kind { Text, Money, Decimal, Count }
}

/** The original screenshot or photo of an image listing. */
sealed interface SourceImage {
    data object None : SourceImage

    data object Loading : SourceImage

    class Loaded(
        val bytes: ByteArray,
    ) : SourceImage

    data object Failed : SourceImage
}

data class ReviewUiState(
    val listingType: ListingType? = null,
    val iptuPeriod: IptuPeriod? = null,
    val errors: Map<ReviewField, FieldError> = emptyMap(),
    /** Fields the person changed in this session; their automatic hints disappear. */
    val touched: Set<FactField> = emptySet(),
    val saving: Boolean = false,
    val retrying: Boolean = false,
    val error: DataError? = null,
    val saved: Boolean = false,
)

/**
 * Reviews and corrects a captured listing. Extraction results flow into fields the person hasn't
 * touched and that are still empty, so typing while the backend works never loses anything.
 */
class ListingReviewViewModel(
    private val searchId: String,
    private val listingId: String,
    private val listings: ListingRepository,
    private val clock: Clock = Clock.System,
) : ViewModel() {
    val fields: Map<ReviewField, TextFieldState> = ReviewField.entries.associateWith { TextFieldState() }

    private val retries = MutableStateFlow(0)
    val listing: StateFlow<LoadState<Listing?>> = retryableState(retries) { listings.listing(searchId, listingId) }

    private val mutableState = MutableStateFlow(ReviewUiState())
    val state: StateFlow<ReviewUiState> = mutableState.asStateFlow()

    private val mutableSourceImage = MutableStateFlow<SourceImage>(SourceImage.None)
    val sourceImage: StateFlow<SourceImage> = mutableSourceImage.asStateFlow()

    init {
        viewModelScope.launch {
            listing.collect { loaded ->
                val value = (loaded as? LoadState.Ready)?.value ?: return@collect
                fillFrom(value)
                if (mutableSourceImage.value == SourceImage.None) loadSourceImage()
            }
        }
    }

    /** Loads the original image once (and again on retry); nothing for URL listings. */
    fun loadSourceImage() {
        val current = (listing.value as? LoadState.Ready)?.value ?: return
        if (current.source.type != SourceType.Image || mutableSourceImage.value == SourceImage.Loading) return
        mutableSourceImage.value = SourceImage.Loading
        viewModelScope.launch {
            mutableSourceImage.value =
                when (val result = listings.sourceImage(current)) {
                    is Outcome.Success -> SourceImage.Loaded(result.value)
                    is Outcome.Failure -> SourceImage.Failed
                }
        }
    }

    fun now(): Instant = clock.now()

    fun retryLoading() = retries.update { it + 1 }

    fun onEdited(field: ReviewField) =
        mutableState.update { it.copy(touched = it.touched + field.fact, errors = it.errors - field, error = null) }

    fun setListingType(type: ListingType?) =
        mutableState.update { it.copy(listingType = type, touched = it.touched + FactField.ListingType) }

    fun setIptuPeriod(period: IptuPeriod?) =
        mutableState.update { it.copy(iptuPeriod = period, touched = it.touched + FactField.IptuPeriod) }

    /** Where a field's current value came from, while nobody changed it. */
    fun hint(
        listing: Listing,
        field: FactField,
    ): FactSource? = listing.sourceOf(field)?.takeIf { field !in mutableState.value.touched }

    fun retryExtraction() {
        val current = (listing.value as? LoadState.Ready)?.value ?: return
        if (mutableState.value.retrying) return
        mutableState.update { it.copy(retrying = true, error = null) }
        viewModelScope.launch {
            val result = listings.retryExtraction(current)
            mutableState.update { it.copy(retrying = false, error = (result as? Outcome.Failure)?.error) }
        }
    }

    fun save() {
        val current = (listing.value as? LoadState.Ready)?.value ?: return
        val form = mutableState.value
        if (form.saving) return
        val errors = mutableMapOf<ReviewField, FieldError>()
        val text = { field: ReviewField ->
            val value =
                fields
                    .getValue(field)
                    .text
                    .toString()
                    .trim()
            if (field.maxLength > 0 && value.length > field.maxLength) errors[field] = FieldError.TooLong
            value.ifEmpty { null }
        }
        val money = { field: ReviewField -> number(field, errors, BrNumbers::parseMoney)?.let { Money(it) } }
        val count = { field: ReviewField -> number(field, errors, BrNumbers::parseCount) }
        val facts =
            current.facts.copy(
                title = text(ReviewField.Title),
                description = text(ReviewField.Description),
                listingType = form.listingType,
                price = money(ReviewField.Price),
                condoFee = money(ReviewField.CondoFee),
                iptu = money(ReviewField.Iptu),
                iptuPeriod = form.iptuPeriod,
                areaM2 = number(ReviewField.Area, errors, BrNumbers::parseDecimal),
                bedrooms = count(ReviewField.Bedrooms),
                suites = count(ReviewField.Suites),
                bathrooms = count(ReviewField.Bathrooms),
                parkingSpaces = count(ReviewField.Parking),
                address = text(ReviewField.Address),
                neighborhood = text(ReviewField.Neighborhood),
                city = text(ReviewField.City),
                state = text(ReviewField.State),
            )
        if (errors.isNotEmpty()) {
            mutableState.update { it.copy(errors = errors) }
            return
        }
        mutableState.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            when (val result = listings.saveFacts(searchId, listingId, facts, current.edited + form.touched)) {
                is Outcome.Success -> mutableState.update { it.copy(saving = false, saved = true) }
                is Outcome.Failure -> mutableState.update { it.copy(saving = false, error = result.error) }
            }
        }
    }

    private fun <T> number(
        field: ReviewField,
        errors: MutableMap<ReviewField, FieldError>,
        parse: (String) -> T?,
    ): T? {
        val value =
            fields
                .getValue(field)
                .text
                .toString()
                .trim()
        if (value.isEmpty()) return null
        return parse(value) ?: run {
            errors[field] = FieldError.InvalidNumber
            null
        }
    }

    private fun fillFrom(listing: Listing) {
        val touched = mutableState.value.touched
        val facts = listing.facts
        for (field in ReviewField.entries) {
            val state = fields.getValue(field)
            if (field.fact in touched || state.text.isNotEmpty()) continue
            display(field, facts)?.let(state::setTextAndPlaceCursorAtEnd)
        }
        mutableState.update {
            it.copy(
                listingType =
                    if (FactField.ListingType in
                        it.touched
                    ) {
                        it.listingType
                    } else {
                        it.listingType ?: facts.listingType
                    },
                iptuPeriod =
                    if (FactField.IptuPeriod in
                        it.touched
                    ) {
                        it.iptuPeriod
                    } else {
                        it.iptuPeriod ?: facts.iptuPeriod
                    },
            )
        }
    }

    private fun display(
        field: ReviewField,
        facts: ListingFacts,
    ): String? =
        when (field) {
            ReviewField.Title -> facts.title
            ReviewField.Price -> facts.price?.let { BrNumbers.formatAmount(it.amountMinor) }
            ReviewField.CondoFee -> facts.condoFee?.let { BrNumbers.formatAmount(it.amountMinor) }
            ReviewField.Iptu -> facts.iptu?.let { BrNumbers.formatAmount(it.amountMinor) }
            ReviewField.Area -> facts.areaM2?.let(BrNumbers::formatDecimal)
            ReviewField.Bedrooms -> facts.bedrooms?.toString()
            ReviewField.Suites -> facts.suites?.toString()
            ReviewField.Bathrooms -> facts.bathrooms?.toString()
            ReviewField.Parking -> facts.parkingSpaces?.toString()
            ReviewField.Address -> facts.address
            ReviewField.Neighborhood -> facts.neighborhood
            ReviewField.City -> facts.city
            ReviewField.State -> facts.state
            ReviewField.Description -> facts.description
        }
}
