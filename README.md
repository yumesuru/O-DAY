# O-DAY

오타쿠를 위한 D-day 앱입니다. 생일, 기념일, 이벤트까지의 남은 날과 지난 날을 카드로 보고, 사진과 글꼴을 골라 나만의 카드로 만들 수 있습니다. 안드로이드 전용이고, 로그인 없이 모든 데이터를 기기 안에만 저장합니다.

## 설치
[Releases](https://github.com/yumesuru/O-DAY/releases)에서 최신 `O-DAY-x.y.z.apk`를 받아 설치합니다. 처음에는 '출처를 알 수 없는 앱 설치' 허용이 필요합니다. 스토어에는 올리지 않으므로 Play Protect가 확인되지 않은 앱이라고 안내할 수 있습니다. 앱 안의 '버전' 화면에서 새 버전을 확인하고 업데이트할 수 있습니다.

## 만든 방법
Kotlin, Jetpack Compose. 최소 안드로이드 8.0(API 26), 대상 API 35.

    gradle :app:testDebugUnitTest     # 시험
    gradle :app:assembleDebug         # 시험용 APK
    gradle :app:assembleRelease       # 정식 APK

JDK 17 이상과 안드로이드 SDK(`ANDROID_HOME` 또는 `local.properties`의 `sdk.dir`)가 필요합니다. `gradlew`를 써도 됩니다.

### 정식 서명
정식 키는 저장소에 두지 않습니다. 프로젝트 맨 위에 `keystore.properties`(깃에서 제외됨)를 만들면 그 키로 서명됩니다. 파일이 없으면 서명 없는 APK만 나옵니다.

    storeFile=/경로/oday-release.jks
    storePassword=...
    keyAlias=...
    keyPassword=...

## 릴리스와 앱 안 업데이트
앱은 이 저장소의 GitHub 릴리스를 확인합니다. 초안과 사전 릴리스(pre-release)는 무시하고, 가장 높은 태그(`v1.0.0` 형식)가 설치된 버전보다 높으면 업데이트를 안내합니다. 내려받는 파일은 릴리스에 첨부된 첫 `.apk`이고, 릴리스 본문의 줄이 업데이트 내역으로 보입니다. 같은 서명 키로 만든 APK만 기존 앱 위에 업데이트로 설치됩니다. 시험용 릴리스는 사전 릴리스로 올리세요.

## 라이선스
소스 코드는 [MIT 라이선스](LICENSE)입니다. 가져다 써도 됩니다. 앱에 들어 있는 글꼴 등은 MIT가 아니라 각자의 라이선스를 따르며, 목록과 전문은 [NOTICE.md](NOTICE.md)와 `app/src/main/assets/licenses.txt`에 있습니다. 글꼴 파일은 `app/src/main/assets/fonts/`에 있습니다.

## 문의
yumesuru@gmail.com
