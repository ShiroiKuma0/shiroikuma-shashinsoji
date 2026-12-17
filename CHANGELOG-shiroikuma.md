# Changelog

## 0.3.0+002 — 2026-12-17

### 白い熊 写真掃除

- **The fold button folds the filters away again.** It used to open them only.
- **The order chosen always stands in the filter row**, “Most to gain first” included. The
  first order has no ✕ and counts as no filter.
- **A tap on the order chosen goes on to the next one** — most to gain, oldest, newest, and
  round again —, on its pill in the row as in the fold-under.
- Pinning a chip by carrying it up into the row, and the two buttons that clear the filters,
  always act on the screen as it is now.

## 0.3.0+001 — 2026-12-16

### 白い熊 写真掃除

- **“Keep all” goes on to the next bundle**, as cleaning a bundle does, instead of back to the
  bundles screen. What is learned from the change by hand is now worked out after the next
  bundle is open, and is no longer cut off.
- Leaving a bundle while its photos are being moved no longer stops the move halfway.

## 0.3.0+000 — 2026-12-16

### 白い熊 写真掃除

- **The search is gone from the bundles screen.** It belongs in 白い熊 百万瞬間 — its main
  window and Gallery — where it is being built now; 写真掃除 keeps to cleaning.
  - The filters keep their look. The ✕ that clears them and the count “shown / all” now stand
    in the filter row, left of the fold button.
  - Nothing is read for the search any more after a directory is opened.
- **What was kept for the search is deleted**: the things seen in each photo and where it was
  taken are removed from the app’s records at the first start, and the space they took is given
  back. The offline gazetteer of places (2.7 MB) is no longer in the app. A backup from 0.2.0 or
  0.2.1 still imports; what it holds for the search is dropped.
- What was measured for judging is unchanged: no photo is measured again.

## 0.2.1+000 — 2026-12-16

### 白い熊 写真掃除

- **The bundles come up at once again.** The photos measured before the search existed are read
  for it after the bundles are shown, not before. A line under the search field says how far
  it is (“Search: 4210 of 22079 photos read so far”) with its own Stop, which stops that
  reading alone; what was read is kept, the next opening carries on, and a search fills in as
  the photos are read.
- **What the app has measured and recorded is part of the backup**: Export / Import has a
  fourth part, on by default and shown with its size — the measures, what the search finds
  photos by, what was gone through, the changes by hand and the corrections.
  - It is a whole copy of the app’s database, consistent even while a directory is read.
  - On import it is checked first; a damaged one, or one of a later build, is refused and
    nothing changes. A sound one takes its place at the next start of the app.
  - The quarantine stays as it is on the phone. The records as they were before the import are
    kept aside, once.

## 0.2.0+001 — 2026-12-16

### 白い熊 写真掃除

- A chip, a pinned chip or a line’s heading of the filters gives one short vibration when it
  has been held long enough to be carried. There is none on a tap, and none when a fixed one
  says what it does.

## 0.2.0+000 — 2026-12-16

### 白い熊 写真掃除

- **The bundles screen has a search**, as smart as the measures allow. Words in English,
  Japanese and Czech all work, whatever the app’s language, and every word must match:
  - what is in the photo — the 80 kinds of things the finder knows (dog, cat, bird, car, cup,
    cake …), and “animal” and “people”; this is for the search only, the explanations still
    say “the animal”;
  - colours (red, blue, green …), grey, dark and bright;
  - faces that smile, or whose eyes are closed or lowered — for photos whose faces were read;
  - where it was taken: place, region and country from the file’s GPS position, from the
    GeoNames gazetteer kept offline in the app (CC BY 4.0) — nothing leaves the phone;
  - when it was taken (“2025”, “2025-11”, “November”, “listopad”, “金曜日”) and the file name.
- **The filters of the bundles screen take the theme’s filter look**: the search field with the
  count “found / total” and a ✕ that clears everything, the share bar of close calls and clear
  bundles, the filters that are on as tokens (or the pinned chips while none is), and the fold
  button with its number. The fold-under holds the lines “State”, “Groups” and “Sort by”, in
  two sizes, with “Clear filters”.
  - Hold a chip and carry it to reorder it, up into the row to pin it, down out of it to unpin
    it; carry a line’s heading to move the line.
  - The dialog “Order and groups” and its icon are gone. “Go through” and “Quarantine” keep
    their line; the strictness icon stays in the top bar.
- The UI page has a section “Filters” with its colours and measures, and “Reset filter order”
  in Maintenance. Order, pins and what is open travel in the export.
- The first time a directory is opened after the update, its photos are read once more, for
  what they show and where they were taken — the finder alone, not a full measuring.

## 0.1.2+000 — 2026-12-15

### 白い熊 写真掃除

- **A photo moved to another directory stays the same photo.** Whatever moved it — 白い熊
  百万瞬間, a file manager — the photo keeps all that was known of it: what was measured,
  when it was first seen, and whether it was gone through. Bundles gone through in one
  directory are not proposed again in the other.
  - A photo without a record of its own takes the record of a missing file with the same size
    and the same time of change. Where two records or two files match, it counts as new.
  - The record of a photo that disappeared from a directory waits 90 days for it to turn up
    elsewhere. Before, it was forgotten the next time that directory was read.
  - 白い熊 百万瞬間 says which photos it moved or renamed (the notice
    `shiroikuma.shashinsoji.action.MOVED`), and their records follow them, also back after an
    undo.

## 0.1.1+001 — 2026-12-14

### 白い熊 写真掃除

- A long press on the ⋮ at the top right opens the UI page at once, on every screen that has
  it. Before, it opened the dialog that says what the ⋮ does.

## 0.1.1+000 — 2026-12-14

### 白い熊 写真掃除

- **“Go through” and “Quarantine” are pills with a label on the bundles screen**, at the right
  of the filters: “Go through” — the list of all proposals — as the main pill of the screen,
  “Quarantine” beside it in red. On a narrow screen the two wrap under the filters. “Go
  through” is dimmed while no bundle has anything to clean.
  - The icon “Order and groups” moved into the top bar, to where the icon of the list of all
    proposals was.
  - The quarantine stays in the ⋮ of every screen as well.
- Fixed: in the quarantine, what was brought back or purged stayed in the list until the
  screen was opened again. It now leaves the list as soon as the action is confirmed; a photo
  that could not be moved or removed is in the list again when the work is done.

## 0.1.0+004 — 2026-12-13

### 白い熊 写真掃除

- **Another app can hand a directory over** — 白い熊 百万瞬間 does so from its gallery and its
  viewer, with “Clean in 白い熊 写真掃除”. The directory is read like one chosen here — only new
  and changed photos are measured — and shown at its bundles; it joins the list of directories
  read before. Being asked only opens a reading: nothing is moved without the hand.
  - The request is an explicit intent to `shiroikuma.shashinsoji/.MainActivity` with the action
    `shiroikuma.shashinsoji.action.OPEN_DIRECTORY` and the extras `path` (the directory, an
    absolute path), `deep` (optional: whether the directories below it are read too — for this
    reading only, the setting stays as it is) and `photo` (optional: one photo in it).
  - With `photo`, the bundle of that photo opens once the directory is read. Where there is
    none to show, a message says why: the photo is in no bundle, its bundle was gone through
    already, or the photo is not among those read.
  - A directory that is not there, not on a storage, hidden or inside a hidden one — the
    quarantine is — is not opened; a message says so.
  - Back from the bundles of a directory that was handed over leaves the window and so leads
    back to the app that asked.
  - Without the “All files access” the request waits until the access is given.

## 0.1.0+003 — 2026-12-13

### 白い熊 写真掃除

- Removed: “Add to the list” in the directory chooser. It was there for “Read all
  directories”, which is gone; “Use this directory” puts a directory on the list by reading
  it. A directory that was added before and never read stays on the list as “Not read yet.”
  and is read when it is opened.

## 0.1.0+002 — 2026-12-13

### 白い熊 写真掃除

- Removed: “Read all directories” on the home screen, and “Read again” in the ⋮ of the bundles
  screen. A directory is read anew every time it is opened — only new and changed photos are
  measured —, so neither did anything that opening it does not do.

## 0.1.0+001 — 2026-12-13

### 白い熊 写真掃除

- Bundles screen: every cover says when the bundle's first photo was taken.
- Bundles screen, new icon beside the filters, **“Order and groups”**: the bundles are ordered
  by what there is to gain (as before), the oldest first or the newest first, and can be
  grouped by year, month or day. A group has a heading with its name, how many bundles it
  holds and what they free; a tap folds it. Groups follow one another by time — the newest
  first unless the oldest is asked for first. “Next bundle” and “Bundle N of M” follow the
  same order. Both choices are remembered.

## 0.1.0+000 — 2026-12-13

### 白い熊 写真掃除

- The version is 0.1.0; the build counter starts again at +000.
- **A long press says what a control does.** Every icon button, every button of a screen, the
  filter chips, the keep-or-clean marks on a photo and the “Keep this photo” switch open a
  dialog with the control's name and what it does. On the icons that used to open the UI page
  on a long press — review, strictness and ⋮ — that dialog has a button that leads there.
  Buttons inside dialogs have none: the dialog says what they do.
- **Splitting a bundle proposes the parts.** The split icon no longer asks which photos to take
  out: it looks at the bundle more finely — how unlike the photos look, where the animal or the
  person stands in the picture and how large, and how long after one another they were taken —
  and opens a screen with the parts it proposes, each with all of its photos. “−” and “+” cut
  the bundle into fewer or more parts, a tap opens a photo, the mark in a photo's corner moves
  it to another part or to one of its own, and only “Split into N” makes the parts bundles. A
  photo alone in its part stands alone afterwards. Where someone looks is not measured, so it
  is not what the parts are made by.
- **Merging shows the bundles first.** The merge icon opens a screen with the twelve bundles
  nearest in time, each with all of its photos in a row; a tap opens a photo. Several bundles
  can be marked and merged into the open one at once.
- **What was gone through stays gone through.** A photo that was kept when its bundle was gone
  through used to come back as soon as the bundles were made anew and it fell in with photos
  that had not been gone through yet. Now it comes back only with a photo the app has not seen
  before: the app writes down when it first measured a photo and when a photo was gone through
  (database version 8; what was gone through before this build counts as gone through now).
- **Bundles screen, ⋮:** “Show what was gone through” proposes everything again until the
  directory is closed, and changes nothing that is remembered; “Forget what was gone through”
  does so for good, for the open directory, behind a warning.

## 0.0.0+013 — 2026-12-12

### 白い熊 写真掃除

- Viewer: an enlarged photo is no longer covered by its neighbours. The photos before and after
  it were enlarged with it and drawn over it from the side; now only the photo in view is
  enlarged, and each stays within its own page.

## 0.0.0+012 — 2026-12-12

### 白い熊 写真掃除

- **Report** (home screen): what was cleaned away in all and directory by directory — photos
  and their size, bundles gone through and bundles left —, what the quarantine holds now and
  what was removed for good. Counting begins with this build; what the quarantine held was
  counted in, without its bundles. A photo that is brought back is taken off the count.
- **Read all directories** (home screen, from two directories on the list): reads them one
  after the other without opening any, closer look and faces included, so that each opens at
  once afterwards and its line says how many bundles are left. The directory chooser has “Add
  to the list”, which puts a directory there without reading it.
- The number of bundles in a directory's line counts only bundles with something to clean, and
  follows the cleaning.
- Where the finder sees no animal and no person, sharpness is now judged in the middle half of
  the picture. The part found by colour and detail (+009) was measured against 白い熊's photos
  and lost: on 303 bundles with a known subject the middle half puts 77 % of the clearly
  different pairs in the right order, that part 73 %, the whole picture 70 %. The closer look
  of such bundles is read once more.
- The launcher icon's drawing is sized for the rounded square of a launcher, as the icons of
  the other apps are: 66 of the layer's 108 dp. A round launcher cuts a little off its corners.

## 0.0.0+011 — 2026-12-12

### 白い熊 写真掃除

- The launcher icon's drawing is larger: it now reaches as far as a round launcher shows it
  whole, about a fifth larger than before. `.scratch/icon/icon.py` sizes it by the drawing's
  own outline instead of a fixed share of the layer.

## 0.0.0+010 — 2026-12-12

### 白い熊 写真掃除

Stage 6 of the plan, the last one:

- The app learns from corrections. Every bundle of shots of a scene whose proposal was changed
  by hand before it was cleaned is a lesson: the photos that were kept should come out ahead of
  those that were cleaned away. From 20 such bundles on, the app works out how much sharpness,
  exposure, grain and size should count, and judges the bundles made from then on by that. It
  learns again after every cleaning of a corrected bundle.
- The four weights under “Cleaning” stay where the learning starts, and hold it near them: a
  handful of corrections moves little. What is taken off for a fault (blurred, eyes closed or
  lowered, burnt out, dark) is not learned.
- “Cleaning” has a new part, “Learning from corrections”: a switch (on by default), a line that
  says how many corrected bundles there are and which weights are in use, and “Forget what was
  learned”, after which only later corrections count.
- Bundles of same files and of photos that show nothing teach nothing, and neither does a
  bundle of which everything was kept or everything cleaned away.

## 0.0.0+009 — 2026-12-12

### 白い熊 写真掃除

Stage 5 of the plan, and the last piece of stage 3:

- Files that are the same, byte for byte, are a bundle of their own, marked “same file”: among
  the photos of the open directory, and between them and the photos of every directory read
  before. One is kept. Where the copies lie in different directories it is a close call, the
  paths are shown, and the bundle is not among the clear ones. Only files of the same size and
  look are read through, and each once. Of such copies only one takes part in the bundles of
  scenes — before, two copies and a third shot were three photos of which two were kept.
- Photos that show nothing — black, white, or one even tone — are offered as one bundle, marked
  “nothing to see”. It is always a close call and never cleaned with the clear ones, because
  each of these photos stands alone. Too little detail alone does not put a photo there: on
  白い熊's photos the least detailed were sunsets, views from a plane and a sleeping child.
- Where the finder sees no animal and no person, a bundle is judged on the part that stands
  out in its photos: by how far a part's colour is from that of the picture's rim, and by its
  fine detail — from what is measured of every photo anyway, so nothing is measured again. The
  closer look and the strip use that part, and the explanation says so. Where nothing stands
  out, a bundle is judged as before.
- After cleaning a bundle, every other bundle that held one of the photos that are gone is put
  away until the bundles are made anew.

## 0.0.0+008 — 2026-12-12

### 白い熊 写真掃除

Stage 4 of the plan — tools for going through the proposals:

- All proposals in one list (the checklist icon at the top of the bundles screen): every bundle
  is a row of its photos, the clear ones first, the close calls after them. The mark of a photo
  changes what happens to it, a tap opens it, and one button cleans every clear bundle at once —
  behind the same warning, into the same quarantine. A second button cleans all of them.
- Two photos side by side (the compare icon in the viewer): next to each other on a wide screen,
  one over the other on a tall one. Enlarging and moving one moves the other with it; the arrows
  of a half change its photo, its mark what happens to it.
- A strip at the top of a bundle shows what sharpness was judged on, cut out of every photo: the
  animal, the people, or the part that was compared, each with its share of the sharpest. Only
  that part of a photo is read for it.
- A long press on the checklist icon opens the UI page, as on the other two icons.

## 0.0.0+007 — 2026-12-12

### 白い熊 写真掃除

Stage 3, its third part — faces:

- In a bundle that is judged on its people, the faces are read: YuNet (MIT, 0.2 MB, run by ONNX
  Runtime) finds them, and MediaPipe's Face Landmarker (Apache-2.0, 3.7 MB) says of each how far
  its lids are down and how much it smiles. MediaPipe's own face search was tried first and
  found 5 of some 25 faces on 白い熊's photos; YuNet found them.
- A photo in which a face has its eyes closed or lowered, where another photo of the bundle
  shows them open, is tagged “eyes closed or lowered” and loses as much as a blurred one. Closed
  and lowered cannot be told apart, and the narrowed eyes of a laughing face do not count.
- Where the smiles of a bundle really differ, the widest counts a little for its photo, and the
  explanation says so.
- The faces are read after the closer look, with their own progress line, in up to twelve photos
  of a bundle, and are kept: a photo is read for them once. A face narrower than 56 points of
  the part that was read is left out as too small to tell.
- The explanation says that faces were read, and that whether someone looks at the camera is
  not measured.

Not yet in: a subject where the finder sees none.

## 0.0.0+006 — 2026-12-12

### 白い熊 写真掃除

Stage 3, its second part — the closer look:

- The sharpest candidates of a bundle (up to six that are not clearly less sharp than the
  sharpest) are read once more, far larger than the picture every photo is measured from and
  only the part that counts: their own animal or people, or else the part the sharpest photo is
  sharp in. They are then compared by that. Measured on 白い熊's photos: a blur of 1.5 points at
  full size leaves 93 % of the detail in the small picture and 45 % in the closer look.
- The closer look runs after the bundling, with its own progress line, and is kept: a photo is
  read for it once. The explanation says when it decided.
- A long press on either icon at the top right of the bundles screen, and on the ⋮ of the home
  screen, opens the UI page.
- Fixed: the size to be freed was cut off on a narrow cover.

Not yet in: faces (closed eyes, a smile) and a subject where the finder sees none.

## 0.0.0+005 — 2026-12-12

### 白い熊 写真掃除

- Fixed: opening a directory that was read before could end the app. Its reading was over so
  quickly that the progress was first made in the background while the bundles screen was being
  drawn, and the screen could not read it. What the screens read is now made at the start of the
  app.

## 0.0.0+004 — 2026-12-12

### 白い熊 写真掃除

- By default only shots of the same pose are bundled again (白い熊 on +003: the bundles were
  giant, with clearly different positions of one event in them). The bound, read off the very
  series 白い熊 showed: retakes of one pose looked 0.06 to 0.17 apart, other poses of the same
  minute 0.22 and more — it is 0.20 at the default strictness, and photos taken in quick
  succession are no longer given more room.
- The wide bundles of +003 stay as a choice, for thinning out a long series: the switch “Whole
  events as one bundle”, in the strictness dialog of the bundles screen and under “Cleaning”.

## 0.0.0+003 — 2026-12-12

### 白い熊 写真掃除

Stage 3 of the plan, its first part — subjects — with the bounds of stage 2 set by real photos:

- The app now finds the animals and the people of a photo: YOLOX-Nano (3.7 MB, Apache-2.0),
  run on the phone by ONNX Runtime. Where most photos of a bundle show an animal, or people,
  sharpness is judged on them and no longer on the whole frame, so that a sharp background does
  not beat a sharp dog. The explanation says what sharpness was measured on; a photo in which the
  bundle's subject was not found is judged as a whole and tagged so. Every animal is called
  “animal”: the finder mistakes a dog for a cat or a bear too often to name it.
- Photos are turned upright before the finder looks at them.
- The bounds of bundling are set by 白い熊's own camera photos (22 000, read in place on the PC):
  at the default strictness two photos of a series may look 0.35 apart (before: 0.30), two taken
  in quick succession 0.455.
- Of two keepers, the second is chosen for looking different by what the model saw.
- Every photo is measured again once.
- The UI page has a search field above the chip index: it finds headings, rows, descriptions in
  every language the app carries, and a tap on a hit unfolds the section, scrolls to the item
  and flashes it. Taken from 白い熊 百万瞬間.

Not yet in: faces (closed eyes, a smile), a subject where the finder sees none, and sharpness
from a larger crop for the finalists — the rest of stage 3.

## 0.0.0+002 — 2026-12-12

### 白い熊 写真掃除

Stage 2 of the plan — bundling that understands scenes:

- Every photo is now also looked at by a model, on the phone: DINOv2 (ViT-S/14, quantised to
  8 bits, 24 MB, Apache-2.0) run by ONNX Runtime 1.32.0 (MIT). Photos are bundled by how alike
  they look to it, so that shots of one scene stay together when the dogs have moved in between.
  Where the model cannot be run, photos are bundled by colours and layout as before, and the
  bundles screen says so. The app still has no network permission.
- Every photo is measured again once, because what is measured has changed.
- The strictness has a slider of its own on the bundles screen; the bundles are made anew when
  the finger lets go, and their number is shown.
- A bundle can be split: tap the photos of another scene and split them off — together they are
  a bundle of their own, a single one stands alone.
- A bundle can be merged with one of the eight bundles nearest to it in time.
- What was split or merged by hand stays, whatever the strictness; the strictness dialog undoes
  it for the open directory.
- Bundling runs off the main thread.
- Diagnostics, work trace: how unlike the photos of a series look to the model, as counts in
  steps of 0.05, and the sizes of the bundles — no photo and no file name — so that the bounds
  can be set by what real photos show.
- The build is for arm64-v8a only.

## 0.0.0+001 — 2026-12-12

### 白い熊 写真掃除

- The launcher icon 白い熊 chose: two photos kept, three falling away, in yellow on black.

## 0.0.0+000 — 2026-12-12

### 白い熊 写真掃除

Stage 1 of the plan — a first version that works without any model:

- A new app, written from scratch: it cleans up directories of photos in which the same scene
  was shot many times.
- Choosing a directory with the app's own chooser, which walks the storage as it lies; the
  directories below it can be included. The directories read before are listed at the start.
- Reading: every photo (JPEG, PNG, WebP, HEIC) is read once as a small picture and measured —
  the look of the scene, fine detail in an 8 × 8 grid, burnt-out and drowned points, brightness,
  grain. What was measured is kept, so a second reading only takes in what is new. It runs in a
  foreground service with a notice of its progress and can be stopped.
- Bundles: photos are compared only within a series (no pause longer than 5 minutes), by the
  look of the scene and by when they were taken; photos taken within seconds of each other need
  to look less alike. Strictness, pause and quick succession are settable.
- Judging: within a bundle every photo is compared with the best one — sharpness, exposure,
  grain, size, with settable weights — and photos that are blurred, burnt out or too dark fall
  behind first. Two photos are proposed to be kept (settable, 1–5, and per bundle), and the
  second keeper is not a twin of the first where a different good one exists.
- The explanation of every bundle: why each keeper was chosen, what is wrong with the others,
  and whether the choice was a close call. Only what was measured is named.
- The overview of bundles, the one with most to gain first, with filters for close calls and
  clear ones; a bundle's photos in a grid whose columns follow two fingers; the viewer with
  swipe, pinch and double tap, in which an enlargement stays in place from photo to photo.
- Cleaning away: after a warning the photos not kept move into a hidden quarantine on their own
  storage. The quarantine screen brings a batch or everything back, or purges it behind a
  second warning — the only place a photo is removed for good.
- Moving pictures and videos are counted and left alone.
- A bundle that was gone through is not shown again until a new photo joins it. Every change of
  a proposal by hand is written down for a later stage.
- The black-yellow look in full: the UI page “白い熊 写真掃除 UI” with its chip index, folding
  sections, About block, App language, colour roles for every item, Export / Import, and
  Diagnostics with two recordings that are off by default.
- English, Japanese and Czech, complete.
