# AI — 한윤섭·최승빈

## RGB 실험과 모델

RGB 연구에서는 EfficientNet-B0에 같은 데이터 분할을 사용하고 손실 가중치를 바꿔 비교했다. 아래 각 칸의 **학습** 폴더에는 이력과 선택한 `checkpoints/best.pt`가, **평가** 폴더에는 같은 실행의 `predictions.csv`와 `metrics.json`이 있다. [공통 설정](../ComputerVision-ai/configs/common.json) · [분할 집계](../ComputerVision-ai/provenance/SPLIT_SUMMARY.json)

| 조건과 손실 가중치 | 시드 17 | 시드 42 | 시드 2026 |
|---|---|---|---|
| A · 균일 가중치 | [학습](../ComputerVision-ai/runs/A_seed17/) · [평가](../ComputerVision-ai/evaluation/A_seed17/) | [학습](../ComputerVision-ai/runs/A_seed42/) · [평가](../ComputerVision-ai/evaluation/A_seed42/) | [학습](../ComputerVision-ai/runs/A_seed2026/) · [평가](../ComputerVision-ai/evaluation/A_seed2026/) |
| B · 정상·이상 빈도의 역수에 비례 | [학습](../ComputerVision-ai/runs/B_seed17/) · [평가](../ComputerVision-ai/evaluation/B_seed17/) | [학습](../ComputerVision-ai/runs/B_seed42/) · [평가](../ComputerVision-ai/evaluation/B_seed42/) | [학습](../ComputerVision-ai/runs/B_seed2026/) · [평가](../ComputerVision-ai/evaluation/B_seed2026/) |
| C · 작물×상태 조합 빈도의 역수에 비례 | [학습](../ComputerVision-ai/runs/C_seed17/) · [평가](../ComputerVision-ai/evaluation/C_seed17/) | [학습](../ComputerVision-ai/runs/C_seed42/) · [평가](../ComputerVision-ai/evaluation/C_seed42/) | [학습](../ComputerVision-ai/runs/C_seed2026/) · [평가](../ComputerVision-ai/evaluation/C_seed2026/) |

조건 간 비교는 [성능 요약](../ComputerVision-ai/tables/abc_summary.csv), 작물별 차이는 [작물별 지표](../ComputerVision-ai/tables/crop_metrics.csv)에서 확인한다. 전체 논문 자료는 [연구 아카이브](../ComputerVision-ai/README.md)에 있다.

앱과 GPU 서버의 RGB 모델은 **C · 시드 42**의 체크포인트를 ONNX로 변환한 것이다. 체크포인트와 ONNX의 해시는 각 등록 자료에서 대조할 수 있다. [체크포인트 9개 등록표](../ComputerVision-ai/provenance/MODELS.csv) · [ONNX 변환 기록](../server/models/export-provenance.json) · [앱 모델 카드](../apps/android/app/src/main/assets/vision_rgb_model.json) · [복원 스크립트](../scripts/restore_rgb_model.py)

## 개발용 인터페이스와 후속 계획

`ml/`의 Python 패키지는 공통 추론 인터페이스 `Predictor`와 로컬 개발 API의 대기 결과 `pending_result`를 정의한다. 연구에서 사용한 학습·평가 코드는 별도로 보관한다. [인터페이스](src/vm_ml/interface.py) · [연구 코드](../ComputerVision-ai/code/)

다음은 자체 수집 자료로 RGB·센서·융합 모델을 비교할 때 사용할 예정 구조다.

```text
src/vm_ml/
  preprocessing.py         이미지/센서 전처리, 추론과 학습 공유
  datasets.py              검증된 manifest 읽기
  train_rgb.py             사전학습 CNN 기반 첫 RGB 모델
  train_sensor.py          규칙 기준선과 센서 단독 학습
  train_fusion.py          실제 사진-센서 짝자료만 사용
  evaluate.py              고정 split·공통 지표·오류 분석
  predictors/              모델 로딩·버전·입출력 변환
configs/                   재현 설정
model_cards/               모델별 범위·한계·전처리·출처
```

1. 공개자료 실제 확보·라벨 검토 후 RGB 기준선부터 학습한다.
2. 자체 짝자료가 준비되면 RGB·센서·융합을 같은 분할에서 비교한다. train으로 학습하고 val로 모델·특징·임곗값을 결정한다. test는 12주차 고정 후 13주차 독립평가에서 세 모델에 동일하게 적용하며 개선에 반복 사용하지 않는다. 공개 RGB 사전학습 자료를 썼다면 별도 명시한다.
3. 센서 스케일러·결측 처리·특징 선택은 train에서만 fit한다. calibration은 문서화된 물리 측정 절차로 관리하고 평가자료 라벨을 보며 튜닝하지 않는다.
4. 후속 실험의 가중치는 `artifacts/models/`에 두고 Git에는 설정·모델 카드·전처리 코드·재현 명령·데이터/분할/가중치 해시를 기록한다. [모델 보관 기준](../docs/GIT_COMMITS.md)
5. 정확도 외에 작물별 혼동행렬·오경보·미탐·보류율·모델별 동일 표본 수를 보고한다. 표본이 적으면 불확실성과 그룹 수를 함께 적는다.

`uncertain` 라벨은 정답 미확정 기록이다. 별도 합의 없이 정상·이상 정답으로 바꾸거나 진단 정확도의 분모에 섞지 않는다. 모델의 `inconclusive`는 출력 보류이며 라벨의 `uncertain`과 의미가 다르다. 보류율·평가 제외 기준을 고정 전에 명시한다.

질병 확정·식품 안전·광학 수치의 내부 영상 해석은 범위 밖이다. 가중치 없는 inference에서 임의 클래스를 반환하지 않는다. PyTorch/scikit-learn은 구현 후보이며 설치·GPU 호환 버전은 실제 학습 환경에서 정한다.
