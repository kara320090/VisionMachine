# 아키텍처와 데이터 흐름

## 사진 한 장을 분석하는 경로

Android 앱은 촬영하거나 선택한 사진에 같은 사진·작물의 센서 기록이 있으면 함께 보낸다. 서버는 RGB 사진을 분석하고 원본과 검사 결과를 저장한다. 앱에서 결과를 다시 열면 사진별 판정과 당시 연결한 센서값을 함께 볼 수 있다.

```mermaid
flowchart LR
  CAMERA["카메라·갤러리"] -->|사진| APP["Android 앱"]
  BOARD["UNO R4와 센서"] -->|USB JSONL| APP
  APP -->|사진과 검사 정보| API["FastAPI"]
  API -->|RGB 사진| MODEL["ONNX · CUDA"]
  MODEL -->|정상·이상 확률| API
  API -->|검사 결과| DB[("SQLite")]
  API -->|원본과 메타데이터| FILES["비공개 파일 저장소"]
  API -->|분석 결과| APP
```

- **서버 분석**은 앱의 기본 경로다. `/api/v1/inspections`가 사진과 연결된 센서 기록을 받고, RGB 모델에는 사진만 전달한다. 센서 지수와 종합 지수는 앱의 계산 규칙을 따른다. [GPU 서버](../server/docs/SERVER_GPU.md) · [센서·종합 지수](../apps/android/docs/ANDROID_PHOTO_SENSOR_INDEX.md)
- **기기 내 분석**은 앱에서 직접 선택할 수 있다. Android가 로컬 ONNX로 RGB 결과를 계산한다. [Android RGB](../apps/android/docs/ANDROID_RGB.md)
- **로컬 개발 API**인 `/v1/inspections`도 사진 업로드와 조회를 지원하며 분석 상태로 `pending_model`을 반환한다. 이 경로는 자체 DB와 업로드 폴더를 사용한다. [개발 API](../server/docs/API.md) · [데이터 위치표](../data/README.md)

## 파트별 구현과 자료

| 파트 | 먼저 볼 코드 | 함께 보는 자료 |
|---|---|---|
| 센서·펌웨어 | [Arduino 스케치](../firmware/firmware.ino) · [측정 루프](../firmware/visionmachine.ino.cpp) | [배선·조립도](../firmware/docs/HARDWARE.md) · [휴대폰에 보내는 패킷](../firmware/docs/ARDUINO_PHONE_HANDOFF.md) |
| Android 앱 | [시작 화면](../apps/android/app/src/main/java/org/visionmachine/agriclinic/AnalysisActivity.kt) · [USB 통신](../apps/android/app/src/main/java/org/visionmachine/agriclinic/usb/) | [앱 화면](../apps/android/docs/ANDROID_UI.md) · [서버 주소 설정 파일](../config/android-server.json) |
| 서버·저장 | [FastAPI 진입점](../server/src/vm_server/main.py) · [RGB 업로드·조회](../server/src/vm_server/rgb_inspections.py) · [추론 엔진](../server/src/vm_server/rgb_engine.py) | [서버 실행](../server/docs/SERVER_GPU.md) · [기기 자동 연결](../server/docs/AUTOMATIC_SERVER.md) |
| 공통 입출력 | [Python 계약 원본](../packages/contracts/src/vm_contracts/models.py) | [사진·센서 단위와 필드](../contracts/DATA_PROTOCOL.md) · [JSON Schema](../contracts/schemas/) · [OpenAPI](../contracts/openapi.json) |
| 데이터 수집·검증 | [CSV 명세·그룹 간 분할 누수 검사](../data-pipeline/src/vm_data/validate_manifest.py) | [수집부터 독립평가까지 쓰는 양식](../data/templates/) · [합성 예제](../data/examples/manifest.synthetic.csv) |
| AI 학습·평가 | [EfficientNet-B0 학습](../ComputerVision-ai/code/train.py) · [평가](../ComputerVision-ai/code/evaluate.py) · [개발용 추론 인터페이스](../ml/src/vm_ml/interface.py) | [조건·시드별 모델과 결과](../ml/README.md) · [서버·앱용 ONNX 변환 기록](../server/models/export-provenance.json) |

## 공통 작업

- **계약을 바꿀 때**는 Python 원본을 수정하고 스키마와 OpenAPI를 재생성한다. 변경한 필드를 읽거나 쓰는 앱·펌웨어, 합성 예제와 테스트도 함께 확인한다. [계약 안내](../contracts/README.md) · [생성·검증 스크립트](../scripts/)
- **검사 사진을 연구에 사용할 때**는 학습 사용이 허용된 자료를 선별하고 원본·라벨·분할을 별도로 기록한다. [데이터 위치와 보관 범위](../data/README.md) · [저장·공유 정책](PRIVACY_STORAGE.md)
- **구현·검증 범위**는 날짜순으로 확인할 수 있다. 코드 변경에 대한 공통 검사는 저장소 루트의 `python scripts/check.py`로 실행한다. [구현 현황](STATUS.md) · [검증 스크립트](../scripts/check.py) · [테스트](../tests/)
