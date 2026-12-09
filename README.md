# LinkDeck

흩어진 링크를 한곳에 모으는 안드로이드 앱입니다. **빈 보관함에서 시작**해, `.txt` 파일을 가져오거나 다른 앱에서 '공유하기'로 보낸 링크를 차곡차곡 쌓고, 자동 분류·도메인 필터·검색 연산자로 다시 찾아 씁니다. 저장소 이름은 LinkBrain 입니다.

- 앱 안에 미리 들어 있는 데이터는 없습니다. 처음 열면 0건이고, 가져온 것만 남습니다.
- 가져오기·공유·분류·검색은 기본적으로 폰 안에서 처리합니다. 링크 목록은 어디로도 보내지 않습니다. 단, 제목 수집용 HTTP 요청과 **사용자가 직접 켜고 키를 등록한 AI 자동 분류**는 해당 사이트/제공자와 통신합니다.
- 앱 안에서 새 버전을 확인하고 내려받아 바로 설치할 수 있습니다.

## 화면과 기능

| 기능 | 설명 |
| --- | --- |
| 요약 바 | 전체 / 안 읽음 / 즐겨찾기 수. 누르면 그 조건으로 필터 |
| 검색 | 제목·URL·도메인·출처·태그·메모·설명 실시간 검색(220ms 디바운스) + 아래 연산자 |
| 검색 연산자 | `site:` `-site:` `cat:` `-cat:` `is:unread` `is:read` `is:star` `-is:star` `"정확한 문구"` `OR` `-단어` |
| 빠른 입력 바 | 검색창에 포커스하면 나타나는 연산자 칩. `site:`/`cat:` 은 보유 도메인·카테고리 목록이 바로 떠서 한 번에 완성 |
| 검색 빌더 | 검색창 옆 🎛️ 아이콘. 키보드 없이 도메인·카테고리·상태·OR/제외어를 탭으로 고르고 [적용] |
| 최근 검색 | 마지막 5개를 저장해 포커스 시 원탭으로 다시 불러오기 |
| 필터 칩 | 전체·즐겨찾기·안 읽음 + 출처 + 카테고리 |
| 도메인 필터 | 상위 도메인 칩을 탭할 때마다 기본 → `+ 포함`(초록) → `- 제외`(빨강) → 해제. **[도메인 전체]** 시트에서 모든 도메인을 링크 수와 함께 한눈에 토글 |
| 자동 분류 | 도메인/경로 규칙 + 제목·설명 키워드로 카테고리와 세부 태그를 정하고, 사용자 규칙이 있으면 그것으로 덮어씀 |
| AI 자동 분류 | 내 Gemini/OpenAI/Claude API 키를 등록하면 링크 20건씩 묶어 카테고리·태그 2~3개·한 줄 요약을 받아 반영. 미분류/전체 일괄, 카드별 1건, 새 링크 자동 분류 |
| 정렬 | 최신순 ↔ 오래된순 |
| 카드 | 출처 배지, 날짜, 제목, URL, AI 요약(있으면) 또는 페이지 설명, 태그, 즐겨찾기·읽음·메모·AI 분류 |
| .txt 가져오기 | 상단 📂 또는 메뉴. 대화 내보내기 형식과 일반 링크 목록을 모두 파싱 |
| 공유하기 수신 | 링크 텍스트, 여러 링크가 담긴 텍스트, `.txt` 파일(EXTRA_STREAM/clipData, 여러 개)을 받아 임포트. 카카오톡 등이 보내는 포괄 MIME(`*/*`)도 받고, '다른 앱으로 열기'(`ACTION_VIEW`, content://·file://)로도 열림 |
| 제목 채우기 | 카드의 **정보 가져오기**, 상단 ✨(30~40개씩, 앱이 열려 있는 동안) |
| 재분류 | 설정 시트의 **[기존 링크 일괄 재분류]** |
| 내보내기 | 전체 보관함을 JSON 으로 저장 (SAF) |
| 업데이트 | 하루 1회 자동 확인 + 메뉴의 [업데이트 확인]. 새 버전이 있으면 배너 → 다운로드 → 설치 화면 |

라이트/다크는 시스템 설정을 따르고, 안드로이드 12 이상에서는 동적 색상을 씁니다.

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
│   ├── SecureKeyStore.kt        # Android Keystore AES/GCM 로 API 키 암호화 저장
│   ├── SearchQuery.kt           # 검색 연산자 → SQL 변환
│   ├── UrlUtils.kt              # URL 정규화·도메인·출처 분류
│   ├── MetadataResolver.kt      # OkHttp + Jsoup 로 리다이렉트/title/og 파싱
│   ├── SearchHistory.kt         # 최근 검색 5개
│   └── UpdateManager.kt         # GitHub 릴리스 확인·다운로드·설치
└── ui/
    ├── LinkViewModel.kt         # 상태(StateFlow), 검색/필터/임포트/업데이트
    ├── LinkDeckScreen.kt        # 목록, 검색·빠른칩·빌더, 도메인/규칙 시트
    ├── AiSettingsSheet.kt       # AI 자동 분류 설정 시트·진행률 배너
    ├── LinkCard.kt              # Material 3 카드와 출처 배지 색
    └── theme/Theme.kt
docs/build-apk.yml.example       # GitHub Actions 빌드 워크플로 예시
# 서명 키는 저장소 밖: ../.keys/linkdeck-release.jks + ../.keys/keystore.properties
```

Room·KSP·KAPT·Hilt 는 쓰지 않았습니다. 의존성은 AndroidX(Compose, Browser), OkHttp, Jsoup 뿐입니다.

## 빌드

요구 사항: JDK 17, Android SDK(platform 35, build-tools 35.0.0), Gradle 8.7.

```bash
export ANDROID_HOME=$HOME/Android/Sdk
gradle assembleDebug          # → app/build/outputs/apk/debug/app-debug.apk
gradle assembleRelease        # → app/build/outputs/apk/release/app-release.apk (R8 + 리소스 축소)
```

릴리스 서명은 `../.keys/keystore.properties`(`storeFile`·`storePassword`·`keyAlias`·`keyPassword`) 또는 환경변수(`LINKDECK_STORE_FILE`, `LINKDECK_STORE_PASSWORD`, `LINKDECK_KEY_ALIAS`, `LINKDECK_KEY_PASSWORD`)에서 읽습니다. 키 파일이 없으면 서명을 건너뛰고 unsigned APK 를 만듭니다.

현재 버전: `versionName 1.2.0`, `versionCode 4`.

## 알려진 한계

- 링크 제목 수집은 대상 사이트 응답에 의존합니다. 로그인·자바스크립트·봇 차단 페이지는 제목이 비어 있을 수 있습니다(그 경우 `fetched_at` 만 기록해 같은 링크를 반복 요청하지 않습니다).
- 1.0.0 에서는 첫 실행 때 앱에 들어 있던 시드 데이터가 보관함을 채웠습니다. 1.1.0 은 보관함을 비우고 새 스키마로 시작합니다(업그레이드 시 이전 보관함은 초기화됩니다).
- 1.0.0~1.1.0 초기 배포는 디버그 키로 서명했습니다. 1.1.0 릴리스 APK 부터는 전용 릴리스 키로 서명하므로, 디버그 키로 설치한 앱 위에는 덮어쓰기 업데이트가 되지 않습니다(한 번 삭제 후 재설치 필요).
- 1.1.1 은 카카오톡에서 `.txt` 파일을 공유했을 때 LinkDeck 이 공유 목록에 뜨지 않던 문제를 고쳤습니다. `ACTION_SEND`/`SEND_MULTIPLE` 에 `*/*` 필터를, '다른 앱으로 열기'용 `ACTION_VIEW`(content://·file://, `text/*`) 필터를 추가했습니다.
- 1.2.0 은 내 AI API 키로 하는 자동 분류(카테고리·태그·한 줄 요약)를 넣었습니다. AI 를 쓰면 링크 제목·주소가 사용자가 고른 제공자(Gemini/OpenAI/Claude)에게 HTTPS 로 전송되고, 제공자의 요금·데이터 정책이 적용됩니다. 키가 없으면 기존 온디바이스 분류만 동작합니다. 모델명은 제공자 사정으로 폐기될 수 있어 설정에서 바꿀 수 있습니다.
