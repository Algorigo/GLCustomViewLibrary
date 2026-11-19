# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## What this is

An Android library (Kotlin plus two Java helpers) that provides `CustomGLView`, an OpenGL ES 2.0 `GLSurfaceView` that renders 2D sensor grids (pressure maps) as color-mapped meshes. It also provides helpers that upsample, smooth, or remap sensor arrays before display. The module `glcustomviewlibrary/` is published as `com.algorigo.ui:glcustomview` (version `versionStr` in `glcustomviewlibrary/build.gradle`). Consuming apps either depend on that artifact or include the module locally. `app/` is a sample (`IntroActivity` → `RectActivity` for a grid and `CustomActivity` for a custom mesh, both feeding random data once per second). There are no real tests (only generated `Example*Test` stubs).

Toolchain: AGP 8.5.0, Kotlin 1.9.0 (declared both in the root `ext.kotlin_version` and as a local `def kotlin_version` in the library build file, so keep them in sync), Gradle 8.7, compileSdk 34, minSdk 21, Java/JVM 1.8. The build files are Groovy DSL.

## Commands

```bash
./gradlew build                                       # what CI runs
./gradlew :glcustomviewlibrary:assembleRelease        # AAR → glcustomviewlibrary/build/outputs/aar/glcustomview-release.aar
./gradlew :app:installDebug                           # sample app
./gradlew :glcustomviewlibrary:assembleRelease :glcustomviewlibrary:publish
```

### Build configuration gotchas
- **Any Gradle invocation needs a repository URL property.** The publishing block reads `NEXUS_SNAPSHOT_REPOSITORY_URL` (any branch other than exactly `master`) or `NEXUS_REPOSITORY_URL` (on `master`) as bare Groovy properties at configuration time. `nexusUsername` / `nexusPassword` are read with `findProperty` and only matter when publishing. Put them in `~/.gradle/gradle.properties`. The URLs are not in the repo.
- The version is `versionStr` only when the git branch is exactly `master`. Otherwise it is `<versionStr>-<user.name>-SNAPSHOT`.
- `publish` attaches the **pre-built** `build/outputs/aar/glcustomview-release.aar` (`artifact(...)` inside `pom {}`), so run `assembleRelease` first. **The POM declares no dependencies**, so consumers need RxJava3 for `ImageInterpolator`. RxAndroid, RxKotlin, and RxRelay are declared in the build file but not used at runtime. Publications are signed (`signing` plugin; CI downloads `glcustomviewlibrary/secret-keys.gpg` from `$SECRET_KEY_RING_PATH`).
- **The CI deploy is stale**: `.circleci/config.yml` still uses the legacy `circleci/android:api-30` image, and its `deploy` job (on `master` and `release/*`) runs `./gradlew uploadArchives`, a task that the `maven-publish` setup doesn't provide. Publish manually with the command above. `build` runs on every branch.
- **`BuildConfig.DEBUG` is always `true`.** AGP's `BuildConfig` generation is off, and a hand-written `object BuildConfig` exists in `src/main/java` (`DEBUG = true`). The copies under `src/debug/com/...` and `src/release/com/...` are not in any source set (AGP only compiles `src/<variant>/java|kotlin`), so they are dead files. As a result, `interpolator/Assert.check` **throws in release builds too**. To make the variant split real, move those files to `src/debug/java/...` / `src/release/java/...` and delete the `main` copy.

## Architecture

**`CustomGLView`** (`RENDERMODE_WHEN_DIRTY`, RGBA8888, `setZOrderOnTop(true)` with a transparent clear color, so the surface is drawn above the rest of the window) holds three `SparseArray`s keyed by an int id:
- `colorMaps` stores the user's `ColorMap` descriptions. `onSurfaceCreated` (re)builds a `GLObject` for each one, so objects survive surface recreation, but their colors start blank until the next `setData`.
- `colorMapObjects` stores the live `Square` / `CustomObject` meshes.
- `dataMap` buffers data passed to `setData(key, …)` before that key's object exists and applies it in `onSurfaceCreated`. Calls to `setData` made before the surface exists are therefore not lost.

The two `ColorMap` types:
- `RainbowColorMapRect` → `Square` builds a `sizePerWidth × sizePerHeight` vertex grid (default 57×57) spanning `centerPosition ± vec1 ± vec2`, with optional `Rotation` and horizontal `flip`. `setData` must receive exactly `sizePerWidth * sizePerHeight` floats in row-major order (y outer, x inner). **A wrong length is silently ignored.** The default 57 equals an 8×8 sensor upsampled three times by `LINEAR_INTERPOLATE` (8→15→29→57).
- `RainbowColorMapCustom` → `CustomObject` takes `vertexData` as normalized `PointF`s (0..1, with y pointing down, mapped onto `vec1`/`vec2`), and `heightMapIndexData` is drawn as a `GL_TRIANGLE_STRIP`. `setData` takes one value per vertex.

Coloring: each datum is multiplied by 100 and passed to `ColorMapper.getColorRGBA(percent)` (an `IntArray` RGBA in 0..255). `ColorMapperDefault` is a 465-entry lookup from transparent dark blue (≈0) to dark red (≈1.27, where it saturates). The alpha ramps to 0 near zero, so idle cells are invisible. Plug in a custom `ColorMapper` per color map. The shaders (`res/raw/per_pixel_*_no_tex.glsl`) only pass color through: the lighting code is commented out, so the per-vertex normals computed in `Square`/`CustomObject` are unused.

Rendering details: every `draw()` deletes and re-creates its VBO and IBO and uploads the whole vertex array. Indices are `GL_UNSIGNED_INT`, which on ES 2.0 relies on the `OES_element_index_uint` extension. The camera uses `setLookAtM` (eye `(0,0,21.12)`) plus a `frustumM` that is **always square** (`centerX/centerY ± size/2`), and `onSurfaceChanged` ignores the aspect ratio, so a non-square view stretches the mesh. `setViewport` / `moveViewport` / `zoomViewport` and `setViewStatus` adjust the camera.

**Threading:** nothing is marshalled to the GL thread. `setData`, `addColorMap`, and the camera setters mutate the shared arrays and matrices on the caller's thread while `onDrawFrame` reads them on the GL thread, and `setData` then posts `requestRender()` to the main looper. Call these from the main thread.

**Known bug:** `setViewStatus` and `setViewport` compute `changed` as "new value **equals** old", which is inverted. The new values are stored either way, but the matrix update and redraw only happen when at least one passed value is unchanged.

### `interpolator/`
- `ImageInterpolator.Builder` chains steps. The first step must be `INPUT_DATA(width, height)`, exactly once, or `build()` throws `IllegalInputData`. After that come any number of `LINEAR_INTERPOLATE` (n → 2n−1 per axis, bilinear midpoints) and `SMOOTH` (3×3 box blur at the same size). `getSingle(Array<FloatArray>)` runs on `Schedulers.io()`. Input and output are `[row][col]`, so flatten the output row by row before `setData`. **Each step reuses one preallocated output array**, so don't hold a result across calls or run the same interpolator concurrently.
- `NonSquareToSquare.map(values, width, height, shapes)` resamples sensors laid out on irregular `Triangle`/`Rectangle` shapes (vertices in normalized 0..1 coordinates, with a `heightListDelegate` that picks each shape's corner values from `values`) onto a `width × height` grid. The shapes must cover the whole unit square. A grid point outside every shape triggers `Assert.check`, which throws (see the `BuildConfig` note above).

## Conventions

- Inline comments are a mix of Korean and English (much of the GL code is adapted from tutorial code). Commit messages are in Korean.
- `RawResourceReader` and `ShaderHelper` are Java. The shader attribute and uniform names (`a_Position`, `a_Normal`, `a_Color`, `u_MVPMatrix`, `u_MVMatrix`) are constants in `ShaderHelper` and must match the `.glsl` files.
