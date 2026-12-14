# LinkDeck 1.8.8 — 로그인 벽·차단 페이지 공통 처리

`versionCode 19` · `versionName 1.8.8` · 2026-12-15

## 무엇이 문제였나

`https://naver.me/FlBCOmXW` 를 공유하면 카드 제목이 `NAVER 로그인` 으로 저장됐다.

1. `naver.me/FlBCOmXW` → **307** → `https://m.smartstore.naver.com/maybomnal/products/13736361827?NaPm=…`
2. 스마트스토어 → **307** → `https://nid.naver.com/nidlogin.login?url=…`
3. 로그인 페이지의 `<title>` = `NAVER 로그인` → 이걸 진짜 제목으로 저장

짧은 주소 목록(`REDIRECT_WRAPPER_HOSTS`)에 `naver.me` 가 없었고, 로그인 화면의 제목을 껍데기로
보는 규칙도 없어서 WebView 폴백조차 타지 않았다.

## 이번에 바꾼 것 — 사이트별 예외가 아니라 공통 규칙

네이버만 따로 고치면 다음에 다른 사이트가 같은 방식으로 막힐 때 또 고쳐야 한다. 그래서 로그인 벽·
차단/오류 화면을 **호스트·경로·제목** 세 가지 규칙과 **목적지 복원** 하나로 묶었다.

### 1) 로그인 벽·차단/오류 화면 판정 (`MetadataHeuristics`)

- `isLoginWallHost(host)` — `nid.naver.com`·`accounts.google.com`·`accounts.kakao.com`·`login.microsoftonline.com` 등.
- `isLoginWallUrl(url)` — 호스트 + 경로 한 칸(`login`·`signin`·`auth`·`oauth`·`consent`·`captcha`·`verify` …).
- `isLoginWallTitle(title)` — `NAVER 로그인`·`네이버 : 로그인`·`[에러] 에러페이지 - 시스템오류`·`Sign in` 등.
  `쿠팡 로그인 오류 해결법` 처럼 로그인 낱말이 든 **본문 제목**은 벽으로 보지 않는다(제목 낱말 3개 이내일 때만 껍데기).
- 규칙을 두 폭으로 나눴다 — 주소 교체·폴백 판단에는 넓은 목록(`captcha`·`페이지를 찾을 수 없` 등 포함),
  제목을 지우는 데는 좁은 목록(`isLoginShellTitle`)만 쓴다. `reCAPTCHA 적용기` 같은 기술 글 제목이 지워지지 않게.
- `UrlCanonical.isWall` 은 이 규칙에 그대로 위임한다(판정이 두 곳으로 갈라지지 않게).

### 2) 목적지 URL 복원

- `destinationUrl(url)` — 로그인 벽 주소의 쿼리에서 원래 가려던 주소를 꺼낸다.
  `url`·`redirect`·`redirect_url`·`redirect_uri`·`next`·`returnUrl`·`returl`·`continue`·`goto` 등.
- 한두 번 더 인코딩된 값(`%253A%252F…`)도 풀고, 상대 경로·로그인 벽으로 되돌아가는 값은 버린다.
- 로그인 벽이 아닌 주소의 `url=` 쿼리는 건드리지 않는다.

### 3) 저장·폴백 처리 (`MetadataResolver` · `LinkRepository`)

- OkHttp 가 로그인 벽에서 끝나면 그 주소를 저장하지 않고, 복원한 **목적지 주소**로 WebView 폴백을 연다.
- WebView 에서도 로그인 벽이면 가짜 제목 대신 **빈 제목 + 실제 목적지 주소**를 돌려준다.
- 제목·설명·썸네일이 모두 비어도 목적지 주소를 얻었으면 `url` 을 그 주소로 바꾼다.
- 저장된 제목이 껍데기인데 새 제목을 못 받으면 제목을 비운다(`clearTitle`).
- `needsBrowser` — 제목이 비었거나 껍데기면 로그인 벽·차단/오류 화면, 자바스크립트 전용 사이트
  (X·인스타그램·Threads·**스마트스토어·브랜드스토어**)에서 브라우저로 한 번 더 연다.

### 4) 단축 주소

- `REDIRECT_WRAPPER_HOSTS` 에 `naver.me` 추가(기존 `share.google`·`search.app`·`t.co`·`bit.ly`·`link.naver.com` 과 함께).

### 5) 기존 카드 재수집 (DB v13)

- `SchemaUpgrade.wallTitleStatements` — `naver.me`·`nid.naver.com` 행과 껍데기 제목(`NAVER 로그인`,
  `[에러] 에러페이지 - 시스템오류` …) 행의 `fetched_at`·`image_tried_at` 을 0 으로 되돌린다.
- 자동 검토 SQL 도 껍데기 제목을 후보로 본다(실패 표시가 남은 행은 다음 회차에서 빠져 반복되지 않는다).

## 검증

- JVM 하네스 `tests/Harness.kt` — **767개 통과 / 0 실패** (1.8.8 로그인 벽 구간 69개 추가).
- JUnit `MetadataHeuristicsWallTest` 14개 포함 **28개 통과 / 0 실패**.
- `apksigner verify` — `Verifies`, 인증서 SHA-256 `b22d42e6…d973`(기존과 같은 릴리스 키).
- 서버 회선에서는 `m.smartstore.naver.com` 상품 페이지가 429/로그인으로 튕겨 **상품명 수집은 확인하지 못했다**.
  국내 회선 실기기의 WebView 폴백이 상품명을 받는지는 설치 후 확인이 필요하다.
