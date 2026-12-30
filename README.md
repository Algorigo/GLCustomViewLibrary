# GLCustomViewLibrary

압력 센서 값을 시트 이미지 위에 히트맵으로 그려 주는 Android 뷰 라이브러리입니다. 센서 매트가 이미지의 어디에 있는지 점으로 지정하면, 화면 크기가 달라져도 히트맵이 이미지에 맞춰 움직입니다. 카메라나 x·y·z 축을 설정할 필요가 없습니다.

| 뷰 | 용도 |
|---|---|
| `PressureMapView` | 준비한 시트 이미지 위에 표시합니다. 평평한 매트와 굽은 표면을 모두 지원합니다. |
| `SeatModelView` | 라이브러리가 그리는 단순한 3D 시트에 표시합니다. 손가락으로 돌려 볼 수 있습니다. |

- Maven 좌표: `com.algorigo.ui:glcustomview`
- 최소 Android 버전: 6.0 (API 23)
- 앱의 Kotlin 버전: 2.2 이상
- 추가로 필요한 의존성은 없습니다.

1.x에서 옮기는 방법은 [1.x에서 옮기기](#1x에서-옮기기)를 참고하세요.

## 설치

라이브러리가 배포된 저장소를 앱의 `repositories`에 추가하고 의존성을 선언합니다.

```kotlin
dependencies {
    implementation("com.algorigo.ui:glcustomview:2.0.0")
}
```

## 시트 이미지 위에 표시하기

```xml
<com.algorigo.glcustomviewlibrary.PressureMapView
    android:id="@+id/pressureMap"
    android:layout_width="match_parent"
    android:layout_height="match_parent"
    android:src="@drawable/seat" />
```

`PressureMapView`는 `ImageView`이므로 이미지는 평소처럼 설정합니다. `scaleType`과 `padding`도 그대로 쓸 수 있습니다.

```kotlin
pressureMap.regions = listOf(
    PressureRegion(
        id = "cushion",
        // 이미지 편집기에서 읽은 픽셀 위치: 왼쪽 위, 오른쪽 위, 오른쪽 아래, 왼쪽 아래
        shape = Quad.fromPixels(340, 480, 146f, 319f, 270f, 348f, 170f, 397f, 46f, 353f),
        sensor = SensorMap(SensorLayout.Grid(rows = 8, columns = 8)),
    ),
)

pressureMap.setValues("cushion", values) // FloatArray 또는 IntArray, 행 우선, 8 * 8개
```

`setValues`는 어느 스레드에서나 호출할 수 있고, 넘긴 배열은 복사되므로 재사용해도 됩니다. 한 프레임에 여러 번 호출하면 마지막 값만 그립니다.

### 표면의 모양 고르기

- **`Quad`**: 평평한 매트입니다. 모서리 네 점이면 원근까지 정확하게 표현됩니다.
- **`CurvedSurface`**: 옆면이 볼록하거나 테두리가 곧지 않은 시트입니다. 매트 위에 격자를 그렸다고 생각하고, 격자선이 만나는 점들의 위치를 지정합니다. 바깥쪽 점은 테두리를, 안쪽 점은 표면의 굴곡을 정합니다. 둥근 시트라면 매트의 네 모서리 점도 테두리 위에 두세요. 모서리 점을 양옆 점을 잇는 선보다 훨씬 안쪽으로 옮기면 그 부분의 히트맵이 테두리 밖으로 겹칩니다.

두 경우 모두 **매트의 바깥 테두리**를 기준으로 합니다. 센서는 각 칸의 가운데에 있는 것으로 계산합니다.

### 화면에서 끌어서 맞추기

좌표를 직접 재는 대신 기기에서 점을 끌어 맞출 수 있습니다. 이미지마다 한 번만 하면 됩니다.

1. 앱에 이미지와 대략적인 `Quad`를 설정합니다. 위치를 모르면 `Quad.of(0.2f, 0.2f, 0.8f, 0.2f, 0.8f, 0.8f, 0.2f, 0.8f)`로 시작합니다.
2. `pressureMap.isEditingEnabled = true`로 편집 모드를 켭니다.
3. 네 모서리를 매트의 모서리로 끌어 옮깁니다. 안쪽을 끌면 전체가 움직입니다. 조절점이 많아진 뒤에는 점과 점 사이를 끌면 되지만, 점이 촘촘하면 잡기 어려우니 점을 늘리기 전에 위치부터 맞추세요.
4. 표면이 굽어 있으면 `region.copy(shape = region.shape.toCurvedSurface())`를 `updateRegion`에 넘겨 4 × 4개의 조절점으로 바꾸고 굴곡에 맞춥니다. 더 세밀하게 맞추려면 `toCurvedSurface(columns = 7, rows = 7)`처럼 점을 늘립니다. 4개에서 7개로 늘리면 기존 점 사이에 새 점이 하나씩 생겨, 이미 맞춘 점의 위치가 그대로 유지됩니다. 점들이 심하게 꼬여 있으면 늘릴 수 없고 `IllegalArgumentException`이 발생합니다.
5. 초록색 점(첫 번째 센서)과 화살표(첫 번째 행의 방향)가 실제 센서와 다르면 `SensorMap`의 `rotation`과 `mirrored`를 바꿉니다. `mirrored`가 먼저 적용되고, 그다음 시계 방향으로 회전합니다.
6. `onRegionEdited`로 받은 영역이나 `regions`에서 `shape.toCode()`를 출력해 코드에 붙여 넣고 편집 모드를 끕니다.

샘플 앱의 "시트 이미지에 표시" 화면에서 이 과정을 해 볼 수 있습니다. 이미지를 분석해 자동으로 맞추는 기능은 없습니다. 사진에서 다른 물체가 시트를 가리고 있어도 히트맵은 그 위에 그려집니다.

### 표시 방법 바꾸기

```kotlin
SensorMap(
    layout = SensorLayout.Grid(8, 8),
    rotation = SensorRotation.CLOCKWISE_90,
    mirrored = false,
    valueRange = 0f..4095f,              // 색상표의 처음과 끝에 해당하는 센서 값
    colorScale = ColorScale.BlueWhite,   // Rainbow(기본값), BlueWhite, gradient(...), 직접 구현
    smoothing = 2,                       // 스무딩 횟수. 0이면 보간만 합니다
    softEdges = true,                    // 가장자리를 서서히 투명하게 합니다. 격자는 반 칸, 불규칙한 센서는 매트의 5%입니다
)
```

센서가 격자 모양이 아니면 위치만 알려 주면 됩니다. 값은 위치를 적은 순서대로 넘깁니다.

```kotlin
SensorLayout.Scattered(listOf(UnitPoint(0.2f, 0.15f), UnitPoint(0.5f, 0.1f), UnitPoint(0.8f, 0.9f)))
```

## 돌려 보는 3D 시트

```kotlin
seatModelView.maps = listOf(
    SeatSurfaceMap("cushion", SeatSurface.CUSHION, SensorMap(SensorLayout.Grid(8, 8))),
    SeatSurfaceMap("backrest", SeatSurface.BACKREST, SensorMap(SensorLayout.Grid(6, 6))),
)
seatModelView.setValues("cushion", values)
```

`SeatModel`로 방석과 등받이의 비율, 기울기를 바꿉니다. 시트는 평평한 면으로 이루어진 단순한 모형이며, 준비한 시트 이미지를 돌리는 기능은 아닙니다.

## 1.x에서 옮기기

2.0은 1.x와 API가 호환되지 않습니다. OpenGL을 쓰지 않으며, 시트 `ImageView`와 `CustomGLView`를 겹치던 화면은 `PressureMapView` 하나로 바꿉니다.

| 1.x | 2.0 |
|---|---|
| 시트 `ImageView` 위에 `CustomGLView` | `PressureMapView` 하나 |
| `centerPosition`, `vec1`, `vec2`, `setViewport`, `setViewStatus` | `Quad` 또는 `CurvedSurface` |
| `moveViewport`, `zoomViewport` | 없어졌습니다. 이미지와 히트맵은 `scaleType`이나 `imageMatrix`로 함께 옮기고 확대합니다 |
| `RainbowColorMapRect(sizePerWidth, sizePerHeight)` | `SensorLayout.Grid(rows = 세로 개수, columns = 가로 개수)`. 가로·세로 순서가 반대이니 주의하세요. 보간하지 않은 센서 값을 그대로 넘깁니다 |
| `RainbowColorMapCustom` | `SensorLayout.Scattered` 또는 `CurvedSurface` |
| `ImageInterpolator` | 내장. `smoothing`으로 조절합니다 |
| `NonSquareToSquare` | `SensorLayout.Scattered`. 화면에 그리지 않고 배열만 계산하는 용도는 없어졌습니다 |
| `ColorMapper` (0~100 비율, RGBA 배열) | `ColorScale` (0~1 비율, ARGB 정수) |
| `ColorMapperDefault` | `ColorScale.Rainbow`. 거의 같은 색입니다. 기존처럼 0~1 범위의 값을 쓰면 `valueRange`를 바꿀 필요가 없습니다. 1을 넘는 값(약 1.27까지)이 더 어두운 빨간색이 되던 것만 없어졌습니다 |
| `setData(key, values)` | `setValues(id, values)` |

`rotation`과 `flip`은 이름이 비슷해도 방향이 다를 수 있습니다. 1.x에서는 `vec1`, `vec2`의 방향에 따라 회전 방향이 바뀌었기 때문입니다. 값을 옮겨 적지 말고, 편집 모드에서 초록색 점과 화살표를 보고 정하세요.

그 밖에 달라지는 점은 다음과 같습니다.

- 1.x는 값의 개수가 다르면 조용히 무시했지만, 2.0은 `IllegalArgumentException`을 던집니다. 없는 id를 쓸 때도 마찬가지입니다.
- `setValues`보다 `regions`를 먼저 설정해야 합니다.
- 좌표는 가장 바깥쪽 센서의 위치가 아니라 매트의 바깥 테두리입니다.
- 이제 일반 뷰이므로 히트맵 위에 글자나 버튼을 올릴 수 있습니다.
- 앱의 Kotlin은 2.2 이상, minSdk는 23 이상이어야 합니다. 올릴 수 없는 앱은 1.2.0을 계속 사용하세요.

## 빌드

JDK 17 이상이 필요합니다.

```bash
./gradlew build                                             # 전체 빌드, 단위 테스트, lint
./gradlew :glcustomviewlibrary:connectedDebugAndroidTest    # 기기나 에뮬레이터에서 화면 테스트
./gradlew :app:installDebug                                 # 샘플 앱
```

다른 앱에서 수정 중인 라이브러리를 시험하려면 `./gradlew :glcustomviewlibrary:publishToMavenLocal`을 실행하고 앱에 `mavenLocal()`을 추가하세요. 1.x처럼 소스를 앱의 모듈로 직접 포함하는 방식은 지원하지 않습니다. 빌드 파일이 이 프로젝트의 버전 카탈로그(`gradle/libs.versions.toml`)와 최신 Android Gradle Plugin을 전제로 하기 때문입니다.

## 배포

버전은 `glcustomviewlibrary/build.gradle.kts`의 `releaseVersion`입니다. 브랜치 이름이 정확히 `master`이면 `<releaseVersion>`, 아니면 `<releaseVersion>-<사용자명>-SNAPSHOT`이 됩니다.

`~/.gradle/gradle.properties`에 아래 속성을 설정하세요. 저장소에 커밋하지 마세요. 배포하지 않는 빌드에는 필요하지 않습니다.

```properties
NEXUS_REPOSITORY_URL=...            # master 브랜치 (정식 버전)
NEXUS_SNAPSHOT_REPOSITORY_URL=...   # 그 밖의 브랜치 (SNAPSHOT)
nexusUsername=...
nexusPassword=...
```

```bash
./gradlew :glcustomviewlibrary:publish
```

정식 버전에는 서명 키 설정(`signing.*` 속성)도 필요합니다. CircleCI는 `master`와 `release/*` 브랜치에서 빌드가 성공한 뒤, 사람이 승인하면 배포합니다.

내부 구조는 [CLAUDE.md](CLAUDE.md)를 참고하세요.
