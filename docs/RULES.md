# Implementation rules

- Kotlin only, Compose Material 3 and MVVM. Keep dependencies minimal and code readable.
- Keep Activities out of long-lived objects. Observe immutable state with lifecycle awareness.
- Require an explicit visible start, respect Android restrictions and show ongoing tracking. Never track secretly.
- One service subscription per session. Cancel its scope on destruction. Never use GlobalScope.
- Rethrow CancellationException. Remove callbacks even if registration finishes late.
- Surface revoked access and service startup failures. Never restart tracking automatically.
