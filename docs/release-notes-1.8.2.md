## LinkDeck 1.8.2 — Threads 링크의 글 본문·글쓴이·썸네일

`threads.com` / `threads.net` 링크(카카오톡 등에서 `share.google`로 받은 링크 포함)가 이제 **글 본문·글쓴이·대표 이미지**와 함께 저장됩니다. 1.7.0 부터 Threads 는 제목이 `Threads` 인 채로 썸네일 없이 남아 있었습니다.

### 왜 그랬나

- `https://share.google/Yg6DgrBUOQAnccj1k` 는 302 → `share.google?q=…` → 301 로 **`https://www.threads.com/@choi.openai/post/Dgtx35VEdhc/…?shem=…`** 까지 잘 풀립니다(1.8.0 의 짧은 주소 교체가 하던 일).
- 그런데 `threads.com` 은 **일반 브라우저(모바일 Chrome) UA** 에게는 `<title>Threads</title>` 와 빈 `og:title`·`og:description`·`og:image` 를 줍니다. 자바스크립트로 화면을 그리는 사이트라, 앱의 오프스크린 WebView 로도 글 본문을 안정적으로 얻지 못했습니다.
- **Meta 의 링크 미리보기 크롤러(`User-Agent: facebookexternalhit/1.1`)** 에게는 같은 주소가 `<title>` 에 **글 전체 본문**, `og:title` 에 `CHOI (@choi.openai) on Threads`, `og:image` 에 **실제 글 이미지**를 담아 줍니다. Threads 가 자기 글을 다른 앱에 미리보기로 보여 줄 때 쓰는 경로 그대로라 키나 로그인이 필요 없습니다.
  (2026-12-10 직접 확인: 일반 UA 283,846 bytes `Threads` / 크롤러 UA 681,769 bytes, 본문·글쓴이·`scontent-…fbcdn.net` 이미지 포함)

### 무엇이 달라졌나

- **Threads 글 수집**: `MetadataResolver` 가 Threads 글 주소를 발견하면(직접 주소든, 짧은 주소가 풀린 결과든) 그 주소를 크롤러 UA 로 한 번 더 읽습니다. 카드에는
  - **제목** = 글의 첫 문장 (없으면 140자에서 띄어쓰기로 자름, `1.0` 처럼 숫자 사이의 점은 문장 끝으로 보지 않음)
  - **설명** = `글쓴이 · 본문 전체` (예: `CHOI (@choi.openai) · 드디어 Nous Research의 …`)
  - **썸네일** = `og:image`
  가 들어갑니다. 일반 UA 로 받은 280KB 껍데기는 직접 Threads 주소일 때 아예 받지 않습니다.
- **글 주소 짧게**: 저장 주소를 `https://threads.com/@글쓴이/post/글번호` 로 맞춥니다. Threads 는 뒤의 제목 조각(`/video-드디어-…`)이 없어도 같은 글을 열기 때문에, 같은 글을 다른 조각으로 두 번 공유해도 한 줄로 합쳐집니다. `threads.net` 은 `threads.com` 으로 맞춥니다.
- **`shem` 추적 꼬리표 제거**: `share.google` 이 붙이는 `?shem=dsdf,sharefoc,agadiscoversdl,…`(과 `xmt`)를 추적 파라미터로 넣어 주소에서 뗍니다.
- **`Threads - ` 꼬리표**: Google 공유 카드가 제목 앞에 붙이는 `Threads - ` 를 떼고, 그 카드의 `og:title`(글 제목)을 글쓴이로 잘못 쓰지 않습니다.
- **이미 저장된 링크도 고침(DB v10)**: `domain` 이 `threads.com`·`threads.net` 이면서 제목이 `Threads`(껍데기)거나 썸네일이 빈 링크의 `fetched_at`·`image_tried_at` 을 0 으로 되돌립니다. 업데이트 후 앱을 열면 자동 검토가 그 링크들을 다시 읽어 본문·썸네일을 채웁니다. 원할 때는 `⋮ → 미수집 제목·썸네일 채우기`(1.8.1 처럼 보관함 전체 검토).

### 손대지 않은 것

- 다른 사이트의 제목·썸네일 수집 규칙(og 태그 우선순위, 네이버 블로그 모바일 주소 변환, 유튜브 oEmbed·`hqdefault.jpg`, X fxtwitter), 분류, 화면, 백업 형식은 그대로입니다.
- 저장 형식(스키마)은 바뀌지 않습니다. DB 버전만 v10 으로 올라가 위의 되돌리기 한 줄을 실행합니다.
- 서명 키는 그대로(`b22d42e6…`)라 기존 앱 위에 업데이트로 올라갑니다.

### 확인

- JVM 테스트 **565개 통과** (`./tests/run-tests.sh`, 1.8.1 의 531개 + 신규 34개).
  - `share.google` → `threads.com` 주소에서 `shem` 이 빠지는지, 제목 조각이 붙은 주소가 `@글쓴이/post/글번호` 로 줄어드는지, `threads.net` 이 `threads.com` 으로 바뀌는지, 프로필 주소는 그대로 두는지.
  - 실제 크롤러 응답을 옮겨 적은 HTML 에서 첫 문장 제목·`CHOI (@choi.openai)` 글쓴이·본문 전체 설명·`og:image` 엔티티(`&amp;`) 풀기·백슬래시 `\n` 공백 처리.
  - 일반 UA 껍데기 HTML 은 `null`(그 제목을 저장하지 않음), Google 공유 카드의 `Threads - ` 제거, 설명만 있는 응답, 140자 긴 글 자르기.
  - 1.8.1 이 남긴 `Threads` 제목·빈 썸네일 행이 수동 검토 대상과 `WHERE` 절에 들어오는지, DB v10 되돌리기 SQL.
- 위 HTML 은 2026-12-10 에 실제로 받은 응답(`share.google/Yg6DgrBUOQAnccj1k`, `threads.com/@choi.openai/post/Dgtx35VEdhc`)으로 확인했습니다.
- `versionCode 13`, `versionName 1.8.2`.

**설치**: 아래 `LinkDeck-1.8.2-release.apk` 를 내려받아 설치하면 기존 앱 위에 업데이트로 올라갑니다. 새 권한 요청은 없습니다. 업데이트 후 앱을 열면 예전에 `Threads` 로만 남아 있던 링크가 자동으로 본문·썸네일을 받습니다(링크가 많으면 몇 분 걸릴 수 있고, `⋮ → 미수집 제목·썸네일 채우기` 로 직접 돌릴 수도 있습니다).
