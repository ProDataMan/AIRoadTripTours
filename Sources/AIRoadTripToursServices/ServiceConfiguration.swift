import Foundation

/// Configuration for external service API keys
public struct ServiceConfiguration {

    /// Load environment variables from .env file
    /// Call this once at app startup
    public static func loadEnvironment() {
        EnvironmentLoader.loadDotEnv()
    }

    /// Google Places API key for fetching POI images
    /// To obtain an API key:
    /// 1. Go to https://console.cloud.google.com/
    /// 2. Create a new project or select an existing one
    /// 3. Enable the "Places API" and "Places API (New)"
    /// 4. Create credentials (API Key)
    /// 5. Restrict the key to Places API for security
    /// 6. Add to .env file: GOOGLE_PLACES_API_KEY=your-key-here
    public static var googlePlacesAPIKey: String {
        // Try environment variable (set from .env file or system)
        if let envKey = ProcessInfo.processInfo.environment["GOOGLE_PLACES_API_KEY"], !envKey.isEmpty {
            return envKey
        }

        // No key found
        return "YOUR_GOOGLE_PLACES_API_KEY"
    }

    /// Check if Google Places API is configured
    public static var isGooglePlacesConfigured: Bool {
        let key = googlePlacesAPIKey
        return !key.isEmpty && key != "YOUR_GOOGLE_PLACES_API_KEY"
    }

    /// Yelp Fusion API key for fetching business data and images (FREE - 5,000 calls/day)
    /// To obtain an API key:
    /// 1. Go to https://www.yelp.com/developers/v3/manage_app
    /// 2. Create a new app
    /// 3. Copy your API Key
    /// 4. Add to .env file: YELP_API_KEY=your-key-here
    public static var yelpAPIKey: String {
        // Try environment variable (set from .env file or system)
        if let envKey = ProcessInfo.processInfo.environment["YELP_API_KEY"], !envKey.isEmpty {
            return envKey
        }

        // No key found
        return "YOUR_YELP_API_KEY_HERE"
    }

    /// Check if Yelp API is configured
    public static var isYelpConfigured: Bool {
        let key = yelpAPIKey
        return !key.isEmpty && key != "YOUR_YELP_API_KEY_HERE"
    }

    /// OpenWeatherMap API key for weather data (FREE - 1,000 calls/day)
    /// To obtain an API key:
    /// 1. Go to https://home.openweathermap.org/users/sign_up
    /// 2. Create account and verify email
    /// 3. Go to API Keys section
    /// 4. Copy your API key
    /// 5. Add to .env file: OPENWEATHERMAP_API_KEY=your-key-here
    public static var openWeatherMapAPIKey: String {
        // Try environment variable (set from .env file or system)
        if let envKey = ProcessInfo.processInfo.environment["OPENWEATHERMAP_API_KEY"], !envKey.isEmpty {
            return envKey
        }

        // No key found
        return "YOUR_OPENWEATHERMAP_API_KEY_HERE"
    }

    /// Check if OpenWeatherMap API is configured
    public static var isOpenWeatherMapConfigured: Bool {
        let key = openWeatherMapAPIKey
        return !key.isEmpty && key != "YOUR_OPENWEATHERMAP_API_KEY_HERE"
    }

    /// News API key for recent news articles (FREE - 100 calls/day)
    /// To obtain an API key:
    /// 1. Go to https://newsapi.org/register
    /// 2. Create account
    /// 3. Copy your API key from dashboard
    /// 4. Add to .env file: NEWS_API_KEY=your-key-here
    public static var newsAPIKey: String {
        // Try environment variable (set from .env file or system)
        if let envKey = ProcessInfo.processInfo.environment["NEWS_API_KEY"], !envKey.isEmpty {
            return envKey
        }

        // No key found
        return "YOUR_NEWS_API_KEY_HERE"
    }

    /// Check if News API is configured
    public static var isNewsAPIConfigured: Bool {
        let key = newsAPIKey
        return !key.isEmpty && key != "YOUR_NEWS_API_KEY_HERE"
    }

    /// xAI (Grok) API key for AI narration generation
    /// To obtain an API key:
    /// 1. Go to https://console.x.ai
    /// 2. Create account and add billing/credits
    /// 3. Generate API key
    /// 4. Add to .env file: XAI_API_KEY=your-key-here
    /// Model: grok-4
    /// Temperature: 0.8 (higher creativity for engaging narratives)
    public static var xaiAPIKey: String {
        // Try environment variable (set from .env file or system)
        if let envKey = ProcessInfo.processInfo.environment["XAI_API_KEY"], !envKey.isEmpty {
            return envKey
        }

        // No key found
        return "YOUR_XAI_API_KEY_HERE"
    }

    /// Check if xAI API is configured
    public static var isXAIConfigured: Bool {
        let key = xaiAPIKey
        return !key.isEmpty && key != "YOUR_XAI_API_KEY_HERE"
    }

    /// Google Cloud TTS API key for text-to-speech
    /// To obtain an API key:
    /// 1. Go to https://console.cloud.google.com/apis/credentials
    /// 2. Enable Cloud Text-to-Speech API
    /// 3. Create API key
    /// 4. Add to .env file: GOOGLE_CLOUD_API_KEY=your-key-here
    public static var googleCloudAPIKey: String {
        // Try environment variable (set from .env file or system)
        if let envKey = ProcessInfo.processInfo.environment["GOOGLE_CLOUD_API_KEY"], !envKey.isEmpty {
            return envKey
        }

        // No key found
        return "YOUR_GOOGLE_CLOUD_API_KEY_HERE"
    }

    /// Check if Google Cloud TTS API is configured
    public static var isGoogleCloudConfigured: Bool {
        let key = googleCloudAPIKey
        return !key.isEmpty && key != "YOUR_GOOGLE_CLOUD_API_KEY_HERE"
    }
}

