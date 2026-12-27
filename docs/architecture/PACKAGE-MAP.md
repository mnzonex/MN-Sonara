# MN Sonara package map

The application namespace is `com.mnzonex.sonara`. This is a high-level map of the current main source tree.

```text
com.mnzonex.sonara
├── MainActivity.kt
├── SonaraApplication.kt
├── core/
│   ├── database/           Room entities, DAOs, schemas and migrations
│   ├── designsystem/       Theme, tokens and reusable visual primitives
│   └── player/             Media3 session/service, controllers and data sources
├── data/
│   ├── download/           Background download worker and app-private file handling
│   ├── repository/         Local-library and app data implementations
│   └── scanner/            MediaStore scan and ContentObserver
├── di/                     App container and dependency wiring
├── domain/
│   ├── model/              App-owned track, album and playlist models
│   └── repository/         Provider and repository contracts
├── feature/
│   ├── home/               Home feed and device-library views
│   ├── navigation/         App shell and tab/navigation state
│   ├── player/             Now Playing, queue, lyrics and mixer
│   ├── playlists/          Playlist list and management
│   ├── search/             Catalogue search and browsing pages
│   ├── settings/           Preferences, About and update controls
│   └── update/             GitHub release parsing and APK installer hand-off
└── source/
    ├── api/                Music source contracts
    └── youtube/            YouTube Music catalogue, models and stream resolver
```

Tests are under `app/src/test` and `app/src/androidTest`. Room schemas are committed under `app/schemas`. The separate `macrobenchmark` module contains UI performance scenarios.

Keep dependencies flowing inward: feature UI → domain/provider contracts → data/source implementations. Framework and network dependencies are wired at the application boundary.
