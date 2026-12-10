## LinkDeck 1.8.6 — 게시물을 옮기면 썸네일도 함께 바뀝니다

게시물을 옮기거나 다른 게시물을 골랐는데 **이전 게시물의 그림이 그대로 남던** 문제를 고쳤습니다. 폴더블 펼침·태블릿 상세 패널에서 다른 링크를 고르면 **스크롤도 맨 위로** 돌아갑니다.

### 1. 원인 — 상태가 주소를 따라가지 않았다

- 목록 행·격자 카드·상세 패널의 썸네일은 `produceState(initialValue = ThumbnailLoader.peek(url), key1 = url)` 로 그림을 불러왔습니다.
- Compose 의 `produceState` 는 `key1` 이 바뀌어도 내부 상태를 `initialValue` 로 **되돌리지 않고 직전 값을 그대로** 들고 있습니다(내부 `remember` 에 키가 없습니다).
- 그래서 게시물이 바뀌어 썸네일 주소가 달라져도 슬롯에는 **앞 게시물의 그림이 남아 있었고**, 값이 `null` 이 아니니 새 주소로 `ThumbnailLoader.load` 를 **아예 호출하지 않았습니다**. 화면에는 이전 게시물 그림이 그대로 보였습니다.
- 상세 패널처럼 게시물은 바뀌지만 썸네일 컴포저블의 자리는 그대로인 곳(폴더블 펼침·태블릿 2분할)에서 특히 잘 드러났습니다.

### 2. 고친 방법 — 주소를 키로 상태를 새로 만든다

```kotlin
var bitmap by remember(url) { mutableStateOf(ThumbnailLoader.peek(url)) }
LaunchedEffect(url) {
    if (ThumbnailKey.shouldLoad(url, bitmap)) {
        bitmap = ThumbnailLoader.load(context.applicationContext, url, targetPx, targetPx)
    }
}
```

- `url` 이 바뀌면 상태 자체가 새로 만들어집니다. 캐시에 **없는** 주소는 첫 프레임부터 **빈 판**으로 시작해 이전 그림이 한 프레임도 남지 않고, 캐시에 **있는** 주소는 첫 프레임부터 바로 그려집니다.
- 불러오기가 끝난 뒤 주소가 또 바뀌어도 늦게 도착한 결과는 버려진 옛 상태에만 쓰이므로 새 게시물 그림을 덮어쓰지 않습니다.
- 주소가 빈 문자열이면 아무것도 그리지 않습니다(이전 그림이 남을 자리도 없습니다).
- 같은 주소는 언제나 같은 그림이라는 성질을 지키려고, 캐시 파일 이름을 만드는 일을 `data/ThumbnailKey.kt` 로 옮겼습니다. 게시물 id 나 목록에서의 자리가 아니라 **주소로만** 그림을 찾습니다.

### 3. 함께 점검한 것 — 게시물이 바뀌어도 남던 상태

- 목록 행·격자 카드의 카드 메뉴·별점/깃발 팝업(`menuOpen`, `markOpen`)은 이미 `link.id` 를 키로 써서 게시물이 바뀌면 닫힙니다. 그대로 두었습니다.
- 상세 패널의 카드 메뉴도 `link.id` 키가 있었지만, **스크롤 위치**는 키가 없어 앞 게시물에서 내려 둔 위치가 남았습니다. 이제 `remember(link.id)` 로 게시물마다 맨 위에서 시작합니다.
- 메모 창의 입력값(`remember(link.id)`)은 이미 게시물마다 새로 시작합니다.

### 바뀌지 않은 것

- 필터·검색·분류·수집·백업·재생목록, DB 스키마, 권한, 화면 구성은 그대로입니다.
- 서명 키는 그대로(`b22d42e6…d973`)라 기존 앱 위에 업데이트로 올라갑니다.

### 확인

- JVM 하네스 **656개 통과 · 실패 0** (`./tests/run-tests.sh`, 이전 644개 + 썸네일 캐시 키 12개).
- JUnit 단위 테스트 `testDebugUnitTest` **6개 통과**, `testReleaseUnitTest` **6개 통과** (실패 0).
- `versionCode 17`, `versionName 1.8.6`, 서명 검증(`apksigner verify --print-certs`) 통과 — 인증서 SHA-256 `b22d42e60284794f1d1dcd8e3328daff9f4542a600dfaf27383340ded4f1d973` 로 1.8.5 와 같습니다.
- Compose 화면의 실제 렌더링은 에뮬레이터가 없어 이 환경에서 확인하지 못했습니다. 폰·폴드 실기기에서 게시물을 옮겨 보며 확인해 주세요.

**설치**: 아래 `LinkDeck-1.8.6-release.apk` 를 내려받아 설치하면 기존 앱 위에 업데이트로 올라갑니다.
