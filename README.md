# 오늘의 영양제 (Daily Pill)

하루 한 번 영양제 복용 여부를 놓치지 않도록 만든 **멀티 디바이스 동기화 트래커**예요.  
**Google Sheets + Apps Script**를 무료 백엔드로 두고, **네이티브 안드로이드 위젯(APK)**과 **단독 웹앱(PWA)** 두 가지로 쓸 수 있어요.

---

## 구성

- **안드로이드 네이티브 위젯 (`android/`)**
  - 홈 화면 `2×2` 반투명 다크/라이트 글래스 위젯
  - 톡 누르면 브라우저 없이 **즉시 복용 완료 + 시간 표시 + Google Sheets 실시간 저장**
  - **빠른 두 번 터치로 되돌리기** (실수 방지: 1탭 시 안내 표시, 1.5초 이내 재탭 시 취소)
  - 매일 자정(`00:00`, `Asia/Seoul`) 자동 초기화
  - 미니멀 3D 프로스트 화이트 × 에메랄드 캡슐 / 체크 오브 아이콘
  - 앱 최초 실행 시 **토큰 + API 주소** 입력 → `SharedPreferences` 저장
- **단독 웹앱 / PWA (루트)**
  - `index.html`, `manifest.json`, `sw.js`, `icon.svg`
  - GitHub Pages 주소: `https://coolrame.github.io/daily-pill/?t=<내_토큰>`
  - 상단 Google Apps Script 경고 배너 없이 PC·아이폰·태블릿에서 실시간 동기화
- **백엔드 (`Google Sheets + Apps Script`)**
  - `action=status | take | undo | toggle` JSON API 제공
  - 토큰 검증(`?t=...`)으로 외부 무단 호출 차단

---

## 설치 & 사용

### 1. 안드로이드 위젯 앱 (APK)
1. [daily-pill-widget-1.4-debug.apk 바로 내려받기](https://raw.githubusercontent.com/coolrame/daily-pill/main/release/daily-pill-widget-1.4-debug.apk) *(저장소 `release/` 폴더에 보관)*
2. 폰에서 설치 (*직접 빌드한 앱이므로 최초 1회 '출처를 알 수 없는 앱 허용' 필요*)
3. 앱 실행 후 **토큰** 입력 → **저장** (API 주소는 기본값 유지 또는 본인 주소 입력)
4. 홈 화면 빈 곳 길게 누르기 → **위젯 → 오늘의 영양제 (2×2)** 배치

### 2. PC·태블릿·아이폰 (PWA)
- 브라우저에서 `https://coolrame.github.io/daily-pill/?t=<내_토큰>` 열기
- 첫 접속 시 토큰이 기기 `localStorage`에 저장되어 이후부터는 바로 동기화돼요.

---

## 공유 & 토큰 동작 방식

다른 사람과 APK를 공유할 때 **토큰을 어떻게 넣느냐**에 따라 동작이 달라져요.

- **같은 토큰을 넣으면**: 드라이브나 다른 문서를 볼 수 있다는 뜻은 아니고, **영양제 체크 기록(오늘 먹음·시간) 시트 1장만 같이 묶인다는 뜻**이에요.
  - 상대방이 자기 폰에서 **먹음** 누르면 → 내 위젯도 같이 **완료**로 바뀌어요.
  - 상대방이 **취소** 누르면 → 내 기록도 같이 지워져요.
  - (가족·커플이 "우리 같이 먹었는지 보자" 할 때 적합해요.)
- **각자 따로 체크하려면**: 아무 토큰이나 치면 `Unauthorized` 오류로 막혀요.
  - 본인 Google Sheets에 `Code.gs`를 복사해서 **새 웹앱 URL + 원하는 `TOKEN`**을 만든 뒤,
  - 앱 안 **연결 설정**에 본인 URL과 토큰을 입력하면 완전히 분리되어 각자 쓸 수 있어요.
  - (원하면 `토큰 = 이름` 매핑으로 시트 1개 안에서 탭만 자동 분리하도록 확장할 수 있어요.)

---

## 보안 안내

- 이 공개 저장소에는 **개인 비밀 토큰이 포함되어 있지 않습니다.**
- 토큰은 각 기기 내부(`SharedPreferences` / `localStorage`)에만 저장됩니다.
