<p align="center">
  <img src="docs/assets/readme/hero-wp8-banner.svg" alt="메트로 전화 (MetroDialer) v1.1.0 Windows Phone 8.1 Hero Banner" width="100%" />
</p>

<p align="center">
  <a href="https://dksdlfud.github.io/metro-dialer/">
    <img src="docs/assets/readme/btn-pages.svg" alt="다운로드 및 소개 페이지 열기" width="360" />
  </a>
  &nbsp;
  <a href="https://github.com/dksdlfud/metro-dialer/releases/latest/download/MetroDialer-v1.1.0.apk">
    <img src="docs/assets/readme/btn-apk.svg" alt="MetroDialer v1.1.0 APK 바로 받기" width="360" />
  </a>
</p>

---

# 메트로 전화 (MetroDialer) `v1.1.0`

**Windows Phone 8.1 공식 SDK 디자인**과 **HarmonyOS 풀 UI** 두 가지 스타일을 하나의 **초경량(1.15 MB)** 무료 안드로이드 전화 앱에 담았습니다.

| 항목 | 사양 |
| :--- | :--- |
| **최신 버전** | `v1.1.0` (`versionCode 2`) |
| **APK 크기** | `1.15 MB` (R8 최적화 릴리스 빌드) |
| **최소 지원 버전** | `Android 6.0` (Marshmallow, API 23) 이상 |
| **디자인 스타일** | `Windows Phone 8.1` + `HarmonyOS` 실시간 전환 (다크/라이트 + 20색 액센트) |
| **보안 및 권한** | `INTERNET` 권한 미포함 100% 오프라인 앱, 광고 없음, 추적기 없음 |
| **다운로드 페이지** | https://dksdlfud.github.io/metro-dialer/ |
| **APK 직접 다운로드** | https://github.com/dksdlfud/metro-dialer/releases/latest/download/MetroDialer-v1.1.0.apk |

---

## 2가지 풀 UI 디자인 스타일 (실시간 전환)

앱 내 **테마 설정** 또는 **더보기 메뉴**에서 앱 재시작 없이 **Windows Phone 8.1 ↔ HarmonyOS** UI를 즉시 전환할 수 있습니다.

<p align="center">
  <img src="docs/assets/readme/dual-theme-vector.svg" alt="Windows Phone 8.1 vs HarmonyOS Dual UI Architecture" width="100%" />
</p>

---

## 주요 기능

<p align="center">
  <img src="docs/assets/readme/wp8-features-tiles.svg" alt="Windows Phone 8.1 Live Tile Feature Grid" width="100%" />
</p>

- **Windows Phone 8.1 클래식 엔진**: 공식 3D 방향성 틸트(`TiltEffect.cs`), 턴스타일/깃털 전환, 3D 스위블, 5점 프로그레스 바, 무한 순환 링 피벗(`Pivot_Partial.cpp`), 플릭 제스처 하단 AppBar
- **HarmonyOS 풀 UI 엔진**: 22dp 둥근 카드 레이아웃, 탄성 스프링 모션, 하단 4탭 내비게이션 바, 원형/캡슐 키패드, 에메랄드 그린 통화 FAB, 서비스 위젯 단축카드, 딥 블루 그라데이션 통화 화면
- **한글 초성 / 영문 T9 고속 검색**: 실시간 연락처 매칭, 한국 전화번호 자동 하이픈, 비동기 DTMF 키패드 톤
- **연락처 초성 점프 리스트**: WP8 3D 행별 스위블 캐스케이드 점프 리스트 및 HarmonyOS 우측 빠른 이동 인덱스 레일
- **단축번호 라이브 타일**: 4×2 와이드 + 2×2 미디엄 3D 플립 라이브 타일(부재중 카운트 및 최근 통화 요약 표시)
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

---

## 설치 및 업데이트

1. [MetroDialer-v1.1.0.apk](https://github.com/dksdlfud/metro-dialer/releases/latest/download/MetroDialer-v1.1.0.apk) 파일을 내려받아 설치합니다.
2. 기존 `v1.0.0` 사용자는 앱을 삭제하지 않고 그대로 덮어쓰기 업데이트할 수 있습니다.
3. 앱 실행 후 메뉴에서 **기본 전화 앱 설정**을 켜면 수신/발신 통화 화면까지 동일 스타일로 사용할 수 있습니다.
