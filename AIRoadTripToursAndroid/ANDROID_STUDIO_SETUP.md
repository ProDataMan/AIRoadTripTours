# Android Studio Setup Guide

**Last Updated**: January 7, 2026

This guide walks you through loading the AI Road Trip Tours Android app in Android Studio and running it on an emulator.

---

## Step 1: Open Project in Android Studio

### Method 1: From Android Studio Welcome Screen
1. Launch **Android Studio**
2. Click **Open** on the welcome screen
3. Navigate to: `/Users/baysideuser/GitRepos/AIRoadTripTours/AIRoadTripToursAndroid`
4. Click **Open**

### Method 2: From Finder
1. Navigate to the project folder in Finder
2. Right-click on the `AIRoadTripToursAndroid` folder
3. Select **Open With** → **Android Studio**

### What Happens Next
- Android Studio will index the project files (this may take 1-2 minutes)
- Gradle will automatically sync and download dependencies (3-5 minutes on first run)
- You'll see a progress bar at the bottom: "Gradle Build Running..."

---

## Step 2: Wait for Gradle Sync

### Expected Process
1. **Gradle Wrapper Download**: If gradlew is missing, Android Studio will download it automatically
2. **Dependency Resolution**: Gradle will download all required libraries
3. **Build Configuration**: Project modules will be configured

### Success Indicators
- ✅ Status bar shows: "Gradle build finished"
- ✅ "Build" tab shows no errors
- ✅ File tree appears in Project panel on the left

### If You See Errors
Check the "Build" tab at the bottom of Android Studio and look for:

**Missing SDK Error**:
```
Failed to find target with hash string 'android-34'
```
**Solution**:
- Click **Tools** → **SDK Manager**
- Under **SDK Platforms**, check **Android 14.0 (API 34)**
- Click **Apply** and wait for download

**JDK Version Error**:
```
Unsupported Java Version
```
**Solution**:
- Click **File** → **Project Structure** → **SDK Location**
- Set **Gradle JDK** to **JDK 17** or higher
- Click **Apply**

---

## Step 3: Configure API Keys (Optional but Recommended)

The app will run without API keys but features will be limited.

### Already Configured
✅ **Google Places API**: Already set in `gradle.properties`
```
GOOGLE_PLACES_API_KEY=AIzaSyAC7c88eibag7ulCAc4z1n1OZ5AJYiS_aM
```

### Need to Configure
❌ **OpenAI API Key**: Required for AI narration features (Sprint 5)

### How to Add OpenAI API Key
1. Get a key from: https://platform.openai.com/api-keys
2. Open `gradle.properties` in Android Studio
3. Replace the placeholder:
   ```properties
   OPENAI_API_KEY=sk-your-actual-openai-key-here
   ```
4. Click **File** → **Sync Project with Gradle Files**

### Skip for Now
You can skip OpenAI API key configuration for initial testing. The app will use fallback narrations.

---

## Step 4: Set Up Android Emulator

### Check Existing Emulators
1. Click the **Device Manager** icon in the toolbar (looks like a phone with Android logo)
   - Or: **Tools** → **Device Manager**
2. If you see an emulator listed, skip to Step 5

### Create a New Emulator
1. In **Device Manager**, click **Create Device**
2. **Select Hardware**:
   - Choose **Pixel 6** (recommended for modern Android testing)
   - Click **Next**
3. **System Image**:
   - Select **API Level 34** (Android 14.0)
   - If not downloaded, click **Download** next to it
   - Click **Next**
4. **AVD Configuration**:
   - Name: `Pixel_6_API_34`
   - Graphics: **Hardware - GLES 2.0**
   - Click **Finish**

### Recommended Emulator Settings
After creation, click the **Edit** (pencil icon) next to your emulator:
- **RAM**: 2048 MB (minimum)
- **VM Heap**: 256 MB
- **Internal Storage**: 2048 MB
- **SD Card**: 512 MB
- **Enable Device Frame**: Check this for realistic preview

---

## Step 5: Build the Project

Before running, let's verify the project builds successfully.

### Build Steps
1. Click **Build** → **Make Project** (or press `⌘F9` on Mac, `Ctrl+F9` on Windows/Linux)
2. Wait for build to complete (1-3 minutes on first build)
3. Check the **Build** tab at the bottom

### Success Indicators
```
BUILD SUCCESSFUL in 1m 23s
```

### Common Build Errors

**Error: Cannot find symbol**
```
error: cannot find symbol class PreferencesManager
```
**Solution**: Click **File** → **Invalidate Caches** → **Invalidate and Restart**

**Error: Duplicate class**
```
Duplicate class found in modules
```
**Solution**: Click **Build** → **Clean Project**, then **Build** → **Rebuild Project**

**Error: Kotlin version mismatch**
```
This version of Kotlin is not supported
```
**Solution**: Check `build.gradle.kts` files have consistent Kotlin version (should be 1.9.20)

---

## Step 6: Run the App

### Start the App
1. Select your emulator from the device dropdown in the toolbar
   - Should show: `Pixel_6_API_34` or your emulator name
2. Click the **Run** button (green play icon) or press `⌘R` (Mac) / `Ctrl+R` (Windows/Linux)
3. Wait for emulator to boot (30-60 seconds on first launch)

### What to Expect

**First Launch - Emulator Boot**:
- Emulator window opens
- Shows Android boot animation
- Reaches home screen (may take 30-60 seconds)

**App Installation**:
- Status shows: "Installing APK..."
- Status shows: "Launching app..."

**App Startup**:
- Splash screen appears briefly
- **Onboarding screen** should appear (Sprint 6 feature)
  - Page 1: Welcome to AI Road Trip Tours
  - Page 2: Features overview
  - Page 3: Interest selection
  - Page 4: Location permissions

### Expected Flow
1. ✅ **Onboarding Screen** appears (first time users)
2. Navigate through 4 pages using "Next" button
3. Select interests on page 3
4. Complete onboarding → **Discover Screen** appears
5. **Discover Screen** shows:
   - Map view (may show default location without GPS)
   - "Nearby Points of Interest" section
   - Bottom navigation bar

---

## Step 7: Test Basic Features

### Onboarding Flow
- [ ] Can navigate between onboarding pages
- [ ] Can select/deselect interests
- [ ] "Skip" button works on first page
- [ ] "Get Started" completes onboarding

### Discover Screen
- [ ] Map loads (may need location permission)
- [ ] Bottom navigation visible
- [ ] Profile icon in top bar

### Profile Screen
- [ ] Click profile icon → Profile screen appears
- [ ] Shows user name (or "Guest")
- [ ] Can navigate to Settings
- [ ] Can navigate to Tour History

### Settings Screen
- [ ] All settings sections visible
- [ ] Can toggle switches
- [ ] Can adjust sliders
- [ ] Narrator style dialog works
- [ ] Interests dialog works

### Tour History
- [ ] Shows "No Tour History" message (empty state)
- [ ] Refresh button works

---

## Troubleshooting

### Emulator Won't Start
**Symptom**: Emulator window opens but shows black screen
**Solution**:
1. Close emulator
2. In Device Manager, click **Cold Boot Now** on your emulator
3. Wait 60-90 seconds

### App Crashes on Launch
**Check Logcat**:
1. Click **Logcat** tab at bottom of Android Studio
2. Filter by package name: `com.airoadtrip`
3. Look for red error messages

**Common Crash Causes**:
- Missing API keys → Check `gradle.properties`
- Missing permissions → Check `AndroidManifest.xml`
- Null pointer exceptions → Check Logcat for stack trace

### Location Not Working
**Symptom**: Map shows ocean or default location
**Solution**:
1. In emulator, click the **...** (More) button on the side panel
2. Click **Location**
3. Enter coordinates or select a location
4. Click **Send**

**Recommended Test Location**:
- **San Francisco**: 37.7749, -122.4194
- **New York**: 40.7128, -74.0060
- **Los Angeles**: 34.0522, -118.2437

### Gradle Sync Fails
**Symptom**: "Gradle sync failed" error
**Solutions**:
1. **Check Internet Connection**: Gradle needs to download dependencies
2. **Clear Gradle Cache**:
   - Close Android Studio
   - Delete: `~/.gradle/caches/`
   - Reopen project
3. **Update Gradle**:
   - Open `gradle/wrapper/gradle-wrapper.properties`
   - Update `distributionUrl` to latest 8.x version

### Build is Slow
**Speed Up Builds**:
1. **Increase Heap Size**:
   - Edit `gradle.properties`
   - Change: `org.gradle.jvmargs=-Xmx4096m` (increase to 4GB)
2. **Enable Parallel Builds**:
   - Already enabled: `org.gradle.parallel=true`
3. **Use Build Cache**:
   - Already enabled: `org.gradle.caching=true`

---

## Keyboard Shortcuts

### Essential Shortcuts
- **Build Project**: `⌘F9` (Mac) / `Ctrl+F9` (Windows/Linux)
- **Run App**: `⌘R` (Mac) / `Shift+F10` (Windows/Linux)
- **Stop App**: `⌘F2` (Mac) / `Ctrl+F2` (Windows/Linux)
- **Open Device Manager**: `Tools` → `Device Manager`
- **View Logcat**: `⌘6` (Mac) / `Alt+6` (Windows/Linux)
- **Search Everywhere**: Double `Shift`

### Navigation
- **Go to File**: `⌘O` (Mac) / `Ctrl+N` (Windows/Linux)
- **Go to Class**: `⌘N` (Mac) / `Ctrl+Shift+N` (Windows/Linux)
- **Recent Files**: `⌘E` (Mac) / `Ctrl+E` (Windows/Linux)

---

## Next Steps

Once the app is running successfully:

1. **Test All Onboarding Pages**: Navigate through complete flow
2. **Configure User Preferences**: Set narrator style, interests
3. **Test Settings**: Toggle various preferences
4. **Grant Location Permission**: Enable location for full functionality
5. **Try Discovering POIs**: Use the Discover screen to find nearby places

### Optional: Test AI Narration
If you added an OpenAI API key:
1. Discover some POIs
2. Start a tour
3. Listen to AI-generated narrations

### Report Issues
If you encounter any issues:
1. Check Logcat for errors
2. Note the exact steps to reproduce
3. Check if it's related to missing API keys

---

## Summary Checklist

- [ ] Project opens in Android Studio
- [ ] Gradle sync completes successfully
- [ ] Android SDK API 34 installed
- [ ] Emulator created and boots successfully
- [ ] Project builds without errors
- [ ] App installs on emulator
- [ ] Onboarding screen appears
- [ ] Can navigate to all screens
- [ ] All features are testable

**You're ready to develop!** 🎉
