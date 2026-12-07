# Canvara

Android app (Kotlin + Jetpack Compose) to design app UI/UX on your phone: shapes, text, icons, gradients,
shadows, outlines, groups, layers. Exports PNG + standalone HTML (inline SVG) + fonts.

## Features
- Shapes: rectangle, circle/ellipse, triangle, polygon (3-12 sides), star. Corner rounding slider.
- Shadow (all shapes, icons, text): colour, opacity, blur, distance X / Y sliders.
- Outline (colour + width) and fill (solid or 2-colour gradient with angle).
- Text: edit, import your own .ttf/.otf font, resize/rotate on canvas, line-height slider, letter spacing, alignment.
- Icons: Phosphor + Font Awesome Free (downloaded at build time) + a small built-in Basic pack.
- Groups: **long-press the Group tool in the orbit dial**, tap the items you want, press Group (or the Group chip at the top).
  Tap Ungroup (same button) while a group is selected to undo.
- Layers panel (visibility, lock, tap to select, group rows), Arrange tab (z-order, duplicate, centre, rename).
- Undo / redo, autosave, pinch-zoom and pan.
- **Smart guides**: dragging snaps to the artboard edges/centre and to other items' edges/centres, with live pink guide lines
  (toggle in the canvas size menu).
- **Orbit UI**: tools live in a thumb-corner dial (bottom right) instead of a bottom bar; the style card floats and the canvas
  glides so your selection is never hidden behind it. UI fades away while you drag.
- Animated splash screen.
- Export: PNG (1x/2x/3x) or ZIP = design.png + design.html + fonts/. The HTML is full-screen (no margins or frame).

## Gestures
Tap = select (tap a grouped item selects the group) - Double-tap = select just that item (text: edit) -
Drag item = move - Corner handle = resize - Round handle above = rotate - Drag empty space / pinch = pan / zoom.

## Build (GitHub Actions)
1. Push to `main`. Add these repository secrets (Settings > Secrets and variables > Actions):
   `SIGNING_KEYSTORE_B64`, `SIGNING_KEY_ALIAS`, `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_PASSWORD`
   (values are in the separate private signing zip).
2. The workflow installs SDK platform 36, downloads the icon packs, generates the Gradle wrapper, builds and
   publishes `Canvara-v<version>-universal-all-devices.apk` as a GitHub release.

Versions: AGP 8.13.2, Gradle 8.13, Kotlin 2.3.10, compileSdk 36, Compose BOM 2026.06.01, minSdk 28.
(Compose BOM 2026.09+ needs compileSdk 37 and AGP 9.2+, so it is intentionally not used.)

## Build locally
```
python3 scripts/build_icon_packs.py <phosphor_pkg> <fontawesome_pkg> app/src/main/assets/icons   # optional
gradle wrapper --gradle-version 8.13      # once, if gradlew is missing
./gradlew :app:assembleDebug
```
Without the icon packs the app still works; the Icons sheet then only has the Basic tab.

## Never commit
`signing/`, `*.jks`, `local.properties` (already in .gitignore).
