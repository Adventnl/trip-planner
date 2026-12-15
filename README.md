# Day Atlas

Day Atlas is a native Kotlin travel planner for Android 8.0 and later. It opens with an empty library. Use **Open example** to explore an editable Shanghai trip independently of your own plans.

## Build and install

Use JDK 17 and Node.js 20 or later. Install Android SDK Platform 36, Build Tools 36.0.0, and Platform Tools. Set `JAVA_HOME` and `ANDROID_HOME` for your installation. Connect an Android device with debugging enabled or start an emulator.

```sh
npm run validate
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n dev.dayatlas/.MainActivity
```

`npm run build:android` builds the APK without running the checks. The equivalent Gradle build command is `./gradlew assembleDebug`.

## Enable Amap

1. Register or sign in at the [Amap Open Platform console](https://console.amap.com/). In **应用管理 → 我的应用**, create an application, choose **添加 Key**, then select **Web端 (JS API)**. Copy the Key and security code. [Amap JS API prerequisites](https://lbs.amap.com/api/javascript-api-v2/prerequisites)
2. Run `cp .env.example .env`. Set `AMAP_JS_KEY` to the Web Key. For a personal debug build, set `AMAP_SECURITY_JS_CODE` to its security code and leave `AMAP_SERVICE_HOST` blank. The security code in this mode is readable from the APK. If a domain allowlist is enabled, use the WebView origin host `appassets.androidplatform.net` where the console accepts it. For local testing, Amap documents clearing the allowlist when diagnosing `INVALID_USER_DOMAIN`. [Amap domain troubleshooting](https://lbs.amap.com/faq/js-api/map-js-api/create-project/46515)
3. If you already operate an HTTPS Amap security proxy, set `AMAP_SERVICE_HOST` to its full URL ending in `/_AMapService` and leave `AMAP_SECURITY_JS_CODE` blank. The app uses the existing proxy by configuration. [Amap security options](https://lbs.amap.com/api/javascript-api-v2/guide/abc/jscode)
4. Add a second key to the same application and select **Web服务 (Web Service)**. Set it as `AMAP_WEB_SERVICE_KEY` in `.env`. Day Atlas uses Amap’s [Streamable HTTP MCP endpoint](https://lbs.amap.com/api/mcp-server/gettingstarted) for place search, place details, walking and public transport.
5. Rebuild and reinstall. Open the Shanghai example to check map rendering and a journey. Use **Places → Add place → Search places** in the location picker to check search.

Environment variables override `.env`. The Web Service key and direct JS security code are embedded in personal debug APKs when configured. Keep those APKs private. Release builds omit both secrets.

The Android Navigation SDK adds turn-by-turn navigation. Amap’s command-line tool controls a separate map viewer. Day Atlas uses the embedded 2D JS map and hosted MCP for its planning workflow.

## Planning and data

- **Day** holds fixed, flexible and untimed activities. Use the activity menu to reorder stops and **Sort by time** to restore chronological order. Day hotels can be chosen automatically from stay dates or set individually.
- **Places** supports exact pins, approximate pins, circles and polygons. Search can center the map on an area. Tap the map in order to draw polygon corners, or enter GCJ-02 coordinates.
- **Hotels** holds stay dates and times, the map pin, reservation details and notes. **Trip** shows the daily overview and exports the current trip. **Trips** opens the library and imports JSON as a separate trip.
- Trips are kept in app-private storage on the device. Export personal backups from **Trip**. Selecting live search or using Amap routing sends those search terms or endpoints to Amap.
- Saved pins, areas and coordinate editing are available without credentials. Streets require the JS key. Place search, walking and public transport require the Web Service key. Journey times and fares are estimates where supplied. Day Atlas draws route geometry when Amap includes it in the MCP result.

[Shanghai Metro endpoint findings](docs/shanghai-metro.md)
