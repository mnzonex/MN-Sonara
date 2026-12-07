# Package map

```text
com.mnzonex.sonara
├── MainActivity.kt
├── SonaraApplication.kt
├── navigation/                 App routes and navigation host
├── di/                         Dependency wiring
├── core/
│   ├── common/                 Result types and shared utilities
│   ├── designsystem/           Theme and reusable visual primitives
│   ├── database/               Room database, entities, DAOs, migrations
│   ├── datastore/               Preferences and settings persistence
│   ├── network/                 Shared HTTP clients and network policy
│   └── player/                  Media3 player, session, service, queue
├── domain/
│   ├── model/                   App-owned business models
│   ├── repository/              Repository contracts
│   └── usecase/                 Feature use cases
├── data/
│   ├── repository/               Repository implementations
│   └── mapper/                   DTO/entity/domain mappings
├── source/api/                   Music source capability interfaces
└── feature/
    ├── home/
    ├── search/
    ├── library/
    ├── player/
    └── settings/
```

Keep dependencies flowing inward: UI -> domain contracts -> data implementations. Infrastructure dependencies are injected at the app boundary.
