# 비전머신 컴퓨터비전 캡스톤 최종 제출 안내

비전머신은 아파트에서 처음 작물을 기르는 사람이 잎이나 열매에 변화가 생겼을 때 무엇부터 살필지 알려 주는 앱이다. 사진에서 보이는 변화를 분석하고, 같은 화분의 공기 온습도, 토양 수분, 빛, 잎 표면온도를 UNO R4 Minima와 USB로 읽어 기록한다.

## 코드 위치

| 구성 | 소스 및 실행 문서 |
|---|---|
| 제출용 Android 시험 앱 | [0.7.8-lab76-guide 소스, 빌드, 모델 복원](../../apps/android/lab76/README.md) |
| 학습과 평가 | [학습 코드](../../ComputerVision-ai/code/train.py), [모델·데이터 로더](../../ComputerVision-ai/code/learning.py), [전처리](../../ComputerVision-ai/code/image_cache.py), [평가](../../ComputerVision-ai/code/evaluate.py) |
| 38,404장 재현 | [검증·학습 실행기](reproduction/reproduce.py), [고정 Python 패키지](reproduction/requirements.lock.txt), 아래 실행 순서 |
| API·SQLite·인증 웹 | [공개 서버 코드와 실행 방법](../../server/README.md), [시스템 구조](../ARCHITECTURE.md) |
| Arduino·USB | [펌웨어와 센서 설정](../../firmware/README.md), [배선](../../firmware/docs/HARDWARE.md), [호스트 C++ 점검](../../scripts/check_firmware.py) |
| 데이터 출처·분할 | [자료 출처와 이용 범위](../../data/DATASET_REVIEW.md), [분할·검사 도구](../../data-pipeline/README.md) |

공개 서버는 개발용이다. 보고서에 적힌 4090 격리 시험 서버의 모델과 실행 기록은 학교 제출 PDF의 첨부 자료를 참조한다. 공개 저장소의 과거 기본 앱과 제출용 시험 앱은 서로 다른 빌드다.

## 보고서의 주요 검증

| 검증 대상 | 결과 | 보고서 |
|---|---:|---:|
| 기존 제출 기본 앱 0.7.7, 8종 학교 시험 1,884장 | 작물 균등 F1 **90.84%** | 9쪽 |
| 격리 4090 서버, 지원 6종 학교 시험 1,745장 | 작물 균등 F1 **95.52%** | 24쪽 |
| 야외 바질 1화분, 실물 Android와 USB 보드 | 센서 4종 읽기, 로컬 저장, 기준 부족 시 환경 판단 보류 | 15쪽 |
| 시험 앱 0.7.8-lab76-guide, x86_64 가상기기에서 4090·SQLite·웹 연결 | 보관한 보드 응답 재생, 원본 SHA 대조, 저장→조회→원본 회수 **192/192** | 51쪽 |

6종 시험 서버와 lab76 시험 앱은 바질, 청경채, 오이, 상추, 고추, 토마토의 사진 상태 판정을 지원한다. 케일과 로즈마리는 사진과 센서값을 저장하고 사진 판정을 보류한다. 사진 경고와 센서 점검은 별도로 표시한다. 위 수치는 시험 분모와 장비가 다르며 직접적인 성능 차이로 해석할 수 없다.

## 학습 자료 검증과 B0 재현

학교 제출로 받은 `동일조건_학습입력_38404장.zip`과 torchvision의 `efficientnet_b0_rwightman-7f5810bc.pth`가 필요하다. 학습 34,622장, 검증 1,898장, 시험 1,884장으로 고정했다. 아래는 저장소 루트에서 실행한다. 경로는 내려받은 자료에 맞춰 바꾼다.

```bash
python docs/capstone/reproduction/reproduce.py verify --data "동일조건_학습입력_38404장.zip" --b0-weight "efficientnet_b0_rwightman-7f5810bc.pth"
python docs/capstone/reproduction/reproduce.py prepare --data "동일조건_학습입력_38404장.zip" --b0-weight "efficientnet_b0_rwightman-7f5810bc.pth" --work capstone-work
```

B0 재학습은 보고서 7쪽의 Linux x86_64·Python 3.10·CUDA 12.8 조건에서 진행한다. `prepare`가 푼 자료의 의존성을 별도 가상환경에 설치한다. 시드 17·42·2026을 학습한다.

```bash
python -m pip install --extra-index-url https://download.pytorch.org/whl/cu128 -r capstone-work/inputs/reproducibility/requirements.lock.txt
python docs/capstone/reproduction/reproduce.py refit-b0 --data "동일조건_학습입력_38404장.zip" --b0-weight "efficientnet_b0_rwightman-7f5810bc.pth" --work capstone-work
```

백본 비교 전체를 실행하는 `train` 모드는 별도의 학교 재현 부록에 있는 `portable_train.py`가 필요하다. 보고서 수치를 검산할 때는 최종 PDF 20쪽에 적힌 내장 ZIP과 실행 파일을 사용한다.

## 학교 제출 파일

| 제출물 | 파일과 위치 |
|---|---|
| 최종 보고서 | `비전머신_최종결과보고서_전체문장교정.pdf` 및 편집용 DOCX |
| 발표 자료 | `비전머신_15분_최종발표.pptx` |
| 데이터와 코드 | 학교 제출 ZIP의 `03_코드와_데이터`에 학습·검증 ZIP, 코드·모델 ZIP, 시험 APK, GitHub 링크가 있다. |
| 시연 이미지와 영상 | 학교 제출 ZIP의 `05_결과물_이미지와_영상`에 있다. |
| 캡스톤 서식 5·6 | 학교 제출 ZIP의 `04_캡스톤_공식서식`에 있다. |

학교 제출용 데이터, APK, 모델 가중치, 발표 및 학교 서류는 팀의 제출 경로에서 전달한다. 원래 제출 ZIP의 01번 보고서 폴더에는 교정 이전 PDF가 들어 있으므로 최종 보고서는 위의 전체 문장 교정본을 기준으로 한다.
