# Build and Run Guide - AI Road Trip Tours Android

**Version**: 1.0.0-MVP
**Last Updated**: January 7, 2026

---

## Table of Contents

1. [Prerequisites](#prerequisites)
2. [Initial Setup](#initial-setup)
3. [API Key Configuration](#api-key-configuration)
4. [Building the Project](#building-the-project)
5. [Running the App](#running-the-app)
6. [Development Workflow](#development-workflow)
7. [Build Variants](#build-variants)
8. [Troubleshooting](#troubleshooting)

---

## Prerequisites

### Required Software

**Android Studio**:
- Version: Hedgehog (2023.1.1) or later
- Download: [developer.android.com/studio](https://developer.android.com/studio)

**Android SDK**:
- SDK Platform: Android 14.0 (API 34)
- Build Tools: 34.0.0 or later
- Install via Android Studio SDK Manager

**Java Development Kit**:
- JDK 17 (LTS) required
- Verify: `java -version` should show 17.x.x
- Download: [adoptium.net](https://adoptium.net/) if needed

**Gradle**:
- Version: 8.2+ (included with project)
- Wrapper: `./gradlew` (Linux/Mac) or `gradlew.bat` (Windows)

### Optional Tools

**Git**: For version control
```bash
git --version
```

**ADB (Android Debug Bridge)**: For device communication
```bash
adb version
```

**Emulator**: Android Virtual Device (AVD) via Android Studio

---

## Initial Setup

### 1. Clone the Repository

```bash
# HTTPS
git clone https://github.com/yourusername/AIRoadTripToursAndroid.git
cd AIRoadTripToursAndroid

# SSH (if configured)
git clone git@github.com:yourusername/AIRoadTripToursAndroid.git
cd AIRoadTripToursAndroid
```

### 2. Open in Android Studio

1. Launch Android Studio
2. Select **File → Open**
3. Navigate to `AIRoadTripToursAndroid` folder
4. Click **OK**
5. Wait for Gradle sync to complete (2-5 minutes first time)

### 3. Verify Gradle Wrapper

```bash
# Make gradlew executable (Mac/Linux only)
chmod +x gradlew

# Test gradle wrapper
./gradlew --version

# Expected output:
# Gradle 8.2
# Kotlin: 1.9.20
# JVM: 17.0.x
```

---

## API Key Configuration

### Required API Keys

**Google Places API Key** (Required):
1. Go to [Google Cloud Console](https://console.cloud.google.com/)
2. Create a new project or select existing
3. Enable the following APIs:
   - **Places API**
   - **Maps SDK for Android**
   - **Geocoding API**
4. Navigate to **Credentials**
5. Click **Create Credentials → API Key**
6. Restrict the key:
   - **Application restrictions**: Android apps
   - **Package name**: `com.airoadtrip`
   - **SHA-1 certificate fingerprint**: Your debug keystore SHA-1
7. Copy the API key

**Get Debug SHA-1**:
```bash
# Mac/Linux
keytool -list -v -keystore ~/.android/debug.keystore -alias androiddebugkey -storepass android -keypass android

# Windows
keytool -list -v -keystore "%USERPROFILE%\.android\debug.keystore" -alias androiddebugkey -storepass android -keypass android

# Look for: SHA1: XX:XX:XX:XX:...
```

### Optional API Keys

**Yelp API** (Deprecated - not actively used):
- Get key: [yelp.com/developers](https://www.yelp.com/developers)

**OpenWeatherMap API** (Optional - using Open-Meteo instead):
- Get key: [openweathermap.org/api](https://openweathermap.org/api)

**News API** (Future feature):
- Get key: [newsapi.org](https://newsapi.org/)

### Configure API Keys

#### Option 1: Create gradle.properties (Recommended)

```bash
# Copy template
cp gradle.properties.example gradle.properties

# Edit gradle.properties
nano gradle.properties  # or use any text editor
```

Add your keys:
```properties
GOOGLE_PLACES_API_KEY=AIzaSyC_your_actual_key_here
YELP_API_KEY=your_yelp_key_here
OPENWEATHERMAP_API_KEY=your_weather_key_here
NEWS_API_KEY=your_news_key_here
```

#### Option 2: Environment Variables

```bash
# Mac/Linux: Add to ~/.bashrc or ~/.zshrc
export GOOGLE_PLACES_API_KEY="AIzaSyC_your_actual_key_here"
export YELP_API_KEY="your_yelp_key_here"

# Windows: Set via System Properties
setx GOOGLE_PLACES_API_KEY "AIzaSyC_your_actual_key_here"
```

#### Verify Configuration

```bash
# Build should succeed if keys are configured
./gradlew assembleDebug

# Check if keys are included in BuildConfig
# Keys should NOT be empty strings
```

---

## Building the Project

### Build All Modules

```bash
# Clean build (removes all build artifacts)
./gradlew clean

# Build debug APK
./gradlew assembleDebug

# Build release APK (requires signing config)
./gradlew assembleRelease

# Build all variants
./gradlew build
```

### Build Specific Modules

```bash
# Build app module only
./gradlew :app:assembleDebug

# Build domain module
./gradlew :domain:build

# Build data module
./gradlew :data:build

# Build core module
./gradlew :core:build
```

### Build Output Locations

```
app/build/outputs/apk/
├── debug/
│   └── app-debug.apk           # Debug build (signed with debug key)
└── release/
    └── app-release-unsigned.apk # Unsigned release build
```

### Build Performance

**First Build**: 3-5 minutes (downloads dependencies)
**Incremental Build**: 10-30 seconds (only changed modules)
**Clean Build**: 1-2 minutes

**Optimize Build Speed**:
```properties
# In gradle.properties
org.gradle.jvmargs=-Xmx4096m -Dfile.encoding=UTF-8
org.gradle.parallel=true
org.gradle.caching=true
org.gradle.configuration-cache=true
```

---

## Running the App

### On Physical Device

#### Setup Device
1. Enable **Developer Options**:
   - Go to **Settings → About Phone**
   - Tap **Build Number** 7 times
   - Developer Options now available

2. Enable **USB Debugging**:
   - Go to **Settings → Developer Options**
   - Enable **USB Debugging**

3. Connect Device:
   - Connect via USB cable
   - Allow USB debugging prompt on device

4. Verify Connection:
```bash
adb devices

# Expected output:
# List of devices attached
# ABC123456789    device
```

#### Install and Run
```bash
# Install debug APK
./gradlew installDebug

# Install and run
./gradlew installDebug
adb shell am start -n com.airoadtrip/.MainActivity

# Or use Android Studio:
# Run → Run 'app' (Shift+F10)
```

### On Emulator

#### Create Emulator
1. **Android Studio → Tools → Device Manager**
2. Click **Create Device**
3. Select **Phone → Pixel 5**
4. Select **System Image → API 34 (Android 14)**
5. Click **Next → Finish**

#### Recommended Emulator Settings
- **Device**: Pixel 5
- **API Level**: 34 (Android 14)
- **RAM**: 2048 MB
- **Internal Storage**: 2048 MB
- **Graphics**: Hardware - GLES 2.0

#### Start Emulator
```bash
# List available emulators
emulator -list-avds

# Start emulator
emulator -avd Pixel_5_API_34 -netdelay none -netspeed full

# Or use Android Studio:
# Device Manager → Click Play button
```

#### Install on Emulator
```bash
# Install debug APK
./gradlew installDebug

# Or use Android Studio Run button
```

### First Launch Setup

1. **Grant Location Permission**:
   - Tap **Allow** when prompted
   - Or: Settings → Apps → AI Road Trip Tours → Permissions → Location → Allow all the time

2. **Grant Notification Permission** (Android 13+):
   - Tap **Allow** when prompted
   - Required for background audio notifications

3. **Enable Google Play Services** (Emulator):
   - Emulator may need Google Play image
   - Select "Play Store" system image when creating AVD

4. **Configure TTS** (if needed):
   - Settings → Accessibility → Text-to-Speech
   - Install Google TTS if not present

---

## Development Workflow

### Typical Development Cycle

```bash
# 1. Make code changes in Android Studio

# 2. Run tests
./gradlew :domain:test

# 3. Build and install
./gradlew installDebug

# 4. Run on device/emulator
# (Android Studio handles this automatically with Run button)

# 5. View logs
adb logcat | grep "AIRoadTrip"
```

### Hot Reload (Compose)

Jetpack Compose supports **Live Edit** in Android Studio:
1. Make changes to `@Composable` functions
2. Changes apply instantly to running app
3. No need to rebuild/reinstall

**Enable Live Edit**:
- Settings → Build, Execution, Deployment → Debugger → Live Edit
- Check "Enable Live Edit"

### Debugging

**Attach Debugger**:
1. Set breakpoints in code
2. Run → Debug 'app' (Shift+F9)
3. App pauses at breakpoints
4. Use debug controls to step through

**View Logs**:
```bash
# All logs
adb logcat

# Filter by tag
adb logcat -s "AIRoadTrip"

# Filter by priority (V=Verbose, D=Debug, I=Info, W=Warn, E=Error)
adb logcat *:E

# Clear logs
adb logcat -c
```

**Useful Log Tags**:
- `AudioTourManager`: Tour orchestration
- `ProximityMonitor`: Distance calculations
- `TTSService`: Text-to-speech operations
- `TourAudioService`: Foreground service
- `DiscoverViewModel`: POI discovery
- `TourViewModel`: Active tour

### Code Formatting

**Kotlin Code Style**:
```bash
# Format code (requires ktlint plugin)
./gradlew ktlintFormat

# Check formatting
./gradlew ktlintCheck
```

**Android Studio Auto-Format**:
- Mac: `Cmd + Option + L`
- Windows/Linux: `Ctrl + Alt + L`

---

## Build Variants

### Debug Build

**Characteristics**:
- Debuggable: Yes
- Minification: Disabled
- ProGuard: Disabled
- Signing: Debug keystore
- BuildConfig.DEBUG: true

**Use Cases**:
- Development
- Testing
- Debugging

**Build**:
```bash
./gradlew assembleDebug
./gradlew installDebug
```

### Release Build

**Characteristics**:
- Debuggable: No
- Minification: Enabled (R8)
- ProGuard: Enabled
- Signing: Release keystore (required)
- BuildConfig.DEBUG: false

**Use Cases**:
- Production
- Google Play Store distribution
- Beta testing

**Build**:
```bash
# Unsigned (won't install)
./gradlew assembleRelease

# Signed (requires keystore configuration)
./gradlew assembleRelease
```

### Release Signing Configuration

Create `keystore.properties` in project root:
```properties
storeFile=/path/to/your/keystore.jks
storePassword=your_store_password
keyAlias=your_key_alias
keyPassword=your_key_password
```

Update `app/build.gradle.kts`:
```kotlin
signingConfigs {
    create("release") {
        val keystorePropertiesFile = rootProject.file("keystore.properties")
        val keystoreProperties = Properties()
        keystoreProperties.load(FileInputStream(keystorePropertiesFile))

        storeFile = file(keystoreProperties["storeFile"] as String)
        storePassword = keystoreProperties["storePassword"] as String
        keyAlias = keystoreProperties["keyAlias"] as String
        keyPassword = keystoreProperties["keyPassword"] as String
    }
}

buildTypes {
    release {
        signingConfig = signingConfigs.getByName("release")
        // ...
    }
}
```

### Generate Keystore

```bash
keytool -genkey -v -keystore release-key.jks -keyalg RSA -keysize 2048 -validity 10000 -alias airoadtrip-release

# Follow prompts to set passwords
# Store keystore securely (DO NOT commit to git)
```

---

## Troubleshooting

### Build Issues

#### Gradle Sync Failed

**Problem**: `Could not resolve all dependencies`

**Solutions**:
```bash
# Refresh dependencies
./gradlew --refresh-dependencies

# Clear Gradle cache
./gradlew clean
./gradlew cleanBuildCache

# Restart Gradle daemon
./gradlew --stop
./gradlew build
```

#### API Key Issues

**Problem**: `GOOGLE_PLACES_API_KEY is not defined`

**Solution**: Verify `gradle.properties` exists with correct keys
```bash
cat gradle.properties | grep GOOGLE_PLACES_API_KEY
```

**Problem**: API requests fail with `REQUEST_DENIED`

**Solutions**:
1. Verify API is enabled in Google Cloud Console
2. Check API key restrictions match package name and SHA-1
3. Wait 5-10 minutes for key activation

#### Out of Memory

**Problem**: `java.lang.OutOfMemoryError: Java heap space`

**Solution**: Increase heap size in `gradle.properties`
```properties
org.gradle.jvmargs=-Xmx4096m -Dfile.encoding=UTF-8
```

### Runtime Issues

#### App Crashes on Launch

**Check Logcat**:
```bash
adb logcat -c  # Clear logs
adb logcat | grep "AndroidRuntime"  # View crash logs
```

**Common Causes**:
1. Missing API keys → Check BuildConfig
2. Location permission denied → Grant in settings
3. Google Play Services missing → Install on emulator
4. TTS not available → Install Google TTS

#### Location Not Working

**Solutions**:
1. Grant location permission: Settings → Apps → Permissions
2. Enable location services: Settings → Location
3. On emulator: Send fake GPS coordinates
   ```bash
   # Enable mock location
   adb shell settings put global mock_location_app com.airoadtrip

   # Send location (San Francisco)
   adb emu geo fix -122.4194 37.7749
   ```

#### TTS Not Working

**Solutions**:
1. Install Google TTS: Play Store → Google Text-to-Speech
2. Enable TTS: Settings → Accessibility → Text-to-Speech
3. Download English language pack
4. Restart app after installation

#### Background Audio Stops

**Solutions**:
1. Grant notification permission (Android 13+)
2. Disable battery optimization:
   - Settings → Battery → Battery Optimization
   - Find "AI Road Trip Tours"
   - Select "Don't optimize"
3. Keep app in foreground on older devices

### Performance Issues

#### Slow Build Times

**Solutions**:
```properties
# gradle.properties
org.gradle.parallel=true
org.gradle.caching=true
org.gradle.configuration-cache=true
org.gradle.jvmargs=-Xmx4096m

# Disable unused build features
android.defaults.buildfeatures.aidl=false
android.defaults.buildfeatures.renderscript=false
```

#### App Runs Slowly

**Solutions**:
1. Use release build for testing performance
2. Enable hardware acceleration on emulator
3. Test on physical device
4. Profile with Android Studio Profiler

---

## Quick Command Reference

```bash
# Setup
./gradlew --version                    # Verify gradle
cp gradle.properties.example gradle.properties  # Configure API keys

# Build
./gradlew clean                        # Clean build artifacts
./gradlew build                        # Build all variants
./gradlew assembleDebug                # Build debug APK

# Test
./gradlew test                         # Run unit tests
./gradlew :domain:test                 # Run domain tests
./gradlew connectedAndroidTest         # Run instrumentation tests

# Install & Run
./gradlew installDebug                 # Install debug APK
adb devices                            # List connected devices
adb logcat                             # View logs

# Emulator
emulator -list-avds                    # List emulators
emulator -avd Pixel_5_API_34           # Start emulator
adb emu geo fix -122.4194 37.7749      # Send GPS coordinates

# Maintenance
./gradlew --stop                       # Stop Gradle daemon
./gradlew --refresh-dependencies       # Refresh dependencies
./gradlew cleanBuildCache              # Clear build cache
```

---

## Build Configuration Summary

**Gradle Version**: 8.2
**Android Gradle Plugin**: 8.2.0
**Kotlin Version**: 1.9.20
**Compile SDK**: 34 (Android 14)
**Min SDK**: 26 (Android 8.0)
**Target SDK**: 34 (Android 14)
**JDK Version**: 17

**Key Dependencies**:
- Jetpack Compose: 2023.10.01 BOM
- Hilt: 2.48
- Google Play Services: 21.0.1 (Location), 18.2.0 (Maps)
- Kotlin Coroutines: 1.7.3
- Retrofit: 2.9.0
- Room: 2.6.0

---

**Build Status**: ✅ **MVP Ready**
**Last Verified**: January 7, 2026
**Next Steps**: See [TESTING_GUIDE.md](TESTING_GUIDE.md) for testing instructions

For architecture details, see [MVP_COMPLETE.md](MVP_COMPLETE.md)
For sprint documentation, see [SPRINT_X_COMPLETE.md](SPRINT_1_COMPLETE.md)
