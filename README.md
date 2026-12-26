# GlassStream

Native Android (Kotlin + Jetpack Compose) streaming hub with a custom **Liquid Glass** design system, **Media3 ExoPlayer** engine, **TMDb v3** discovery, and a built-in **Local CB Providers Server** (`127.0.0.1:17890`).

## Architecture
- **Liquid Glass Engine (`ui/glass/`)**: Directional tilt- and scroll-reactive specular rim borders, layered translucent fills, inner specular sheen, dynamic `Palette` artwork-tinted drifting background orbs, spring press-scale (`0.97f`), haptic feedback, and `Reduce Transparency` / `Reduce Motion` accessibility modes.
- **Media3 ExoPlayer (`player/PlayerController.kt`)**: Supports `.m3u8` (HLS), `.mpd` (DASH), `.mp4`, and `.mkv` streams plus local offline downloads. Injects custom `stream.headers` / `behaviorHints.proxyHeaders.request` (`Referer`, `Origin`, `User-Agent`, `Cookie`) via `OkHttpDataSource.Factory`, loads external `VTT`/`SRT` subtitles, supports instant quality/language switching without losing playback position, auto-fallback on server failure, gestures (double-tap seek, brightness/volume swipe), and speed/aspect controls.
- **Embedded Local Provider Server (`server/`)**: Zero-dependency loopback HTTP/1.1 server serving bundled CB Providers `manifest.json` and `providers/*.js` directly from internal storage (`filesDir/cb-providers/`), with automatic foreground service keep-alive and optional GitHub bootstrap sync.

## Configuration
1. Add `TMDB_API_KEY` in the **AI Studio Secrets panel** to load live posters, cast, seasons, and episodes.
2. Open **Profile -> Local Provider Server** inside the app to check server status, restart the loopback server, or sync providers.
