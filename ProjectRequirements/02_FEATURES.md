# Feature Requirements

## 1. POI Discovery and Search

### 1.1 Location-Based Search
**Description**: Find points of interest near a location within a specified radius.

**Requirements**:
- Search within configurable radius (default: 25 miles)
- Support current location (GPS) or manual location entry
- Geocoding for text-based location search (e.g., "San Francisco, CA")
- Filter by POI categories
- Sort results by distance, category, name, or rating

**Implementation Status**:
- ✅ iOS: Fully implemented in DiscoverView
- ⏳ Android: Pending

**Data Sources**:
- Primary: OpenStreetMap (via custom POI repository)
- Enrichment: Google Places API, Yelp

### 1.2 Category Filtering
**Description**: Filter POIs by type/category.

**Categories**:
- Restaurant
- Cafe
- Attraction
- Museum
- Park
- Historic Site
- Waterfall
- Beach
- Lake
- Hiking
- Scenic Viewpoint
- Hotel
- EV Charger
- Shopping
- Entertainment

**Requirements**:
- Multi-select category filter
- Visual category chips with icons and colors
- Persistent filter state during session
- Clear all filters option

**Implementation Status**:
- ✅ iOS: CategoryFilterChip component
- ⏳ Android: Pending

### 1.3 POI Details
**Description**: Comprehensive information view for individual POIs.

**Data Displayed**:
- Name, category, description
- Location (coordinates, address)
- Distance from user
- Hours of operation (open/closed status)
- Contact information (phone, website)
- Rating and review count
- Price level
- Photos (from multiple sources)
- Tags and keywords

**Requirements**:
- Full-screen detail view
- Image carousel/slideshow
- Actionable links (call, website, directions)
- Add to tour button
- Share functionality

**Implementation Status**:
- ✅ iOS: POIDetailView
- ⏳ Android: Pending

## 2. Audio Tour System

### 2.1 Tour Creation
**Description**: Build custom tours by selecting POIs.

**Requirements**:
- Add/remove POIs from tour
- Visual selection indicator
- Tour summary (POI count, total distance)
- Reorder POIs (manual or optimized route)
- Save tours for later
- Load saved tours

**Implementation Status**:
- ✅ iOS: Tour selection in DiscoverView
- ⏳ Android: Pending

### 2.2 User Interests/Preferences
**Description**: Personalize narration based on user interests.

**Interest Categories**:
- History
- Architecture
- Nature
- Food & Dining
- Art & Culture
- Science & Technology
- Local Stories
- Photography

**Requirements**:
- Multi-select interest picker
- Store preferences in user profile
- Use interests for narration personalization
- Update anytime in settings

**Implementation Status**:
- ✅ iOS: UserInterest enum in Core module
- ⏳ Android: Pending

### 2.3 Proximity-Based Narration
**Description**: Automatic narration triggered by distance to POI.

**Narration Phases**:
1. **Approaching** (3-5 min ETA):
   - Brief teaser (30 seconds)
   - Ask if user wants more details

2. **Detailed** (1-2 min ETA):
   - Comprehensive information (90 seconds)
   - Historical context, interesting facts

3. **Arrival** (At location):
   - Arrival prompt
   - Offer guided tour

4. **Guided Tour** (User accepts):
   - Extended narration (3+ minutes)
   - Deep dive into history, significance

5. **Passed** (Moved beyond POI):
   - Move to next POI

**Requirements**:
- GPS tracking with configurable update interval (5 seconds)
- Speed-aware distance calculations
- ETA calculations based on current speed
- Phase state machine
- User interaction prompts (voice or buttons)
- Skip/pause/resume controls

**Implementation Status**:
- ✅ iOS: ProximityMonitor, AudioTourManager
- ⏳ Android: Pending

### 2.4 AI-Generated Narration
**Description**: Generate personalized tour narration using LLM.

**Content Sources**:
- Wikipedia articles and summaries
- Yelp reviews and tips
- OpenWeatherMap weather context
- News API current events
- Historical facts from enriched data

**Requirements**:
- Target duration control (30s, 90s, 180s)
- User interest personalization
- Factual accuracy verification
- Natural conversational tone
- Source attribution

**Implementation Status**:
- ✅ iOS: EnrichedContentGenerator
- ⏳ Android: Pending

**LLM Integration**:
- Currently: Direct API calls (OpenAI/Anthropic)
- Future: Server-side generation with caching

### 2.5 Voice Synthesis
**Description**: Text-to-speech for narration playback.

**Requirements**:
- Natural-sounding voice
- Adjustable speech rate
- Pause/resume capability
- Background audio handling
- Voice selection (male/female, accent)

**Implementation Status**:
- ✅ iOS: AVSpeechNarrationAudioService
- ⏳ Android: TextToSpeech (planned)

### 2.6 Voice Interaction (Optional)
**Description**: Voice commands for hands-free operation.

**Commands**:
- "Yes" / "No" for continuation prompts
- "Skip" to next POI
- "Pause" / "Resume" narration
- "Repeat" last section

**Implementation Status**:
- ✅ iOS: VoiceInteractionService (basic)
- ⏳ Android: Pending

## 3. Content Enrichment System

### 3.1 Multi-Source Data Aggregation
**Description**: Combine data from multiple FREE sources before paid APIs.

**Source Priority Chain**:
1. **Memory Cache** (instant)
2. **Disk Cache** (30-day TTL)
3. **Wikipedia** (FREE, unlimited) - Articles, history
4. **Yelp** (FREE, 5,000/day) - Photos, reviews, ratings
5. **OpenWeatherMap** (FREE, 1,000/day) - Weather context
6. **News API** (FREE, 100/day) - Current events
7. **Google Places** (PAID) - Last resort fallback

**Requirements**:
- Check each source in order
- Stop at first successful response
- Cache results at all levels
- Track source attribution
- Monitor API usage

**Implementation Status**:
- ✅ iOS: POIImageService, WikipediaService, YelpService, OpenWeatherMapService, NewsService
- ⏳ Android: Pending
- 📋 Server: Planned for centralized caching

### 3.2 Image Management
**Description**: Fetch and cache POI images from multiple sources.

**Requirements**:
- Up to 3 images per POI (reduced from 5 for cost savings)
- Multi-tier caching (memory, disk, network)
- Thumbnail generation
- Lazy loading (only when viewed)
- Fallback to category icons
- Disk cache with expiration (30 days)

**Implementation Status**:
- ✅ iOS: POIImageService, ImageDiskCache
- ⏳ Android: Pending

### 3.3 POI Enrichment
**Description**: Enhance basic POI data with additional context.

**Enrichments**:
- Google Places: Description, hours, ratings
- Wikipedia: Historical facts, significance
- Yelp: Reviews, user tips, photos
- Weather: Current conditions, forecast
- News: Recent articles about location

**Requirements**:
- Asynchronous batch enrichment
- Graceful degradation if sources unavailable
- Cache enriched data
- Update stale data (configurable TTL)

**Implementation Status**:
- ✅ iOS: POIEnrichmentService, WikipediaEnrichmentService
- ⏳ Android: Pending

## 4. Caching and Offline Support

### 4.1 Memory Cache
**Description**: In-memory cache for session data.

**Implementation**:
- iOS: NSCache with count limit (100 items)
- Android: LruCache (planned)

**Cached Items**:
- POI images (full array per POI)
- Narration text
- Recent search results

**Implementation Status**:
- ✅ iOS: NSCache in POIImageService
- ⏳ Android: Pending

### 4.2 Disk Cache
**Description**: Persistent file-based cache.

**Implementation**:
- iOS: FileManager with Caches directory
- Android: Internal storage cache directory (planned)

**Cached Items**:
- POI images (JPEG format)
- Enriched POI data (JSON)
- Downloaded articles

**Requirements**:
- Automatic expiration (30-day TTL)
- Size limits with LRU eviction
- Atomic file operations
- Cache statistics tracking

**Implementation Status**:
- ✅ iOS: ImageDiskCache actor
- ⏳ Android: Pending

### 4.3 Offline Mode
**Description**: Support tour playback without network.

**Requirements**:
- Pre-download tour content
- Offline map tiles (optional)
- Cached narration audio
- GPS-only operation
- Queue network requests for later

**Implementation Status**:
- 🔄 iOS: Partial (disk cache only)
- ⏳ Android: Pending
- 📋 Full offline mode: Planned

## 5. Map Integration

### 5.1 POI Map View
**Description**: Visual map showing POI locations.

**Requirements**:
- Display all POIs as map markers
- Category-based marker icons
- Cluster markers when zoomed out
- Tap marker to view POI details
- User location indicator
- Route polyline between POIs

**Implementation Status**:
- ✅ iOS: TourMapView with MapKit
- ⏳ Android: Google Maps SDK (planned)

### 5.2 Tour Introduction Zoom
**Description**: Automated map zoom during tour introduction.

**Requirements**:
- Zoom to each POI during introduction narration
- Smooth animations between POIs
- Return to full tour view after introduction
- Sync with narration timing

**Implementation Status**:
- ✅ iOS: NotificationCenter coordination
- ⏳ Android: Pending

### 5.3 Navigation Integration
**Description**: Integrate with platform navigation apps.

**Requirements**:
- Open Apple Maps / Google Maps for directions
- Pass POI coordinates to navigation
- Handle return to tour app

**Implementation Status**:
- ✅ iOS: URL scheme integration
- ⏳ Android: Intent-based navigation (planned)

## 6. User Profile and Settings

### 6.1 User Profile
**Description**: Store user preferences and tour history.

**Profile Data**:
- Name
- Home location
- Preferred interests
- Notification preferences
- Audio preferences (voice, speed)
- Distance units (miles/km)

**Implementation Status**:
- ✅ iOS: UserProfile model, ProfileView
- ⏳ Android: Pending

### 6.2 Tour History
**Description**: Track completed tours.

**History Data**:
- Tour name
- Date completed
- Duration (minutes)
- Distance traveled (miles)
- POIs visited
- Route coordinates

**Implementation Status**:
- ✅ iOS: TourHistoryStorage, TourHistoryView
- ⏳ Android: Pending

### 6.3 Settings
**Description**: App configuration and preferences.

**Settings Categories**:
- Audio (voice, speed, volume)
- Notifications
- Location permissions
- API keys (developer mode)
- Cache management (clear cache, view stats)
- About (version, credits)

**Implementation Status**:
- ✅ iOS: Distributed across views
- ⏳ Android: Pending

## 7. Onboarding

### 7.1 First-Time User Experience
**Description**: Guide new users through app setup.

**Onboarding Screens**:
1. Welcome and app purpose
2. Location permission request
3. Interest selection
4. Optional profile setup
5. Tutorial (how tours work)

**Requirements**:
- Skip option for returning users
- Single-time display
- Persistent completion state

**Implementation Status**:
- ✅ iOS: OnboardingView, OnboardingStorage
- ⏳ Android: Pending

## 8. Cost Optimization Features

### 8.1 Request Tracking
**Description**: Monitor API usage and costs.

**Tracking Metrics**:
- Requests per API source
- Cache hit/miss rates
- Daily/weekly/monthly totals
- Estimated costs

**Requirements**:
- Local analytics
- Console logging (development)
- Usage dashboard (future)

**Implementation Status**:
- 📋 iOS: Planned
- ⏳ Android: Pending

### 8.2 Rate Limiting
**Description**: Prevent excessive API calls.

**Limits**:
- Max requests per minute per source
- Daily quota enforcement
- Cooldown periods
- Queue requests when limit reached

**Implementation Status**:
- 📋 iOS: Planned
- ⏳ Android: Pending

### 8.3 Placeholder Images
**Description**: Category-based icons when images unavailable.

**Requirements**:
- SF Symbols (iOS) / Material Icons (Android)
- Color-coded by category
- Graceful degradation
- No API calls

**Implementation Status**:
- ✅ iOS: CategoryIcon in DiscoverView
- ⏳ Android: Pending

## Platform-Specific Features

### iOS Only
- SF Symbols for icons
- AVSpeechSynthesizer for TTS
- Apple Maps integration
- SwiftUI previews

### Android Only (Planned)
- Material Design 3
- Google Maps integration
- Android TextToSpeech
- Jetpack Compose previews

## Feature Parity Goals

All core features should be available on both platforms:
- ✅ POI discovery and search
- ✅ Audio tour narration
- ✅ Content enrichment
- ✅ Multi-source APIs
- ✅ Caching (memory + disk)
- ✅ User profiles
- ✅ Tour history

Platform-specific UI/UX variations are acceptable as long as functionality matches.
