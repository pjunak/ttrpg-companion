# TTRPG Companion

Native Android app for TTRPG Codex campaign sites, called **Living Scroll**
on the phone and on Google Play (`app_name`; the repository and packages keep
`ttrpg-companion`). The host
([`ttrpg-codex`](https://github.com/pjunak/ttrpg-codex)) owns every campaign
record; the app signs in with a site's password, reads the role-projected
campaign, keeps a copy for offline reading and opens the site's own web pages
in the device's browser for anything without a native screen. Why it exists and what it will cover is
in the host's [ADR-0008](https://github.com/pjunak/ttrpg-codex/blob/main/docs/decisions/0008-android-companion-app.md);
its tasks live in the host's
[backlog](https://github.com/pjunak/ttrpg-codex/blob/main/docs/BACKLOG.md).

This is a personal project. Keep campaign data and sessions safe, then favour
simple, clear code over extra hardening or process.

## Read by task

- [README.md](README.md) for setup, testing against a local host and releases.
- Before changing a host call: the host's
  [client API](https://github.com/pjunak/ttrpg-codex/blob/main/docs/reference/CLIENT_API.md)
  lists every route this app may use, including add-on services by contract
  (host 2.2.0 and newer).
- Maps follow the host's `docs/reference/MAPS.md` and
  `frontend/src/app/campaign-map.ts` (which pins a map shows, marker sizes
  and the hash that picks random marker images, the event trail);
  `core-model` `CampaignMap.kt`, `MapTiles.kt` and `MapViewport.kt` mirror
  them.
- Record pages, list subtitles, excerpts and icons follow the host's
  `frontend/src/app/routes.ts` and `campaign-projection.ts`; the dashboard
  and settings lists follow `campaign-projection.ts`, `campaign-party.ts`
  and the record views; record facts follow `codex-record-page.ts` and, for
  characters, `codex-character-profile.ts`; questions, theories and clues
  follow `campaign-notebook.ts` (`Notebook.kt`). `core-model` turns them into
  `CampaignPages`, `CampaignOverview`, `RecordDetails` and
  `CampaignSettings`.
- Titles beside names and the marks on portraits follow `record-name.ts` and
  `character-marks.ts` (`RecordNaming.kt`).
- Revealing and hiding whole records follows `codex-record-audience.ts` and
  `campaign-preparation.ts` (`CampaignAudience.kt`), search follows `campaign-search.ts`
  (`CampaignSearch.kt`) and sessions follow `campaign-timeline.ts`
  (`SessionNotes.kt`).

## Commands

Gradle needs JDK 17+; Android Studio's bundled JBR works.

```powershell
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
.\gradlew.bat assembleDebug test lintDebug
.\gradlew.bat :core-model:test :core-network:testDebugUnitTest   # focused
```

## Architecture

```text
app/             Compose UI, navigation, ViewModels, theme, live updates
core-model/      Pure Kotlin: host wire formats, record pages, wiki links, search, map math
core-network/    OkHttp client and per-site cookies, host client, sites, campaign and sheet copies, maps, events, add-on services
feature-update/  GitHub release check, verified download, installer handoff (github flavour only)
```

Dependencies point inward: `app` uses everything, `core-network` uses
`core-model`, and `core-model` has no Android dependencies.

The app has two distribution flavours. `github` (the default) includes
`feature-update` and its install permission; `play` leaves both out, because
Google Play forbids self-updates. Only `AppUpdates` and Settings'
`UpdatesSection` differ (`app/src/github`, `app/src/play`); everything else is
shared. The `play` build installs as its own app,
`eu.junak.ttrpg.companion.play` (see Release). `lintDebug` and `lintRelease`
lint both.

## Host contract

- Routes: `GET /api/version` (major version 2), `GET /api/auth`,
  `POST /api/login`, `POST /api/logout`, `GET /api/campaign`
  (`campaign-data.v1`), `GET /api/events` (SSE with `Last-Event-ID`),
  `GET /api/media/{blob}`, for maps `GET /api/media/latest/world-map/main`,
  `GET /api/media/{blob}/tiles/v1/manifest` (`map-tiles.v1`) and
  `.../tiles/v1/{level}/{x}/{y}`, and, for session notes (events only),
  `POST /api/campaign/transactions`. Anything else opens in the device's
  browser.
- Writes are online only. They change only the fields the editor shows,
  merge with changes made elsewhere and ask before overwriting the same field
  (`core-model` `SessionNotes.kt`, `core-network` `EventWriter`).
- The host decides roles and projections. The app never shows data the
  session's projection lacks and never asks for a role.
- Find add-on features by service contract and version through
  `POST /api/services/connect` and `/call`, never by add-on ID. Optional
  features hide themselves when no provider answers or the host is older than
  2.2.0 (`405`).
- A wire change needs both sides checked: the host's tests and this app's
  model and client tests.

## Character sheet

- Service `dnd5e.character` `^4.2.0` (Character Sheets 6.7.0), found by
  contract through `CharacterService`, never by the add-on's ID; the sheet
  hides itself without a provider. Every request asks for the play view
  (`character.v3` with `view: true`); the answer (`character-response.v3`)
  carries a `character-view.v1` view and the authored inputs
  ([ADR-0009](https://github.com/pjunak/ttrpg-codex/blob/main/docs/decisions/0009-sheet-commands-and-views.md)).
- The app draws the view and derives no rules from it: what a row is called,
  what it can do now (its `commands`, with `available`), every way to cast a
  spell and what a value is changed by all come from the service.
  `CharacterSheet` is the screens' model, read from the view's `entries` by
  kind; a view that is not `playable` (changed or missing rules, a refused
  change, a repeated save's receipt) shows the saved sheet without spells to
  cast.
- The readers are hand-written: `core-model` `character/`
  (`CharacterAnswer`, `CharacterSheet`, `CharacterRequest`, `RulesRecord`).
  Their tests check requests and readers
  against pinned copies of the contract's schemas and recorded answers in
  `core-model/src/test/resources/character/` (its README says from which
  versions and how they were recorded).
- Every change is a play command (`PlayChange`): damage and casts, and also
  conditions, Inspiration, spent uses, coins and item counts (the last two
  from the service's 4.3.0). A control is offered only while the row lists
  its command. The app never edits or sends
  the raw inputs. `core-network` `CharacterSession` owns the rules. Commands go
  one at a time and name no revision, so the service makes each on the
  character as it is now. A command whose answer was lost is sent again with
  the same operation ID and the revision it was made on, so it is never made
  twice; later changes wait behind it, and one that then meets a sheet
  changed elsewhere is given up with a notice. The app never adopts rules: changed or unavailable rules make the
  sheet read-only and send the player to the website. The sheet loads again
  when the add-on's data changes and when its screen returns.
- The device copy (`SiteStore`, `character-copy.v2`) is the newest answer,
  kept with the role it was received under, shown only to that role and only
  until the host answers. An answer that the sheet is not for this session
  (signed out, forbidden, not found, not offered) ends its showing, and
  forbidden or not found removes it.
- The sheet's top bar holds only the name, species and classes, and the save
  badge. Each tab starts with its glance card, built from `ui/components`
  `Glance.kt`; a glance shows only values the answer carries and leaves out a
  box or row it lacks, never looking it up elsewhere.
- Temporary effect marks are the `marks` of the view's rows and of the view
  itself, shown only for a view made with the current rules.
  `TemporaryEffects` skips a mark it cannot read. `ui/sheet/MarkPresentation.kt`
  maps what a screen shows to the view's row and value name; screens never
  derive a tone from conditions or roll marks. Tones are `MarkColors` in the theme,
  shown by `ui/components/Marked.kt`. Adv and Dis tags show the sheet's own
  net roll marks (skills, every attack) and take a tone only from
  `tagTone`, when a temporary cause gives them.
- A tap on a row opens its detail (`ui/sheet/DetailPresentation.kt`, shown by
  `DetailSheet.kt` through `LocalSheetDetails`). A detail shows the row's own
  values at once, then the whole rules text of the record the row names
  (`record`: kind, ID and content hash). `core-network` `RulesRecords` fetches
  it through `dnd5e.rules-engine` `^6.1.0` `get-record`, found by contract,
  and keeps it per site by its hash, so a record is fetched once per content
  and opens again without a connection; without one and without a copy the
  detail says the text could not be loaded.
  A detail shows a value once: a fact the rules text already states is left
  out (`states`). A condition's or concentration's chip opens from its name
  and ends from its cross; a feature switch changes only from the switch.
- Before changing the sheet, read the Character Sheets add-on's `contracts/`
  (`character.service.json` and the schemas) and `docs/`; Czech names that
  its `locales/cs.json` has are taken from there, so the phone and the website
  agree.

## Conventions

- Kotlin, Compose Material 3, Hilt, coroutines and Flow, versions from
  `gradle/libs.versions.toml` (kept in step with Baton where they overlap).
- ViewModels own orchestration; composables render state and send events.
- Colours, spacing and typography come from `ui/theme`; screens use shared
  pieces from `ui/components` instead of local styling.
- User-visible text lives in `res/values/strings.xml` with a Czech copy in
  `res/values-cs/`; add both. A site's screens follow its theme and language
  through `SiteScope`; icon-only buttons have content descriptions.
- Titles use Cinzel and articles Lora (`res/font`, licences in
  `assets/licenses`), as on the website.
- Icons are the website's: `ui/icons` draws them by semantic name
  (`UiIcon`, `UiMapMarker`, `UiArt`, `StoredIcon` for `icon:<name>` values)
  with the site's custom pack laid over them. A subject's icon takes the
  colour of its meaning (`IconTone`) unless the caller asks for `plain`.
  `core-model` `CampaignIcons.kt` mirrors the host's
  `frontend/src/ui/icons` (names, stored tokens, `codex-icon-pack.v1`
  parsing). `IconPacks.kt`, `res/drawable-nodpi/art_*` and the licence note
  `assets/licenses/icons.md` are generated: run
  `node tools/generate-icon-packs.mjs ../ttrpg-codex` after the host's icons
  change. Do not add Material icons.
- One OkHttp client and cookie jar serve REST, images and the event stream.
  Session cookies are stored encrypted per site origin; passwords are never
  stored.
- Each site keeps its campaign copy, map details, character sheet copies and
  "My character" on the device (`SiteStore`); removing the site removes them.
  The campaign copy is kept with the session role it was read under and shown
  only to that role (the site's saved role while it has a session, else
  signed out), as the sheet copies are.
- HTTPS only. Debug builds also accept plain HTTP to local development hosts.

## Release

A push to `main` builds, tests, lints and signs both flavours (see
[CI](.github/workflows/ci.yml)). The `github` APK is published as GitHub
release `v0.1.<build>`; the in-app updater offers it and Android's installer
asks the user. The `play` app bundle is released to Google Play's internal
testing track when the `PLAY_SERVICE_ACCOUNT_JSON` secret is set;
[play-store/](play-store/README.md) holds the listing and the Play Console
steps. The build number is the workflow run number and must only grow. Both
flavours share it and the signing key. The `play` build is its own app,
`eu.junak.ttrpg.companion.play`, because `eu.junak.ttrpg.companion` is
registered for developer verification in the Android Developer Console
account and Google Play accepts only names registered in the Play account;
Play signs installs with its own key and takes ours as the upload key.
Signing needs the
`KEYSTORE_BASE64`, `KEYSTORE_STORE_PASSWORD`, `KEYSTORE_KEY_ALIAS` and
`KEYSTORE_KEY_PASSWORD` secrets; never commit a keystore or change the signing
key without the owner. Commit locally after validation; pushing and publishing
need the owner's explicit approval.
`app/src/main/assets/adi-registration.properties` proves the signing key for
Google's Android developer verification and ships in every release; do not
remove or edit it without the owner.

## Testing

Models, wire parsing, the host client, the repositories, `EventWriter`, the
character session, the sheet's presentation rules and the session-note
ViewModels have JVM tests. Network and ViewModel tests run against
`FakeHost` (MockWebServer), shared as `core-network` test fixtures; app tests
use Robolectric for Android classes such as navigation routes. For UI or
protocol changes, also run the app on an emulator against a throwaway local
host (README); never point it at a live site's data during development.
