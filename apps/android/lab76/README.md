# Android 시험 앱 0.7.8-lab76-guide

[최종 제출 안내](../../../docs/capstone/README.md)

최종 보고서 51쪽에서 검증한 시험 앱의 Android 소스다. 앱 ID는 `org.visionmachine.agriclinic.lab076`이고 기본 모드는 기기 안에서 사진을 분석한다. 토마토 잎·열매는 부위를 직접 확인한 뒤 다시 분석할 수 있다.

## Windows에서 빌드

JDK 17과 Android SDK 36을 준비하고 `JAVA_HOME`과 `ANDROID_HOME`을 설정한다. 이 폴더에서 아래 명령을 실행한다.

```powershell
python .\restore_assets.py "경로\비전머신_lab76_시험.apk"
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest
```

macOS·Linux에서는 `./gradlew :app:assembleDebug :app:testDebugUnitTest`로 실행한다. 복원 스크립트에는 Python 3.11 이상이 필요하다. `apk-assets.json`에 기록한 지문을 확인한 뒤 학교 제출 APK에서 ONNX 4개와 4가지 ABI의 JPEG 해독용 라이브러리를 꺼낸다. 기존 파일이 다를 경우 오류를 내고 유지한다.

기기 내 추론과 화면은 디버그 앱에서 확인할 수 있다. 실물센서 시험에는 USB 호스트를 지원하는 Android 기기와 UNO R4 보드가 필요하다. 4090과 인증 웹 연동은 격리 시험 서버의 모델과 별도 접속 설정이 필요하다.
