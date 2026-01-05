# Getting API Keys for AI Road Trip Tours

This guide provides step-by-step instructions for obtaining all FREE API keys used in the app.

## Overview of APIs Used

| API | Cost | Daily Limit | Purpose |
|-----|------|-------------|---------|
| Yelp Fusion API | FREE | 5,000 calls | Business photos, reviews, ratings |
| Wikipedia API | FREE | Unlimited | Articles, history, cultural content |
| OpenWeatherMap | FREE | 1,000 calls | Current weather, climate data |
| News API | FREE | 100 calls | Recent news about locations |
| Google Places API | PAID | Pay per use | Fallback for images (last resort) |

## 1. Yelp Fusion API (FREE - 5,000 calls/day)

**Purpose**: Business photos, reviews, ratings, hours, price level

### Steps to Get Your Yelp API Key:

1. **Create a Yelp Account** (if you don't have one)
   - Go to https://www.yelp.com
   - Click "Sign Up" in the top right
   - Complete registration

2. **Access the Developer Portal**
   - Go to https://www.yelp.com/developers
   - Click "Get Started" or "Manage App"
   - You'll be redirected to: https://www.yelp.com/developers/v3/manage_app

3. **Create a New App**
   - Click "Create New App" button
   - Fill out the form:
     - **App Name**: AI Road Trip Tours (or any name)
     - **Industry**: Travel & Transportation
     - **Company**: Your name or company
     - **Website**: Your website (or use http://localhost for testing)
     - **Description**: AI-powered road trip tour guide app
   - Accept the terms of service
   - Click "Create New App"

4. **Get Your API Key**
   - After creation, you'll see your app dashboard
   - Your **API Key** will be displayed under "App Credentials"
   - Copy the entire API key (long alphanumeric string)

5. **Add to .env File**
   ```bash
   YELP_API_KEY=your_copied_api_key_here
   ```

**Important Notes:**
- FREE tier: 5,000 API calls per day
- No credit card required
- Rate limit: 5,000 calls per 24 hours
- Documentation: https://www.yelp.com/developers/documentation/v3

## 2. OpenWeatherMap API (FREE - 1,000 calls/day)

**Purpose**: Current weather, forecasts, climate data for tour locations

### Steps to Get Your OpenWeatherMap API Key:

1. **Create an Account**
   - Go to https://home.openweathermap.org/users/sign_up
   - Fill in:
     - Username
     - Email
     - Password
   - Accept terms and click "Create Account"
   - Verify your email

2. **Access API Keys**
   - Log in to https://home.openweathermap.org
   - Click on your username (top right)
   - Select "My API Keys"

3. **Generate API Key**
   - Default key is auto-generated (named "Default")
   - Or click "Generate" to create a new key
   - Give it a name: "AI Road Trip Tours"
   - Copy the API key

4. **Add to .env File**
   ```bash
   OPENWEATHERMAP_API_KEY=your_copied_api_key_here
   ```

**Important Notes:**
- FREE tier: 1,000 API calls per day
- No credit card required
- API key activation takes ~10 minutes to 2 hours
- Documentation: https://openweathermap.org/api

## 3. News API (FREE - 100 calls/day)

**Purpose**: Recent news articles about locations, events

### Steps to Get Your News API Key:

1. **Create an Account**
   - Go to https://newsapi.org/register
   - Fill in:
     - First Name
     - Email
     - Password
   - Select "Individual" for account type
   - Click "Submit"

2. **Get Your API Key**
   - After registration, you'll be redirected to your dashboard
   - Your API key will be displayed immediately
   - Copy the API key

3. **Add to .env File**
   ```bash
   NEWS_API_KEY=your_copied_api_key_here
   ```

**Important Notes:**
- FREE tier: 100 API calls per day
- No credit card required for developer tier
- Cannot use in production without upgrading (fine for testing)
- Documentation: https://newsapi.org/docs

## 4. Wikipedia API (FREE - Unlimited)

**Purpose**: Articles, history, cultural information, summaries

**No API Key Required!**

The Wikipedia API is completely open and doesn't require authentication. Just add this to your .env file:

```bash
# Wikipedia API - No key needed, completely free and unlimited
WIKIPEDIA_API_ENABLED=true
```

**Important Notes:**
- Completely FREE, unlimited requests
- No registration required
- Please set a User-Agent header to identify your app
- Documentation: https://www.mediawiki.org/wiki/API:Main_page

## 5. Google Places API (PAID - Pay Per Use)

**Purpose**: Fallback for images when free sources don't have data

### Steps to Get Your Google Places API Key:

1. **Create Google Cloud Account**
   - Go to https://console.cloud.google.com/
   - Sign in with Google account
   - Accept terms of service
   - **Note**: Requires credit card, but includes $200 free credit monthly

2. **Create a Project**
   - Click "Select a project" (top left)
   - Click "New Project"
   - Name: "AI Road Trip Tours"
   - Click "Create"

3. **Enable Places API**
   - In search bar, type "Places API"
   - Click "Places API"
   - Click "Enable"
   - Also enable "Places API (New)" if available

4. **Create API Key**
   - Go to "Credentials" (left sidebar)
   - Click "Create Credentials" → "API Key"
   - Copy the API key

5. **Restrict API Key (IMPORTANT for security)**
   - Click "Restrict Key"
   - Under "API restrictions":
     - Select "Restrict key"
     - Check "Places API"
   - Click "Save"

6. **Add to .env File**
   ```bash
   GOOGLE_PLACES_API_KEY=your_copied_api_key_here
   ```

**Important Notes:**
- Requires credit card
- $200 monthly free credit (covers ~40,000 Place Details requests)
- With our optimizations, Google is now LAST RESORT
- Monitor usage at: https://console.cloud.google.com/billing

## Complete .env File Example

After getting all API keys, your `.env` file should look like:

```bash
# API Keys Configuration
# DO NOT COMMIT THIS FILE - it contains sensitive API keys

# Google Places API Key (PAID - last resort fallback)
GOOGLE_PLACES_API_KEY=AIzaSyAC7c88eibag7ulCAc4z1n1OZ5AJYiS_aM

# Yelp Fusion API Key (FREE - 5,000 calls/day)
YELP_API_KEY=your_yelp_api_key_here

# OpenWeatherMap API Key (FREE - 1,000 calls/day)
OPENWEATHERMAP_API_KEY=your_openweathermap_api_key_here

# News API Key (FREE - 100 calls/day)
NEWS_API_KEY=your_news_api_key_here

# Wikipedia API - No key needed, completely free
WIKIPEDIA_API_ENABLED=true
```

## Priority Order for Getting Keys

If you're just getting started, get them in this order:

1. **Yelp** - Most important for images and business data
2. **Wikipedia** - No key needed, just enable it
3. **OpenWeatherMap** - Adds weather context to narratives
4. **News API** - Adds current events (optional)
5. **Google Places** - Only if you need fallback images

## Testing Your API Keys

After adding keys to `.env` file:

1. Restart the app
2. Search for POIs near a location
3. Check console logs for:
   - "✅ Retrieved ... images from [source]"
   - "⚠️ API key not configured" (if missing)

## Cost Monitoring

Even with FREE tiers, it's good to monitor usage:

- **Yelp**: Check dashboard at https://www.yelp.com/developers/v3/manage_app
- **OpenWeatherMap**: Check dashboard at https://home.openweathermap.org/
- **News API**: Check dashboard at https://newsapi.org/account
- **Google**: Check billing at https://console.cloud.google.com/billing

## Troubleshooting

### "API key not configured" message

- Check .env file exists in project root
- Verify no typos in API key
- Restart app after adding new keys

### "Invalid API key" error

- Verify you copied the entire key (no extra spaces)
- For OpenWeatherMap: Wait 10 minutes - 2 hours for activation
- For Google: Make sure Places API is enabled

### Rate limit errors

- Yelp: 5,000/day limit
- OpenWeatherMap: 1,000/day limit
- News API: 100/day limit
- Consider implementing request caching (already done for images)

## Need Help?

If you encounter issues:
1. Check API provider's status page
2. Review their documentation links above
3. Verify API key is active in provider dashboard
4. Check app console logs for specific error messages
