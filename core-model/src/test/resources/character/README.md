# Character service recordings

Real answers of the `dnd5e.character` **4.1.0** service (requests
`character.v3` with `view: true`, answers `character-response.v3` carrying a
`character-view.v1` play view) and of `dnd5e.rules-engine` 6.1.0 `get-record`,
recorded on 2026-12-02 through the host's client service routes against a
throwaway local host.

| Part | Version | Commit |
| --- | --- | --- |
| Host (`ttrpg-codex`) | 2.2.0 | `84e2b24` |
| Character Sheets (`dnd-sheets`, provides `dnd5e.character`) | 6.6.0 | `5dc7188` |
| Engine (`dnd-engine`, provides `dnd5e.rules-engine`) | 6.6.0 | `03cc68b` |
| D&D 2024 Compendium | 3.8.0 | `6b0f079` |

`character.request.schema.json` and `character.response.schema.json` are
copied unchanged from the Sheets add-on's `contracts/` at that commit.

## The characters

Mira Quill (`mira-quill`, public) is a made-up level 5 High Elf wizard
(Evoker, Sage background) with a quarterstaff, daggers, two Potions of Healing
pinned for quick use, coins, prepared spells and ritual spells in her
spellbook. Hollow Agent (`hollow-agent`) is a DM-only record without a sheet.
The `load-*` and `save-*` files follow one session of play on her sheet,
revisions 1 to 19.

Bren Ashcroft (`bren-ashcroft`) is the companion mockup's made-up Human
Paladin 5 (Oath of Devotion): chain mail, shield, a longsword with Sap,
javelins and a backpack and belt pouch, Lay on Hands, Channel Divinity with
Sacred Weapon, and Find Steed and Divine Smite with one free cast each. His
`sheet-bren-load.json` shows him at 31 of 44 hit points, concentrating on
Bless, poisoned and inspired. In `sheet-bren-marks.json` he is Poisoned, at
Exhaustion 2, with Sacred Weapon on and a timed DM grant "Shrine blessing"
(+1 Armor Class), so the view's rows carry temporary effect marks. Corin Vale
(`corin-vale`) is a made-up Human Warlock 2 with pact slots and a thrown
dagger.

## Files

Each `.json` file is `{method, params, http, ms, response}`: the params sent
to `POST /api/services/call`, the HTTP status, the local time in milliseconds
and the host's body (the `client-service-result.v1` envelope, or
`{"error":{...}}`). Answers are whole; a play answer is small enough to keep.

- `connect-present.json` and `connect-rules-engine.json` are answers to
  `POST /api/services/connect`. `connect-absent.json` is that answer when no
  add-on provides the contract, written by hand in the same shape.
- `load-sheet.json`, then `save-play-*` and `save-build-*`, are Mira's
  session. A build save's `params.inputs` are the answer before it with one
  field changed. `save-play-refused` is a change the rules refuse (`invalid`),
  `save-play-conflict` one made on an old revision (`conflict`), and
  `save-play-repeat-second` the same operation sent again: its answer is the
  first one's receipt, a saved sheet whose view is not playable.
- `load-rules-adopted` was read after the DM removed a book no character
  uses: the change is adopted quietly and the sheet stays playable.
  `load-rules-changed`, `save-play-rules-changed` and
  `save-build-rules-changed` were recorded after the DM removed the book of
  Mira's potion, a change that needs a review on the website.
- `load-engine-disabled` and `save-play-engine-disabled` are answers without
  a rules engine (`unavailable`, with the saved sheet).
- `load-dm-agent-no-sheet` and `load-player-missing` have no sheet;
  `load-player-dm-only` and `save-build-missing-key` are refused (403) and
  `save-build-unknown-field` is not a valid request (400).
- `sheet-bren-*.json` and `sheet-corin-load.json` are the other two
  characters, as described above.
- `rules-get-record-item.json` and `rules-get-record-spell.json` are whole
  rules records as a sheet's detail fetches them; `rules-get-record-missing`
  is the Engine's answer for a record that does not exist (500).
- `events-addon-data-changed.txt` is what a second player session read from
  `GET /api/events` while a sheet was saved (kept from the recordings of
  2026-11-23; the host is the same version).

Files are written as one line; pretty-print them to read.

Compendium text (summaries, descriptions, excerpts, rules text, materials and
long casting times) is replaced by `Placeholder: compendium text removed.`;
names, IDs and numbers are kept. Actor IDs are replaced by `<role>-actor-<n>`.
Engine and Sheets wording (messages) is unchanged.
