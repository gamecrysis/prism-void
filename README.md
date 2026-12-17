# Prism Void

Android music player and live spectrum visualizer, built as one Java project with no external libraries.

![Prism Void demo](docs/demo.gif)
Prism Void is the standalone test build that runs next to **Prism Player** (different `applicationId`,
`dev.prism.void`): no VisBridge helper, the spectrum of any app comes from `Visualizer(0)` on the global mix,
with an optional `AudioPlaybackCapture` fallback.

## Features

- Controls any player through Android media sessions (play/pause, next/prev, seek, likes where supported)
- Own player: MediaPlayer + MediaSession + foreground service, library from MediaStore
- 15 spectrum styles, palettes, day/night themes, reflections, an independent extra layer
- Flips between the theme gradient and the rainbow, per-layer brightness/saturation
- Picture-in-picture, home-screen widget, eight launcher icon variants
- Russian and English documentation; the UI is currently Russian only

## Requirements

- Android 10+ (`minSdk 29`), target SDK 36
- Notification access for controlling other players
- Microphone permission for the spectrum sources

## Building

With Gradle (PC):

```
./gradlew assembleDebug
```

Without Gradle, directly on the device (used for this project): `build-phone.sh` in the parent
directory compiles resources with `aapt2` (x86_64 under qemu on ARM), Java with `javac`,
dex with `d8` and signs with `apksigner`.

```
./build-phone.sh          # Prism Player
./build-phone.sh void     # Prism Void (this app)
```

## Layout

```
app/src/main/java/dev/prism/player/   sources
app/src/main/res/                    icons, widget layout
app/src/main/AndroidManifest.xml
```

## License

See LICENSE.
