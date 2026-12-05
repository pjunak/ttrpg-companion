# Google Play

The Play build is the `play` flavour: the same app without the in-app updater
and its install permission. CI signs it as an app bundle on every push to
`main` and, once `PLAY_SERVICE_ACCOUNT_JSON` is set, releases it to the
internal testing track. Players on the tester list install it from the Play
Store and Play keeps it up to date. A public listing would first need a closed
test with at least 12 testers opted in for 14 days in a row (the rule for
personal developer accounts), so the players use internal testing.

| Path | What it is |
| --- | --- |
| `listing/<language>/` | Title, short and full description for English (`en-US`, the default) and Czech (`cs-CZ`) |
| `graphics/` | The 512 × 512 icon and the 1024 × 500 feature graphics; `node tools/render-store-graphics.mjs ../ttrpg-codex` renders them from the launcher icon and the app's fonts |
| `privacy-policy.md` | The privacy policy; Play links to <https://github.com/pjunak/ttrpg-companion/blob/main/play-store/privacy-policy.md> |
| `../captures/play-store/<language>/` | Phone screenshots from the `Pixel_7` emulator. Git-ignored, because they show campaign content |

## Setting up Play Console

Only the account owner can do these steps. Nothing here needs a password or
key typed anywhere but on your own computer and in Play Console.

1. **Create the app.** Play Console → Create app: name *TTRPG Companion*,
   default language *English (United States) – en-US*, *App*, *Free*, accept
   the declarations.
2. **Keep our signing key.** Before the first upload: Test and release →
   App integrity → App signing (or the signing box on the first release's
   page) → *Change app signing key* → export and upload a key from a Java
   keystore (PEPK). Download `pepk.jar` and the encryption key Play offers,
   then run the command Play shows with
   the keystore `L:\Backups\ttrpg-companion\signing\companion-release.p12` and
   alias `companion`, using Android Studio's Java:
   `& 'C:\Program Files\Android\Android Studio\jbr\bin\java.exe' -jar pepk.jar …`.
   Type the keystore password (from `store-password.txt` beside it) when
   asked, upload the ZIP it writes and delete the ZIP. Do not register a
   separate upload key: CI signs bundles with this same key. Afterwards App
   signing shows the certificate SHA-256 starting `10:B7:F1` and ending
   `C6:5E`, as in `L:\Backups\ttrpg-companion\README.md`.
3. **First release by hand.** Once the commit that adds the `play` flavour
   is pushed and CI has passed, download the `play-bundle` artifact
   of that run (GitHub → Actions → CI → the run → Artifacts; kept 14 days)
   and unzip `ttrpg-companion-<build>.aab`. In Play Console: Test and release
   → Testing → Internal testing → Testers → create an email list (for example
   *Players*) with each player's Google account address → Save. Then Create
   new release → upload the `.aab` → Next → Save and publish (or *Start
   rollout to Internal testing*).
   If Play refuses the package name `eu.junak.ttrpg.companion` because it is
   already registered (it is, in your Android Developer Console, for developer
   verification), or asks for a new `adi-registration.properties` snippet,
   stop there and decide before changing either: every installed copy uses
   that package name, and the file proves the key for developer
   verification.
4. **Invite the players.** Internal testing → Testers → *Copy link* and send
   it. Each player opens it signed in with the listed Google account, accepts,
   and installs from the Play Store. A phone that has the GitHub build gets
   the Play build over it and keeps its sites and sign-ins, because both use
   the same key.
5. **Fill the store listing.** Grow users → Store presence → Main store
   listing: the texts from `listing/en-US/`, `graphics/icon-512.png`,
   `graphics/feature-graphic-en-US.jpg` and the phone screenshots from
   `captures/play-store/en-US/`. Then *Manage translations* → *Add your own
   translations* → Czech (`cs-CZ`) with `listing/cs-CZ/`, the Czech feature
   graphic and screenshots. Store settings: category *Entertainment*, your
   contact email (shown on the listing), website
   `https://github.com/pjunak/ttrpg-companion`.
6. **Let CI upload.** In Google Cloud Console: create a project, enable the
   *Google Play Android Developer API*, create a service account with no
   roles, and add a JSON key to it (Keys → Add key → JSON). In Play Console →
   Users and permissions → Invite new users: the service account's email,
   App permissions → TTRPG Companion → *Release apps to testing tracks* → Invite.
   In GitHub → the repository → Settings → Secrets and variables → Actions,
   add `PLAY_SERVICE_ACCOUNT_JSON` with the whole JSON file, then delete the
   downloaded file (a new key can be made at any time). From the next push on,
   every `main` build reaches the testers within minutes. This works only
   after step 3: Play accepts uploads through its API only for an app that
   already has a release.

## App content answers

Internal testing does not wait for these, but Play Console lists them on its
dashboard and a closed test or public listing needs them. Policy → App content:

| Declaration | Answer |
| --- | --- |
| Privacy policy | The URL above |
| Ads | No ads |
| App access | All or some functionality is restricted: the app needs the address of a TTRPG Codex site. Only for a closed test or public release: give reviewers a site address and a player password that stays valid; a throwaway demo site is safest, never a DM password |
| Content rating | Category *All other app types*. No violence, sexual content, profanity, drugs or gambling in the app itself; *Users can interact or exchange content*: Yes (players and the DM share notes on their site); no location sharing, no digital purchases. Expect *Everyone* / *PEGI 3* with *Users Interact* |
| Target audience | 18 and over (avoids the Families policy) |
| Data safety | Data collected: Yes. *App activity → Other user-generated content* (session notes and character sheet changes, sent to the campaign site the user adds): collected, not shared, not processed ephemerally, optional, for *App functionality*. No other data types. Encrypted in transit: Yes. Deletion: the data lives on the site the user chose, so its owner deletes it; the app creates no accounts |
| Advertising ID | No |
| Government, financial, health, news | None |

The app sends nothing to the developer; declaring what it sends to the site
the user adds is the cautious reading of Google's definition of collection.
