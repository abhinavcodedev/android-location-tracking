# ARCHITECTURE

## Phase 0
Planned single process in com.example.locationbasedapp. Keep the template ui.theme package. Group tracking classes at package root for a short learning path. Hilt will share one repository between the service and ViewModel.
## Phase 1
MainActivity owns permission launchers. LocationScreen receives display values and events. A grant can start tracking only while the Activity is visible.
