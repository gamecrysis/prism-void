# Prism Void

Android music player and live spectrum visualizer, built as one Java project with no external libraries.

![Prism Void demo](docs/demo.gif)

## Features

- Live spectrum of any app: `Visualizer` on the global audio mix, with `AudioPlaybackCapture` as a fallback
- Controls any player through Android media sessions (play/pause, next/prev, seek, likes where supported)
- Own player: MediaPlayer + MediaSession + foreground service, library from MediaStore
- 15 spectrum styles, palettes, day/night themes, reflections, an independent extra layer
- Theme gradient or rainbow colours, per-layer brightness and saturation
- English and Russian interface (flag button in About)
- Picture-in-picture, home-screen widget, eight launcher icon variants

## Requirements

- Android 10+ (`minSdk 29`), target SDK 36
- Notification access to control other players
- Microphone permission for the spectrum sources

## Building

With Gradle:

```
./gradlew assembleDebug
```

Without Gradle, directly on the device: `build-phone.sh` in the parent directory compiles
resources with `aapt2` (x86_64 under qemu on ARM), Java with `javac`, dex with `d8` and signs
with `apksigner`.

```
./build-phone.sh          # default variant
./build-phone.sh void     # Prism Void
```

## Layout

```
app/src/main/java/dev/prism/player/   sources
app/src/main/res/                    icons, widget layout
app/src/main/AndroidManifest.xml
```

## License

See LICENSE.
