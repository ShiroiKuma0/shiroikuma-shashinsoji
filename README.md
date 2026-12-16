<div align="center">

<img src="app/src/main/res/mipmap-xxxhdpi/ic_launcher_foreground.png" width="120" alt="白い熊 写真掃除 icon" />

# 白い熊 写真掃除

**Cleans up directories of photos in which the same scene was shot many times — for Android, in black and yellow.**

**📥 Latest release: [`0.2.1+000`](https://github.com/ShiroiKuma0/shiroikuma-shashinsoji/releases/latest)** — [all releases »](https://github.com/ShiroiKuma0/shiroikuma-shashinsoji/releases)

</div>

---

Dogs at play, a sky at dusk: twenty shots, of which two are worth keeping. 白い熊 写真掃除 reads a
directory, puts shots of the same scene into bundles, proposes which photos of each bundle to
keep, and says why. It is written from scratch, in Kotlin and Jetpack Compose.

## What it does

- **Photos stay where they are**, and nothing leaves the phone: the app has no network
  permission, and every model runs on the phone.
- **Bundles of the same pose.** Photos are compared within a series, by what the scene looks
  like to a model (DINOv2) and by when they were taken. By default only retakes of the same
  pose are put together; whole events as one bundle are a switch. A bundle can be split — the
  app proposes the parts, and photos are viewed and moved between them first — or merged with
  others after looking through them, and what was done by hand stays.
- **A proposal with its reasons.** Within a bundle every photo is compared with the best one:
  sharpness, exposure, grain and size. The explanation names only what was measured.
- **Sharpness where it matters.** Where a bundle shows an animal or a person (YOLOX-Nano),
  sharpness is measured on it; elsewhere on the part that stands out. The sharpest candidates
  get a closer look at a larger size.
- **Faces.** Of people the app reads whether eyes are closed or lowered and how much a face
  smiles (YuNet, MediaPipe Face Landmarker). It never claims to know where someone looks.
- **Same files and empty photos.** Files that are the same byte for byte — also across
  directories read before — are a bundle of their own, and so are photos that show nothing.
- **A search as smart as the measures allow.** “dog”, “Hawaiʻi”, “red”, “smile”, “2025-11” —
  in English, Japanese and Czech at once: what the finder sees in a photo, its colours, its
  faces, where it was taken (from its GPS position, with the GeoNames gazetteer kept on the
  phone), when, and its file name.
- **Filters in one look.** A search with its count, a bar of close calls and clear bundles,
  chips that can be carried into a new order and pinned, and a fold-under that stays open.
- **Review tools.** All proposals in one list, with the clear ones cleaned in one go; two
  photos side by side with linked zoom; a strip of the judged part of every photo.
- **Learning from corrections.** When proposals are changed by hand, the app shifts how much
  sharpness, exposure, grain and size count. It can be switched off, and forgotten.
- **A quarantine instead of deletion.** What is cleaned away moves into a hidden directory on
  the same storage and can be brought back until the quarantine is purged.
- **Moving pictures and videos are left alone.**
- **Photos that move stay the same photos.** Whatever moved a photo to another directory, it
  keeps what was measured and decided about it.
- **Nothing measured is lost.** What the app has measured and recorded travels in its backup,
  checked before it is taken back.
- **Opened from the gallery.** 白い熊 百万瞬間 hands the directory of its gallery over — or the
  photo in its viewer —, and the app opens at that directory's bundles, or at that photo's.
- **Japanese, English and Czech**, and every colour settable on the app’s UI page.

## Building

`JAVA_HOME=<JDK 21> ./gradlew assembleRelease` — signing reads a `keystore.properties` that is
not part of the repository. `./gradlew testDebugUnitTest` runs the unit tests.

## Licence

GPL-3.0-or-later. See `LICENSE`. The four models and the libraries they run in — DINOv2,
YOLOX-Nano, YuNet and MediaPipe’s Face Landmarker; ONNX Runtime and MediaPipe Tasks — and the
GeoNames gazetteer (CC BY 4.0) are named in `licenses/NOTICE.txt`.
