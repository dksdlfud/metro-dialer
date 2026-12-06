# GitHub Pages & APK 배포 5분 가이드

## 1. `docs/config.js` 본인 정보 입력
`docs/config.js`를 열어 `YOUR_GITHUB_ID` 부분을 본인 GitHub 아이디로 변경하세요.

## 2. GitHub 저장소 생성 및 푸시
GitHub에서 `metro-dialer` 공개(Public) 저장소를 만든 뒤 프로젝트 폴더에서 실행:
```bash
git init
git add .
git commit -m "Release MetroDialer v1.0.0 and GitHub Pages site"
git branch -M main
git remote add origin https://github.com/YOUR_GITHUB_ID/metro-dialer.git
git push -u origin main
```
> `.gitignore`에 `keystore/`와 `keystore.properties`가 이미 제외되어 있으므로 서명 키는 GitHub에 올라가지 않습니다.

## 3. GitHub Releases에 APK 올리기
1. GitHub 저장소 우측 **Releases** → **Create a new release**
2. Tag: `v1.0.0`, Title: `MetroDialer v1.0.0`
3. `app/build/outputs/apk/release/app-release.apk` 파일 이름을 **`MetroDialer-v1.0.0.apk`** 로 바꿔서 첨부 후 **Publish release**

## 4. GitHub Pages 켜기
1. GitHub 저장소 **Settings** → 좌측 **Pages**
2. Source: **Deploy from a branch**
3. Branch: **`main`**, Folder: **`/docs`** → **Save**
4. 1~2분 후 `https://YOUR_GITHUB_ID.github.io/metro-dialer/` 접속 확인

## 5. 네이버 카페 홍보
`docs/NAVER_CAFE_POST.md` 템플릿을 복사해 `docs/assets/screenshots/`의 스크린샷과 함께 게시하세요.
