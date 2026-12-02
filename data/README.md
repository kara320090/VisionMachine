# 데이터 위치표

어떤 작물에 사진 분석이나 센서 기록을 쓸 수 있는지는 [작물별 지원 범위](DATASET_REVIEW.md#작물별-지원-범위)에서 확인한다.

## 저장소에서 열 수 있는 자료

| 찾는 자료 | 파일 또는 폴더 | 들어 있는 내용 |
|---|---|---|
| 공개자료 후보와 이용조건 | [출처 목록](catalog/sources.csv) · [자료 검토 기록](DATASET_REVIEW.md) | 출처별 검토 상태, 공식 배포처, 이용조건 |
| 현장 수집·센서 교정 | [수집표](templates/collection.csv) · [교정표](templates/calibration.csv) | 검사·개체·묶음 ID, 사진·센서 경로, 교정 버전과 단위를 기록하는 빈 양식 |
| 라벨·분할·독립평가 | [라벨표](templates/labels.csv) · [manifest](templates/manifest.csv) · [독립평가 기록표](templates/independent_evaluation.csv) | 라벨 근거, 중복 그룹, 분할, 예측 저장과 정답 공개 시점을 기록하는 빈 양식 |
| 개발·테스트 예제 | [합성 manifest](examples/manifest.synthetic.csv) · [합성 검사·센서 JSON](../contracts/examples/) | 가상 경로와 해시를 넣은 CSV 3행, 요청 형식과 센서 패킷 예제 |
| RGB 연구의 데이터 구성 | [분할별 집계와 해시](../ComputerVision-ai/provenance/SPLIT_SUMMARY.json) · [검토 자료](../ComputerVision-ai/review/) | 보관된 실험의 분할 집계, 검토 화면과 시각 주석 근거 |
| RGB 연구의 결과 | [조건별 요약 CSV](../ComputerVision-ai/tables/abc_summary.csv) · [실험별 모델·예측·평가](../ml/README.md) | 학습 조건 A·B·C와 시드별 체크포인트, 테스트 예측과 지표 |

합성 manifest만 검사하려면 저장소 루트에서 다음 명령을 실행한다. 실제 사진을 포함한 수집 자료는 `--image-root`를 지정해 파일과 해시까지 검사할 수 있다. [검사 도구 사용법](../data-pipeline/README.md)

```sh
python -m vm_data.validate_manifest data/examples/manifest.synthetic.csv --allow-synthetic
```

## 수집하거나 실행할 때 생기는 자료

아래 경로는 기기나 서버에서 생성한다. 서버 경로는 기본 저장 루트 `storage/`를 기준으로 하며 `VM_STORAGE_DIR`로 바꿀 수 있다.

| 생성하는 곳 | 기본 위치 | 데이터 |
|---|---|---|
| Android 앱 | 앱 전용 `files/photos/`, `files/rgb_history.json`, SharedPreferences의 `sensor_records_v1` | 앱 촬영 원본, 사진별 RGB 결과 이력, 연결한 USB 측정 기록 |
| RGB 서버 | `storage/rgb_inspections.sqlite3`, `storage/rgb_uploads/` | 검사 결과, 사진 원본과 전송한 메타데이터 |
| 기기 등록 | `storage/rgb_devices.sqlite3` | 설치별 등록·인증 기록 |
| 로컬 개발 API | `storage/visionmachine.db`, `storage/uploads/` | 개발용 검사 메타데이터와 업로드 원본 |
| 자체 수집·정제 | `data/raw/` → `data/interim/` → `data/processed/` | 수집한 사진·센서 로그, 정제 중간물, 학습 입력 |
| 자체 평가 | `data/private/`, `data/splits/private/` | 비공개 현장 정보·정답 및 실제 분할 파일 |

자체 수집 manifest에는 데이터 루트 기준 상대경로를 쓴다. 실제 수집물과 시험 정답은 비공개로 보관한다. 논문에 보존한 집계·검토 자료와 로컬에만 보관하는 이미지별 전체 목록의 범위는 별도로 기록돼 있다. [저장·공유 정책](../docs/PRIVACY_STORAGE.md) · [연구 자료 보관 범위](../ComputerVision-ai/LOCAL_ONLY.md)
