# Learning Android location tracking through Field visit

A **location fix** is an estimate of the device's position at a particular time. Tracking means requesting successive fixes during a session. This app keeps the newest fix and a count. It does not save a route.

The shortest path through the code is **Start Tracking → service → Fused client → repository → screen**. The actual latitude and longitude first enter our Kotlin data model inside `onLocationResult` in [LocationClient.kt](../app/src/main/java/com/example/locationbasedapp/LocationClient.kt). The screen reads them from `state.latest` in [MainActivity.kt](../app/src/main/java/com/example/locationbasedapp/MainActivity.kt).

## 1. Reading a position

Latitude and longitude are angles expressed here in decimal degrees. Think of a globe with a grid drawn on it. A pair of coordinates identifies the intersection of a parallel and a meridian.

| Coordinate | Reference and range | How to read it |
|---|---|---|
| Latitude | The equator is 0°. Values run from −90° to +90°. | Positive means north, negative means south. Lines of equal latitude run east–west. |
| Longitude | The prime meridian is 0°. Values run from −180° to +180°. | Positive means east, negative means west. Meridians meet at the poles. |

Android supplies horizontal coordinates in the WGS 84 reference system. Longitude lines get closer together toward the poles, so a degree of longitude covers different distances at different latitudes. Subtracting two coordinate pairs gives angular differences, not travel distance in metres. This app displays coordinates directly and does not compute distance, altitude or a street address.

### Read the project's own sample

The fixture in [LocationRepositoryTest.kt](../app/src/test/java/com/example/locationbasedapp/LocationRepositoryTest.kt) uses this exact argument order.

```kotlin
private val fix = LocationData(12.0, 77.0, 5f, null, 100L)
```

Compare it with the declaration in [LocationClient.kt](../app/src/main/java/com/example/locationbasedapp/LocationClient.kt).

```kotlin
data class LocationData(
    val latitude: Double, val longitude: Double, val accuracy: Float?,
    val speed: Float?, val timestamp: Long
)
```

| Field | Test value | Interpretation |
|---|---|---|
| latitude | 12.0 | 12° north of the equator |
| longitude | 77.0 | 77° east of the prime meridian |
| accuracy | 5f | Estimated horizontal accuracy radius of 5 metres |
| speed | null | No speed measurement available |
| timestamp | 100L | Synthetic time in milliseconds since the Unix epoch, chosen for a test |

Both angles use `Double`. Swapping them can produce a plausible but completely different position. Keep the field order consistent from the callback through the UI.

**Precision and accuracy are different.** The digits printed by `toString()` describe the stored number. Android's horizontal accuracy is an estimated radius around the reported point at roughly 68% confidence. The screen's ± label is shorthand for that radius. It is neither an error bound on each angle nor a guarantee. A stationary phone can report slightly different coordinates and small speeds as estimates change.

## 2. Architecture and ownership

All production Kotlin classes below live in `com.example.locationbasedapp`. The existing `ui.theme` package supplies the Compose theme. The service and Activity run in the same app process, so they can share a repository object.

| Component | Responsibility |
|---|---|
| [TrackerApp.kt](../app/src/main/java/com/example/locationbasedapp/TrackerApp.kt) | Initializes Hilt and binds the LocationClient interface to FusedClient. |
| [LocationScreen.kt](../app/src/main/java/com/example/locationbasedapp/LocationScreen.kt) | Draws the Compose controls, status and last reading. Sends button events through lambdas. |
| [MainActivity.kt](../app/src/main/java/com/example/locationbasedapp/MainActivity.kt) | Owns permission dialogs, checks device settings, observes state and formats rows. |
| [LocationViewModel.kt](../app/src/main/java/com/example/locationbasedapp/LocationViewModel.kt) | Receives Start and Stop commands, addresses the service and exposes repository state. |
| [LocationTrackingService.kt](../app/src/main/java/com/example/locationbasedapp/LocationTrackingService.kt) | Owns the one running collection job and the foreground service lifecycle. |
| [TrackingNotification.kt](../app/src/main/java/com/example/locationbasedapp/TrackingNotification.kt) | Creates the notification channel, ongoing notification and open/stop actions. |
| [LocationClient.kt](../app/src/main/java/com/example/locationbasedapp/LocationClient.kt) | Registers for updates, maps Android fixes to LocationData and removes listeners. |
| [LocationRepository.kt](../app/src/main/java/com/example/locationbasedapp/LocationRepository.kt) | Stores TrackingState and applies session transitions. |

![Location tracking architecture showing commands, notification actions and the flow of readings back to the screen](./location-tracking.svg)

Follow the arrows in two directions. A **command** starts or stops work. A **reading** travels back through the repository. The ViewModel exposes the repository's existing stream. It never subscribes to the provider. This separation lets the screen disappear without ending the visit.

## 3. Implement the session step by step

### Step 1 — Configure the module and declare access

Start with [libs.versions.toml](../gradle/libs.versions.toml), [build.gradle.kts](../app/build.gradle.kts) and [AndroidManifest.xml](../app/src/main/AndroidManifest.xml). The project uses minimum API 26 and compile/target 36. Play services location provides the fused client. Coroutines provide Flow and cancellation. Lifecycle Compose handles screen observation. Hilt and KSP supply generated dependency wiring.

The original starter targeted API 37. During the move to API 36, Gradle's `checkDebugAarMetadata` identified incompatible Core and Lifecycle Compose dependencies. The catalog now requests Core 1.17.0 and Lifecycle 2.10.0. A successful build checks compatibility, but a phone still needs working Google Play services and location access.

| Manifest entry | Role in this app |
|---|---|
| ACCESS_COARSE_LOCATION | Allows approximate positions. |
| ACCESS_FINE_LOCATION | Allows precise positions if granted. Signal quality still matters. |
| FOREGROUND_SERVICE and FOREGROUND_SERVICE_LOCATION | Declare foreground service use and its location capability. |
| POST_NOTIFICATIONS | Supports notification visibility on Android 13 and later. |
| Private service with foregroundServiceType="location" | Identifies the service's purpose and prevents direct launches by other apps. |

The app starts a user-requested visit while visible and can continue it through a location foreground service. It does not request ACCESS_BACKGROUND_LOCATION. A later attempt to start from the background has different restrictions.

### Step 2 — Connect the dependencies

The manifest selects TrackerApp as the Application. Hilt creates the dependency graph. LocationModule's binding lets the service depend on the interface while receiving FusedClient. The client uses application context, so it does not keep an old Activity alive. The repository is annotated `@Singleton`. The service and ViewModel therefore see the same in-memory state for the lifetime of this process.

### Step 3 — Handle Start in the visible Activity

The Start lambda passed to LocationScreen contains these checks.

```kotlin
if (!locationEnabled()) showLocationPrompt = true
else if (access() == "No location access")
    location.launch(arrayOf(ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION))
else authorized()
```

1. **Device switch.** `locationEnabled()` uses LocationManagerCompat. If Location is off, the dialog opens the system Location page through ACTION_LOCATION_SOURCE_SETTINGS. Enable it, return and tap Start again.
2. **App permission.** When neither permission is granted, the Activity Result launcher requests fine and coarse together. Android calls the result handler later. The app rechecks actual access and accepts either Precise or Approximate. An existing grant explains why no new permission popup appears.
3. **Denial.** A rationale can explain a retry. When the system may suppress the dialog, the app offers its own App settings page. A false rationale alone cannot prove permanent denial. The Activity refreshes the displayed permission on resume.
4. **Notifications.** On API 33+, the app requests notification permission if needed. The result callback sets `pending` even after denial. The user can still stop from the app if the drawer entry is hidden.
5. **Visible launch.** Permission dialogs can temporarily pause the Activity. The following code waits until it is resumed, consumes the pending request and checks the device switch again.

```kotlin
val lifecycleState by lifecycle.currentStateFlow.collectAsState()
LaunchedEffect(pending, lifecycleState) {
    if (pending && lifecycleState == Lifecycle.State.RESUMED) {
        pending = false
        if (locationEnabled()) model.start()
        else showLocationPrompt = true
    }
}
```

This explains the blinking Start button observed on the phone. The phone granted Precise permission while its device Location switch was off. The original path briefly activated the session and immediately failed. The new preflight dialog prevents that start. The client still checks because settings can change after the tap.

### Step 4 — Start and promote the service

In [LocationViewModel.kt](../app/src/main/java/com/example/locationbasedapp/LocationViewModel.kt), the ViewModel refuses a duplicate active start. It calls `repository.begin()` before asking Android to start the service. That immediately gives the screen a waiting state. If the launch is rejected, it ends the session with an error.

```kotlin
fun start() {
    if (state.value.active) return
    repository.begin()
    try {
        if (context.startForegroundService(service()) == null)
            repository.end("Service unavailable")
    } catch (e: SecurityException) {
        repository.end("Check location permission and retry.")
    } catch (e: IllegalStateException) {
        repository.end("Start tracking while this screen is visible.")
    }
}
```

Android creates the service if needed and sends start requests to `onStartCommand`. A started service receives commands without a binding. This service returns null from `onBind`. Calling `startForegroundService` requests startup. The service must promptly call `startForeground` with a notification before waiting for a fix.

```kotlin
ServiceCompat.startForeground(this, TrackingNotification.ID,
    TrackingNotification.create(this), ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
repository.begin()
collection = scope.launch {
    try {
        client.updates().collect { repository.record(it) }
```

TrackingNotification creates the low-importance visits channel, opens MainActivity on tap and sends an explicit immutable Stop action to the service. Android 8+ uses channels. Android 12+ limits foreground service starts from the background, and Android 14+ checks location foreground service prerequisites at creation. Starting from the resumed Activity addresses the normal user-initiated case.

The service owns `CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)`. A service does not automatically get a worker thread. The coroutine suspends between readings, and the callback does little work. SupervisorJob isolates child failures from sibling jobs. Exceptions still require handling. The service checks the existing job before collecting again. Both the ViewModel and service can call begin safely because an active session is preserved.

### Step 5 — Ask the fused provider for updates

FusedClient obtains a handle to Google Play services using the application context.

```kotlin
private val provider = LocationServices.getFusedLocationProviderClient(context)
```

Getting the client does not start tracking. The service calls `collect` on the cold flow returned by `updates()`. Cold means the registration code runs separately for each collector. A second collector in the ViewModel would create another callback. The screen observes repository state instead.

```kotlin
override fun updates() = callbackFlow<LocationData> {
    val precise = context.checkSelfPermission(ACCESS_FINE_LOCATION) == PERMISSION_GRANTED
    if (!precise && context.checkSelfPermission(ACCESS_COARSE_LOCATION) != PERMISSION_GRANTED)
        throw SecurityException("Location access required")
    val priority = if (precise) Priority.PRIORITY_HIGH_ACCURACY else Priority.PRIORITY_BALANCED_POWER_ACCURACY
    val request = LocationRequest.Builder(priority, 10_000L)
        .setMinUpdateIntervalMillis(5_000L).setMaxUpdateAgeMillis(0).build()
```

The client rechecks actual permission before touching the provider. The source's MissingPermission lint suppression only affects static analysis. It cannot grant access. When neither grant is present the code throws SecurityException.

| Request setting | Practical effect |
|---|---|
| PRIORITY_HIGH_ACCURACY | Used with fine access. May use more energy to improve the estimate. |
| PRIORITY_BALANCED_POWER_ACCURACY | Used with coarse access. The system may deliver less precise fixes less frequently. |
| 10_000L | Preferred interval of ten seconds. Delivery can be slower or faster. |
| setMinUpdateIntervalMillis(5_000L) | Requests a fastest interval of five seconds. A callback can contain several previously measured fixes. |
| setMaxUpdateAgeMillis(0) | Disallows an initial historical fix. Waiting for a fresh measurement can delay the first update. |

A cached last location can be old or missing. A single current-location request returns one result. This code uses only the repeated-update API because a visit continues until Stop or termination. There is no polling timer in the Activity.

### Step 6 — Understand what happens on the device

```kotlin
provider.requestLocationUpdates(request, callback, Looper.getMainLooper())
    .addOnFailureListener { close(it) }
    .addOnCanceledListener { close(IllegalStateException("Request cancelled")) }
    .addOnSuccessListener {
        if (closed.get()) provider.removeLocationUpdates(callback)
    }
```

1. Play services receives the request, the callback object and a Looper. The returned task reports **registration**. Successful registration does not mean a position has arrived yet.
2. The fused provider can use available sources, including satellite navigation, Wi-Fi and cellular signals. GPS is one satellite system. A receiver estimates ranges from satellite signal timing and uses multiple satellites to estimate position and clock offset. Walls and reflected signals can reduce accuracy. Network estimates can help indoors.
3. Play services chooses how to obtain the estimate within the request and system constraints. The app does not choose satellites or calculate angles from radio signals. Its code cannot tell which sources contributed to an individual fix.
4. Android enforces the user's access level. Approximate access can reduce precision even when more accurate signals exist. A fine grant permits precise data without promising a particular radius.
5. When fixes are available, Play services schedules the callback on the main Looper requested above. The system can deliver multiple measurements together. The time a measurement was taken can precede its display.

### Step 7 — Extract latitude and longitude

This is the exact conversion in LocationClient.kt.

```kotlin
val callback = object : LocationCallback() {
    override fun onLocationResult(result: LocationResult) {
        for (fix in result.locations) {
            trySend(LocationData(fix.latitude, fix.longitude,
                fix.accuracy.takeIf { fix.hasAccuracy() },
                fix.speed.takeIf { fix.hasSpeed() }, fix.time))
        }
    }
}
```

- `result.locations` contains Android Location objects. The loop processes each one, so one callback can increment the count more than once.
- `fix.latitude` and `fix.longitude` read the platform's degree values. Kotlin exposes the Android getter methods as properties. Both values come from the same measurement.
- `hasAccuracy()` and `hasSpeed()` tell us whether optional measurements exist. The conversion preserves missing values as null. A measured speed of zero means something different from an unavailable speed. Speed is in metres per second.
- `fix.time` is the measurement's wall-clock timestamp in milliseconds. The app uses it for display. A clock adjustment can change wall time, so this field alone is unsuitable for reliable elapsed-time measurement.
- `trySend` offers the immutable LocationData to the channel inside callbackFlow without blocking the callback. The service's suspending collector receives it. A closed or full channel can reject an offer. The code ignores that result, so the counter measures accepted readings and cannot prove every provider fix was saved.

### Step 8 — Publish a snapshot and redraw the screen

The service collector calls `repository.record(it)`. In LocationRepository.kt the mutable flow is private. The public view is read-only.

```kotlin
private val mutable = MutableStateFlow(TrackingState())
val state = mutable.asStateFlow()

fun begin() = mutable.update { if (it.active) it else TrackingState(active = true) }
fun record(data: LocationData) = mutable.update {
    if (it.active) it.copy(latest = data, count = it.count + 1) else it
}
fun end(error: String? = null) = mutable.update {
    it.copy(active = false, error = error ?: it.error)
}
```

An update creates a new immutable snapshot atomically. The repository retains one latest value. The ViewModel's `val state = repository.state` exposes that same stream. MainActivity subscribes with the following line.

```kotlin
val state by model.state.collectAsStateWithLifecycle()
```

By default, lifecycle-aware observation runs while the Activity is at least STARTED. On return it receives the current snapshot. StateFlow can skip intermediate snapshots for a slow observer. The count still reflects updates already applied in the repository.

```kotlin
val fix = state.latest
val hidden = !androidx.core.app.NotificationManagerCompat.from(this).areNotificationsEnabled()
LocationScreen(state.status, permission, listOf(
    "Updates" to state.count.toString(),
    "Latitude" to (fix?.latitude?.toString() ?: "—"),
    "Longitude" to (fix?.longitude?.toString() ?: "—"),
    "Accuracy" to (fix?.accuracy?.let { "±$it m" } ?: "—"),
    "Speed" to (fix?.speed?.let { "$it m/s" } ?: "—"),
    "Measured at" to (fix?.let { DateFormat.getDateTimeInstance().format(Date(it.timestamp)) } ?: "—")
```

MainActivity turns the snapshot into label/value pairs. LocationScreen draws those pairs in the Last reading card. A missing value appears as a dash. DateFormat uses the device's date and time conventions. Compose can redraw when observed state changes without re-registering a location request.

**Trace the repository test by hand.** These are the actual transitions in `stopIgnoresLateFixAndRestartResets`.

```kotlin
@Test fun stopIgnoresLateFixAndRestartResets() {
    repo.begin()
    repo.record(fix)
    repo.end()
    repo.record(fix.copy(timestamp = 200L))
    assertEquals(TrackingState(false, fix, 1), repo.state.value)
    repo.begin()
    assertEquals(TrackingState(active = true), repo.state.value)
}
```

| Event | Status | Count | Latest |
|---|---|---|---|
| New repository | Stopped | 0 | Empty |
| begin | Waiting for a fix… | 0 | Empty |
| record the fixture | Tracking | 1 | Fixture at 100L |
| end | Stopped | 1 | Fixture at 100L |
| record the late copy | Stopped | 1 | Still the fixture at 100L |
| begin again | Waiting for a fix… | 0 | Empty |

This explains the phone result after a manual stop. The observed screen showed **Stopped** and **2 updates** with coordinates still present. The last reading describes the previous session. The status tells you whether collection is active. Neither a redraw nor an unchanged position increments the counter by itself. A new accepted reading increments it even if its coordinates match the previous reading.

### Step 9 — Stop, cancel and release resources

The in-app Stop action calls the ViewModel's `stopService` path. The notification sends the service its STOP action, which cancels collection and calls `stopSelf()`. Normal teardown reaches the service's lifecycle callback.

```kotlin
override fun onDestroy() {
    scope.cancel()
    repository.end()
    stopForeground(STOP_FOREGROUND_REMOVE)
    super.onDestroy()
}
```

Cancelling the scope cancels its collection job. The service rethrows CancellationException so an ordinary stop does not produce a failure message. The provider registration belongs to a separate API, so cancelling Kotlin work alone is insufficient. LocationClient.kt explicitly unregisters the receiver and requests callback removal.

```kotlin
    // A late registration success must also remove this callback.
    awaitClose { closed.set(true) }
} finally {
    closed.set(true)
    context.unregisterReceiver(receiver)
    provider.removeLocationUpdates(callback)
}
```

**The late-registration race.** Stop can arrive while Play services is still registering the callback. The first removal may run too early. The atomic closed flag makes the state visible to the success listener from Step 6. If success arrives after closure, that listener requests removal again for this session's callback. The finally block also runs when setup inside the try block throws before awaitClose is reached.

## 4. Lifecycle, failure paths and practical limits

| Situation | What to expect and where to look |
|---|---|
| Home or rotation | UI observation may pause. The service owns collection. The same process-scoped repository supplies the latest snapshot when the screen returns. Check that the count did not reset. |
| Waiting for a fix… | The session is active without a reading. Check signal conditions, the device switch, permission and Play services. This implementation has no first-fix timeout. |
| Device Location switched off during a visit | The mode-change receiver rechecks the system setting and closes the flow with an error. The service publishes the error and stops. Enable Location and start again. |
| Registration fails | The task failure listener closes the flow. The service handles the exception. The repository preserves the error through teardown until a fresh begin. |
| Permission revoked | Access checks or the provider can fail. Android may also kill the process. There is no guarantee that an error is displayed before termination. |
| Process death or force stop | In-memory readings disappear. START_NOT_STICKY does not request automatic restart. Force stop places the app in a stopped state. Reopen and explicitly start another visit. |

### What the project tests establish

- `duplicateStartPreservesSession` checks that a second begin does not clear an active snapshot. The service job guard separately prevents duplicate collection.
- `stopIgnoresLateFixAndRestartResets` checks the sequence above.
- `destructionPreservesFailureUntilRetry` checks that normal cleanup cannot erase a failure before retry.
- The debug build and JVM tests passed. The connected-phone check verified the disabled-Location prompt. The user confirmed working coordinate display, manual Stop and successful tracking. The JVM tests do not exercise radio signals, system permission dialogs or provider registration timing.

### Practical review on the phone

For a repeatable check, follow the [device checklist](../README.md). Observe the count and measurement time before pressing Home and after returning. Test the notification Stop separately. Stop immediately after starting to exercise registration timing. To debug, follow the Start lambda, onStartCommand, onLocationResult and record in that order. The first point that is never reached helps isolate the failure.

For battery life, end the visit when tracking is no longer needed. High accuracy and frequent measurements can cost power even when the UI is hidden. For privacy, avoid sharing real coordinates in screenshots or logs. The notification contains no coordinates. The last reading remains visible after Stop until a new session or process loss. This project has no durable history or upload path.
