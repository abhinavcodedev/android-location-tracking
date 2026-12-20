# LocationBasedApp

Android learning project for an explicitly started field visit. Kotlin, Compose Material 3, MVVM, Hilt, coroutines, Play services location and a location foreground service. No backend or stored route.

Open in Android Studio with SDK 36 and the bundled JDK. Sync and run app on API 26+ with Google Play services and Location enabled. Start with [the learning log](docs/LEARNING.md), then [architecture](docs/ARCHITECTURE.md), [API notes](docs/ANDROID_SKILL.md), [interview practice](docs/INTERVIEW_PREPARATION.md), [rules](docs/RULES.md) and [progress](docs/TASKS.md).

## Walk through one visit

In com.example.locationbasedapp, MainActivity requests permission and renders LocationScreen with the existing ui.theme. LocationViewModel starts LocationTrackingService from a resumed Activity. The service promotes itself, then collects one FusedClient flow. LocationRepository publishes the latest reading and count through StateFlow. Pressing Home can suspend UI observation while the service continues. Stop from the app or notification ends collection and removes callbacks. No database, automatic restart or background permission.

## Permissions and platform limits

- Request ACCESS_FINE_LOCATION and ACCESS_COARSE_LOCATION together. Approximate access works. Denial offers App settings.
- API 26+ needs a notification channel. The manifest declares FOREGROUND_SERVICE and FOREGROUND_SERVICE_LOCATION and a private location service. Android 12+ limits background starts. Android 14+ enforces service type and eligible location access.
- API 33+ requests POST_NOTIFICATIONS. Denial can hide the drawer controls. Stop in the app instead. Do not rely on notification visibility alone.
- Revocation can kill the process. Force stop, system termination and manufacturer battery policies can interrupt visits. State lives in memory. A disabled device Location switch ends the session. A poor signal can leave it waiting indefinitely.

## Battery and readings

A cached lastLocation can be stale. getCurrentLocation suits one check-in. Here requestLocationUpdates asks for fresh fixes around every 10 seconds with a 5-second minimum interval. Precise uses high accuracy and can drain the battery. Approximate uses balanced power. Intervals vary. Count reflects accepted readings. Missing speed or accuracy displays a dash. For longer visits increase intervals and evaluate distance filters. For offline sync consider Room for queued points, WorkManager for retry and Retrofit for uploads.

## Device checklist

- [ ] Start with Location off. Expect a prompt. Tap Open Location settings, enable Location, return and tap Start Tracking again.
- [ ] Deny location repeatedly, open Settings and allow approximate. Retry separately with precise.
- [ ] Inject successive emulator positions or walk outdoors. Check coordinates, time, count and units.
- [ ] Rotate and press Home. Change position, return and verify the same session.
- [ ] Stop via notification and screen separately. Confirm count freezes. Restart rapidly and check for duplicate updates.
- [ ] Deny notifications on API 33+, verify the app Stop control. Revoke location mid-session and check for safe shutdown or process restart.

## Verification

SDK 36 android.jar present. Minimum 26, compile and target 36. AGP 9.5.3 and Gradle 9.6.0 retained. Core 1.20.0 and Lifecycle Compose 2.11.1 failed API 36 metadata checks. Catalog now requests 1.17.0 and 2.10.0 respectively.

The Windows batch launcher failed with a classpath error. This PowerShell command using the local Studio runtime succeeded with cached dependencies. Omit --offline on a fresh setup.

```powershell
& "C:\Program Files\Android\Android Studio1\jbr\bin\java.exe" -jar gradle/wrapper/gradle-wrapper.jar :app:assembleDebug :app:testDebugUnitTest --console=plain --offline --max-workers=2
```

BUILD SUCCESSFUL in 2m 21s. 51 tasks, 3 executed, 48 up-to-date. Debug assembly up-to-date and JVM test task executed successfully. Repository tests cover duplicate begin, late fixes, reset and failure preservation. Source manifest and notification reviewed, manifest processing passed. No device was available at the original build. A subsequent connected phone showed Precise access with Location off and zero readings. No release build tested.

Follow-up build and JVM tests passed in 2m 3s. Installed the update on the connected phone and confirmed Start opens the Location settings prompt when the device switch is off. Live readings are still unverified.
