# LinkDeck

흩어진 링크를 한곳에 모으는 안드로이드 앱입니다. **빈 보관함에서 시작**해, `.txt` 파일이나 LinkDeck `.json` 백업을 가져오거나 다른 앱에서 '공유하기'로 보낸 링크를 차곡차곡 쌓고, 자동 분류·도메인 필터·검색 연산자로 다시 찾아 씁니다. 링크마다 **별점(1~5)** 과 **4색 깃발(빨강·파랑·하양)** 을 붙여 라이트룸처럼 골라 볼 수 있습니다. 폰에서는 Google Discover 를 닮은 **초슬림 2줄 목록** 또는 **2열 격자**, 폴더블 펼침·태블릿에서는 목록(또는 격자)+상세 2분할로 열립니다. 링크마다 대표 이미지(og:image)가 있으면 썸네일로 보여줍니다. 저장소 이름은 LinkBrain 입니다.

- 앱 안에 미리 들어 있는 데이터는 없습니다. 처음 열면 0건이고, 가져온 것만 남습니다.
- 가져오기·공유·분류·검색은 기본적으로 폰 안에서 처리합니다. 링크 목록은 어디로도 보내지 않습니다. 단, 제목 수집용 HTTP 요청과 **사용자가 직접 켜고 키를 등록한 AI 자동 분류**는 해당 사이트/제공자와 통신합니다.
- 유튜브 링크는 자막을 받아 **핵심 5줄 + 주요 포인트**로 요약해 저장합니다(사용자가 등록한 AI 키 필요).
- 유튜브 **재생목록**을 연결해 두면 로그인·API 키 없이 RSS 로 새 영상을 주기적으로 받아 보관함에 넣습니다(1.6.0).
- **1.7.0**: 즐겨찾기(★ on/off)를 **별점 1~5 + 4색 깃발**로 바꾸고, 유튜브 썸네일 즉시 채우기·`share.google`/`search.app` 브라우저 재시도·X 본문(fxtwitter) 대체 수집을 넣었습니다.
- **1.8.0**: 탭 아래에 **접히는 빠른 필터 카드**(별점·깃발·카테고리·도메인)와 **`유튜브` 탭**(재생목록별 모아 보기)을 넣었습니다. 카드를 누르면 다른 앱으로 나가지 않고 **앱 안 브라우저**(뒤로·앞으로·새로고침·외부 앱으로 열기)에서 열립니다. `share.google`·`t.co`·`bit.ly` 같은 짧은 주소는 풀린 **진짜 주소로 `url` 자체를 바꾸고**, 같은 주소가 이미 있으면 두 줄을 하나로 합칩니다(로그인·동의·차단 화면에서 끝난 리다이렉트는 원래 주소 유지).
- **1.8.1**: `⋮` → **미수집 제목·썸네일 채우기** 가 40건에서 멈추지 않고 보관함 전체를 끝까지 검토합니다(진행 배너·`중단`, 무한 반복 없음).
- **1.8.3**: 링크의 **수집 오류를 그 링크만 골라 피클에게 바로 신고**합니다. 폴더블 펼침·태블릿 상세 창의 `[오류 신고]` 버튼과 폰 카드 `⋮` → `수집 오류 신고` 를 누르면, 앱 버전·주소(최종 주소)·현재 제목·도메인·썸네일 유무·수집 시각·상태(제목 미수집·껍데기 제목·썸네일 없음·단축 주소 미해결)를 한 통의 글로 묶어 공유창을 띄웁니다(설정 없음). API 키·메모·AI 요약·설정은 넣지 않고, 주소에 섞인 `api_key`·`token` 같은 비밀값은 값만 `***` 로 가립니다.
- **1.8.2**: **Threads**(`threads.com`·`threads.net`, `share.google`로 받은 링크 포함)의 글 본문·글쓴이·썸네일을 채웁니다. Threads 는 일반 브라우저에게 `Threads` 껍데기만 주므로, Meta 의 링크 미리보기 크롤러(`facebookexternalhit/1.1`)로 글 주소를 한 번 더 읽습니다(키·로그인 없음). 글 주소는 `threads.com/@글쓴이/post/글번호` 로 짧게 맞추고 `shem` 추적 꼬리표를 뗍니다.
- 앱 안에서 새 버전을 확인하고 내려받아 바로 설치할 수 있습니다.

## 화면과 기능

| 기능 | 설명 |
| --- | --- |
| 상단 바 (50dp) | `LinkDeck` + `안읽음 / 전체` 알약, 🔍 검색 · `[목록 \| 격자]` 아이콘 토글 · ⋮ 메뉴. 넓은 화면에서는 검색창이 항상 펼쳐짐 |
| 접히는 검색 | 평상시엔 숨기고 🔍 를 눌렀을 때만 슬림 1줄 검색창(40dp) + 연산자 칩 1줄 + 값 후보(도메인/카테고리)·최근 검색 1줄 |
| 검색 | 제목·URL·도메인·출처·태그·메모·설명 실시간 검색(220ms 디바운스) + 아래 연산자 |
| 검색 연산자 | `site:` `-site:` `cat:` `-cat:` `is:unread` `is:read` `is:star` `-is:star` `star:3+` `star:5` `flag:red` `-flag:blue` `flag:none` `"정확한 문구"` `OR` `-단어` |
| 검색 빌더 | 검색창 옆 🎛️ 아이콘. 키보드 없이 도메인·카테고리·상태·**별점·깃발**·OR/제외어를 탭으로 고르고 [적용] |
| 최근 검색 | 마지막 5개를 저장해 검색창을 열면 원탭으로 다시 불러오기 |
| 필터 탭 (밑줄) | `전체` · `안 읽음` · `별점` · `깃발` · `유튜브` — 선택한 탭 아래에만 2.5dp 파란 선. `AI 요약` 은 탭 대신 아래 빠른 필터 카드의 칩으로 옮겨 탭 간격을 넓혔다 |
| 빠른 필터 카드 (1.8.0) | 밑줄 탭 바로 아래 접히는 카드(`#F4F6F9`, 14dp, 1dp `#E8EAED`). 헤더 `빠른 필터 · 적용 중 N개 · 초기화` + `접기 ▲/펼치기 ▼`(접힘 상태는 `SharedPreferences` 에 기억). 펼치면 ① 별점 `★4+` `★5` · 깃발 🔴🔵⚪ · `깃발 없음` · `AI 요약` ② 카테고리 3단계(+포함/−제외/해제) ③ 자주 쓰는 도메인 6개 + `전체 보기`(필터 시트) |
| 유튜브 탭 (1.8.0) | `전체` + 등록한 재생목록 알약, 오른쪽 `동기화`·`관리`. 고른 재생목록의 영상만 보이고(`links.playlist_id`), 연결한 재생목록이 없으면 `연결하기` 안내 카드 |
| 앱 안 브라우저 (1.8.0) | 카드·상세의 링크를 앱 안 WebView 로 연다. 위 막대에 `✕`·`←`·`→`·`↻`·제목/주소·**외부 앱으로 열기**, 읽는 동안 얇은 진행 막대. 자바스크립트·DOM 저장소·혼합 콘텐츠 허용, `intent://`·`market://`·`mailto:` 는 기기 앱으로 넘긴다. 열면 읽음 표시 |
| 필터 시트 | 위에 적용 중인 조건(`포함 … ✕` · `제외 … ✕` · 초기화), 아래는 출처·**별점(`★1+` `★3+` `★4+` `★5`)·깃발(🔴🔵⚪ 없음)**·카테고리·도메인 **태그 구름**. 태그를 누르면 포함(+) → 제외(−) → 해제 |
| 초슬림 목록 | 1줄 제목(14.5sp Medium, 1줄 …), 2줄 출처 점·출처 이름·AI 알약·태그 1~2개 + **별점·깃발 단추** `✓ ⋮`. 별점·깃발이 있으면 `★4`·깃발 아이콘만 작게 보이고, 없으면 옅은 별 하나만 남는다. 누르면 ★1~5·깃발 4색 팝업. 오른쪽은 대표 이미지가 있을 때만 48dp 둥근 썸네일 — 없으면 제목이 끝까지 쓰임. 1dp 헤어라인 구분선으로 한 화면에 8~9개 |
| 2열 격자 | `LazyVerticalGrid` 2열, 10dp 간격, 16dp 둥근 카드 + 1dp 헤어라인 테두리. 이미지가 있으면 86dp 썸네일(+`AI 요약` 알약), 없으면 옅은 출처 머리띠. 출처·제목 2줄·날짜·**별점·깃발 단추** `✓ ⋮` |
| 별점 · 깃발 | **별점 0~5**(0=없음, 같은 별을 다시 누르면 지워짐) · **깃발 없음·빨강(#EA4335)·파랑(#1A73E8)·하양(회색 테두리)**. 목록·격자의 작은 단추, 상세 창/공유 시트의 큰 `★ 1 2 3 4 5` + 깃발 알약, 밑줄 탭(`별점`·`깃발`), 필터 시트, 검색 연산자, 정렬(`별점 높은 순`)에서 모두 다룬다 |
| 썸네일 | `og:image`·`twitter:image`·`link[rel=image_src]`, 유튜브는 oEmbed `thumbnail_url` 또는 `img.youtube.com/vi/{id}/hqdefault.jpg`. **1.7.0 부터 유튜브 링크는 주소만으로 썸네일을 네트워크 없이 즉시 채운다.** OkHttp + LruCache + 캐시 폴더로만 처리(새 라이브러리 없음), 실패하면 조용히 빈 판만 |
| 2분할 (600.dp 이상) | 갤럭시 폴드 펼침·태블릿에서 좌측 목록(44%, 목록/격자 전환 가능) + 우측 상세(56%). 상세에 썸네일·전체 제목·클릭 가능한 URL·**★ 1~5 + 깃발 4색 선택 줄**·카테고리/태그 칩·AI(유튜브) 요약 박스·메모·[브라우저로 열기]·[AI 재분류/유튜브 요약]·[복사]·[공유]·[오류 신고] |
| 자동 분류 | 도메인/경로 규칙 + 제목·설명 키워드로 카테고리와 세부 태그를 정하고, 사용자 규칙이 있으면 그것으로 덮어씀 |
| AI 자동 분류 | 내 Gemini/OpenAI/Claude API 키를 등록하면 링크 20건씩 묶어 카테고리·태그 2~3개·한 줄 요약을 받아 반영. 미분류/전체 일괄, 카드별 1건, 새 링크 자동 분류 |
| 유튜브 핵심 요약 | 유튜브 링크의 자막(한국어 수동→자동→영어)을 받아 AI 로 `[핵심] 5줄 + [포인트]`를 만들어 `ai_summary` 에 저장. 자막이 없으면 Gemini 키로 영상 자체 분석 |
| 유튜브 재생목록 연동 | ⋮ 메뉴 → **유튜브 재생목록 연동**. 재생목록 주소(`…?list=PL…`)를 붙여넣으면 RSS 로 새 영상을 받아 보관함에 넣음. 여러 개 등록·재생목록별 이름/태그/카테고리·앱 열 때 자동·백그라운드 1/3/6/12시간·`지금 동기화` |
| 수집 오류 신고 (1.8.3) | 상세 창의 `[오류 신고]` 또는 카드 `⋮` → **수집 오류 신고**. 그 링크의 앱 버전·주소·최종 주소·현재 제목·도메인·썸네일 유무·수집 시각·상태(제목 미수집·껍데기 제목·주소가 제목·도메인만 제목·썸네일 없음·단축 주소 미해결)를 한국어 글로 만들어 `ACTION_SEND` 공유창(`피클로 오류 신고 보내기`)으로 넘긴다. 앱이 직접 보내지 않고, API 키·메모·AI 요약·설정은 넣지 않으며 주소의 `api_key`·`token`·`secret`·`signature` 등 비밀값은 `***` 로 가린다 |
| 정렬 | 최신순 ↔ 오래된순 ↔ **별점 높은 순** (⋮ 메뉴, 마지막 선택을 기억) |
| .txt / .json 가져오기 | 우측 하단 pill FAB 또는 ⋮ 메뉴. 대화 내보내기·일반 링크 목록·LinkDeck JSON 백업을 모두 인식 |
| 공유하기 수신 | 링크 텍스트, 여러 링크가 담긴 텍스트, `.txt`·`.json` 파일(EXTRA_STREAM/clipData, 여러 개)을 받아 임포트. 카카오톡 등이 보내는 포괄 MIME(`*/*`)도 받고, '다른 앱으로 열기'(`ACTION_VIEW`, content://·file://)로도 열림 |
| 제목 채우기 | 카드 `⋮` → 정보 가져오기, ⋮ 메뉴의 **미수집 제목·썸네일 채우기**(1.8.1 부터 40건에서 멈추지 않고 **보관함 전체**를 끝까지 검토: 진행 배너 `전체 검토 중 N / M` + `중단`, 끝나면 `N건 보완 완료 (남은 미수집 M건)`) |
| 내보내기 / 백업 | ⋮ 메뉴 → **내보내기 / 백업**: 대상(전체 / 현재 필터·검색 결과) × 형식 3종 — **JSON 백업**(전 필드, 복원용) · **TXT**(읽기용 목록) · **마크다운**(카테고리별 `[제목](URL)`). 파일 저장(SAF) 또는 다른 앱으로 공유 |
| 복원 | `.json` 백업을 가져오면 태그·AI/유튜브 요약·메모·**별점·깃발**·읽음까지 되살리고 중복 URL 은 건너뜀 |
| 업데이트 | 하루 1회 자동 확인 + 메뉴의 [업데이트 확인]. 새 버전이 있으면 배너 → 다운로드 → 설치 화면 |

색은 Google Discover 를 참고한 고정 팔레트입니다 — 흰 바탕(`#FFFFFF`) · 옅은 면(`#F4F6F9`) · 본문 `#1F1F1F` · 보조 `#5F6368` · 강조 `#1A73E8` · 1dp 헤어라인(`#E8EAED`). 시스템 다크 모드에는 어두운 대응 팔레트를 씁니다. 기기 배경화면 색을 따라가는 동적 색상은 끕니다(화면이 기기마다 달라지지 않게).

## 유튜브 핵심 요약

`data/YouTubeParsing.kt` + `data/YouTubeSummarizer.kt`

1. `youtube.com/watch?v=`, `youtu.be/`, `youtube.com/shorts/`, `/embed/`, `/live/` 주소에서 videoId 추출
2. 영상 페이지 HTML 의 `ytInitialPlayerResponse.captions.playerCaptionsTracklistRenderer.captionTracks` 파싱
   (없으면 `"captionTracks":[…]` 정규식 폴백) → **한국어 수동 → 한국어 자동 → 영어 수동 → 영어 자동 → 아무 수동** 순 선택
3. 자막을 XML 로 먼저 받고, 비면 `fmt=json3` 로 다시 받아 평문으로 변환(엔티티·타임코드·태그 제거)
4. 등록된 AI(Gemini/OpenAI/Claude)에 자막 앞부분(최대 14,000자)을 보내 `[핵심] 1~5` + `[포인트]` 형식으로 요약 → `ai_summary`·`summary_kind='youtube'` 로 영구 저장
5. 자막이 없고 **Gemini 키**가 있으면 `file_data.file_uri` 로 영상 URL 자체를 분석하는 폴백
6. 카드 `⋮` 메뉴와 폴더블 우측 상세 창의 **[▶ 유튜브 요약]** 버튼으로 실행. 진행 중에는 카드에 작은 스피너

## 내보내기 / 백업

`data/BackupFormat.kt` + `data/BackupJson.kt`

| 형식 | 내용 | 저장/공유 |
| --- | --- | --- |
| JSON 백업 (`.json`) | id·URL·제목·날짜·출처·카테고리·태그·AI/유튜브 요약(`aiSummary`, `summaryKind`)·메모·**`rating`(0~5)·`flag`(none/red/blue/white)**·`isFavorite`(호환용)·읽음·최종 주소·설명 | SAF 저장 |
| 텍스트 (`.txt`) | 카테고리별 번호 목록: 제목, URL, 날짜·출처, 요약, 메모, 태그 | SAF 저장 · 공유 |
| 마크다운 (`.md`) | 카테고리별 `- [제목](URL)` + 출처·날짜·**★1~5·깃발**, 요약, `#태그`, 메모 | SAF 저장 · 공유 |

- 대상은 **전체 링크** 또는 **현재 필터/검색 결과** 중에서 고릅니다.
- JSON 은 **API 키·AI 설정·보안 저장소 값을 담지 않습니다** (`SecureKeyStore` 를 읽지 않음).
- 복원: 가져오기에서 `.json` 을 고르거나, 파일 관리자에서 'LinkDeck 으로 열기'/'공유하기'. 중복 URL 은 건너뜁니다.
- 1.6.0 이하 백업(`isFavorite: true`)도 그대로 읽어 **별점 5점**으로 복원합니다.

## .txt 파서

`data/TxtParser.kt` 가 폰 안에서 두 형식을 모두 읽습니다.

1. **대화 내보내기 형식** — `2026년 3월 23일 오후 11:30, 이름 : 내용` 로 시작하는 메시지, 이어지는 여러 줄, `출처: ○○` 표기, 한 메시지에 여러 URL. 날짜 구분선과 파일 머리말은 버립니다.
2. **일반 링크 목록** — URL 이 들어 있는 줄이 한 건. 바로 앞의 제목 줄(최대 3줄)을 함께 묶고, `#` 로 시작하는 머리말은 무시합니다.

공통 규칙

- URL 정규화: 호스트 소문자화, `www.`/`m.` 제거, 트래킹 파라미터(`si`, `utm_*`, `fbclid`, 네이버 `proxyReferer` 등) 제거, 프래그먼트·끝 슬래시 제거
- 같은 URL 은 파일 안에서 한 건으로 합치고, 제목은 비어 있지 않은 값 우선
- 제목은 메시지에서 URL 을 뺀 나머지. `출처:` 뒤는 제목이 아니며, 끝에 붙은 사이트 이름과 반복 구절(`A - B - A - B`)은 정리
- 파일 인코딩은 UTF-8(BOM 포함) 우선, 깨지면 EUC-KR/CP949
- 저장은 URL 기준 중복 스킵. 결과는 "N개 새 링크를 가져왔어요 (중복 M개 제외)" 시트로 알림

## 자동 분류

`data/Classifier.kt`

1. **도메인/경로** — YouTube·GitHub·GeekNews·Reddit·블로그·뉴스·쇼핑·여행·강의 등
2. **제목·설명 키워드** — AI/LLM/에이전트, 개발, 인프라, 보안, 데이터, 주식, 부동산, 여행, 건강, 디자인 등 → 카테고리 보정 + 세부 태그
3. **사용자 규칙** — 키워드가 제목·설명·도메인·주소에 들어 있으면 지정한 카테고리로 덮어씀 (메뉴 → 자동 분류 규칙에서 추가/삭제, 일괄 재분류)

단축 링크(`share.google`, `search.app` 등)는 제목을 가져올 때 최종 주소로 풀리고, 그 **최종 도메인 기준으로 다시 분류**됩니다.

## AI 자동 분류 (내 API 키)

메뉴 → **AI 자동 분류 설정**. 앱에 키가 들어 있지 않고, 사용자가 등록한 키로만 동작합니다.

| 제공자 | 엔드포인트 | 기본 모델 | 인증 |
| --- | --- | --- | --- |
| Google Gemini | `generativelanguage.googleapis.com/v1beta/models/{model}:generateContent` | `gemini-2.5-flash` | `x-goog-api-key` 헤더 |
| OpenAI | `api.openai.com/v1/chat/completions` | `gpt-4o-mini` | `Authorization: Bearer` |
| Claude | `api.anthropic.com/v1/messages` | `claude-3-5-haiku-latest` | `x-api-key` + `anthropic-version: 2023-06-01` |

- 모델명은 프리셋을 고르거나 직접 수정할 수 있습니다.
- **[연결 테스트]** 는 실제로 1건을 분류해 보고 성공/실패와 이유를 보여줍니다.
- 링크는 **20건씩** 묶어 JSON(`category` / `tags` / `summary`)으로 요청합니다. 429(요청 한도)면 `Retry-After` 또는 지수 대기(5·10·20초) 후 최대 4회까지, 5xx는 3·6초 후 재시도합니다. 진행률과 **[중단]** 을 제공합니다.
- 일괄: **[미분류(기타)·제목 있는 링크 AI 일괄 분류]**, **[전체 AI 재분류]**, 카드의 ✨ **[AI 분류]** 1건.
- **새 링크 자동 AI 분류** 토글을 켜면 가져오기·공유 후 제목을 채운 뒤 조용히 분류합니다(기본 꺼짐).
- AI 요약은 `ai_summary` 컬럼에 저장하고 카드에는 요약이 있으면 그것을, 없으면 페이지 설명을 보여줍니다.

### 키 보안

- 키는 **Android Keystore** 의 AES-256 키로 `AES/GCM/NoPadding` 암호화해 앱 전용 `linkdeck_secure_prefs.xml` 에만 저장합니다(IV 는 매번 새로). 화면에는 `••••abcd` 마스킹만 보이고, **[키 삭제]** 로 즉시 지울 수 있습니다.
- `res/xml/backup_rules.xml`·`res/xml/data_extraction_rules.xml` 에서 `linkdeck_secure_prefs.xml` 을 `exclude` — 클라우드 백업·기기 이전으로 나가지 않습니다. `exportJson` 에도 키·AI 설정을 넣지 않습니다.
- Gemini 도 URL 쿼리(`?key=`) 대신 **헤더**로 키를 보내고, 오류/예외 문구는 `AiSecrets.sanitize` 로 키 문자열과 `?key=`·`Bearer` 값을 지웁니다.

## 제목·주소 수집 (1.4.0)

- **진짜 주소만 저장**: `UrlUtils.normalize()` 가 `utm_*`·`pk_*`·`mtm_*`·`si`·`igsh`·`mibextid`·`fbclid`·`gclid`·`ref`·`n_media`·`sxsrf`·`ved` 같은 공유·추적 파라미터를 떼고, `#해시` 를 버리고, `www.`·`m.`(네이버 블로그·유튜브·트위터)를 떼어 같은 글이 같은 주소가 되게 합니다. 글 내용을 바꾸는 `q`·`v`·`list`·`id`·`no`·`page`·`logNo` 등은 그대로 둡니다(모르는 파라미터도 지우지 않습니다).
- **대화 글을 제목으로 쓰지 않음**: 카카오톡 `.txt`(대화 내보내기 형식)에서 가져온 링크는 채팅 본문을 제목으로 저장하지 않고 비워 둡니다. 공유할 때 딸려 오는 대화 본문·사이트 이름(`YouTube`, `네이버 블로그`)도 `sanitizeSharedTitle` 이 걸러 냅니다.
- **제목 덮어쓰기 규칙**: 웹에서 한 번도 받지 않은 링크(`fetched_at = 0`)이거나, 저장된 제목이 껍데기·주소·대화 글이면 웹에서 받은 진짜 제목으로 바꿉니다. 이미 웹에서 받아 둔 제목은 건드리지 않습니다.
- **빠르게**: 유튜브는 `youtube.com/oembed` JSON, X 는 `publish.twitter.com/oembed` 로 제목을 먼저 받고, HTML 은 `</head>` 까지만(최대 192KB) 읽습니다. 타임아웃은 연결 5초·읽기 7초·전체 12초. 제목 없는 링크는 **6개씩 동시에** 받습니다(예전엔 1건마다 350ms 대기).
- **정확하게**: 네이버 블로그 PC 주소는 제목 없는 껍데기라 `m.blog.naver.com` 으로 바꿔 읽고, X 는 문서 제목에서 트윗 본문을 뽑습니다. `Just a moment...`·`Access denied`·`로그인`·`YouTube` 같은 껍데기 제목은 진짜 제목으로 치지 않습니다.
- **DB v5**: 예전에 대화 글·껍데기 이름이 제목으로 들어간 링크는 `fetched_at` 을 되돌려 다음에 앱을 열 때 제목을 다시 받습니다.

## 기존 링크 주소 정리·중복 병합 (1.4.1)

1.4.0 의 주소 규칙은 그때부터 새로 저장한 링크에만 적용됐습니다. 1.4.1 은 **이미 보관함에 있던 링크에도 같은 규칙을 한 번 적용**합니다.

- **DB v6**: 앱을 업데이트해 처음 열 때 `links` 전체를 한 번 훑어 `UrlUtils.normalize()` 결과로 `url`·`resolved_url` 을 다시 쓰고 `domain` 을 다시 계산합니다. 추적 파라미터(`utm_*`·`si`·`igsh`·`fbclid` 등), `www.`·`m.blog.naver.com`, 끝 슬래시, `#해시` 가 이때 정리됩니다. 글 내용을 바꾸는 파라미터는 그대로 둡니다.
- **중복 병합**: 정리하고 나니 두 행 이상이 같은 주소가 되면(`url` UNIQUE 제약 때문에 그냥 덮어쓰면 앱이 죽습니다) 한 행으로 합칩니다. 남길 행은 ★ 즐겨찾기 · 메모 · AI 요약 · 읽음 · 진짜 제목이 붙은 행을 우선하고, 비슷하면 먼저 저장된 행을 남깁니다.
- **합칠 때 잃지 않는 것**: ★·읽음은 하나라도 있으면 유지, 태그는 합집합(대소문자만 다른 태그는 하나), 서로 다른 메모는 빈 줄로 이어 붙임(최대 1000자), AI/유튜브 요약과 그 종류·시각, 카테고리(남길 행이 `기타` 면 분류된 행의 카테고리), 제목·설명·최종 주소 중 쓸 만한 값. 저장 시각(`timestamp`)은 가장 먼저 저장된 시각을 남깁니다.
- **안전하게**: 한 트랜잭션에서 (1) 합쳐질 행 삭제 → (2) 주소가 바뀌는 행을 임시 주소로 비켜 두기 → (3) 최종 값 쓰기 순서로 처리합니다. 계산이 순수 Kotlin(`data/UrlMigration.kt`)이라 폰 없이 JVM 테스트로 같은 순서를 검증했고, 실제 SQLite 에서도 같은 순서로 적용해 UNIQUE 위반이 없음을 확인했습니다. 중간에 실패하면 되돌리고 보관함은 그대로 뜹니다.
- **복원도 같은 규칙**: 예전에 내보낸 JSON 백업에는 꼬리표 붙은 주소가 들어 있어, 복원할 때도 `normalize()` 후 저장해 중복이 다시 생기지 않게 했습니다.

## 화면 개편·썸네일 (1.5.0)

- **초슬림 목록**: 카드 상자를 없애고 1dp 헤어라인으로만 나눕니다. 제목 1줄 + 출처·AI·태그 1줄, 오른쪽 48dp 썸네일(이미지가 있을 때만). 한 화면에 8~9개가 들어갑니다.
- **2열 격자**: Discover 스타일 카드. 86dp 썸네일 또는 옅은 출처 머리띠, 제목 2줄, `★ ✓ ⋮`. 보기 방식은 `SharedPreferences`(`linkdeck-ui/view_mode`)에 저장되어 다음에 열어도 유지됩니다.
- **썸네일**: `MetadataResolver` 가 head 의 `og:image:secure_url` → `og:image` → `twitter:image` → `link[rel=image_src]` 순으로 고르고, 상대 주소는 최종 주소 기준으로 풀며, `data:`·`.svg` 는 버립니다. 유튜브는 oEmbed `thumbnail_url`, 없으면 `img.youtube.com/vi/{id}/hqdefault.jpg`.
- **DB v7**: `links.image_url TEXT NOT NULL DEFAULT ''` + `links.image_tried_at INTEGER NOT NULL DEFAULT 0`. `PRAGMA table_info(links)` 로 컬럼을 확인한 뒤 없는 것만 `ALTER TABLE` 하므로 두 번 실행해도 안전합니다(`data/SchemaUpgrade.kt` 로 JVM 테스트). `image_tried_at` 은 og:image 가 없던 링크를 앱을 열 때마다 다시 묻지 않게 하는 표시입니다.
- **DB v8(1.7.0)**: `links.rating INTEGER NOT NULL DEFAULT 0` + `links.flag TEXT NOT NULL DEFAULT 'none'` 를 더하고, `is_favorite = 1` 인 행을 `rating = 5` 로 옮깁니다(이미 별점이 있는 행은 그대로). `is_favorite` 컬럼은 남겨 두고 별점을 저장할 때 0점 여부로 함께 맞춥니다. 컬럼이 이미 있으면 `ALTER` 는 건너뜁니다.
- **DB v9(1.8.0)**: `links.playlist_id TEXT NOT NULL DEFAULT ''` + `idx_links_playlist` 를 더합니다. 유튜브 탭의 재생목록별 보기가 이 컬럼으로 걸러지고(`playlist_id = ?`), 재생목록 동기화가 이미 저장된 영상을 다시 만나면 비어 있는 `playlist_id` 만 채웁니다. 같은 업그레이드에서 `domain` 이 짧은 주소(`share.google`·`t.co`·`bit.ly`… )인 링크는 `fetched_at = 0` 으로 되돌려 다음 수집에서 진짜 주소로 바꿉니다. JSON 백업(`version 4`)에도 `playlistId` 가 실리며, 예전 백업은 빈 값으로 읽힙니다.
- **DB v10(1.8.2)**: 스키마는 그대로고, `domain` 이 `threads.com`·`threads.net` 이면서 제목이 껍데기(`Threads`)거나 썸네일이 빈 링크의 `fetched_at`·`image_tried_at` 을 0 으로 되돌립니다. 1.8.1 이 저장해 둔 `Threads` 제목이 업데이트 후 첫 실행의 자동 검토에서 본문·글쓴이·썸네일로 바뀝니다.
- **짧은 주소 교체(1.8.0)**: 제목을 수집할 때 리다이렉트가 진짜 목적지로 풀렸으면 `url` 자체를 정리된 목적지로 바꿉니다(`data/UrlCanonical.kt`). `share.google`·`search.app`·`t.co`·`bit.ly`·`tinyurl.com`·`naver.me`·`han.gl`·`vo.la`·`me2.do`·`goo.gl`·`l.instagram.com`·`l.facebook.com` 등이 대상이고, 목적지가 `accounts.google.com`·`nid.naver.com`·`/sorry/`·`/consent` 같은 **로그인·동의·차단 벽**이거나 제목이 “Before you continue”·“Just a moment” 면 원래 주소를 그대로 둡니다. 바꿀 주소가 이미 보관함에 있으면 두 행을 합치고(높은 별점·깃발·읽음 OR·비어 있지 않은 제목/썸네일/요약/메모·태그 합집합·먼저 저장한 시각) 짧은 주소 행을 지웁니다.
- **기존 링크 채우기**: 앱을 열 때마다 이미지가 빈 링크 12개까지 조용히 받아 채웁니다(제목·분류는 건드리지 않음). 한 번 찾아봤는데 없던 링크는 `image_tried_at` 을 남겨 다시 묻지 않습니다. 원할 때는 `⋮ → 정보 다시 가져오기`.
- **필터**: `FilterChip` 테두리를 걷어내고 밑줄 탭 + `필터 N` 알약 + 태그 구름 시트로 바꿨습니다. 카테고리도 도메인처럼 포함/제외할 수 있습니다(`category IN/NOT IN`).

## 유튜브 재생목록 자동 동기화 (1.6.0)

`data/PlaylistRss.kt` (순수 로직) + `data/PlaylistSync.kt` + `data/PlaylistScheduler.kt` + `ui/PlaylistSyncSheet.kt`

유튜브는 **공개·일부공개** 재생목록에 대해 RSS(Atom) 피드를 제공합니다. 로그인도 API 키도 필요 없습니다.

```
https://www.youtube.com/feeds/videos.xml?playlist_id=PL…
```

1. **주소 해석** — `youtube.com/playlist?list=`, `youtube.com/watch?v=…&list=`(모바일·music.youtube 포함), `youtu.be/…?list=`, `list=` 값만 있는 글, `PL…`·`UU…`·`OLAK5uy_…` ID 그대로를 받아 재생목록 ID 를 뽑습니다. `list=` 가 없으면 추가하지 않고 이유를 알려 줍니다.
2. **피드 해석** — `<entry>` 마다 `yt:videoId`, `title`, `author/name`, `published`, `media:thumbnail` 을 읽고, 없으면 `img.youtube.com/vi/{id}/hqdefault.jpg` 로 채웁니다. XML 라이브러리 없이 정규식 + 엔티티 복원으로 처리해 JVM 테스트로 검증합니다.
3. **보관함 저장** — 주소를 `UrlUtils.normalize` 로 정리해 `links` 에 넣습니다(`url` UNIQUE + `CONFLICT_IGNORE` 라 몇 번을 동기화해도 중복이 생기지 않음). 발행 시각은 `published` 를 기기 시간대로 바꿔 `timestamp` 로 저장하고, 썸네일은 `image_url` 에 바로 넣어 다시 받지 않습니다. 재생목록에 지정한 태그·카테고리가 있으면 그것을, 없으면 분류기 판단(`영상`)을 씁니다. 사용자가 붙인 이름은 카드 출처 배지(`source_label`)로 보입니다.
4. **주기 동기화** — 새 라이브러리(WorkManager) 없이 `AlarmManager.setInexactRepeating` + `BroadcastReceiver` 로 1/3/6/12시간마다 한 번씩 읽습니다. 앱을 열 때도 10분에 한 번까지만 자동으로 확인합니다. 재부팅하면 `BOOT_COMPLETED` 로 알람을 다시 잡습니다. 배터리 절약(도즈)·삼성 절전 설정에 따라 몇 분~몇 시간 늦을 수 있어 `지금 동기화` 를 함께 둡니다.
5. **설정 저장** — `SharedPreferences`(`linkdeck-playlists/playlist_sync_v1`)에 JSON 한 덩어리로 보관합니다. DB 스키마를 올리지 않아 마이그레이션 위험이 없고, 안드로이드 자동 백업에도 함께 실립니다.
6. **오류 안내** — 404 는 “비공개이거나 삭제된 재생목록”, 403·429 는 “잠시 요청을 막음”, 연결 실패는 “네트워크 확인”, 피드가 아니면 “공개/일부공개인지 확인” 처럼 구분해 시트와 재생목록 줄에 남깁니다.

## 업데이트

`data/UpdateManager.kt`

- `https://api.github.com/repos/betterflow1027/LinkBrain/releases/latest` 의 `tag_name` 을 현재 버전과 숫자 구간끼리 비교
- 더 높은 버전이고 `.apk` asset 이 있으면 배너 표시 → OkHttp 로 `cacheDir/updates/` 에 다운로드(진행률) → `FileProvider` URI + `ACTION_VIEW` 로 설치 화면
- '알 수 없는 앱 설치' 권한이 없으면 `ACTION_MANAGE_UNKNOWN_APP_SOURCES` 설정으로 안내
- 서명 키가 같아야 기존 설치 위에 업데이트로 올라갑니다. 배포용 APK 는 전용 릴리스 키(`/workspace/android-apps/.keys/linkdeck-release.jks`, 저장소 밖)로 서명합니다. 키 파일과 `keystore.properties` 는 저장소에 커밋하지 않습니다.

## 구조

```
app/src/main/java/com/linkdeck/app/
├── MainActivity.kt              # Compose 진입점, ACTION_SEND/ACTION_VIEW(텍스트/파일) 수신, Custom Tabs
├── LinkDeckApp.kt               # Application (Repository 싱글턴)
├── data/
│   ├── Link.kt                  # 모델, 조회 조건, 도메인 상태
│   ├── LinkDatabase.kt          # SQLiteOpenHelper (links + classify_rules)
│   ├── LinkRepository.kt        # DB 접근, .txt 읽기/임포트, 메타데이터, 검색 기록
│   ├── TxtParser.kt              # 온디바이스 .txt 파서
│   ├── Classifier.kt            # 자동 분류(도메인·키워드·사용자 규칙)
│   ├── AiClassifier.kt          # AI 제공자·프롬프트·요청·응답 파싱·재시도·배치
│   ├── YouTubeParsing.kt        # 유튜브 URL·자막 트랙·XML/JSON3 파싱·요약 프롬프트 (순수 로직, JVM 테스트)
│   ├── YouTubeSummarizer.kt     # 영상 페이지/자막 GET + AI 요약 요청 (자막 없으면 Gemini 영상 분석)
│   ├── PlaylistRss.kt           # 재생목록 주소/ID 해석 + RSS(Atom) 해석 (순수 로직, JVM 테스트)
│   ├── PlaylistSync.kt          # 재생목록 설정 저장(SharedPreferences)·RSS 다운로드·결과 타입
│   ├── PlaylistScheduler.kt     # AlarmManager 반복 예약 + 동기화/부팅 BroadcastReceiver
│   ├── BackupFormat.kt          # JSON 백업·TXT·마크다운 내보내기
│   ├── BackupJson.kt            # JSON 백업 해석(복원), 순수 로직
│   ├── MiniJson.kt              # 의존성 없는 JSON 파서
│   ├── SecureKeyStore.kt        # Android Keystore AES/GCM 로 API 키 암호화 저장
│   ├── SearchQuery.kt           # 검색 연산자 → SQL 변환
│   ├── UrlUtils.kt              # URL 정규화(공유·추적 파라미터 제거)·도메인·출처 분류 (순수 로직, JVM 테스트)
│   ├── UrlMigration.kt          # 기존 링크 주소 정리·중복 병합 계산 (순수 로직, JVM 테스트)
│   ├── MetadataHeuristics.kt    # oEmbed 주소·네이버 모바일 변환·껍데기 제목 판정·fxtwitter 해석·head 잘라 읽기 (순수 로직, JVM 테스트)
│   ├── MetadataResolver.kt      # OkHttp + Jsoup 로 리다이렉트/title/og 파싱, X fxtwitter 대체
│   ├── WebViewResolver.kt       # 오프스크린 WebView 로 share.google·JS 페이지 최종 주소/제목 읽기
│   ├── LinkMarks.kt             # 별점·깃발 규칙, 정렬·필터 계산 (순수 로직, JVM 테스트)
│   ├── PlaylistLibrary.kt       # 유튜브 탭의 재생목록별 조회 조건 (순수 로직, JVM 테스트)
│   ├── UrlCanonical.kt          # 짧은 주소 → 진짜 주소 교체·로그인 벽 판정·행 병합 (순수 로직, JVM 테스트)
│   ├── SearchHistory.kt         # 최근 검색 5개
│   └── UpdateManager.kt         # GitHub 릴리스 확인·다운로드·설치
└── ui/
    ├── LinkViewModel.kt         # 상태(StateFlow), 검색/필터/임포트/업데이트
    ├── LinkDeckScreen.kt        # 컴팩트 상단 바·검색·필터 스트립·목록/2분할, 시트 연결
    ├── LinkSheets.kt            # 도메인·고급필터/별점·깃발/규칙/검색 빌더/내보내기 시트
    ├── LinkDetailPanel.kt       # 폴더블 우측 상세 패널
    ├── LinkMarksUi.kt           # 별점·깃발 표시·선택 팝업·상세 선택 줄
    ├── AiSettingsSheet.kt       # AI 자동 분류 설정 시트·진행률 배너
    ├── PlaylistSyncSheet.kt     # 유튜브 재생목록 연동 시트(목록·추가·주기·지금 동기화)
    ├── LinkCard.kt              # 컴팩트 카드 · ⋮ 메뉴 · 출처 배지 색
    ├── InAppBrowser.kt          # 앱 안 WebView 브라우저(뒤로/앞으로/새로고침/외부 앱으로 열기)
    └── theme/Theme.kt
tests/                     # 순수 로직 JVM 테스트 하네스
docs/build-apk.yml.example       # GitHub Actions 빌드 워크플로 예시
# 서명 키는 저장소 밖: ../.keys/linkdeck-release.jks + ../.keys/keystore.properties
```

Room·KSP·KAPT·Hilt 는 쓰지 않았습니다. 의존성은 AndroidX(Compose, Browser), OkHttp, Jsoup 뿐입니다.

## 별점 · 깃발

`data/LinkMarks.kt` + `ui/LinkMarksUi.kt`

| 값 | 설정 | 보이는 곳 |
| --- | --- | --- |
| 별점 0~5 | 카드의 별 단추 → ★1~5 팝업, 상세/공유 시트의 `★ 1 2 3 4 5` 줄, 별점 탭·필터(`★1+` `★3+` `★4+` `★5`), 검색 `star:3+` `star:5`, 정렬 **별점 높은 순** | `★4` 금색 배지(카드), 큰 별 줄(상세) |
| 깃발 없음·빨강·파랑·하양 | 같은 팝업/상세의 깃발 알약, 깃발 탭·필터, 검색 `flag:red` `flag:none` | 빨강 `#EA4335` · 파랑 `#1A73E8` · 하양은 회색 테두리를 깔아 흰 카드에서도 보임 |

- 같은 별을 한 번 더 누르면 **별점이 지워집니다(0점)**. `★ 없음` 버튼도 있습니다.
- 예전 즐겨찾기(`is_favorite = 1`)는 DB v8 에서 **별점 5점**으로 옮겨지고, JSON 백업의 `isFavorite: true` 도 5점으로 읽습니다.
- 0점·깃발 없음인 링크는 카드에 옅은 별 하나만 남아, 예전 ★ 버튼과 같은 자리를 차지합니다.

## 링크 정보 다시 채우기 (1.7.0)

- **유튜브 썸네일**: 앱을 열 때 주소만으로 `img.youtube.com/vi/{id}/hqdefault.jpg` 를 바로 채웁니다(네트워크 없음).
- **share.google · search.app**: OkHttp 가 403·자바스크립트 리다이렉트로 막히면 화면에 보이지 않는 **WebView** 로 한 번 더 열어 최종 주소·제목·og 값을 읽고, 최종 도메인 기준으로 다시 분류합니다(최대 8초).
- **X(트위터)**: `publish.twitter.com/oembed` 가 빈 본문을 주면 `api.fxtwitter.com/{아이디}/status/{번호}` JSON 으로 트윗 본문·글쓴이·사진/영상 썸네일을 받아 `@아이디: 본문` 으로 저장합니다.
- **Threads(1.8.2)**: `threads.com`·`threads.net` 은 일반 브라우저 UA 에게 `<title>Threads</title>` 와 빈 og 태그만 줍니다(자바스크립트로 그리는 껍데기). Meta 가 링크 미리보기를 만들 때 쓰는 `facebookexternalhit/1.1` UA 로 글 주소를 읽으면 `<title>` 에 글 전체 본문, `og:title` 에 `CHOI (@choi.openai) on Threads`, `og:image` 에 실제 글 이미지가 옵니다. LinkDeck 은 이 값으로 **카드 제목은 첫 문장**, **설명은 `글쓴이 · 본문 전체`**, **썸네일은 og:image** 를 채우고, 주소는 `threads.com/@글쓴이/post/글번호` 로 줄여 `shem` 같은 공유 꼬리표를 뗍니다. `share.google` 링크는 리다이렉트가 threads 로 풀린 뒤 같은 방식으로 한 번 더 읽습니다.
- ⋮ 메뉴 → **미수집 제목·썸네일 채우기**: `fetched_at`·`image_tried_at` 에 남은 실패 기록을 모두 지우고 **보관함 전체**를 다시 확인합니다(1.8.1). 40건 묶음으로 나눠 끝까지 돌고, 10건마다 목록을 새로 고쳐 제목·썸네일이 바로 보입니다. 풀리지 않는 링크는 그 회차에 실패 표시를 남겨 다음 자동 검토에서 빠지고, 이 메뉴를 다시 누를 때만 재시도합니다.

## 빌드

요구 사항: JDK 17, Android SDK(platform 35, build-tools 35.0.0), Gradle 8.7.

```bash
export ANDROID_HOME=$HOME/Android/Sdk
gradle assembleDebug          # → app/build/outputs/apk/debug/app-debug.apk
gradle assembleRelease        # → app/build/outputs/apk/release/app-release.apk (R8 + 리소스 축소)
```

릴리스 서명은 `../.keys/keystore.properties`(`storeFile`·`storePassword`·`keyAlias`·`keyPassword`) 또는 환경변수(`LINKDECK_STORE_FILE`, `LINKDECK_STORE_PASSWORD`, `LINKDECK_KEY_ALIAS`, `LINKDECK_KEY_PASSWORD`)에서 읽습니다. 키 파일이 없으면 서명을 건너뛰고 unsigned APK 를 만듭니다.

현재 버전: `versionName 1.8.3`, `versionCode 14`.

## 테스트

```bash
./tests/run-tests.sh         # URL 정규화·기존 링크 정리/중복 병합·.txt 제목 처리·제목 판정·oEmbed/네이버 변환·유튜브 자막·JSON 백업·og:image 추출·DB v7/v8/v10·별점·깃발·검색 연산자·fxtwitter·재생목록 RSS·전체 검토(후보 고르기·묶음·무한 반복 없음)·Threads(글 주소·shem 제거·크롤러 head 해석)·수집 오류 신고문(항목별 상태·단축 주소·비밀값 가리기)
```

안드로이드에 의존하지 않는 `MiniJson.kt`·`YouTubeParsing.kt`·`PlaylistRss.kt`·`UrlUtils.kt`·`Link.kt`·`LinkMarks.kt`·`SearchQuery.kt`·`MetadataHeuristics.kt`·`TxtParser.kt`·`BackupJson.kt`·`BackupFormat.kt`·`UrlMigration.kt`·`SchemaUpgrade.kt`·`ErrorReport.kt` 와 `tests/Harness.kt` 만
JDK 17 + Kotlin 컴파일러로 컴파일해 검증합니다. 현재 604개 검사가 통과합니다.

## 알려진 한계

- 1.7.0 의 WebView 재시도는 `share.google`·`search.app` 과 자바스크립트 전용 페이지(X·인스타그램 등)에만 쓰입니다. 로그인·앱 열기(`intent://`)로 끝나는 링크는 브라우저에서도 최종 주소를 못 얻어 원래 주소가 남을 수 있습니다(8초 제한). 오프스크린 WebView 한 개를 잠시 만들기 때문에 아주 느린 폰에서는 그동안 메타데이터 수집이 조금 느려질 수 있습니다.
- X 본문 대체는 `api.fxtwitter.com`(공개 서드파티 API)에 의존합니다. 이 서비스가 막히면 oEmbed/HTML 결과만 남습니다. 트윗 본문이 곧 링크 제목이 되므로 긴 글은 280자에서 잘립니다.
- Threads 본문·썸네일은 Threads 가 `facebookexternalhit/1.1`(Meta 의 링크 미리보기 크롤러)에게 주는 og 태그에 의존합니다. Threads 가 이 경로를 막거나 og 태그를 빼면 껍데기 제목(`Threads`)만 남고, 그때는 `⋮ → 미수집 제목·썸네일 채우기` 로 다시 시도합니다. 글 번호 조각(`/video-…`)을 떼고 짧은 주소로 저장하므로 같은 글을 다른 조각으로 공유해도 한 줄로 합쳐집니다.
- 유튜브 썸네일은 `hqdefault.jpg` 고정이라 영상이 아주 오래됐거나 비공개로 바뀌면 회색 기본 이미지가 보일 수 있습니다.
- 수집 오류 신고(1.8.3)는 **공유창까지만** 엽니다. 실제 전송은 고른 앱이 하고, 앱 안에서 자동으로 등록·전송하지는 않습니다. 신고문에는 그 링크의 주소·제목이 들어가므로, 비공개 주소를 신고하면 받는 쪽(피클 등)이 그 주소를 보게 됩니다. `api_key`·`token` 같은 이름의 파라미터 값과 `user:pass@` 계정 정보는 자동으로 가리지만, 이름이 다른 비밀값까지 모두 알아보지는 못합니다.
- 별점·깃발은 링크마다 하나씩만 붙습니다. 깃발을 색깔별로 여러 개 동시에 쓰지는 않습니다.

- 유튜브 재생목록 RSS 는 재생목록마다 **최신 15개 영상까지만** 알려줍니다. 처음 연결하면 최근 15개가 들어오고, 그보다 오래된 영상은 들어오지 않습니다. `공개`·`일부공개` 재생목록만 읽히고 비공개 재생목록은 404 로 실패합니다.
- 재생목록 백그라운드 동기화는 `AlarmManager` 반복 알람이라 안드로이드 도즈·제조사 절전 설정에서 늦어질 수 있습니다(앱을 열 때도 확인하므로 보통은 앱을 열면 바로 반영). 힘을 강제 종료하면 알람이 사라져 다음에 앱을 열 때 다시 잡힙니다.
- 재생목록 설정은 `SharedPreferences` 에 있어 JSON 백업(내보내기)에는 실리지 않습니다. 기기를 바꾸면 재생목록은 다시 등록해야 합니다(들어온 영상 링크는 백업으로 복원됨).
- 링크 제목 수집은 대상 사이트 응답에 의존합니다. 로그인·자바스크립트·봇 차단 페이지는 제목이 비어 있을 수 있습니다(그 경우 `fetched_at` 만 기록해 같은 링크를 반복 요청하지 않습니다).
- 1.0.0 에서는 첫 실행 때 앱에 들어 있던 시드 데이터가 보관함을 채웠습니다. 1.1.0 은 보관함을 비우고 새 스키마로 시작합니다(업그레이드 시 이전 보관함은 초기화됩니다).
- 1.0.0~1.1.0 초기 배포는 디버그 키로 서명했습니다. 1.1.0 릴리스 APK 부터는 전용 릴리스 키로 서명하므로, 디버그 키로 설치한 앱 위에는 덮어쓰기 업데이트가 되지 않습니다(한 번 삭제 후 재설치 필요).
- 1.1.1 은 카카오톡에서 `.txt` 파일을 공유했을 때 LinkDeck 이 공유 목록에 뜨지 않던 문제를 고쳤습니다. `ACTION_SEND`/`SEND_MULTIPLE` 에 `*/*` 필터를, '다른 앱으로 열기'용 `ACTION_VIEW`(content://·file://, `text/*`) 필터를 추가했습니다.
- 1.5.0 은 화면 팔레트를 고정해(동적 색상 끔) 기기 배경화면 색과 무관하게 보입니다. 썸네일은 페이지가 `og:image` 를 주지 않으면 표시되지 않고(빈 상자도 그리지 않음), 이미지 서버가 막으면 옅은 판만 남습니다. 기존 링크의 썸네일은 앱을 열 때마다 12개씩 채워지므로 보관함이 크면 며칠 걸릴 수 있습니다.
- 1.4.1 은 업데이트 후 처음 열 때 기존 링크 주소를 한 번 정리하고, 같은 주소가 된 링크를 합칩니다. 합쳐진 중복 행은 되돌릴 수 없으므로 지우기 전에 보관함을 백업(⋮ → 내보내기 / 백업 → JSON)해 두는 편이 안전합니다. 합칠 때 남길 행은 ★·메모·AI 요약·읽음·진짜 제목이 붙은 행을 우선합니다. 정리 뒤에도 주소가 다른 중복(단축 주소, 서로 다른 도메인)은 자동으로 합치지 않습니다.
- 1.4.0 은 제목·주소 수집을 고쳤습니다. 유튜브·X 는 oEmbed, 네이버 블로그는 모바일 주소로 제목을 받고 HTML 은 `</head>` 까지만 읽으며 6개씩 동시에 받습니다. 그래도 로그인·봇 차단 페이지는 제목이 비어 있을 수 있고, oEmbed 가 막히면 HTML 제목으로 대체합니다. 제목을 한 번 받은 링크는 다시 받지 않으므로, 제목이 잘못 들어간 예전 링크 중 위 DB v5 규칙에 걸리지 않는 것은 그대로 남을 수 있습니다.
- 1.3.0 은 초슬림 컴팩트 UI, 폴더블 2분할 레이아웃, 유튜브 핵심 요약, 내보내기/백업(JSON·TXT·Markdown)과 JSON 복원을 넣었습니다. 유튜브 요약은 자막을 유튜브에서 직접 받아 오므로 영상 공개 상태·자막 유무에 따라 실패할 수 있고, 자막 없는 영상은 Gemini 키가 있어야 영상 자체를 분석합니다. AI 요약은 링크 제목·주소(또는 자막)가 사용자가 고른 제공자에게 전송됩니다.
- 1.2.0 은 내 AI API 키로 하는 자동 분류(카테고리·태그·한 줄 요약)를 넣었습니다. AI 를 쓰면 링크 제목·주소가 사용자가 고른 제공자(Gemini/OpenAI/Claude)에게 HTTPS 로 전송되고, 제공자의 요금·데이터 정책이 적용됩니다. 키가 없으면 기존 온디바이스 분류만 동작합니다. 모델명은 제공자 사정으로 폐기될 수 있어 설정에서 바꿀 수 있습니다.
