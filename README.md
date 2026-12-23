# TTRPG Companion

**Living Scroll**, an Android app for players and DMs of TTRPG Codex campaign
sites.

## What works

- **Sites:** add any number of campaign sites by address and sign in with the
  site's player or DM password, or read the public campaign without one. The
  app reopens the site used last.
- **Overview:** each site opens on its party, the last session's events,
  recently changed records, what you read last and every page with records.
- **Reading:** every record page (characters, locations, events, mysteries,
  factions, pantheon, artifacts, history, companions) with its portrait,
  facts, Markdown article, known facts and questions, relationships, related
  records, the records that mention it and a preview of a location's own map.
  Wiki links open records natively; pages filter by name, party and status;
  search finds every word, in any order and ignoring accents, across names,
  subtitles, tags and excerpts, as the website does. A DM sees which entries
  are hidden from players and can reveal or hide an entry from its page.
- **Maps:** the world map and each location's own map, panned and pinched
  across the site's map tiles (or the original image when the site does not
  tile it), with a marker for every placed location this session may see and,
  on request, the story trail of events. Tapping a marker opens its page; a
  location's page shows it on its map.
- **Session notes:** sessions list the campaign's events by session; start
  the next session, write a note whose first line becomes the event's name,
  or open the full editor for its session, date, priority, summary,
  description and the characters and places involved (a DM's new events
  start hidden unless the campaign's settings say otherwise). Saving needs a connection and a signed-in session. Leaving
  with an unsent note or unsaved changes asks first, leaving while a save is
  on its way offers to wait for it, and a save keeps going if the screen is
  left anyway.
- **Character sheet:** on sites running host 2.2.0 or newer with the Character
  Sheets add-on (6.7.0 or newer) and the Rules Engine, a character's page
  offers "Open sheet". The sheet is native. Its top bar holds the name, species
  and classes and whether the sheet is saved; each of its five tabs starts with
  a glance card. Combat: hit points with a keypad for damage, healing and
  temporary hit points, armor, speed, initiative, inspiration, concentration
  and conditions, then attacks, limited uses, feature switches, resistances and
  immunities, hit dice and rests. Abilities: proficiency, Passive Perception
  and special senses, the abilities with their saves, and skills. Initiative,
  checks, saves, skills and attacks show the sheet's net Advantage or
  Disadvantage, with the full word for screen readers. Spells: save
  DC, spell attack and prepared spells per casting class, concentration, slots
  and every way to cast. Gear: carried weight, attunement and coins (a tap on
  a coin spends or adds an amount), then quick use, hands, worn and carried
  items, each counted up or down from its detail. More: class, species and
  size, background and languages, then features, feats and proficiencies. A
  tap on an item, an attack, a spell, a limited use, a feature switch, a
  condition, the spell being concentrated on, a feature, a feat, the species
  or the background opens what the rules say about it, with the player's
  notes on an item; the rules text is whole, loads when first opened and is
  then kept on the phone. A value that something temporary changes right now
  (a condition, a feature switched on, a DM grant that expires) takes a
  colour, green for a bonus, red for a penalty, violet for both or neither,
  with a soft glow and a small marker; tapping it lists what changes it.
  An unfinished character links to the web Builder. Equipment management,
  import and export also open the website. The phone keeps a read-only
  copy for offline use. The app removes it when the site reports a missing
  character or denies access. An open sheet refreshes when rules change.
  Changes need the site and save one at a time. If a save stalls, choose
  "Try again" or "Discard". Back asks before leaving with changes pending.
  Leaving stops retries and drops queued actions. A request already sent
  may still succeed. "My character" puts one
  character on the site's home screen.
- **Look and language:** the website's fonts (Cinzel and Lora), the site's
  Classic or Moonlit colours in light or dark, and English or Czech following
  the site's language.
- **Offline and failures:** the last campaign copy stays on the phone; without
  a connection the app shows it and says how old it is. A copy is shown only
  to the role it was read under, so it goes when the session ends or changes.
  Maps and map tiles already viewed stay viewable from a bounded cache. A
  failed load, sign-in or save says why in the reader's language (no
  connection, timeout, an error from the site) and offers to try again.
- **Live:** while a site is open, changes made on the website appear within
  seconds; reconnecting catches up on what was missed.
- **Website:** anything without a native screen (the Builder, DM tools, map
  editing, add-ons) opens the site's page in the phone's browser.
- **Updates:** installed from Google Play, the app is updated by Play.
  Installed from GitHub, it checks GitHub quietly at start; when a newer
  release exists, the Settings button (or the menu on a site's home) shows a
  dot, and Settings → Updates downloads, verifies and installs it.

## Requirements

- A TTRPG Codex 2.x site over HTTPS.
- Android 8.0 or newer.

## Build

Open the folder in Android Studio and run the `app` configuration, or:

```powershell
$env:JAVA_HOME = 'C:\Program Files\Android\Android Studio\jbr'
.\gradlew.bat assembleDebug test lintDebug
```

The debug build installs beside a release build as
`eu.junak.ttrpg.companion.debug`. The app has two distribution flavours,
`github` (with the in-app updater, the default in Android Studio) and `play`
(for Google Play, without it); the commands above cover both, and a single
one builds with, for example, `assembleGithubDebug` or `bundlePlayRelease`.

## Testing against a local host

Run the host on a throwaway data directory (see the host's README), for
example on `127.0.0.1:3077`, then forward that port into the emulator and add
the site as `http://localhost:3077`. Debug builds accept plain HTTP only for
local hosts.

```powershell
adb reverse tcp:3077 tcp:3077
```

For the character sheet, sign in to that host as DM, install the D&D 2024
Compendium, Rules Engine and Character Sheets release ZIPs under Settings →
Add-ons, and build a character on its page; its sheet then opens in the app.
The recorded answers in `core-model/src/test/resources/character/` come from
such a host; their README names the versions.

## Releases

Every push to `main` that passes CI publishes a signed APK as release
`v0.1.<build>` and, once Google Play is set up, releases the signed app bundle
of the same build to Play's internal testing track as its own app,
`eu.junak.ttrpg.companion.play`. CI signs both with the same key; for Play it
is the upload key, and Play signs what it installs with its own key (Play App
Signing). Before the first
release, create a signing key once and add it to the repository's Actions
secrets:

```powershell
keytool -genkeypair -v -keystore companion-release.jks -alias companion -keyalg RSA -keysize 4096 -validity 36500
```

| Secret | Value |
| --- | --- |
| `KEYSTORE_BASE64` | The keystore file, base64-encoded |
| `KEYSTORE_STORE_PASSWORD` | The keystore password |
| `KEYSTORE_KEY_ALIAS` | `companion` |
| `KEYSTORE_KEY_PASSWORD` | The key password |
| `PLAY_SERVICE_ACCOUNT_JSON` | Optional: a Google Play service account's JSON key; without it the app bundle is only kept as a workflow artifact |

Keep the keystore outside the repository; losing it means players must
uninstall before the next update. Players install the first APK from the
release page (allowing installs from the browser once) and update from the
app afterwards, or join the Play test and install from the Play Store. The
two are separate apps: a player who moves to Play adds their sites again and
can then uninstall the GitHub app.
[play-store/](play-store/README.md) holds the store listing and the Play
Console steps.

## Layout

```text
app/             Compose UI, navigation, theme
core-model/      Host wire formats and campaign presentation rules (pure Kotlin)
core-network/    HTTP client, sessions, sites, campaign and sheet copies, live events
feature-update/  GitHub release updates
```
