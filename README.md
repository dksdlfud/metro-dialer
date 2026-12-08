<p align="center">
  <img src="docs/assets/readme/hero-wp8-banner.svg" alt="메트로 전화 (MetroDialer) v2.0.0 Windows Phone 8.1 Hero Banner" width="100%" />
</p>

<p align="center">
  <a href="https://dksdlfud.github.io/metro-dialer/">
    <img src="docs/assets/readme/btn-pages.svg" alt="다운로드 및 소개 페이지 열기" width="360" />
  </a>
  &nbsp;
  <a href="https://github.com/dksdlfud/metro-dialer/releases/latest/download/MetroDialer-v2.0.0.apk">
    <img src="docs/assets/readme/btn-apk.svg" alt="MetroDialer v2.0.0 APK 바로 받기" width="360" />
  </a>
</p>

---

# 메트로 전화 (MetroDialer) `v2.0.0`

**Windows Phone 8.1 자체 피플 허브(라이브 타일 연락처 CRUD)**, **안드로이드 홈 화면 각진 0dp 3종 WP8 라이브 타일 위젯**, **MetroCore Turbo v2 (185Hz + ADPF + 오프스레드 GPU 프리업로드)**, **무고지 통화 녹음**, 그리고 **폴더블 2단 분할 UI**를 안드로이드 네이티브(Kotlin + Jetpack Compose)로 구현한 초경량 무료 전화 다이얼러 앱입니다.

| 항목 | 사양 |
| :--- | :--- |
| **최신 버전** | `v2.0.0` (`versionCode 17`) |
| **APK 크기** | `1.24 MB` (R8 5-패스 최적화 릴리스 빌드) |
| **최소 지원 버전** | `Android 6.0` (Marshmallow, API 23) 이상 |
| **자체 연락처** | **WP8.1 피플 허브** — 3×2 라이브 타일 모자이크 · 상세 카드 · 네이티브 `ContactsContract` 추가/수정/삭제/즐겨찾기 |
| **홈 화면 위젯** | 완전 직각 `0dp` **WP8 피플(3×3 모자이크)** · **WP8 전화** · **WP8 단축번호** 라이브 타일 3종 (전면↔후면 자동 플립) |
| **화면 지원** | 일반 폰 1단 피벗 + 와이드 폴더블(4:3) / 일반 폴더블(1:1) / 가로 모드 **2단 분할** |
| **테마** | 공식 WP8 20종 액센트 컬러 + 다크 / 라이트 모드 (홈 위젯 3종 실시간 동기화) |
| **보안 및 권한** | 업데이트 확인 시에만 GitHub 통신, 광고 없음, 추적기 없음 |
| **다운로드 페이지** | https://dksdlfud.github.io/metro-dialer/ |
| **APK 직접 다운로드** | https://github.com/dksdlfud/metro-dialer/releases/latest/download/MetroDialer-v2.0.0.apk |

---

## 주요 기능

<p align="center">
  <img src="docs/assets/readme/wp8-features-tiles.svg" alt="Windows Phone 8.1 Live Tile Feature Grid" width="100%" />
</p>

- **자체 연락처 — WP8.1 피플 허브 (NEW v2.0.0)**: 외부 연락처 앱 없이 안드로이드 `ContactsContract`를 직접 읽고 쓰는 네이티브 CRUD 내장. `연락처` 탭 상단 3×2 각진 `0dp` 라이브 타일 모자이크(3D X축 자동 플립) + `+ 새 연락처` 타일, 2×2 액션 타일·통화 기록·2단계 삭제를 갖춘 **피플 상세 카드**, `MetroTextBox`·`MetroRadioButton`·돌출형 `MetroToggleSwitch` 기반 **자체 연락처 편집기** 제공
- **각진 0dp 홈 화면 WP8 라이브 타일 위젯 3종 (UPGRADED v2.0.0)**: Android 12+ 런처의 자동 라운드 클리핑을 차단하고 정사각 크롭 비트맵으로 완전 직각 `0dp` 모서리를 강제. 3×3 연락처 모자이크가 5.8초마다 자동 플립되는 **`WP8 피플 타일`** 신규 추가 + **`WP8 전화 타일`** + **`WP8 단축번호 타일`** (원터치 홈 고정 & 액센트 컬러 실시간 동기화)
- **직관적 4탭 피벗 설정 허브 & 무고지 통화 녹음 (v1.7.1)**: `통화 / 녹음 / 차단 / 테마` 4개 WP8 피벗 탭 통합 설정, 안내 멘트 없는 수동/자동(모든 통화/미등록 번호) 통화 녹음, 기종별 오디오 소스 자동 탐색·수동 선택, 실시간 적응형 음량 증폭(AGC) + M4A(AAC) 저장, 접근성 동시 녹음 도우미, WP8 자체 녹음 보관함(재생·공유·삭제)
- **연락처 실제 사진 연동 & 3D 사진 플립 라이브 타일**: 외부 라이브러리 없는 자체 `LruCache` 비동기 사진 디코더로 연락처 프로필 사진을 0dp 정사각형 타일로 표시하며, 단축번호 라이브 타일이 앞면 연락처 사진 ↔ 뒷면 최근 통화 요약으로 3D 플립됩니다
- **WP8.1 위로 밀어서 받기 & 거절 빠른 문자 답장**: 주머니 오터치를 방지하는 위로 밀기 수신 커튼과 "회의 중입니다", "운전 중이라 곧 연락드리겠습니다" 등 빠른 문자 거절 프리셋을 지원합니다
- **시스템 번호 차단 목록 & 통화 편의 설정**: Android `BlockedNumberContract` 기반 OS 스팸 차단/관리, 통화 연결·종료 시 짧은 진동, 키패드 DTMF 소리·진동 개별 설정, 최근 통화 연속 묶기(`김민수 (3)`)·복사·개별 삭제 지원
- **MetroCore 185Hz 자체 고속 엔진**: 60~185Hz 네이티브 해상도 디스플레이 자동 잠금 해제(`MetroRefreshEngine`), 전체 9종 WP8 물리 곡선 1024-LUT 베이킹(CubicBezier 대비 4.8배 가속), 무할당 피벗/3D 틸트, 분리형 Radix-10 T9 역색인(검색 최대 43.3배 가속), 정수 그레고리력 시간 포맷(18.0배 가속)
- **인앱 자동 업데이트**: 설정 메뉴에서 원터치로 최신 릴리스 확인, APK 자동 다운로드 및 설치 지원
- **폴더블 2단 분할 UI**: 갤럭시 폴드8 / 샤오미 18 폴드 등 와이드 폴더블(4:3, `40:60`), 일반 폴더블(1:1, `46:54`), 가로 모드(`36:64`) 자동 분할 및 접기/펼치기 연속성 유지 (통화 중 화면도 2단 분할 지원)
- **WP8 공식 3D 물리 모션**: 방향성 3D 틸트(`TiltEffect.cs`), 턴스타일/깃털 전환(`TurnstileFeatherEffect.cs`), 3D 스위블, 5점 프로그레스 바
- **무한 순환 링 피벗 & 하단 AppBar**: `Pivot_Partial.cpp` 기반 1:1 헤더 트래킹 피벗과 플릭 제스처 확장형 하단 AppBar
- **한글 초성 / 영문 T9 고속 검색**: 실시간 연락처 매칭, 한국 전화번호 자동 하이픈, 비동기 DTMF 키패드 톤
- **연락처 초성 점프 리스트**: 전체 화면 4열 3D 행별 스위블 캐스케이드 점프 리스트
- **공식 20종 액센트 & 다크/라이트 테마**: WP8.1 설정과 동일한 20색 액센트 타일 및 다크/라이트 배경 전환
- **기본 전화 앱 완벽 연동**: Android `InCallService` 수신/발신/통화 중 화면, 근접 센서 화면 끄기, 통화 중 상태바 알림

---

## 실제 구동 스크린샷

<p align="center">
  <img src="docs/assets/screenshots/keypad.png" alt="키패드 화면" width="15.5%" />
  <img src="docs/assets/screenshots/recents.png" alt="최근 통화 화면" width="15.5%" />
  <img src="docs/assets/screenshots/contacts.png" alt="연락처 화면" width="15.5%" />
  <img src="docs/assets/screenshots/speed_dial.png" alt="단축번호 라이브 타일" width="15.5%" />
  <img src="docs/assets/screenshots/theme.png" alt="20색 테마 설정" width="15.5%" />
  <img src="docs/assets/screenshots/light.png" alt="라이트 모드" width="15.5%" />
</p>

<p align="center">
  <img src="docs/assets/screenshots/foldable_wide.png" alt="와이드 폴더블 4:3 2단 분할 화면" width="72%" />
</p>

---

## 설치 및 업데이트

1. [MetroDialer-v2.0.0.apk](https://github.com/dksdlfud/metro-dialer/releases/latest/download/MetroDialer-v2.0.0.apk) 파일을 내려받아 설치합니다.
2. 기존 버전 사용자는 앱을 삭제하지 않고 그대로 덮어쓰기 업데이트할 수 있습니다.
3. 앱 실행 후 하단 AppBar 메뉴에서 **기본 전화 앱 설정**을 켜면 수신/발신 통화 화면까지 WP8 스타일로 사용할 수 있습니다.
