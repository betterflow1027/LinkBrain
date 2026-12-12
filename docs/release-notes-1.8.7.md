## LinkDeck 1.8.7 — 인스타그램 릴스·게시물의 제목·글쓴이·썸네일

`https://www.instagram.com/youtubejocoding/reel/DgzsFBqOtEP/` 같은 **인스타그램 릴스·게시물 링크**와, 인스타그램 앱의 '링크 복사'가 주는 **공유 주소**(`instagram.com/share/BAkJ3NgEym`)가 이제 제목과 함께 저장됩니다. 1.8.6 까지는 인스타그램 링크가 제목 없이 빈 카드로 남았습니다.

### 왜 그랬나

- `instagram.com` 은 화면을 자바스크립트로 그리는 사이트라, 앱이 보내던 **일반 브라우저(모바일 Chrome) UA** 에게는 `<title>Instagram</title>` 껍데기만 주고 `og:title`·`og:image` 를 주지 않습니다(2026-12-12 직접 확인: 브라우저 UA 613,307 bytes, og 태그 없음).
- 1.8.2 의 Threads 처럼 **Meta 의 링크 미리보기 크롤러(`User-Agent: facebookexternalhit/1.1`)** 에게는 같은 주소가 모든 값을 담아 줍니다(HTTP 200, 721,606 bytes).

  | 태그 | 실제 값 |
  | --- | --- |
  | `og:title` | `Instagram의 조코딩님 : "앤트로픽이 공개한 LLM 성능 높여주는 오픈소스"` (영어 응답은 `조코딩 on Instagram: "…"`) |
  | `twitter:title` | `조코딩 (@youtubejocoding) • Instagram 릴스` |
  | `og:url` | `https://www.instagram.com/youtubejocoding/reel/DgzsFBqOtEP/` |
  | `og:image` | `https://scontent-sea5-1.cdninstagram.com/…_n.jpg` (릴스 썸네일) |
  | `og:description` | `172 likes, 6 comments - youtubejocoding - December 11, 2026: "앤트로픽이 공개한 LLM 성능 높여주는 오픈소스". ` |

- 공유 주소(`/share/…`)는 HTTP 리다이렉트가 글쓴이가 빠진 `instagram.com/reel/코드/` 로 끝나지만, **`og:url` 에는 글쓴이가 붙은 실제 게시물 주소**가 들어 있습니다.

### 무엇이 달라졌나

- **인스타그램 수집 경로(`MetadataResolver.resolveInstagram`)**: 인스타그램 주소를 만나면 크롤러 UA 로 먼저 읽습니다. OkHttp 디스크 캐시가 일반 UA 로 받아 둔 껍데기를 돌려주지 않도록 이 요청만 네트워크로 강제합니다.
- **카드에 들어가는 값**: `MetadataHeuristics.parseInstagramHtml`
  - **제목** = `og:title` 의 **본문 문장**(따옴표 안). `Instagram의 …님 :` 같은 꼬리표를 떼어, 목록 두 줄 안에서 읽어야 할 본문이 잘리지 않게 했습니다. 본문이 없으면 글쓴이 → `og:title` → `twitter:title` 순으로 대신합니다.
  - **설명** = `조코딩 (@youtubejocoding) · 172 likes, 6 comments - December 11, 2026` (`og:description` 에서 본문을 떼고 아이디 중복을 지운 뒤 글쓴이를 앞에 붙임).
  - **썸네일** = `og:image`(없으면 `twitter:image`). `&amp;` 엔티티를 풀어 실제 이미지 주소로 저장합니다.
  - 한국어 응답(`Instagram의 조코딩님 : "…"`)과 영어 응답(`조코딩 on Instagram: "…"`)을 모두 같은 결과로 해석합니다.
- **공유 주소 → 게시물 주소**: `og:url` 이 게시물 주소면 그 주소를 최종 주소로 돌려줘, 저장된 `url` 자체가 `instagram.com/youtubejocoding/reel/DgzsFBqOtEP/` 로 바뀝니다. 같은 릴스를 공유 주소로 한 번, 게시물 주소로 한 번 넣어도 한 줄로 합쳐집니다. `?igsh=…` 같은 공유 꼬리표는 주소 정리 규칙이 뗍니다.
- **출처·분류**: 인스타그램 링크의 출처 이름이 `Instagram`, 카테고리가 `커뮤니티·SNS` 로 붙습니다(Threads·X 와 같음).
- **이미 저장된 링크도 고침(DB v12)**: 도메인이 `instagram.com` 이면서 제목이 비었거나 `Instagram` 껍데기·`인스타그램`, 또는 썸네일이 빈 링크의 `fetched_at`·`image_tried_at` 을 0 으로 되돌립니다. 업데이트 후 앱을 열면 자동 검토가 그 링크들을 다시 읽어 제목·썸네일을 채웁니다. 원할 때는 `⋮ → 미수집 제목·썸네일 채우기`.
- **실패하면 예전 폴백 그대로**: 크롤러에게도 껍데기만 오면 1.7.0 의 오프스크린 WebView 재시도가 마지막 수단으로 남습니다(코드 경로 변경 없음).

### 손대지 않은 것

- 다른 사이트의 수집 규칙(og 태그 우선순위, 네이버 블로그 모바일 주소, 유튜브 oEmbed·`hqdefault.jpg`, X fxtwitter, Threads)과 분류·검색·화면·백업 형식은 그대로입니다.
- 저장 테이블 구조는 바뀌지 않습니다. DB 버전만 v12 로 올라가 위의 되돌리기 한 줄을 실행합니다.
- 서명 키는 그대로(`b22d42e6…d973`)라 기존 앱 위에 업데이트로 올라갑니다.

### 확인

- JVM 하네스 **698개 통과 · 실패 0** (`./tests/run-tests.sh`, 이전 656개 + 인스타그램 42개).
  - 게시물·공유 주소 판별(`/p/`, `/reel/`, `/reels/`, `/tv/`, 프로필·탐색·오디오 목록 제외), 게시물 주소 짧게 만들기, `l.instagram.com` 제외.
  - 실제 크롤러 응답을 옮겨 적은 HTML(한국어·영어)에서 본문 제목·`조코딩 (@youtubejocoding)`·좋아요/댓글 설명·`og:image` 엔티티 풀기·`og:url` 게시물 주소.
  - 일반 UA 껍데기 HTML 은 `null`(그 제목을 저장하지 않음), 이미지만 오는 응답은 이미지·주소만 살림, 공유 주소가 게시물 주소로 바뀌는지(`UrlCanonical.replacement`), 출처 `Instagram`·카테고리 `커뮤니티·SNS`, DB v12 SQL.
- JUnit 단위 테스트 `testDebugUnitTest` **14개 통과**(인스타그램 8개 + 썸네일 캐시 키 6개), 실패 0.
- 실제로 받은 응답(위 표의 값)을 그대로 넣어 확인한 결과: 제목 `앤트로픽이 공개한 LLM 성능 높여주는 오픈소스`, 글쓴이 `조코딩 (@youtubejocoding)`, 설명 `조코딩 (@youtubejocoding) · 172 likes, 6 comments - December 11, 2026`, 최종 주소 `https://www.instagram.com/youtubejocoding/reel/DgzsFBqOtEP/`, 썸네일 `scontent-sea5-1.cdninstagram.com/…_n.jpg`. 일반 UA 응답에서는 `null`.
- `versionCode 18`, `versionName 1.8.7`, 서명 검증(`apksigner verify --print-certs`) 통과 — 인증서 SHA-256 `b22d42e60284794f1d1dcd8e3328daff9f4542a600dfaf27383340ded4f1d973` 로 1.8.6 과 같습니다.
- 폰 화면의 실제 렌더링은 에뮬레이터가 없어 이 환경에서 확인하지 못했습니다. 실기기에서 인스타그램 릴스 링크를 넣어 제목·썸네일이 보이는지 봐 주세요.

**설치**: 아래 `LinkDeck-1.8.7-release.apk` 를 내려받아 설치하면 기존 앱 위에 업데이트로 올라갑니다. 업데이트 후 앱을 열면 예전에 빈 카드로 남아 있던 인스타그램 링크가 자동으로 제목·썸네일을 받습니다.
