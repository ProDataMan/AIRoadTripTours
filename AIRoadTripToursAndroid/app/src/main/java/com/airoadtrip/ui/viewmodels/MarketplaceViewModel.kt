package com.airoadtrip.ui.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.airoadtrip.core.models.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.*

data class MarketplaceUiState(
    val tours: List<MarketplaceTour> = emptyList(),
    val featuredTours: List<MarketplaceTour> = emptyList(),
    val selectedCategory: TourCategory? = null,
    val selectedDifficulty: TourDifficulty? = null,
    val sortOption: com.airoadtrip.ui.screens.TourSortOption = com.airoadtrip.ui.screens.TourSortOption.TRENDING,
    val isLoading: Boolean = false,
    val error: String? = null
)

data class TourDetailUiState(
    val tour: MarketplaceTour? = null,
    val hasPurchased: Boolean = false,
    val isPurchasing: Boolean = false,
    val purchaseSuccess: Boolean = false,
    val purchaseError: String? = null
)

data class MyToursUiState(
    val purchases: List<TourPurchase> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null
)

class MarketplaceViewModel : ViewModel() {
    private val _marketplaceState = MutableStateFlow(MarketplaceUiState())
    val marketplaceState: StateFlow<MarketplaceUiState> = _marketplaceState.asStateFlow()

    private val _tourDetailState = MutableStateFlow(TourDetailUiState())
    val tourDetailState: StateFlow<TourDetailUiState> = _tourDetailState.asStateFlow()

    private val _myToursState = MutableStateFlow(MyToursUiState())
    val myToursState: StateFlow<MyToursUiState> = _myToursState.asStateFlow()

    init {
        loadMarketplace()
    }

    fun loadMarketplace() {
        viewModelScope.launch {
            _marketplaceState.value = _marketplaceState.value.copy(isLoading = true)

            try {
                // TODO: Replace with actual service call
                val allTours = getSampleTours()
                val featured = allTours.filter { it.isFeatured }
                val filtered = filterAndSortTours(
                    allTours,
                    _marketplaceState.value.selectedCategory,
                    _marketplaceState.value.selectedDifficulty,
                    _marketplaceState.value.sortOption
                )

                _marketplaceState.value = _marketplaceState.value.copy(
                    tours = filtered,
                    featuredTours = featured,
                    isLoading = false
                )
            } catch (e: Exception) {
                _marketplaceState.value = _marketplaceState.value.copy(
                    error = e.message,
                    isLoading = false
                )
            }
        }
    }

    fun updateCategory(category: TourCategory?) {
        _marketplaceState.value = _marketplaceState.value.copy(selectedCategory = category)
        loadMarketplace()
    }

    fun updateDifficulty(difficulty: TourDifficulty?) {
        _marketplaceState.value = _marketplaceState.value.copy(selectedDifficulty = difficulty)
        loadMarketplace()
    }

    fun updateSortOption(sortOption: com.airoadtrip.ui.screens.TourSortOption) {
        _marketplaceState.value = _marketplaceState.value.copy(sortOption = sortOption)
        loadMarketplace()
    }

    fun loadTourDetail(tourId: String, userId: String) {
        viewModelScope.launch {
            try {
                // TODO: Replace with actual service call
                val tour = getSampleTours().find { it.id == tourId }
                val purchased = checkPurchaseStatus(tourId, userId)

                _tourDetailState.value = TourDetailUiState(
                    tour = tour,
                    hasPurchased = purchased
                )
            } catch (e: Exception) {
                _tourDetailState.value = _tourDetailState.value.copy(
                    purchaseError = e.message
                )
            }
        }
    }

    fun purchaseTour(tourId: String, userId: String, tokenBalance: Int) {
        viewModelScope.launch {
            _tourDetailState.value = _tourDetailState.value.copy(isPurchasing = true)

            try {
                val tour = _tourDetailState.value.tour
                    ?: throw IllegalStateException("No tour loaded")

                // Check if already purchased
                if (_tourDetailState.value.hasPurchased) {
                    throw IllegalStateException("Already purchased")
                }

                // Check token balance
                if (!tour.isFree && tokenBalance < tour.price) {
                    throw IllegalStateException(
                        "Insufficient balance. Required: ${tour.price}, Available: $tokenBalance"
                    )
                }

                // TODO: Replace with actual service call
                val purchase = TourPurchase(
                    id = UUID.randomUUID().toString(),
                    userId = userId,
                    tourId = tourId,
                    price = tour.price,
                    purchasedAt = System.currentTimeMillis()
                )

                _tourDetailState.value = _tourDetailState.value.copy(
                    hasPurchased = true,
                    isPurchasing = false,
                    purchaseSuccess = true
                )
            } catch (e: Exception) {
                _tourDetailState.value = _tourDetailState.value.copy(
                    isPurchasing = false,
                    purchaseError = e.message
                )
            }
        }
    }

    fun loadMyTours(userId: String) {
        viewModelScope.launch {
            _myToursState.value = _myToursState.value.copy(isLoading = true)

            try {
                // TODO: Replace with actual service call
                val purchases = getSamplePurchases(userId)

                _myToursState.value = _myToursState.value.copy(
                    purchases = purchases,
                    isLoading = false
                )
            } catch (e: Exception) {
                _myToursState.value = _myToursState.value.copy(
                    error = e.message,
                    isLoading = false
                )
            }
        }
    }

    private fun filterAndSortTours(
        tours: List<MarketplaceTour>,
        category: TourCategory?,
        difficulty: TourDifficulty?,
        sortOption: com.airoadtrip.ui.screens.TourSortOption
    ): List<MarketplaceTour> {
        var filtered = tours

        category?.let {
            filtered = filtered.filter { tour -> tour.category == it }
        }

        difficulty?.let {
            filtered = filtered.filter { tour -> tour.difficulty == it }
        }

        return when (sortOption) {
            com.airoadtrip.ui.screens.TourSortOption.TRENDING ->
                filtered.sortedByDescending { it.purchaseCount }
            com.airoadtrip.ui.screens.TourSortOption.RATING ->
                filtered.sortedByDescending { it.rating }
            com.airoadtrip.ui.screens.TourSortOption.PRICE_LOW_TO_HIGH ->
                filtered.sortedBy { it.price }
            com.airoadtrip.ui.screens.TourSortOption.PRICE_HIGH_TO_LOW ->
                filtered.sortedByDescending { it.price }
            com.airoadtrip.ui.screens.TourSortOption.NEWEST ->
                filtered.sortedByDescending { it.createdAt }
            com.airoadtrip.ui.screens.TourSortOption.POPULAR ->
                filtered.sortedByDescending { it.reviewCount }
        }
    }

    private fun checkPurchaseStatus(tourId: String, userId: String): Boolean {
        // TODO: Replace with actual service call
        return false
    }

    private fun getSampleTours(): List<MarketplaceTour> {
        val now = System.currentTimeMillis()
        return listOf(
            MarketplaceTour(
                id = UUID.randomUUID().toString(),
                title = "Pacific Coast Highway Adventure",
                description = "Experience the stunning California coastline from San Francisco to Los Angeles",
                creatorId = UUID.randomUUID().toString(),
                creatorName = "Sarah Johnson",
                price = 15,
                category = TourCategory.COASTAL,
                difficulty = TourDifficulty.MODERATE,
                duration = 600,
                distance = 450.0,
                poiCount = 25,
                rating = 4.8,
                reviewCount = 142,
                purchaseCount = 523,
                createdAt = now - (86400000L * 30),
                updatedAt = now - (86400000L * 5),
                tags = listOf("Coastal", "Scenic", "Beach"),
                region = "California",
                isFeatured = true,
                isTrending = true
            ),
            MarketplaceTour(
                id = UUID.randomUUID().toString(),
                title = "Oregon Wine Country Explorer",
                description = "Tour the best wineries and vineyards in Willamette Valley",
                creatorId = UUID.randomUUID().toString(),
                creatorName = "Michael Chen",
                price = 20,
                category = TourCategory.CULINARY,
                difficulty = TourDifficulty.EASY,
                duration = 360,
                distance = 120.0,
                poiCount = 15,
                rating = 4.9,
                reviewCount = 89,
                purchaseCount = 267,
                createdAt = now - (86400000L * 60),
                updatedAt = now - (86400000L * 10),
                tags = listOf("Wine", "Food", "Relaxing"),
                region = "Oregon",
                isFeatured = true,
                isTrending = false
            ),
            MarketplaceTour(
                id = UUID.randomUUID().toString(),
                title = "Columbia River Gorge Waterfalls",
                description = "Discover hidden waterfalls and stunning vistas along the Historic Highway",
                creatorId = UUID.randomUUID().toString(),
                creatorName = "Emily Rodriguez",
                price = 0,
                isFree = true,
                category = TourCategory.NATURE,
                difficulty = TourDifficulty.EASY,
                duration = 240,
                distance = 85.0,
                poiCount = 12,
                rating = 4.7,
                reviewCount = 312,
                purchaseCount = 1456,
                createdAt = now - (86400000L * 90),
                updatedAt = now - (86400000L * 2),
                tags = listOf("Waterfalls", "Hiking", "Photography"),
                region = "Oregon/Washington",
                isFeatured = false,
                isTrending = true
            )
        )
    }

    private fun getSamplePurchases(userId: String): List<TourPurchase> {
        // TODO: Replace with actual service call
        return emptyList()
    }
}
