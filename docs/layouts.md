# Keyboard layouts

One JSON file per language in `app/src/main/assets/layouts/<language>.json` (ISO 639-1 code). The keyboard shows the active language (the device language the first time, if enabled; then the last one chosen), else `en`. Adding a language = its layout file + a `LANGUAGE_NAME_<CODE>` string in `values/` and `values-es/` (the name in its own language); no code changes.

```json
{
  "language": "es",
  "name": "LANGUAGE_NAME_ES",
  "rows": [
    [{"type": "character", "output": "q"}, …],
    [{"type": "shift", "width": 1.5}, …, {"type": "delete", "label": "⌫", "width": 1.5}],
    [{"type": "layer", "to": "symbols", "label": "?123", "width": 1.5}, {"type": "character", "output": ","}, …]
  ],
  "layers": {
    "symbols": [[…], …],
    "symbols2": [[…], …]
  }
}
```

| Field | Required | Default | Notes |
|---|---|---|---|
| `language` | yes | – | must match the file name |
| `name` | yes | – | string key of the language name, shown on the space bar |
| `shortName` | no | – | string key of a shorter name, used when `name` doesn't fit the space bar (then it is cut with "…") |
| `rows` | yes | – | non-empty rows of keys: the letters page |
| `layers` | no | – | other pages by name: `symbols`, `symbols2`; each has as many rows as `rows` (005) |
| `type` | yes | – | `character`, `space`, `shift`, `delete`, `enter`, `layer`, `emoji` (opens the emoji panel; hidden where the field allows no emoji, like passwords, and the row's space takes its width), `spacer` (an empty slot: keeps a pad's columns aligned, not drawn, takes no touch), `currency` (symbol pages only: the device region's currency, see below) |
| `to` | `layer` | – | page the key opens: `letters` or a page in `layers` |
| `output` | `character` | – | text committed on tap |
| `label` | no | `output` (characters), empty | drawn on the key |
| `shifted` | no | `output` uppercased | used from 004 |
| `width` | no | 1 | key units, > 0; the widest row spans the keyboard, shorter rows are centered |
| `longPress` | no | `[]` | non-empty strings: alternatives shown on hold, first one preselected (005) |
| `a11y` | no | label | string key read by TalkBack (004) |
| `shortcuts` | no | `[]` | `character` keys without `longPress`: shortcut ids offered on hold instead of characters, `language` (next language, only with several enabled), `settings` (the app's settings), `one_handed` (one-handed mode on or off, only in portrait and from 360 dp wide) and `clipboard` (clipboard history, only with its setting on, never in password fields or while locked), in the order shown (029, 037, 058, 059) |
| `slot` | `currency` | 0 | 0 = the region's main currency, with the others on long-press; 1–3 = the others in order (029) |

Currency (029): `app/src/main/assets/currency.json` lists the currencies in order (`symbol` and its TalkBack string key `name`), the `default` one, and `regions` (ISO 3166 code → symbol). The region is the first system locale's country, read on every show; an unknown region gets `default`. Validated on load (version 1, four currencies, known symbols, two-letter codes); an invalid table gives the dollar everywhere, logged. Adding a region = one entry, no code.

Validated on load: an invalid file is skipped and logged, and `en` is used; `en` itself must be valid. Every bundled layout must keep each key's hit area ≥ 32 × 48 dp at 360 dp, on every page, and the same bottom row on every page (the build's tests check both): a language that needs more keys per row moves letters to long-press.

## Field pads and variants (007)

The focused field picks what is shown (`field/FieldPolicy`): letters of the active language for text and passwords; for email and URL the same letters with the bottom row's `,` replaced by `@` or `/`, which keeps its shortcuts (a layout without that comma is shown unchanged); a pad for number, numeric password, datetime and phone fields.

Pads are language-independent, in `app/src/main/assets/pads/<pad>.json`: `number`, `datetime`, `phone`. Same format as a layout, with `"pad": "<pad>"` instead of `language` and `name`, and the same row count as the letters (no height jump between fields). A 4 × 4 grid: digits in place, a right column for delete, symbols and Enter. On the number pad, `,` and `.` show in every number field except numeric passwords, and `-` only in signed ones; otherwise their slot is left empty.


## Number row (008)

With the number row setting on, letter layouts (text, password, email, URL) show the first row of the `symbols` page above the letters; it must be all character keys (the digits). Both symbols pages show it too, in the same place: page 1 shows the first row of `symbols2` in place of its own digits, and `symbols2` keeps its four rows under it (050). Every page keeps the letters' key size and height: a layout without `symbols2` keeps page 1 as with the number row off and leaves the missing row empty at the top, so switching pages never moves the bottom rows or changes the keyboard's height (031). Pads never get the number row. While searching emoji every page is as with the number row off, without digits on long-press either, and the search takes the row's place (049).

With it off, each key of the first letters row gets on long-press the digit at its index in that `symbols` row (none past the last digit): after the first alternative, or first with the "numbers first" setting, or alone (047). Keys with something on long-press show a corner hint, derived from the popup, never from layout data.
