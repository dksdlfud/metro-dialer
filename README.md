<p align="center">
  <img src="docs/assets/readme/hero-wp8-banner.svg" alt="메트로 전화 (MetroDialer) v1.1.2 Windows Phone 8.1 Hero Banner" width="100%" />
</p>

<p align="center">
  <a href="https://dksdlfud.github.io/metro-dialer/">
    <img src="docs/assets/readme/btn-pages.svg" alt="다운로드 및 소개 페이지 열기" width="360" />
  </a>
  &nbsp;
  <a href="https://github.com/dksdlfud/metro-dialer/releases/latest/download/MetroDialer-v1.4.0.apk">
    <img src="docs/assets/readme/btn-apk.svg" alt="MetroDialer v1.4.0 APK 바로 받기" width="360" />
  </a>
</p>

---

# 메트로 전화 (MetroDialer) `v1.4.0`

**Windows Phone 8.1 공식 SDK 디자인**과 **3D 물리 애니메이션**, 그리고 **폴더블 2단 분할 UI**를 안드로이드 네이티브(Kotlin + Jetpack Compose)로 구현한 초경량 무료 전화 다이얼러 앱입니다.

| 항목 | 사양 |
| :--- | :--- |
| **최신 버전** | `v1.4.0` (`versionCode 8`) |
| **APK 크기** | `1.13 MB` (R8 최적화 릴리스 빌드) |
| **최소 지원 버전** | `Android 6.0` (Marshmallow, API 23) 이상 |
| **화면 지원** | 일반 폰 1단 피벗 + 와이드 폴더블(4:3) / 일반 폴더블(1:1) / 가로 모드 **2단 분할** |
| **테마** | 공식 WP8 20종 액센트 컬러 + 다크 / 라이트 모드 |
| **보안 및 권한** | 업데이트 확인 시에만 GitHub 통신, 광고 없음, 추적기 없음 |
| **다운로드 페이지** | https://dksdlfud.github.io/metro-dialer/ |
| **APK 직접 다운로드** | https://github.com/dksdlfud/metro-dialer/releases/latest/download/MetroDialer-v1.4.0.apk |

---

## 주요 기능

<p align="center">
  <img src="docs/assets/readme/wp8-features-tiles.svg" alt="Windows Phone 8.1 Live Tile Feature Grid" width="100%" />
</p>

- **MetroCore 자체 고속 엔진**: 분리형 Radix-10 T9 역색인(검색 최대 27.7배 가속), 정수 그레고리력 시간 포맷(12.8배 가속), 120Hz 리컴포지션 제로 GPU 모션 렌더링
- **인앱 자동 업데이트**: 설정 메뉴에서 원터치로 최신 릴리스 확인, APK 자동 다운로드 및 설치 지원
- **폴더블 2단 분할 UI**: 갤럭시 폴드8 / 샤오미 18 폴드 등 와이드 폴더블(4:3, `40:60`), 일반 폴더블(1:1, `46:54`), 가로 모드(`36:64`) 자동 분할 및 접기/펼치기 연속성 유지 (통화 중 화면도 2단 분할 지원)
- **WP8 공식 3D 물리 모션**: 방향성 3D 틸트(`TiltEffect.cs`), 턴스타일/깃털 전환(`TurnstileFeatherEffect.cs`), 3D 스위블, 5점 프로그레스 바
- **무한 순환 링 피벗 & 하단 AppBar**: `Pivot_Partial.cpp` 기반 1:1 헤더 트래킹 피벗과 플릭 제스처 확장형 하단 AppBar
- **한글 초성 / 영문 T9 고속 검색**: 실시간 연락처 매칭, 한국 전화번호 자동 하이픈, 비동기 DTMF 키패드 톤
- **연락처 초성 점프 리스트**: 전체 화면 4열 3D 행별 스위블 캐스케이드 점프 리스트
- **3D 플립 단축번호 라이브 타일**: 4×2 와이드 + 2×2 미디엄 3D 플립 타일(부재중 카운트 및 최근 통화 요약 표시)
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

1. [MetroDialer-v1.4.0.apk](https://github.com/dksdlfud/metro-dialer/releases/latest/download/MetroDialer-v1.4.0.apk) 파일을 내려받아 설치합니다.
2. 기존 버전 사용자는 앱을 삭제하지 않고 그대로 덮어쓰기 업데이트할 수 있습니다.
3. 앱 실행 후 하단 AppBar 메뉴에서 **기본 전화 앱 설정**을 켜면 수신/발신 통화 화면까지 WP8 스타일로 사용할 수 있습니다.
