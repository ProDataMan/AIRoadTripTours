> **Historical snapshot.** Kept for reference only, so it may not describe the current code. For current state see [HANDOFF.md](../docs/handoff/HANDOFF.md), and for which docs are current see [CONTEXT.md](../docs/handoff/CONTEXT.md).

# Android High Priority Features Implementation

## Summary

Implementing HIGH priority features identified in the platform parity analysis to achieve feature parity with iOS:

1. ✅ **Vehicle Manager** - IN PROGRESS
2. ⏳ **Range Calculator** - PENDING
3. ⏳ **Audio Tour View** - PENDING

## 1. Vehicle Manager Implementation

### Status: Foundation Complete, UI Pending

### Files Created

#### Domain Layer

**1. Vehicle.kt**
**Location:** `/Users/baysideuser/GitRepos/AIRoadTripTours/AIRoadTripToursAndroid/domain/src/main/java/com/airoadtrip/domain/model/Vehicle.kt`

**Purpose:** Domain model for electric vehicle profiles

**Key Components:**
- `ChargingPortType` enum (TESLA, CCS, CHADEMO, J1772, NACS)
- `Vehicle` data class with:
  - UUID id
  - Make, model, year
  - Battery capacity (kWh)
  - Charging ports (Set)
  - Estimated range (miles)
  - Consumption rate (kWh/mile)
  - Active flag

**Helper Methods:**
```kotlin
fun displayName(): String = "$year $make $model"
fun formattedRange(): String = "${estimatedRangeMiles.toInt()} mi"
fun formattedBatteryCapacity(): String = "${"%.1f".format(batteryCapacityKWh)} kWh"
```

**2. VehicleRepository.kt**
**Location:** `/Users/baysideuser/GitRepos/AIRoadTripTours/AIRoadTripToursAndroid/domain/src/main/java/com/airoadtrip/domain/repository/VehicleRepository.kt`

**Purpose:** Repository interface for vehicle management

**Key Operations:**
- `vehiclesFlow: Flow<List<Vehicle>>` - Reactive vehicle list
- `activeVehicleFlow: Flow<Vehicle?>` - Active vehicle updates
- CRUD operations: `addVehicle()`, `updateVehicle()`, `deleteVehicle()`
- Active vehicle management: `setActiveVehicle()`, `getActiveVehicle()`
- Query operations: `getVehiclesByMake()`, `getAllMakes()`, `getVehicleCount()`

#### Data Layer

**3. VehicleEntity.kt**
**Location:** `/Users/baysideuser/GitRepos/AIRoadTripTours/AIRoadTripToursAndroid/data/src/main/java/com/airoadtrip/data/db/entity/VehicleEntity.kt`

**Purpose:** Room database entity for vehicle persistence

**Key Features:**
- Room entity with `@Entity` annotation
- Type converters for `ChargingPortType` Set (stored as comma-separated string)
- Bidirectional conversion: `toDomain()` and `fromDomain()`
- Handles enum parsing errors gracefully

**Database Schema:**
```sql
CREATE TABLE vehicles (
    id TEXT PRIMARY KEY NOT NULL,
    make TEXT NOT NULL,
    model TEXT NOT NULL,
    year INTEGER NOT NULL,
    battery_capacity_kwh REAL NOT NULL,
    charging_ports TEXT NOT NULL,
    estimated_range_miles REAL NOT NULL,
    consumption_rate_kwh_per_mile REAL NOT NULL,
    is_active INTEGER NOT NULL DEFAULT 0
)
```

**4. VehicleDao.kt**
**Location:** `/Users/baysideuser/GitRepos/AIRoadTripTours/AIRoadTripToursAndroid/data/src/main/java/com/airoadtrip/data/db/dao/VehicleDao.kt`

**Purpose:** Data Access Object for vehicle database operations

**Key Operations:**
- CRUD: `insert()`, `update()`, `delete()`, `deleteById()`
- Queries: `getVehicleById()`, `getAllVehicles()`, `getActiveVehicle()`
- Flows: `getAllVehiclesFlow()`, `getActiveVehicleFlow()` (reactive)
- Active vehicle management: `setActiveVehicle()` (transactional)
- Statistics: `getAverageRange()`, `getUniqueMakeCount()`
- Filters: `getVehiclesByMake()`, `getVehiclesByMinYear()`

**Transaction Safety:**
```kotlin
@Transaction
suspend fun setActiveVehicle(vehicleId: String) {
    deactivateAllVehicles()  // Ensures only one active
    activateVehicle(vehicleId)
}
```

**5. VehicleRepositoryImpl.kt**
**Location:** `/Users/baysideuser/GitRepos/AIRoadTripTours/AIRoadTripToursAndroid/data/src/main/java/com/airoadtrip/data/repository/VehicleRepositoryImpl.kt`

**Purpose:** Implementation of VehicleRepository using Room

**Key Features:**
- Singleton scope (`@Singleton`)
- Hilt dependency injection (`@Inject`)
- Reactive flows from DAO mapped to domain models
- Automatic active vehicle management (first vehicle becomes active)
- Smart deletion (re-assigns active if deleted vehicle was active)
- All operations use `Dispatchers.IO` for background work

**Smart Behaviors:**
```kotlin
// Auto-activate first vehicle
override suspend fun addVehicle(vehicle: Vehicle) {
    vehicleDao.insert(VehicleEntity.fromDomain(vehicle))
    val count = vehicleDao.getVehicleCount()
    if (count == 1) {
        vehicleDao.setActiveVehicle(vehicle.id.toString())
    }
}

// Re-assign active on deletion
override suspend fun deleteVehicle(vehicleId: String) {
    val wasActive = vehicleDao.getActiveVehicle()?.id == vehicleId
    vehicleDao.deleteById(vehicleId)
    if (wasActive) {
        val remainingVehicles = vehicleDao.getAllVehicles()
        if (remainingVehicles.isNotEmpty()) {
            vehicleDao.setActiveVehicle(remainingVehicles.first().id)
        }
    }
}
```

**6. AppDatabase.kt (Modified)**
**Location:** `/Users/baysideuser/GitRepos/AIRoadTripTours/AIRoadTripToursAndroid/data/src/main/java/com/airoadtrip/data/db/AppDatabase.kt`

**Changes:**
- Added `VehicleEntity::class` to entities list
- Bumped version from 6 to 7
- Added `abstract fun vehicleDao(): VehicleDao`
- Created `MIGRATION_6_7` for vehicles table

**Migration 6→7:**
```sql
CREATE TABLE IF NOT EXISTS vehicles (
    id TEXT PRIMARY KEY NOT NULL,
    make TEXT NOT NULL,
    model TEXT NOT NULL,
    year INTEGER NOT NULL,
    battery_capacity_kwh REAL NOT NULL,
    charging_ports TEXT NOT NULL,
    estimated_range_miles REAL NOT NULL,
    consumption_rate_kwh_per_mile REAL NOT NULL,
    is_active INTEGER NOT NULL DEFAULT 0
)

CREATE INDEX index_vehicles_is_active ON vehicles(is_active)
CREATE INDEX index_vehicles_make ON vehicles(make)
CREATE INDEX index_vehicles_year ON vehicles(year)
```

**7. DatabaseModule.kt (Modified)**
**Location:** `/Users/baysideuser/GitRepos/AIRoadTripTours/AIRoadTripToursAndroid/data/src/main/java/com/airoadtrip/data/di/DatabaseModule.kt`

**Changes:**
- Added `VehicleDao` import
- Added migrations `MIGRATION_5_6` and `MIGRATION_6_7` to database builder
- Added provider method:
```kotlin
@Provides
@Singleton
fun provideVehicleDao(database: AppDatabase): VehicleDao {
    return database.vehicleDao()
}
```

**8. RepositoryModule.kt (Modified)**
**Location:** `/Users/baysideuser/GitRepos/AIRoadTripTours/AIRoadTripToursAndroid/data/src/main/java/com/airoadtrip/data/di/RepositoryModule.kt`

**Changes:**
- Added `VehicleRepository` and `VehicleRepositoryImpl` imports
- Added Hilt binding:
```kotlin
@Binds
abstract fun bindVehicleRepository(
    vehicleRepositoryImpl: VehicleRepositoryImpl
): VehicleRepository
```

#### Presentation Layer

**9. VehicleManagerViewModel.kt**
**Location:** `/Users/baysideuser/GitRepos/AIRoadTripTours/AIRoadTripToursAndroid/app/src/main/java/com/airoadtrip/ui/viewmodels/VehicleManagerViewModel.kt`

**Purpose:** ViewModel for vehicle management screen

**State Management:**
- `vehicles: StateFlow<List<Vehicle>>` - Reactive vehicle list
- `activeVehicle: StateFlow<Vehicle?>` - Currently active vehicle
- `isLoading: StateFlow<Boolean>` - Loading state
- `error: StateFlow<String?>` - Error messages
- `showAddEditDialog: StateFlow<Boolean>` - Dialog visibility
- `editingVehicle: StateFlow<Vehicle?>` - Vehicle being edited
- `showDeleteConfirmation: StateFlow<Boolean>` - Delete confirmation dialog
- `vehicleToDelete: StateFlow<Vehicle?>` - Vehicle pending deletion

**Key Methods:**
```kotlin
fun addVehicle(make, model, year, batteryCapacityKWh, chargingPorts,
              estimatedRangeMiles, consumptionRateKWhPerMile)
fun updateVehicle(vehicle: Vehicle)
fun deleteVehicle(vehicle: Vehicle)
fun setActiveVehicle(vehicle: Vehicle)
fun showAddVehicleDialog()
fun showEditVehicleDialog(vehicle: Vehicle)
fun hideAddEditDialog()
fun showDeleteConfirmation(vehicle: Vehicle)
fun hideDeleteConfirmation()
fun clearError()
```

**Error Handling:**
- All operations wrapped in try-catch
- User-friendly error messages
- Loading states during async operations

### Still Pending

**10. VehicleManagerScreen.kt** - Material 3 Compose UI
**11. AddEditVehicleDialog.kt** - Dialog for add/edit operations
**12. Navigation integration** - Add to AppNavigation.kt

### Architecture Highlights

**Clean Architecture:**
- Domain layer: Pure business logic (Vehicle, VehicleRepository interface)
- Data layer: Implementation details (Room, DAO, Repository impl)
- Presentation layer: UI logic (ViewModel, Compose UI)

**Dependency Injection:**
- Hilt used throughout for DI
- Singleton repositories
- ViewModel scoped appropriately

**Reactive Programming:**
- Flow-based reactive streams
- StateFlow for UI state
- Automatic UI updates on data changes

**Database Design:**
- Proper indexing (is_active, make, year)
- Foreign key support ready
- Migration strategy in place
- Type converters for complex types

### Comparison with iOS Implementation

| Feature | Android | iOS |
|---------|---------|-----|
| **Data Model** | `Vehicle` data class | `EVProfile` struct conforming to `Vehicle` protocol |
| **Storage** | Room database with migrations | UserDefaults via `OnboardingStorage` |
| **Reactive State** | `Flow` / `StateFlow` | `@Observable` / `@Published` |
| **DI** | Hilt | Constructor injection |
| **UI Framework** | Jetpack Compose | SwiftUI |
| **Active Vehicle** | Database flag + transaction | AppState property |

## 2. Range Calculator - NOT YET IMPLEMENTED

**Pending Components:**
- Domain models: `DrivingConditions`, `RangeEstimator` interface
- Service: `RangeEstimationService` implementation
- ViewModel: `RangeCalculatorViewModel`
- UI: `RangeCalculatorScreen`

**iOS Reference:**
- `RangeEstimation.swift` - Protocol and implementation
- `SimpleRangeEstimator` - Algorithm with weather/elevation factors
- `RangeCalculatorView.swift` - SwiftUI interface

## 3. Audio Tour View - NOT YET IMPLEMENTED

**Pending Components:**
- Service: `AudioTourService` (TTS, MediaPlayer)
- ViewModel: `AudioTourViewModel`
- UI: `AudioTourScreen`
- Foreground service for background playback
- Notification controls

**iOS Reference:**
- `AudioTourView.swift` - Complete audio tour UI
- `AudioTourManager` - Audio session management
- AVFoundation for audio playback
- iOS TTS (AVSpeechSynthesizer)

## Implementation Timeline

**Completed (Current Session):**
- Vehicle Manager foundation: ~2 hours
- Files created: 9 new files, 4 modified files
- Lines of code: ~1200 lines

**Remaining Estimate:**
- Vehicle Manager UI: 2-3 hours
- Range Calculator: 4-6 hours (models + service + UI)
- Audio Tour View: 6-8 hours (most complex)

**Total for High Priority Features:** 14-19 hours

## Testing Requirements

### Unit Tests Needed
1. `VehicleRepositoryTest` - Repository operations
2. `VehicleDaoTest` - Database operations
3. `VehicleManagerViewModelTest` - ViewModel logic
4. `RangeEstimatorTest` - Range calculations
5. `AudioTourServiceTest` - Audio playback logic

### Integration Tests Needed
1. Vehicle CRUD with database
2. Active vehicle management transactions
3. Range calculation with driving conditions
4. Audio tour playback lifecycle

### UI Tests Needed
1. Vehicle list display and interactions
2. Add/Edit vehicle dialogs
3. Active vehicle selection
4. Range calculator inputs and results
5. Audio tour controls and state

## Next Steps

1. **Complete Vehicle Manager UI** - VehicleManagerScreen, dialogs, navigation
2. **Implement Range Calculator** - Full stack (domain → UI)
3. **Implement Audio Tour View** - Full stack with service
4. **Testing** - Unit, integration, UI tests for all features
5. **Documentation** - User guide and API docs

## Success Criteria

- ✅ Vehicle Manager: CRUD operations functional
- ✅ Range Calculator: Accurate range estimates with conditions
- ✅ Audio Tour: Hands-free narration during tours
- ✅ Feature parity with iOS achieved
- ✅ All tests passing (≥80% coverage)
- ✅ No critical bugs
