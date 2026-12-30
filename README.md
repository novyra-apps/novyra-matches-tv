# Novyra TV (نوفيرا TV) — Matches app

Android app for match schedules and live viewing, built for Ahmad's brief of
2026-11-27: matches only, with per-match details (teams, time, date, competition,
stadium, commentator, broadcaster). Stream SOURCES ARE NOT BUNDLED YET — they are
a separate decision to be discussed; only clearly labeled test media is wired in.

## Status (v0.12, 2026-12-03)

- CHANNELS SCREEN (user-approved plan, WhatsApp 2026-12-03 01:36): a new «القنوات»
  screen plays M3U playlists. Two sanctioned sources ONLY: (1) a playlist URL the
  user pastes himself (e.g. from his own paid IPTV subscription), and (2) the ready
  free option - iptv-org's public sports list
  (https://iptv-org.github.io/iptv/categories/sports.m3u, publicly available
  free-to-air streams aggregated by the iptv-org project; live-verified 2026-12-03:
  519 channels). No pirated match streams are bundled, searched for or linked.
  The screen: URL field + load button, the ready free list button, search filter,
  channel list (name + group); a channel plays in the same landscape player.
  The playlist URL and last fetched body persist (files-dir cache; silent refetch
  only when the screen opens and the cache is older than 6 h). The free-list footer
  credits iptv-org and states encrypted channels like beIN are not part of it.
- YOUTUBE WATCH ACTION on every match detail: «بحث يوتيوب عن بث رسمي» opens a
  YouTube search for "<home> vs <away>" (Intent.ACTION_VIEW to
  youtube.com/results?search_query=...), so official federation/broadcaster
  streams and highlights are one tap away while in-app streams still await
  licensed sources. When no in-app stream exists, the note now explains both.
- Schedule data is unchanged: OpenLigaDB (ODbL attribution on the home screen).
- New tests: M3uParserTest (EXTINF parsing, scheme filtering, size cap) and
  ChannelsFeatureTest (list render + play intent, YouTube intent target, channels
  screenshot). All unit + Robolectric tests pass; APK signed with the same release
  key (SHA-256 identical to v0.10, installs as an update).
- Version: versionCode 12 / versionName 0.12. Everything from v0.11 below stands.

## Status (v0.11, 2026-11-29)

- UEFA CONFERENCE LEAGUE added (uecl2026, 2026/27): completes the UEFA club set
  alongside UCL and UEL, same OpenLigaDB source and ODbL terms. Live-verified
  2026-11-29: 108 matches, 36 upcoming. No current-season Turkish Süper Lig or
  La Liga exists on OpenLigaDB (checked the full league catalog), so those stay
  out. Version: versionCode 11 / versionName 0.11.

## Status (v0.10, 2026-11-29)

- CLEAN PLAYER OVERLAY (user feedback on v0.9, from his phone recording): the
  player shows nothing over the video while watching. The overlay (back button,
  source switch, active-link notice) appears only when the viewer taps the
  screen and hides again with the player controller's auto-timeout (wired to
  the PlayerView controller visibility listener). The match title no longer
  appears in the player at all, per the user's follow-up.
- Version: versionCode 10 / versionName 0.10. Everything from v0.9 below stands.

## Status (v0.9, 2026-11-29)

- LANDSCAPE PLAYER: the player screen is locked to sensor landscape
  (android:screenOrientation="sensorLandscape", verified by a manifest test) and
  runs immersive sticky full-screen; the compact top bar (back, title, source
  switch, test-stream notice) floats over the video.
- IN-PLAYER SOURCE SWITCHING: a match can now carry several stream links
  (Match.streams; the single "stream" JSON field is still accepted as a
  one-link list). When more than one link is present a "المصدر" button in the
  player top bar opens a picker with each link's label and switches playback
  instantly (setMediaItem + prepare + play) without leaving the player. The
  notice row always shows the active link's label (plus the test-stream notice
  for test links). Demo matches now exercise this: the demo LIVE match carries
  all three verified test links, and the finished demo matches carry two and
  one link, which also proves the button stays hidden for a single link.
- Version: versionCode 9 / versionName 0.9. Everything from v0.8 below stands.

## Status (v0.8, 2026-11-28)

- NEW: user-invoked DEMO MODE ("وضع التجربة" button on the home header). It loads
  the bundled fictional fixtures and clearly labeled test streams so the viewing
  path can be tried end to end. Entering demo mode loads only bundled local data:
  no fixture fetch of any kind runs while it is on (the refresh loop is fully
  skipped). The only network use in demo mode is video playback itself, and only
  when the user taps watch: the test video streams from the vendor's public test
  CDN. Exiting demo mode restores the live OpenLigaDB data (or the explicit
  loading state). Every demo
  screen keeps its labels: home banner, per-match demo tag, test-stream notice on
  the watch button and inside the player.
- Demo streams bundled (all verified reachable to the segment level AND decoded
  for 5s with a real decoder 2026-11-28; all H.264+AAC HLS, the standard
  ExoPlayer-supported set; none is a real match broadcast): the Mux public live
  LL-HLS test channel on the demo LIVE match, Mux test HLS VOD and the Unified
  Streaming Tears of Steel demo on two finished demo matches (labeled as
  replay/highlights). Scheduled demo matches keep the watch button disabled with
  the explanatory note.
- Demo stream provenance and terms position: every bundled URL is a public test
  endpoint published by its vendor for player testing, used here transiently in a
  private owner-only test build (no redistribution, no public release).
  * Mux live LL-HLS test channel: offered publicly by Mux's founder as "a long
    running LL HLS test stream you can use" on the hls.js tracker
    (github.com/video-dev/hls.js/issues/4343, 2021-10-19).
  * Mux x36xhzz VOD: from test-streams.mux.dev, "test HLS streams, primarily
    used by hls.js and hosted by Mux"; content is Big Buck Bunny (CC BY 3.0,
    Blender Foundation).
  * Unified Streaming Tears of Steel: from demo.unified-streaming.com, USP's
    public demonstration site referenced throughout their official docs; the film
    is CC BY 3.0 (Blender Foundation).
  None of these is a license to embed in a distributed app: before any store
  release the demo catalog and its streams are removed or replaced with licensed
  sources (the real-sources decision is still deferred).
- CC BY 3.0 attribution for the demo media (streamed unmodified; also shown in
  the app on each demo detail screen):
  * Big Buck Bunny, (c) Blender Foundation, www.bigbuckbunny.org, served via
    test-streams.mux.dev, licensed CC BY 3.0
    (https://creativecommons.org/licenses/by/3.0/), no changes made.
  * Tears of Steel, (c) Blender Foundation, tearsofsteel.org, served via
    demo.unified-streaming.com, licensed CC BY 3.0
    (https://creativecommons.org/licenses/by/3.0/), no changes made.
- Earlier status (v0.5, 2026-11-27, rebuilt from v0.4 + recorded v0.5dev changes):

- Compiles and signs: release APK, versionCode 5 / versionName 0.5.
- LIVE FIXTURES wired: OpenLigaDB (api.openligadb.de) - free, no key, no
  registration. Data license ODbL 1.0 (https://openligadb.de/en/license):
  commercial use allowed with attribution; the home screen shows
  "Data from OpenLigaDB (www.openligadb.de), licensed under ODbL 1.0" plus the
  last-refresh time. The app view is a Produced Work under ODbL 4.4 - attribution
  suffices; no share-alike on the app, and no modified database is redistributed.
- Leagues wired (verified current season 2026/27 against the live league list):
  UEFA Champions League (ucl), UEFA Europa League (uel2026), Premier League (pl),
  Bundesliga (bl1). OpenLigaDB has no current Turkish/Spanish/Italian/Saudi
  top-flight data - coverage is community-maintained and selective.
- Source field limits, shown honestly: no live flag (provider supplies only a
  finished flag - unfinished matches show kickoff time, never an inferred LIVE),
  stadium only when the provider has one, and NO broadcaster or commentator data
  (rows show "-"). No scores, no streams.
- Fair-use honoured: in-memory cache with a 5-minute minimum refresh interval,
  descriptive User-Agent, background-thread fetch, explicit loading and error
  states, tap-to-retry, and NO silent demo fallback - if the fetch fails the list
  stays empty with an explicit error. OpenLigaDB's terms ask widely distributed
  apps to fetch once centrally and serve clients from an own cache; that backend
  step is REQUIRED before any store release with a real user base.
- Unit + Robolectric tests passing: OLDB parsing of real saved responses,
  provider-supplied status mapping, filters, demo repository integrity, UI renders
  with real fixtures (`app/build/outputs/screenshots/`).
- EspnMatchRepository remains in the source OFFLINE ONLY (parser reference,
  never invoked): ESPN/Disney terms prohibit automated access and commercial use.

## Project structure

```
app/src/main/java/com/novyra/tv/
  model/
    Match.java            match entity + live/scheduled/finished status window
    Team.java             team with display short name
    MatchStatus.java      SCHEDULED / LIVE / FINISHED
    MatchStream.java      a playable stream; testStream flag marks demo media
  data/
    MatchRepository.java      fixtures source interface
    OpenLigaDbMatchRepository.java  LIVE fixtures (ODbL-licensed, no key)
    RepositoryProvider.java     current source holder (starts empty; no silent demo)
    DemoMatchRepository.java  bundled demo fixtures (tests only, assets/matches.json)
    MatchFilter.java          pure filter logic: ALL / LIVE / TODAY / TOMORROW
    StreamSourceProvider.java EXTENSION POINT for real broadcast sources (later)
  ui/
    MainActivity.java         tabs + matches list
    MatchAdapter.java         match cards (competition, status badge, teams, stadium, broadcaster)
    MatchDetailActivity.java  full details + watch button state
    PlayerActivity.java       ExoPlayer HLS playback (test streams only for now)
app/src/main/assets/matches.json  demo fixtures (fictional teams, offset-based times)
```

## Demo data — clearly labeled

Every bundled fixture is fictional. `matches.json` carries `"demo": true` and an
Arabic note; the home screen shows a permanent banner while demo mode is on, and
it is entered only by the user's explicit tap. Kickoff times are stored as minute
offsets from load time (re-anchored on each entry) so live/today/tomorrow/finished
states are all visible. Demo matches that carry a stream use only public test
media (Mux/Unified Streaming test assets), each labeled on screen as a
test stream, so the player path is exercised without claiming any real broadcast.

## Where real sources plug in (next step, to be discussed)

- Fixtures/schedules: a licensed fixtures API replaces `DemoMatchRepository`
  behind the same `MatchRepository` interface.
- Streams: `StreamSourceProvider.streamFor(match)` returns the verified stream
  for a match. Only permission-clean, official sources (e.g. broadcaster-owned
  players or licensed feeds) will be wired in. Premium football rights (beIN etc.)
  cannot be legally bundled; free-to-air availability varies by country.
- `MatchDetailActivity` already handles both states: stream present (watch
  enabled) vs absent (disabled with an explanatory note).

## Build

Requirements: JDK 17, Android SDK (platform 34, build-tools), Gradle 8.4.

```bash
export JAVA_HOME=/path/to/jdk17 ANDROID_HOME=/path/to/android-sdk
gradle assembleRelease          # APK at app/build/outputs/apk/release/app-release.apk
gradle testReleaseUnitTest      # unit + Robolectric tests
```

## Signing

The release APK is signed with a release key that is **not** part of this
repository. Provide the keystore and its credentials locally, never in the repo:

* keystore file: place it at the repo root (default name `novyra.jks`; change it
  with `storeFile` in `keystore.properties`), and
* credentials: either a `keystore.properties` file at the repo root

  ```
  storePassword=...
  keyPassword=...
  keyAlias=...
  storeFile=novyra.jks
  ```

  or the environment variables `NOVYRA_STORE_PASSWORD`, `NOVYRA_KEY_PASSWORD`,
  `NOVYRA_KEY_ALIAS` (and optionally `NOVYRA_STORE_FILE`).

`keystore.properties`, `local.properties`, `*.jks` and `*.keystore` are
gitignored. There is no default password in the build: a release build without
credentials fails with an explicit error.

To create your own key:
`keytool -genkeypair -v -keystore novyra.jks -alias novyra -keyalg RSA -keysize 2048 -validity 10000`

Keep the keystore and its credentials private and never commit them.

## Open and build (Android Studio)
File > Open > select this folder, let Gradle sync, press Run.
Debug APK from the command line: `./gradlew assembleDebug` (needs JDK 17 and the Android SDK; Android Studio sets both up). Output: `app/build/outputs/apk/debug/`. Release signing: create your own keystore, never commit it.
