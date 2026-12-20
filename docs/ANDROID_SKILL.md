# ANDROID SKILL

## Phase 0

GPS uses satellites and often works best outdoors. Network estimates use signals like Wi-Fi and cell towers. Fused location selects signals based on costs and availability. A priority like `Priority.PRIORITY_HIGH_ACCURACY` is a preference, never a guarantee.

## Phase 1

Fine permits precise fixes. Coarse permits less precise, potentially throttled fixes. Request both with `launcher.launch(arrayOf(ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION))`. The Activity Result callback runs asynchronously. `rememberSaveable` retains small UI messages across recreation.

## Phase 2

`provider.lastLocation` reads a nullable cache that can be old. `provider.getCurrentLocation(priority, token)` requests one estimate and may reuse a recent fix. This demo avoids a second request. `provider.requestLocationUpdates(request, callback, looper)` asks for repeated fixes. LocationCallback receives batches. `callbackFlow { trySend(value); awaitClose { /* cleanup */ } }` bridges a listener into a cold stream. Each collector registers afresh. Cleanup in finally also covers synchronous exceptions.

## Phase 3

`mutable.update { it.copy(count = it.count + 1) }` atomically replaces a snapshot. StateFlow keeps the newest value in memory. `val state by model.state.collectAsStateWithLifecycle()` observes while started and resumes with the latest snapshot.

## Phase 4

A started service receives `onStartCommand`. `ServiceCompat.startForeground(...)` promotes it with a notification. API 26+ uses a user-controlled channel. `CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)` groups work under the service. A supervisor isolates sibling failures but does not catch exceptions. Coroutines suspend while waiting for fixes. A Service has no dedicated worker thread.

## Phase 5

`scope.cancel()` propagates cancellation to the collector. `awaitClose` suspends until closure or cancellation. The finally block unregisters both listeners. `catch (e: CancellationException) { throw e }` keeps Stop from becoming a failure. Android can kill the process on permission revocation without calling onDestroy.

## Phase 6

Use `assertEquals(1, repo.state.value.count)` after one record. In Logcat distinguish SecurityException from an unavailable provider. Avoid logging coordinates.
