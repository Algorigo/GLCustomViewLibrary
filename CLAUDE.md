# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this is

An Android library (Kotlin, no runtime dependencies besides the Kotlin standard library) that shows pressure sensor values as heat maps on a seat. The module `glcustomviewlibrary/` is published as `com.algorigo.ui:glcustomview`. `app/` is a sample. The names still contain "GL" because apps depend on the coordinates; since 2.0 the library draws with `Canvas` and does not use OpenGL.

- `PressureMapView` is an `ImageView` that draws heat maps on a seat image. Positions are image coordinates.
- `SeatModelView` draws a simple 3D seat that can be turned with a finger.

## Commands

```bash
./gradlew build                                                     # compile, JVM tests, lint; what CI runs
./gradlew :glcustomviewlibrary:testDebugUnitTest --tests '*QuadTest*'
./gradlew :glcustomviewlibrary:connectedDebugAndroidTest            # rendering and touch tests, needs a device
./gradlew :app:installDebug
./gradlew :glcustomviewlibrary:publishToMavenLocal
```

`testReleaseUnitTest` does not exist: AGP 9 only creates unit tests for the debug variant.

## Build configuration

- Versions are in `gradle/libs.versions.toml`. AGP 9 compiles Kotlin itself, so no Kotlin Android plugin is applied; the root build file puts a newer Kotlin Gradle plugin on the classpath to choose the compiler version.
- **The library uses an older Kotlin language version and standard library than its compiler on purpose** (`kotlin {}` in its build file). A compiler reads metadata up to one language version newer than itself, so language version 2.3 supports apps from Kotlin 2.2. Raising it raises the requirement for apps.
- `aarMetadata.minCompileSdk` is set explicitly, because AGP 9 would otherwise require consumers to use this project's compileSdk.
- The sample has a higher minSdk than the library because of its AndroidX dependencies.
- The version is `releaseVersion` only on the git branch named exactly `master`, otherwise `<releaseVersion>-<user.name>-SNAPSHOT`. Signing is only required for releases.
- `NEXUS_REPOSITORY_URL` / `NEXUS_SNAPSHOT_REPOSITORY_URL` are only needed to publish. `publish` fails with a message when the URL is missing.

## Architecture

Public types are in the root package, implementation in `internal` classes of the sub-packages.

**From values to pixels** (`heatmap/`, shared by both views): `HeatmapLayers` finds the layer of an id. `HeatmapLayer.setValues` copies the values under a lock and may run on any thread; the drawing thread resamples at most once per drawn frame. `HeatmapField` normalises, interpolates (`GridSampler` or `ScatteredSampler`), smooths, fades the edges and looks up colours into a small ARGB bitmap (64 cells per side, at least 4 cells per sensor along an axis with up to 64 sensors), without allocating. The GPU does the scaling. Layers are kept when only position or orientation change; values survive unless the `SensorLayout` changes.

**From pixels to the image** (`surface/`): `SurfaceShape` is sealed. `Quad` is a projective mapping of four corners and is drawn with one `Matrix.setPolyToPoly`; this is exact for every perspective view of a flat mat. `CurvedSurface` is a Catmull-Rom surface through a grid of control points with limited tangents (`SplineMapper`; without the limit, unevenly spaced points such as narrow slanted sides make the surface fold over its own edge), drawn with `drawBitmapMesh` (`CurvedPlacement`, rebuilt only when points or orientation change). Curves are always calculated in image coordinates and the results converted to the view, because the tangent limit is not invariant under uneven scaling. `SurfaceMapper` is the shared mapping that the editor uses for grid, outline and hit test. `isUnfolded` rejects twisted cells but allows one inward corner per cell, which rounded seats need.

**Positions**: control points describe the outer edge of the mat and sensors sit at cell centres. `ImageFrame` converts with the `ImageView`'s own `imageMatrix`, so every scale type and padding works. Orientation is applied by reordering corners (`orientCorners`): mirroring first, then clockwise rotation.

**Editing** (`alignment/`): `AlignmentEditor` handles touches, `AlignmentOverlay` draws handles, grid, first sensor and row direction. Drags are relative to the start, and positions that would fold the shape are ignored.

**3D seat** (`seat/`): `SeatGeometry` builds convex `Slab`s. There is no depth buffer; `drawOrder` is correct because the plane z = 0 separates the cushion from the rest and the top plane of the backrest separates the headrest. Keep that when changing the geometry. `OrbitCamera` keeps the seat inside the view at every angle.

## Tests

- JVM tests cover the numeric code. Instrumented tests compare heat maps with markers painted into a test picture, in software and, through `PixelCopy`, as the GPU renders them. The markers are the ground truth: do not compute them with library code.
- Touch tests send `MotionEvent`s to the views directly.

## Conventions

- Commit messages are in Korean, code and KDoc in English, README in Korean.
- The library API is used from published artifacts: treat changes to public types as breaking.
