# 메트로 전화 (MetroDialer)

Windows Phone 8.1 공식 SDK 디자인과 3D 물리 애니메이션을 구현한 초경량(1.14 MB) 무료 안드로이드 전화 다이얼러 앱입니다.

- **다운로드 & 소개 페이지**: https://dksdlfud.github.io/metro-dialer/
- **최신 APK 직접 다운로드**: https://github.com/dksdlfud/metro-dialer/releases/latest/download/MetroDialer-v1.0.0.apk
- **최소 지원 버전**: Android 6.0 (API 23) 이상
- **보안**: `INTERNET` 권한 미포함 100% 오프라인 앱 · 광고 없음 · 추적 없음

## 주요 기능
- WP8 공식 3D 방향성 틸트(`TiltEffect.cs`), 턴스타일/깃털 전환, 스위블, 5점 프로그레스 바
- 무한 순환 링 피벗(`Pivot_Partial.cpp`) 및 플릭 제스처 하단 AppBar
- 한글 초성/영문 T9 실시간 검색 & DTMF 톤
- 연락처 초성 점프 리스트 (3D 행별 캐스케이드)
- 와이드/미디엄 3D 플립 단축번호 라이브 타일
- 공식 20종 액센트 컬러 & 다크/라이트 테마
- Android `InCallService` 기본 전화 앱 연동, 근접 센서 화면 끄기, 통화 중 상태바 알림
