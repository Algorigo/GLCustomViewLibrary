# GLCustomViewLibrary

압력 센서 같은 2차원 센서 값을 OpenGL ES 2.0으로 색상 맵(히트맵)으로 그려 주는 Android 뷰 라이브러리입니다. `CustomGLView`에 사각형 격자나 직접 정의한 메시를 등록하고 값 배열을 넘기면, 값에 따라 색이 입혀져 표시됩니다. 센서 해상도를 높이는 보간(선형 보간, 스무딩)과 불규칙한 센서 배치를 격자로 바꾸는 도구도 들어 있습니다.

- Maven 좌표: `com.algorigo.ui:glcustomview`
- 패키지: `com.algorigo.glcustomviewlibrary`
- 최소 Android 버전: 5.0 (API 21), OpenGL ES 2.0 필수 (`uses-feature`)

## 설치

이 라이브러리가 배포된 저장소(`NEXUS_REPOSITORY_URL`, SNAPSHOT은 `NEXUS_SNAPSHOT_REPOSITORY_URL`)를 앱의 `repositories`에 추가하고 의존성을 선언합니다. 배포된 POM에는 의존성이 들어 있지 않으므로, `ImageInterpolator`를 쓰려면 RxJava3도 추가하세요.

```groovy
dependencies {
    implementation 'com.algorigo.ui:glcustomview:1.2.0'

    implementation 'io.reactivex.rxjava3:rxjava:3.1.8'       // ImageInterpolator
}
```

라이브러리 소스를 함께 수정하려면 앱의 `settings.gradle`에서 `glcustomviewlibrary/` 디렉터리를 모듈로 포함해 `implementation project(':glcustomviewlibrary')`로 사용할 수 있습니다.

## 사용 방법

### 1. 사각형 격자 (`RainbowColorMapRect`)

```xml
<com.algorigo.glcustomviewlibrary.CustomGLView
    android:id="@+id/customGlView"
    android:layout_width="300dp"
    android:layout_height="300dp" />
```

```kotlin
glView.addColorMap(
    CustomGLView.ColorMap.RainbowColorMapRect(
        sizePerWidth = 57,
        sizePerHeight = 57,
    )
)

// 값은 행 우선(row-major), 개수는 정확히 57 * 57 이어야 합니다 (다르면 무시됩니다)
glView.setData(FloatArray(57 * 57) { Math.random().toFloat() })
```

- 값은 0~1 범위를 기준으로 색이 정해집니다. 0에 가까우면 투명한 파란색이고, 커질수록 빨간색이 됩니다(약 1.27 이상은 같은 색). 다른 색상표를 쓰려면 `ColorMapper`를 구현해 `colorMapper`로 넘기세요.
- `centerPosition`, `vec1`, `vec2`로 위치와 크기를, `rotation`(0/90/180/270도)과 `flip`으로 방향을 정합니다.
- 키를 지정하면(`addColorMap(key, …)`, `setData(key, …)`) 여러 맵을 한 뷰에 그릴 수 있습니다. 뷰가 준비되기 전에 넘긴 값은 보관했다가 표시합니다.
- 화면 비율을 보정하지 않으므로 뷰를 **정사각형**으로 두는 것이 좋습니다. 뷰는 다른 뷰 위에 그려집니다(`setZOrderOnTop`).
- `setData` 등은 main thread에서 호출하세요.

### 2. 직접 정의한 메시 (`RainbowColorMapCustom`)

꼭짓점은 0~1로 정규화한 좌표(y는 아래쪽이 1)로 주고, 인덱스는 triangle strip 순서로 줍니다. 값은 꼭짓점마다 하나씩 넘깁니다.

```kotlin
glView.addColorMap(
    CustomGLView.ColorMap.RainbowColorMapCustom(
        vertexData = listOf(PointF(0f, 0f), PointF(1f, 0f), PointF(1f, 1f), PointF(0f, 1f)),
        heightMapIndexData = intArrayOf(0, 1, 2, 1, 3, 0),
    )
)
glView.setData(floatArrayOf(0.1f, 0.5f, 0.9f, 0.3f))
```

### 3. 센서 값 보간 (`ImageInterpolator`)

8×8 센서 값을 선형 보간 3번으로 57×57로 늘린 뒤 스무딩하는 예입니다(8 → 15 → 29 → 57).

```kotlin
val interpolator = ImageInterpolator.Builder()
    .addImageProcessor(ImageInterpolator.InterpolatorProcess.INPUT_DATA(8, 8))   // 반드시 첫 단계
    .addImageProcessor(ImageInterpolator.InterpolatorProcess.LINEAR_INTERPOLATE())
    .addImageProcessor(ImageInterpolator.InterpolatorProcess.LINEAR_INTERPOLATE())
    .addImageProcessor(ImageInterpolator.InterpolatorProcess.LINEAR_INTERPOLATE())
    .addImageProcessor(ImageInterpolator.InterpolatorProcess.SMOOTH())
    .build()                                                                     // outputWidth/outputHeight = 57

interpolator.getSingle(sensorRows)                        // Array<FloatArray> [행][열], io 스레드에서 처리
    .map { rows -> rows.flatMap { it.asList() }.toFloatArray() }
    .observeOn(AndroidSchedulers.mainThread())
    .subscribe { glView.setData(it) }
```

결과 배열은 다음 호출에서 재사용되므로 보관하지 말고 바로 사용하세요.

### 4. 불규칙한 센서 배치 (`NonSquareToSquare`)

센서가 격자 모양이 아닐 때, 센서 위치를 꼭짓점으로 하는 `Triangle`/`Rectangle` 도형 목록을 만들어 `NonSquareToSquare.map(values, width, height, shapes)`로 격자 값을 계산합니다. 도형들이 0~1 정사각형 전체를 덮어야 합니다. 덮지 않는 점이 있으면 예외가 납니다.

## 빌드

`~/.gradle/gradle.properties`에 아래 속성을 설정하세요. 저장소에 커밋하지 마세요. Gradle 설정 단계에서 저장소 주소를 읽으므로, 배포하지 않는 빌드도 해당 브랜치의 주소 속성이 없으면 실패합니다.

```properties
NEXUS_REPOSITORY_URL=...            # master 브랜치 (정식 버전)
NEXUS_SNAPSHOT_REPOSITORY_URL=...   # 그 밖의 브랜치 (SNAPSHOT)
nexusUsername=...                   # 배포할 때 필요
nexusPassword=...
```

```bash
./gradlew build                                  # 전체 빌드
./gradlew :glcustomviewlibrary:assembleRelease   # AAR → glcustomviewlibrary/build/outputs/aar/glcustomview-release.aar
./gradlew :app:installDebug                      # 샘플 앱 (사각형 격자 / 직접 정의한 메시)
```

## 배포

버전은 `glcustomviewlibrary/build.gradle`의 `versionStr`입니다. 브랜치 이름이 정확히 `master`이면 `<versionStr>`, 아니면 `<versionStr>-<사용자명>-SNAPSHOT`이 됩니다.

```bash
./gradlew :glcustomviewlibrary:assembleRelease :glcustomviewlibrary:publish
```

`publish`는 미리 빌드된 AAR을 올리므로 `assembleRelease`를 먼저 실행해야 합니다. 서명 키 설정(`signing.*` 속성)도 필요합니다. CircleCI의 배포 job은 더 이상 없는 `uploadArchives` 작업을 실행하므로 동작하지 않습니다. 배포는 위 명령으로 직접 합니다.

## 프로젝트 구조

```
glcustomviewlibrary/   배포되는 라이브러리
  CustomGLView.kt        GLSurfaceView, 렌더러, ColorMap 정의
  Square.kt, CustomObject.kt   사각형 격자 / 직접 정의한 메시
  ColorMapper.kt, ColorMapperDefault.kt   값 → RGBA 색상표
  interpolator/          ImageInterpolator(선형 보간, 스무딩), NonSquareToSquare
  res/raw/               셰이더(GLSL)
app/                   샘플 앱 (IntroActivity → RectActivity, CustomActivity)
```

내부 동작과 알려진 문제는 [CLAUDE.md](CLAUDE.md)를 참고하세요.
