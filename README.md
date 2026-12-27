# Flipzy

Flipzy is a hand-drawn flipbook animation studio for Android, made by **The Markk Brandon Collective (TMBC)**.
Draw one frame at a time with a finger or stylus, play the frames back, and export an MP4 or GIF right on the phone.

Flipzy is built for new phone shapes: book fold phones, clamshell flip phones and regular phones.
The layout always keeps the drawing on the top half and the controls on the bottom half.

- Package: `com.themarkkbrandoncollective.flipzy`
- Minimum Android version: Android 8.0 (API 26)
- No accounts, no network, no ads, no data collection. The app requests no Android permissions.

## What works

### Drawing studio
- Draw with a finger or a stylus on the stage. Stylus pressure changes the line width when the pen reports pressure.
- Pen with three sizes (S, M, L) and 10 colours, including paper white.
- Eraser (paints the paper colour).
- Undo and redo for the current frame (10 steps).
- Onion skin: the previous frame shows as a soft orange ghost under the current drawing. Toggle it with **Onion**.
- Playback shows the frames on the top stage. **Loop** repeats forever; turn Loop off to play once.
- Frame rate slider from 1 to 24 FPS.

### Frame list
- Thumbnail strip of every frame. Tap a frame to edit it.
- **+** tile adds a new blank frame after the current frame.
- **Copy** duplicates the current frame after it.
- Arrow buttons move the current frame left or right.
- Delete button removes the current frame (the last remaining frame cannot be deleted).

### Flipbook settings
- Rename the flipbook.
- Frame shape: **Square 1:1** or **Wide 16:9**.
- Frame size: Small, Medium or Large:
  - Square: 480 × 480, 720 × 720, 1080 × 1080
  - Wide: 854 × 480, 1280 × 720, 1920 × 1080
- Changing shape or size redraws every frame at the new size. The drawing stays centred and keeps its proportions.

### Saving and gallery
- Every flipbook is saved on the device in the app's private storage (`project.json` + one PNG per frame).
- Autosave runs while you draw, and also when you change frames, press Play, leave the app or go to the gallery.
- Gallery shows every flipbook with its first frame, frame count, FPS and shape.
- Create, open, rename and delete flipbooks from the gallery. New flipbook names are editable, and the default shape follows the device mode.

### Export and share
- **MP4**: H.264 video made on the device with the platform encoder, with no audio track and no watermark.
- **GIF**: animated GIF89a that loops forever, made with Flipzy's own encoder, with no watermark.
- Both use the flipbook's frame shape: Wide flipbooks export 16:9, Square flipbooks export 1:1.
- When export finishes, the Android share sheet opens with the file ready to send.
- Export files are stored in the app cache (`cache/exports`), and files older than one day are cleaned up automatically.

### Adaptive layout (Jetpack WindowManager)
- Window size classes come from `calculateWindowSizeClass` (Material 3, backed by Jetpack WindowManager).
- Fold posture comes from `WindowInfoTracker.windowLayoutInfo` and `FoldingFeature` (orientation and state).
- **Book mode** is chosen when the window width is in the `Expanded` size class (840dp or wider, for example an unfolded book fold phone) or when a flat vertical fold is reported in `Medium` width.
  - Top half: stage. Bottom half: tools, colours, frame strip, frame actions and FPS.
  - New flipbooks default to Wide 16:9, so the stage and the exported MP4 are widescreen.
- **Phone mode** is chosen for every other window: regular phones, clamshell flip phones (closed or open), tabletop posture and small cover screens.
  - Same top-half stage and bottom-half controls.
  - New flipbooks default to Square 1:1, so the stage and the exported MP4 are square.
- Both modes use the same top/bottom split. The layout also adapts to rotation and resizing without restarting the activity.
- **Cover screen (bonus)**: Flipzy is resizeable and works in any small window, so it can run on a cover display when the phone maker allows apps on the cover screen. It then uses phone mode with square flipbooks. There is no separate cover-screen launcher entry.

## What is verified, and what needs a real device

### Verified in this repository
- `gradle testDebugUnitTest` and `gradle assembleRelease` pass on JDK 17 with Android SDK 35 and Gradle 8.9.
- Unit tests cover:
  - GIF encoder: generated GIFs are decoded by a GIF89a reader inside the test (and checked with ffmpeg); frame count, size, palette colours, loop extension and LZW dictionary resets on noisy frames are verified.
  - YUV converter used by the MP4 encoder: plane sizes, BT.601 luma/chroma values, alpha compositing on paper, chroma subsampling.
  - Project model: JSON save/load, sizes and aspect ratios (16:9 and 1:1), fallbacks for bad data.
  - Device mode decision: window size class plus fold posture mapping to Book and Phone modes.
- The GitHub Actions workflow runs the same tests and builds the release APK on every push to `main`.
- A release APK is checked with Android build tools (package name, app name, min SDK, signature, permissions).

### Needs a real device check
These parts use Android hardware or window features that the build machine cannot run:

| Area | What to check on a device |
| --- | --- |
| Book fold phone | Unfold the phone: layout switches to book mode with a 16:9 stage and a new flipbook defaults to 16:9. Fold it: layout switches to phone mode. |
| Clamshell flip phone | Open and close the phone. Tabletop (half-open) and closed states stay in phone mode with a 1:1 stage and square exports. |
| Regular phone | Top half stage, bottom half controls in portrait and landscape; square flipbook default. |
| Cover screen | Whether Flipzy can launch on the cover display depends on the phone maker's cover screen settings. |
| Drawing feel | Finger and stylus latency, stylus pressure width, palm touches, line quality. |
| Onion skin | Ghost alignment and visibility on real frames. |
| MP4 export | Play an exported MP4 in Gallery, Google Photos and a social app; check 16:9 vs 1:1 shape and timing against the chosen FPS. The encoder uses MediaCodec in flexible YUV mode. |
| GIF export | Open the GIF in a browser or chat app; check colours (216-colour palette), loop and timing. |
| Share sheet | Share sheet opens and the receiving app can read the file through FileProvider. |
| Autosave | Draw, leave the app from the recents screen, reopen: the drawing is still there. |
| Hinge crossing | Content crossing the fold crease in tabletop posture; adjust top/bottom split if needed. |

## Install the APK

1. Open the latest release on GitHub: `https://github.com/TheMarkkBradonCollective/flipzy/releases/latest`
2. Download `FLIPZY-ANDROID-<version>.apk`.
3. On the phone, allow "Install unknown apps" for the browser or file manager, open the downloaded APK and tap **Install**.
4. Or install with a computer and USB debugging:

```bash
adb install -r FLIPZY-ANDROID-0.1.0.apk
```

The release APK is signed with the TMBC Flipzy release key, which is kept in the repository Actions secrets.
If those secrets are missing, the workflow falls back to the Android debug key.

## Build from source

Requirements: JDK 17, Gradle 8.9, Android SDK with platform 35 and build-tools 35.0.0, and `ANDROID_HOME` set.

```bash
gradle testDebugUnitTest
gradle assembleRelease
```

Run `gradle wrapper --gradle-version 8.9` once if you prefer to use `./gradlew`.

The release APK is written to `app/build/outputs/apk/release/app-release.apk`.

## CI and releases

`.github/workflows/android.yml` runs on every push to `main`, on pull requests and manually:

1. Runs `testDebugUnitTest` and `assembleRelease`.
2. Verifies the APK with `apksigner verify` and fails the job if the signature is bad or not made with the keystore from the secrets.
3. On pushes to `main`, copies the APK to `FLIPZY-ANDROID-<version>.apk` and publishes it as a **GitHub Release asset** on tag `v<version>`.
   The workflow does not use Actions artifacts.
4. Version comes from `versionName` in `app/build.gradle.kts`. Bump `versionCode` and `versionName` to publish a new release.

### Signing

If these repository secrets exist, the workflow signs the release APK with the real key:

| Secret | Value |
| --- | --- |
| `FLIPZY_KEYSTORE_BASE64` | Base64 of the keystore file (`.jks`) |
| `FLIPZY_KEYSTORE_PASSWORD` | Keystore password |
| `FLIPZY_KEY_ALIAS` | Key alias |
| `FLIPZY_KEY_PASSWORD` | Key password |

Without these secrets, the workflow signs with the Android debug key. The keystore file is never committed to the repository.

## Project layout

```
app/src/main/java/com/themarkkbrandoncollective/flipzy/
  MainActivity.kt              Compose entry point
  data/Models.kt               Project, shape, size and device mode models
  data/ProjectStore.kt         Project files, thumbnails, frame resize
  data/Ink.kt                  Paper and ink colours
  media/GifEncoder.kt          GIF89a encoder (pure Kotlin)
  media/YuvConverter.kt        ARGB to YUV 4:2:0 for MediaCodec
  media/Mp4Exporter.kt         MediaCodec + MediaMuxer H.264 MP4 export
  ui/FlipzyApp.kt              WindowManager size class and fold detection, navigation
  ui/WindowMode.kt             Window mode mapping
  ui/GalleryScreen.kt          Gallery, new, rename, delete
  ui/editor/EditorViewModel.kt Drawing state, frames, autosave, playback, export
  ui/editor/EditorScreen.kt    Top stage, bottom controls, frame strip
  ui/editor/EditorDialogs.kt   Flipbook settings and export dialogs
  ui/theme/                    Dark theme with one bright accent, icon
```

## Known limits (first version)

- No audio or music in exports.
- Undo history is kept per frame and clears when you switch frames.
- Changing frame shape or size redraws all frames and asks you to wait for a short "Resizing frames…" step.
- GIF uses a 216-colour palette, so gradients in a GIF show light banding. MP4 keeps full colour.
- Flipbooks are stored in app storage. Uninstalling the app removes them. There is no cloud storage sync by design.

---

Made by The Markk Brandon Collective. Flipzy only.
