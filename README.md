# VisionMachine / AgriClinic

아파트에서 작물을 처음 기르는 사람을 위한 컴퓨터비전 캡스톤 프로젝트. Android 앱에서 사진을 분석하고, UNO R4에 연결한 센서 4종으로 같은 화분의 환경을 기록한다. 원본 사진, 당시 점수, 센서값은 인증 웹에서 다시 조회할 수 있다.

## 최종 제출 및 평가 근거

**[평가항목별 근거 01~22](docs/capstone/README.md#평가항목별-근거)** · **[최종 ZIP 파일 위치](docs/capstone/README.md#최종-zip-파일-위치)** · [학습과 앱 재현](docs/capstone/README.md#학습과-앱-재현)

보고서 58쪽에서 01~16번의 근거를, 최종 PPT 33장에서 실물 시연을 확인할 수 있다. 발표 자료와 질의응답 근거는 평가항목별 표의 17~22번에 있다.

## 파트별 폴더

[시스템 구성과 데이터 흐름](docs/ARCHITECTURE.md) · [현재 인계와 실휴대폰 시험](docs/NEXT_STEPS.md) · [데이터 위치표](data/README.md) · [개발 환경 설정](START_HERE.md) · [GitHub 저장소](https://github.com/kara320090/VisionMachine)

| 파트 | 코드·작업 폴더 | 자료를 찾을 때 | 담당 |
|---|---|---|---|
| 센서·펌웨어 | [firmware](firmware/) | [배선과 조립도](firmware/docs/HARDWARE.md) · [USB 패킷 규격](firmware/docs/ARDUINO_PHONE_HANDOFF.md) | 최승빈·정회서 |
| Android 앱 | [apps/android](apps/android/) | [촬영·결과 화면](apps/android/docs/ANDROID_UI.md) · [USB 센서 연결](apps/android/docs/ANDROID_USB.md) | 이봉헌·유재윤 |
| 서버·통합 | [server](server/) | [GPU 분석 API](server/docs/SERVER_GPU.md) · [로컬 개발 API](server/docs/API.md) | 정회서·이봉헌 |
| 공통 입출력 | [Python 원본](packages/contracts/src/vm_contracts/) · [contracts](contracts/) | [JSON Schema](contracts/schemas/) · [합성 요청·패킷 예제](contracts/examples/) | 연결되는 파트 공동 검토 |
| 데이터·독립평가 | [data](data/) · [data-pipeline](data-pipeline/) | [수집·라벨 양식](data/templates/) · [공개자료 출처](data/catalog/sources.csv) | 한윤섭·유재윤 |
| AI·모델 | [ml](ml/) · [ComputerVision-ai](ComputerVision-ai/) | [A·B·C 실험별 학습·평가](ml/README.md) · [체크포인트 등록표](ComputerVision-ai/provenance/MODELS.csv) | 한윤섭·최승빈 |

## 구현 및 배포 이력

기능별 검증 범위는 [구현 현황](docs/STATUS.md)에 기록한다. Android 0.7.0에는 작물별 증상과 센서 기록을 함께 확인하는 안내가 추가됐다. [화면 안내](apps/android/docs/ANDROID_UI.md) · [내부 테스트 배포 이력](apps/android/docs/PLAY_INTERNAL_TEST.md)

Android [0.6.1 화면 개선](apps/android/docs/ANDROID_UI.md)을 2026-11-15 18:05(KST)에 기존 Play 내부 테스트 앱의 업데이트로 배포했다. 촬영 중심 첫 화면, 하단 사진/센서/기록 이동, 고정 분석 버튼, 기록별 상세 조회를 제공한다. Console의 ‘내부 테스터에게 제공됨’을 확인했으며 기존 테스터와 자동 서버 연결을 유지한다.

Android 0.6.0은 2026-11-15 02:20(KST)에 기존 Play 내부 테스트 앱의 업데이트로 배포됐다. 앱을 열면 주소·키 입력 없이 [4090 자동 연결](server/docs/AUTOMATIC_SERVER.md)을 수행하며, 설치별 인증도 자동으로 발급·갱신한다. 에뮬레이터에서 실제 서버 CUDA 결과 8건을 확인했다.

4090 서버 연결 경로는 [SERVER_GPU](server/docs/SERVER_GPU.md)를 따른다. 기존 C_seed42 가중치에서 앱과 SHA-256이 같은 ONNX를 복원하고 CUDA 추론·Android 에뮬레이터의 8장 성공 결과를 확인했다. 사진별 센서 스냅샷 전송·인증·중복 방지·기존 결과 화면 연결을 제공하며 실휴대폰 접속 검증은 별도다.

이전 Android 0.5.0 내부 테스트 배포: [바로 촬영·최대 8장 분석·사진별 센서/종합 지수](apps/android/docs/ANDROID_PHOTO_SENSOR_INDEX.md)에 4090 서버 RGB 분석 연결 설정을 추가했다. 배포된 앱은 새 버전이 설치되기 전까지 이 기능을 갖지 않는다. 종합 지수는 사용자 가중평균 참고값이며 학습된 융합 모델 결과와 구분한다. 작물별 기준은 출처와 측정 조건을 확인해 적용한다.

- 실행 가능: 최소 FastAPI 서버의 상태·지원범위 조회와 검사 메타데이터 검증, 로컬 전용 실제 JPEG/PNG 업로드·SQLite 저장·단건 조회, Android 원본 사진 촬영·로컬 저장·디버그 loopback 전송과 수동 재시도·USB JSONL 패킷 파서, JSON Schema/OpenAPI 생성, CSV manifest 및 개체/과실/구매묶음/중복 누수 검사, 계약·누수 회귀시험.
- 추가 구현: Android의 [RGB 사진 분석 동반 화면](apps/android/docs/ANDROID_RGB.md), [USB 연결·4종 센서 측정·사진 연결·이력/CSV](apps/android/docs/ANDROID_USB.md), 4090 서버 RGB 연결 설정, UNO R4의 [센서 USB 실측](firmware/README.md). 0.6.0은 주소 조회·설치 인증을 자동으로 처리하며 별도 입력이 필요 없다. 실제 물리 휴대폰의 사진 분석 왕복은 아직 확인하지 않았다.
- 기존 `/v1/` 개발 API는 분석 모델 대신 `pending_model`을 반환하며, GPU 경로는 모델/GPU가 준비되지 않으면 503을 반환한다. 임의 정상 판정·정확도·가상 성능을 만들지 않는다.

먼저 [START_HERE.md](START_HERE.md), 이후 [구조](docs/ARCHITECTURE.md), [커밋 기준](docs/GIT_COMMITS.md)을 읽는다. 개발은 각자의 로컬 clone에서 `main`으로 진행한다. 검증한 단위마다 commit·push하며, 선행 push가 있으면 내 커밋과 원격 변경을 병합·재검증하여 `origin/main`에 올린다.

촬영·수집을 준비할 때는 해당 작물의 USB 센서 기록과 RGB 분석 지원 여부를 먼저 확인한다. [작물별 지원 범위](data/DATASET_REVIEW.md#작물별-지원-범위) · [공개 이미지 자료와 내려받기](data/DATASET_REVIEW.md)

센서 조립에는 배선, 장착 치수, 조립 순서 자료를 사용한다. 2026-10-07 구매안에 전자부품 통합 견적과 AI 구매 제외 후 미배정액을 기록했다. 이전 구매 의사결정 PDF는 2026-09-20의 비교 기록이다. [배선도](firmware/docs/HARDWARE.md) · [장착 치수](firmware/docs/HARDWARE_FIT_CHECK.md) · [조립 순서](firmware/docs/HARDWARE_ASSEMBLY_GUIDE.md) · [구매 계획](docs/PURCHASE_PLAN.md)

## Python 빠른 실행 (Windows PowerShell, Python 3.12)

```powershell
python -m venv .venv
& ./.venv/Scripts/python.exe -m pip install -r requirements.lock.txt
& ./.venv/Scripts/python.exe -m pip install --no-deps -e .
& ./.venv/Scripts/python.exe scripts/check.py
& ./.venv/Scripts/python.exe -m vm_server init-db
& ./.venv/Scripts/python.exe -m uvicorn vm_server.main:app --host 127.0.0.1 --port 8000
```

`http://127.0.0.1:8000/docs`에서 로컬 개발 API를 확인한다. Android의 이전 디버그 전송 시험은 `adb reverse tcp:8000 tcp:8000`으로 PC loopback 서버에 접속한다. 배포 앱의 HTTPS·기기 인증·GPU 자동 연결은 [AUTOMATIC_SERVER](server/docs/AUTOMATIC_SERVER.md)의 별도 실행 경로다.

`init-db`는 이전 로컬 개발 저장소 `storage/visionmachine.db`와 `storage/uploads/`를 준비한다. GPU 앱의 RGB 검사와 설치 인증 DB는 이 경로와 구분하며 [SERVER_GPU](server/docs/SERVER_GPU.md)를 따른다. `VM_STORAGE_DIR`로 저장 위치를 바꿀 수 있다. 이 CLI와 일반 uvicorn은 `.env`를 자동으로 읽지 않고 GPU 실행 스크립트는 `.env`를 읽는다.

`scripts/check.py`는 의존성·pytest·계약/OpenAPI 동기화·합성 manifest·실제 localhost HTTP 기동을 점검한다. HTTP 점검 프로세스는 스크립트가 종료한다. Android 빌드·lint는 `apps/android/gradlew`로 별도 확인하며 실기기/센서/AI 성능 시험은 포함하지 않는다.

GitHub Actions는 push와 pull request마다 프로젝트 문서의 상대 링크도 검사한다. [문서 링크 검사 방법](docs/VALIDATION.md#문서-링크-검사)

Google Play 내부 시험 빌드와 서명키 취급은 [PLAY_INTERNAL_TEST](apps/android/docs/PLAY_INTERNAL_TEST.md)를 따른다. UI 개선 0.6.1 signed AAB를 2026-11-15 18:05(KST)에 기존 내부 테스트 트랙에 출시했다. Console의 ‘내부 테스터에게 제공됨’을 확인했다. 이전 0.6.0의 에뮬레이터 실서버 자동 연결·CUDA 분석 검증과 실제 휴대폰 왕복 시험은 구분한다. 앱 연결과 서버 준비 상태는 [STATUS](docs/STATUS.md)를 따른다.

```powershell
& ./.venv/Scripts/python.exe scripts/export_contracts.py --check
& ./.venv/Scripts/python.exe -m vm_data.validate_manifest data/examples/manifest.synthetic.csv --allow-synthetic
```

자체 촬영 원본, 비공개 시험 정답, 비밀키와 개인정보가 담긴 학교 서류는 비공개로 보관한다. 논문용으로 공개한 검토 자료와 선정 체크포인트의 범위는 [연구 아카이브](ComputerVision-ai/README.md)에 기록돼 있다.
