# INTERVIEW PREPARATION

## Phase 0

**Why separate the screen and service?** An Activity can disappear on rotation or Home. A started service has its own lifetime.

## Phase 1

**Why does a fine-only check fail?** Android 12+ lets users select approximate. Accept coarse and adapt priority.

**How do you handle blocked prompts?** After denial use the rationale signal to explain retry or offer Settings. Recheck on resume.

## Phase 2

**Why continuous updates?** A field visit needs repeated observations. A ten-second interval is a request, and coarse access can deliver much slower updates.

**What does accuracy mean?** Estimated horizontal uncertainty in metres. Missing speed is unknown, distinct from zero.

## Phase 3

**Why a singleton?** Hilt supplies the same instance to the service and screen model within this process.

**Why StateFlow?** A returning screen needs the most recent state. A slow UI may skip intermediate snapshots. Persist a route separately if every point matters.

## Phase 4

**Can I start from the background?** Android 12+ restricts starts. On 14+ location also has while-in-use checks at creation. Start from a resumed screen.

**Why a channel?** Android 8+ groups notifications under user-controlled settings. Android 13+ notification denial can hide the drawer entry even though service promotion still requires a notification.

**Why avoid GlobalScope?** Its work can outlive Stop. Cancel the owning service scope.

## Phase 5

**Why duplicate callbacks?** A cold flow registers per collector. Guard the service Job and never collect fixes in the ViewModel.

**What if the process dies?** State disappears. START_NOT_STICKY avoids requesting automatic recreation. Force stop also places the package in a stopped state until explicit user interaction.

**What if the user switches Location off?** A receiver checks the real system setting and closes the stream. Show the error and require another Start.

## Phase 6

**How would you prepare this for mCRM?** Collect only during a consented visit. Use Room for an offline queue, WorkManager for retryable uploads and Retrofit for transport. Define retention and duplicate handling before release.

**Why FusedLocationProviderClient?** It combines available sources and lets us specify power and accuracy priorities without managing GPS and network providers separately.
