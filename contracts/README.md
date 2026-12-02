# 공통 계약 v0.1.0 — 검토 초안

검사·센서·분석 결과의 필드는 [Python 모델](../packages/contracts/src/vm_contracts/models.py)에 정의한다. 여기서 `python scripts/export_contracts.py`로 [JSON Schema](schemas/)를 생성한다. Python 모델을 변경했으면 생성물도 함께 커밋한다. 앱·펌웨어는 같은 예제로 계약 시험을 만든다.

2026-11-13: `SensorMeasureRequest`와 버전이 있는 선택적 `SensorPacket.extensions`를 추가했다. 기본 요청은 확장 키 없는 기존 응답을 유지한다. 광학·표면온도는 `sensor_profile=extended` 요청에서만 추가한다. 실측 단위·통신 조건은 [아두이노 휴대폰 인계](../firmware/docs/ARDUINO_PHONE_HANDOFF.md)를 따른다. 앱 코드는 이번 펌웨어 작업에서 수정하지 않는다.

[OpenAPI](openapi.json)는 `python scripts/export_openapi.py`로 FastAPI 앱에서 생성한다. 로컬 개발 API와 RGB 서버의 업로드·조회 규격이 함께 들어 있다. 두 생성 스크립트의 `--check`와 CI가 변경 누락을 검사한다. [개발 API와 예정 기능](../server/docs/API.md) · [RGB 서버 API](../server/docs/SERVER_GPU.md)

`examples/`의 모든 값은 **합성**이며 실제 측정·사진·성능이 아니다. 해시 a×64는 실제 파일 해시가 아니다. 실제 업로드 시험은 별도 생성한 사진 바이트의 SHA-256을 사용해야 한다.

JSON Schema는 타입과 범위를 표현한다. `request_id` 연결, ADC 비트 범위, 결측 사유, 교정 ID와 mock 경고 등 필드 간 관계에는 Python validator와 [데이터 규격](DATA_PROTOCOL.md)의 의미 규칙을 적용한다.
