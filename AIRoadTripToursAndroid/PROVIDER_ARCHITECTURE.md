# AI and TTS Provider Architecture

This document explains the multi-provider abstraction architecture for AI narration generation and text-to-speech services in the AI Road Trip Tours Android app.

## Overview

The app uses a provider abstraction pattern that allows easy switching between different AI and TTS services without changing application code. This provides flexibility to:

- Choose the best provider for your use case
- Switch providers based on cost, quality, or availability
- Test different providers in development
- Add new providers without modifying existing code

## Architecture Components

### Domain Layer (Interfaces)

**AIService** (`domain/src/main/java/com/airoadtrip/domain/repository/AIService.kt`)
- Interface for AI narration generation
- Methods: `generatePOINarration()`, `generateTourIntroduction()`, `generatePOITeaser()`, `generatePOIFacts()`

**TTSService** (`domain/src/main/java/com/airoadtrip/domain/repository/TTSService.kt`)
- Interface for text-to-speech conversion
- Methods: `textToSpeech()`, `getAvailableVoices()`, `getProviderName()`
- Data classes: `TTSAudio`, `TTSVoice`, `TTSOptions`, `VoiceGender`

### Data Layer (Implementations)

#### AI Providers

**OpenAIService** (`data/src/main/java/com/airoadtrip/data/ai/OpenAIService.kt`)
- Implements `AIService` using OpenAI GPT-4
- Uses `com.aallam.openai:openai-client` library
- Model: `gpt-4`
- Requires: `OPENAI_API_KEY`

**XAIService** (`data/src/main/java/com/airoadtrip/data/ai/xai/XAIService.kt`)
- Implements `AIService` using xAI Grok-4
- Uses Retrofit for REST API calls
- Model: `grok-4`
- API: `https://api.x.ai/v1/chat/completions`
- Requires: `XAI_API_KEY`

#### TTS Providers

**GoogleTTSService** (`data/src/main/java/com/airoadtrip/data/tts/google/GoogleTTSService.kt`)
- Implements `TTSService` using Google Cloud Text-to-Speech
- Uses Retrofit for REST API calls
- API: `https://texttospeech.googleapis.com/v1/text:synthesize`
- Default voice: `en-US-Neural2-C` (WaveNet quality)
- Requires: `GOOGLE_CLOUD_API_KEY`
- Free tier: 1-4 million characters/month

**OpenAI TTS** (Future)
- Planned implementation using OpenAI TTS API
- Not yet implemented

### Configuration

**ServiceProviderConfig** (`data/src/main/java/com/airoadtrip/data/config/ServiceProviderConfig.kt`)

Configuration constants for selecting providers:

```kotlin
object ServiceProviderConfig {
    // Change these to switch providers
    const val CURRENT_AI_PROVIDER = "XAI"           // "OPENAI" or "XAI"
    const val CURRENT_TTS_PROVIDER = "GOOGLE_CLOUD" // "GOOGLE_CLOUD" or "OPENAI"
}
```

### Dependency Injection

**AIModule** (`data/src/main/java/com/airoadtrip/data/di/AIModule.kt`)
- Provides configured `AIService` based on `CURRENT_AI_PROVIDER`
- Creates both OpenAI and xAI clients
- Returns selected provider implementation

**TTSModule** (`data/src/main/java/com/airoadtrip/data/di/TTSModule.kt`)
- Provides configured `TTSService` based on `CURRENT_TTS_PROVIDER`
- Creates Google Cloud TTS client
- Returns selected provider implementation

## How to Switch Providers

### 1. Configure API Keys

Edit `gradle.properties`:

```properties
# For OpenAI (optional if using xAI)
OPENAI_API_KEY=sk-...

# For xAI (current default for AI)
XAI_API_KEY=xai-...

# For Google Cloud TTS (current default for TTS)
GOOGLE_CLOUD_API_KEY=AIza...
```

### 2. Select Provider

Edit `data/src/main/java/com/airoadtrip/data/config/ServiceProviderConfig.kt`:

```kotlin
object ServiceProviderConfig {
    // Change to "OPENAI" to use OpenAI GPT-4
    // Change to "XAI" to use xAI Grok-4 (current)
    const val CURRENT_AI_PROVIDER = "XAI"

    // Change to "GOOGLE_CLOUD" for Google TTS (current)
    // Change to "OPENAI" for OpenAI TTS (when implemented)
    const val CURRENT_TTS_PROVIDER = "GOOGLE_CLOUD"
}
```

### 3. Rebuild

Rebuild the project in Android Studio:
- **Build → Make Project** (Cmd+F9)

The app now uses the selected providers without any code changes.

## Provider Comparison

### AI Narration Providers

| Provider | Model | Strengths | Cost | Notes |
|----------|-------|-----------|------|-------|
| **xAI** | grok-4 | Fast, conversational, up-to-date knowledge | Competitive | Current default |
| **OpenAI** | gpt-4 | Proven quality, reliable | $0.03/1K tokens | Well-tested |

### TTS Providers

| Provider | Quality | Free Tier | Cost | Notes |
|----------|---------|-----------|------|-------|
| **Google Cloud TTS** | High (WaveNet, Neural2) | 1-4M chars/month | $4-16/M chars | Current default, best for development |
| **OpenAI TTS** | Good | None | $15-30/M chars | Planned, simpler API |

## API Key Setup Instructions

### xAI API Key

1. Visit https://console.x.ai
2. Sign in with X/Twitter account
3. Navigate to API Keys section
4. Create new API key
5. Copy key starting with `xai-...`
6. Add to `gradle.properties`: `XAI_API_KEY=xai-...`

### Google Cloud TTS API Key

1. Visit https://console.cloud.google.com
2. Create or select a project
3. Enable "Cloud Text-to-Speech API"
4. Go to **APIs & Services → Credentials**
5. Create API key
6. Restrict key to "Cloud Text-to-Speech API" (recommended)
7. Copy key starting with `AIza...`
8. Add to `gradle.properties`: `GOOGLE_CLOUD_API_KEY=AIza...`

### OpenAI API Key (Optional)

1. Visit https://platform.openai.com/api-keys
2. Create new API key
3. Copy key starting with `sk-...`
4. Add to `gradle.properties`: `OPENAI_API_KEY=sk-...`

## Usage in Application Code

The application code doesn't need to know which provider is being used. It simply injects the interface:

```kotlin
@Inject
lateinit var aiService: AIService  // Could be OpenAI or xAI

@Inject
lateinit var ttsService: TTSService  // Could be Google Cloud or OpenAI

// Use the services
val narrationResult = aiService.generatePOINarration(poi, context, style)
val audioResult = ttsService.textToSpeech(narrationText)
```

Hilt automatically provides the configured implementation.

## Adding New Providers

To add a new AI provider:

1. Create implementation class in `data/src/main/java/com/airoadtrip/data/ai/newprovider/`
2. Implement the `AIService` interface
3. Add provider to `AIProvider` enum in `ServiceProviderConfig`
4. Update `provideAIService()` in `AIModule` to support new provider
5. Add API key to `gradle.properties` and `build.gradle.kts`

To add a new TTS provider:

1. Create implementation class in `data/src/main/java/com/airoadtrip/data/tts/newprovider/`
2. Implement the `TTSService` interface
3. Add provider to `TTSProvider` enum in `ServiceProviderConfig`
4. Update `provideTTSService()` in `TTSModule` to support new provider
5. Add API key to `gradle.properties` and `build.gradle.kts`

## Testing Different Providers

To test a provider switch:

1. Update `CURRENT_AI_PROVIDER` or `CURRENT_TTS_PROVIDER` in `ServiceProviderConfig.kt`
2. Ensure the corresponding API key is configured in `gradle.properties`
3. Rebuild the project
4. Run the app
5. Generate narrations or TTS audio
6. Verify the correct provider is being used (check logs for provider name)

## Current Configuration

**Default AI Provider:** xAI (Grok-4)
**Default TTS Provider:** Google Cloud TTS

This configuration provides:
- Cost-effective AI narration with Grok-4
- High-quality TTS with generous free tier
- Easy switching to OpenAI if needed
- Future-proof architecture for new providers
