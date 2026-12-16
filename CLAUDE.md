# 白い熊 写真掃除 — shiroikuma-shashinsoji

## What this is

An own Android app, not a fork: it cleans up directories of photos in which the same scene was
shot many times. It reads a directory, puts shots of the same scene into bundles, proposes which
photos of each bundle to keep and says why, and moves the others into a quarantine from which
they can be brought back until it is purged.

- Label `白い熊 写真掃除`, UI page `白い熊 写真掃除 UI`, app ID and namespace `shiroikuma.shashinsoji`.
- Kotlin, Jetpack Compose, one `:app` module, `minSdk 30`. No Fossify commons.
- Licence GPL-3.0-or-later. The theme package `sk` and `diag` come from 白い熊 百万瞬間. Of others
  the tree holds four models — DINOv2 ViT-S/14 quantised to 8 bits (Apache-2.0,
  `dinov2-small-int8.onnx`), YOLOX-Nano (Apache-2.0, `yolox-nano.onnx`), YuNet (MIT,
  `yunet.onnx`) and MediaPipe's Face Landmarker (Apache-2.0, `face-landmarker.task`), all in
  `app/src/main/assets/` — run by ONNX Runtime (MIT) and MediaPipe Tasks (Apache-2.0), both
  dependencies; `licenses/NOTICE.txt` names them.
- Japanese, English and Czech, all complete in every build: every string added or reworded gets
  its Japanese and its Czech in the same change, and the key sets of `values`, `values-ja` and
  `values-cs` are compared before a build is called done — plurals included. Czech: vykání in
  messages, the infinitive on buttons, „…“ quotation marks, „adresář“ and never „složka“.

The plan, with every decision 白い熊 took, is
`~/.claude/plans/harmonic-tumbling-candy-of-56796515-58c6-4789-a5a8-fd063d33de62.md`. Read it
before starting a stage. `CHANGELOG-shiroikuma.md` says what each build brought.

## Repository

- Own project: branch `main` only, no upstream, no mirror branch.
- Sync, commit and release are the global skills “up”, “c”, “p”, with the sheet
  `~/.claude/skills/up/repos/shiroikuma-shashinsoji.md`. “up” has nothing to do here.
- Never commit or push unless 白い熊 says so. The GitHub repository
  `ShiroiKuma0/shiroikuma-shashinsoji` is created at the first “/c”.

## Version and build

- `gradle.properties` holds `APP_VERSION` (ours; it changes only when 白い熊 authorises it, never
  with a stage of the plan — 0.1.1 since 2026-12-14),
  `BUILD_NUMBER` (the `+NNN`, back to 0 whenever `APP_VERSION` rises) and `FORK_VERSION_CODE` (a
  plain number, one higher per build, never reset).
- Build, sign, copy to `~/tmp` and raise the counters:
  `JAVA_HOME=/usr/lib/jvm/java-21-openjdk-amd64 ./gradlew buildFork < /dev/null`
- `assembleRelease` alone compiles and signs without copying or counting — use it for checks.
- Unit tests: `./gradlew testDebugUnitTest`. `LookerTest` runs the real model on the PC; with
  `-Dsoji.photos=<directory of .jpg>` it also compares two photos, with
  `-Dsoji.subjects=<directory>` it counts in how many the finder sees animals or people.
- Signing reads the gitignored `keystore.properties`, which names the keystore and a password
  file outside the tree. No password is ever written here, in a commit or in a chat.

## Where things live

`app/src/main/java/shiroikuma/shashinsoji/`:

| package | holds |
| --- | --- |
| `core` | what is measured in a photo (`Measure`), how photos become bundles (`Grouping`), where a photo's animals and people are and how sharp (`Subjects`), the part judged where there are none — the middle half, set by measuring (`Salient`), how a bundle is judged and its keepers chosen (`Ranking`), what the corrections teach about the weights (`Learning`), which photo was moved from where (`Moves`), the words the search finds a photo by (`Lookup`), the names of where a photo was taken (`Places`); pure Kotlin, unit-tested |
| `data` | `Store`: what was measured, the directories read before, what the quarantine holds, the corrections made by hand (SQLite, `soji.db`). `AppState`: the settings of bundling and judging |
| `scan` | `Scanner`: listing a directory and measuring what is new in it. `Looker`: the model that says what a scene looks like. `Finder`: the model that finds animals and people. `Copies`: files that are the same byte for byte. `Closer`: the closer look at the sharpest candidates of a bundle, at a larger size. It also has the faces read, by `FaceReader`: the two models that find faces and say whether eyes are closed or lowered and how much a face smiles. `ScanService`: the foreground service a reading runs in |
| `files` | `Access`: the “all files access” and the storages. `Quarantine`: moving photos away, bringing them back, purging |
| `ui` | `Desk` (the open directory and its bundles), `Finding` (the search over them), `Filters` (the filter look), the screens — home and directory chooser, bundles, all proposals in one list, a bundle, its split as proposed, merging it with others, the viewer, two photos compared, the quarantine, the report —, the dialog that says what a control does (`Hint`), the wording of the explanations (`Words`), the picture loader, the section “Cleaning” of the UI page |
| `sk` | the theme: colour roles, sizes, fonts, pills, switches, dialogs, menus, rows, the UI page, Export / Import, app language (from 白い熊 百万瞬間) |
| `diag` | diagnostics: the index trace (readings) and the work trace (bundling, quarantine), each behind a switch that is off by default |

`.scratch/icon/icon.py` draws the launcher icon and installs its layers.

## Rules of this app

- **Nothing is ever deleted outside the quarantine’s “Purge”.** Cleaning a bundle moves photos
  into `.shashinsoji-quarantine` at the top of their own storage, with a `manifest.tsv` of where
  each came from. Purging, behind its own warning, is the only place a photo is removed.
- **Photos are read where they lie, by their paths, and never copied.** The app has no network
  permission: the two MediaPipe asks for are taken out in the manifest, and the package is checked
  for them after a change of dependencies.
- **A photo alone is never proposed.** Only bundles of two or more are judged, and only against
  each other: every measure is a share of the best of the bundle, never an absolute mark.
  Two exceptions, each a bundle of its own kind (`Sort`): files that are the same byte for byte,
  and photos that show nothing (black, white, one even tone) — the latter always a close call,
  never cleaned with the clear ones. Too little detail alone never makes a photo junk.
- **An explanation names only what was measured.** The finder tells people from animals, and no
  more: every animal is “the animal”. Of a face it says “eyes closed or lowered” — the two cannot be told apart —
  and how much it smiles; never where someone looks.
- **The search of the bundles screen is as smart as the measures allow** (白い熊, 2026-12-16:
  “dog, Hawaiʻi, red, smile etc.”). `core/Lookup` turns each photo into words in English,
  Japanese and Czech at once: the COCO classes the finder is sure of (`Subjects.things` — for the
  search only; the judging and the explanations still know only “the animal” and people), the
  colours of the signature, faces that smile or have closed eyes, the place from the file's GPS
  position (`core/Places`, the asset `places.tsv.gz` from GeoNames, CC BY 4.0, rebuilt by
  `.scratch/geo/build_places.py`), the date and the file name. What the search needs beyond the
  measures is kept as `Tags` (columns `things`, `lat`, `lon`, `tagged`); raise `Store.TAGS` when
  they change — older photos are read again for them alone, not measured again, and only after
  the bundles are shown (`Scanner.tag`, run by `ScanService` after `Desk.take`): the reading for
  the search never stands between 白い熊 and the bundles, and its Stop stops it alone.
- **Every narrowed list uses the theme's filter look** (`ui/Filters`: `FilterTop`, `FoldUnder`):
  search with count and ✕, share bar of the states, tokens or pinned chips, fold button with its
  number, the fold-under in two sizes. Its roles and measures are the UI page's section
  “Filters”; order, pins and what is open are `SkUi.filter` keys (`flt_…`), which travel in the
  export and are reset by “Reset filter order”.
- **By default only shots of the same pose are bundled** (白い熊, 2026-12-12, on +003); whole
  events as one bundle are a switch (`AppState.WIDE`), off by default.
- **The bounds of bundling were set by 白い熊's own photos** (`GroupRule`, 2026-12-12); change
  them only by measuring again, never by feel.
- **Another app may hand a directory over** (`ui/Handover`, from +004; 白い熊 百万瞬間 does): an
  explicit intent with the action `shiroikuma.shashinsoji.action.OPEN_DIRECTORY` and the extras
  `path`, `deep` (for that reading only) and `photo`. It only opens a reading — nothing is moved
  without the hand —, takes paths and never URIs, and gives no result back. Tell the Hyakuman
  chat before changing any of it.
- **Moving pictures and videos are left alone**: counted, never bundled, never proposed.
- **A photo is measured once.** Its row in `soji.db` is good while the file keeps its size and
  its time of change; raise `Store.MEASURE` whenever what is measured, or how, changes.
- **A photo moved by either app stays the same photo in 写真掃除**: its rows follow the file —
  by size and time of change (`core/Moves`, in `Scanner.scan`), or by 白い熊 百万瞬間's notice
  `shiroikuma.shashinsoji.action.MOVED` with the extras `from` and `to` (`data/MovedReceiver`,
  exported, package-targeted). A vanished photo's row is kept 90 days (`photo.gone`) to be found
  again; a match that is not one to one takes nothing. Tell the Hyakuman chat before changing
  the notice.
- **What was gone through is not shown again** until a photo joins it that the app first saw
  afterwards (`FLAG_SETTLED`, columns `seen` and `settled`, `Grouping.unsettled`). “Show what
  was gone through” in the ⋮ of the bundles screen lifts that until the directory is closed
  (`Desk.again`); “Forget what was gone through” does so for good.
- **Splitting proposes, the hand decides**: `Grouping.finer` orders the photos of one bundle by
  look, by where the animal or person stands and by time; its weights are no bounds of bundling
  and say nothing about what belongs in a bundle. Where someone looks is not measured.
- **Every control of a screen says what it does on a long press** (`Hint`, `IconPill(help =)`,
  `SkPill(onLongClick = hint(…))`): a control added to a screen gets its `help_…` string in
  all three languages. The one exception is the ⋮ at the top right: a long press on it opens
  the UI page at once (白い熊, 2026-12-14, on 0.1.1+000).
- **What was put together or taken apart by hand stays** (table `byhand`): those photos are not
  compared again, whatever the strictness, until it is undone from the strictness dialog.
- **The model never decides alone whether the app works**: where it cannot be loaded or run, the
  photos are bundled by colours and layout, and the bundles screen says so.
- **Every change of a proposal by hand is written down** (table `correction`), and learned
  from (`Learning`, from 20 corrected bundles on): only the four weights move, they stay near
  the ones that are set, and the learned ones are kept apart from them (`AppState.learned`).
- **No colour outside the role table.** Every colour is a role in `sk`, set on the UI page. The
  only colour in XML is the window background in `themes.xml`.
- **Designed for thousands of photos in a directory**: nothing but drawing on the main thread;
  pictures are read at about the size they are shown at.
- The settings live in the preferences file `shiroikuma_shashinsoji`; the theme’s in
  `shiroikuma_ui`. Both travel in Export / Import.
- **What the app has measured and recorded is part of the backup** (白い熊, 2026-12-16: “It must
  be robust, so it's not lost — it should also be part of backup.”): the part “measures” of
  Export / Import is `soji.db` itself, copied whole by `VACUUM INTO` (`Store.copyTo`). On import
  it is checked (`Store.sound`), put aside, and takes its place at the next start, before anything
  opens it (`Store.adopt`); the table `held` is carried over from the live database, because the
  quarantine is what lies on the phone now, and the database before the import is kept once as
  `soji-before-restore.db`. A new table belongs in the backup by itself; one that describes the
  phone as it is now, like `held`, is carried over in `adopt` too.
- No file written on the phone ends in `.log`.
