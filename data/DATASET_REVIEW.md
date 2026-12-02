# 공개 식물 이상 이미지 자료 검토

공개자료 조사일은 2026-09-23, 프로젝트 수집 후보 확정일은 2026-09-28이다.

## 결론

2026-09-28 사용자가 케일과 깻잎 대신 **가지와 오이**를 후보 8종에 채택했다. 두 작물은 같은 공개자료에서 정상(신선)·병해 잎 이미지가 함께 제공되고, Mendeley Data 상세 페이지의 `Download All`로 한 번에 받을 수 있다. 해당 자료는 CC BY 4.0이며 가지 2,944장, 오이 2,159장을 명시한다.

## 작물별 지원 범위

수집 후보는 프로젝트가 자체 수집 대상으로 정한 8종이다. 센서 기록은 앱이 해당 작물 코드로 USB 측정값을 저장하는 기능이고, RGB 분석은 사진을 모델에 입력하는 기능이다. 현장 정확도는 별도 독립시험에서 평가한다. [프로젝트 범위](../docs/PROJECT_SCOPE.md) · [기본 수집 코드](../packages/contracts/src/vm_contracts/models.py)

| 작물 | 앱 코드 | 자체 수집 후보 | USB 센서 기록 | 앱 RGB 분석 |
|---|---|---|---|---|
| 방울토마토 | `cherry_tomato` | 포함 | 가능 | 가능 · 일반 토마토 자료 참고 |
| 고추 | `pepper` | 포함 | 가능 | 가능 |
| 오이 | `cucumber` | 포함 | 가능 | 가능 |
| 상추 | `lettuce` | 포함 | 가능 | 가능 |
| 청경채 | `bok_choy` | 포함 | 가능 | 가능 |
| 가지 | `eggplant` | 포함 | 가능 | 지원 범위 밖 |
| 바질 | `basil` | 포함 | 가능 | 가능 |
| 로즈마리 | `rosemary` | 포함 | 가능 | 가능 |
| 토마토 | `tomato` | 후보 외 | 가능 | 가능 |
| 케일 | `kale` | 후보 외 | 가능 | 가능 |

RGB 모델 카드의 8종에는 일반 토마토와 케일이 들어 있다. 앱은 방울토마토를 별도 코드로 기록하고 분석할 때 토마토 자료를 참고한다. 가지는 사진에 센서 측정값을 연결해 보관할 수 있다. [앱 작물 목록](../apps/android/app/src/main/java/org/visionmachine/agriclinic/PhotoReferenceStore.kt) · [센서 기록](../apps/android/app/src/main/java/org/visionmachine/agriclinic/SensorViewModel.kt) · [RGB 분석 조건](../apps/android/app/src/main/java/org/visionmachine/agriclinic/RgbAnalysisViewModel.kt) · [RGB 모델 카드](../apps/android/app/src/main/assets/vision_rgb_model.json)

## 추천 자료

| 우선순위 | 자료 | 쓸 수 있는 작물·용도 | 규모·라벨 | 내려받기 | 라이선스·주의 |
|---|---|---|---|---|---|
| 1 | PlantVillage | 토마토, 피망, 감자, 딸기 등 RGB 기본 학습 | 전체 54,306장, 14개 작물, 26개 병해. 정상·병해 폴더 라벨 | [공식 GitHub](https://github.com/spMohanty/PlantVillage-Dataset) 또는 [Hugging Face](https://huggingface.co/datasets/mohanty/PlantVillage) | Hugging Face 카드: CC BY-SA 3.0. 배경이 단순한 잎 사진이므로 현장 성능으로 해석하지 않는다. |
| 2 | Plant Leaf Freshness and Disease Detection Dataset From Bangladesh | **가지·오이용 공개자료 후보**, 토마토·콜리플라워·여주·박 포함 | 가지 2,944장, 오이 2,159장, 토마토 2,449장, 콜리플라워 1,598장 등. fresh/diseased | [Mendeley Data 상세 페이지](https://data.mendeley.com/datasets/n67gctmjyj/2)의 `Download All` | CC BY 4.0. 폴더명과 실제 이미지 수를 받은 뒤 다시 검사한다. |
| 3 | PlantDoc 분류 자료 | 토마토·피망·감자·딸기 등 실제 배경 보강·독립시험 | 전체 2,598장, 13개 작물, 최대 17개 병해 | [분류용 공식 GitHub](https://github.com/pratikkayal/PlantDoc-Dataset) | CC BY 4.0. 인터넷 수집 이미지이므로 중복·출처 편향을 검사한다. |
| 4 | PlantDoc 객체탐지 자료 | 병해 잎 위치 표시 실험 | RGB와 경계상자, train/test CSV | [객체탐지용 공식 GitHub](https://github.com/pratikkayal/PlantDoc-Object-Detection-Dataset) | CC BY 4.0. 분류 모델만 만들 때는 3번이 더 간단하다. |
| 보조 | A Database of Leaf Images | 바질 정상/병해 후보 검토 | 12개 식물, 전체 4,503장, 정상 2,278장·병해 2,225장 | [Mendeley Data 상세 페이지](https://data.mendeley.com/datasets/hb74ynkjcn/5) | CC BY 4.0. 바질별 표본 수와 클래스 폴더를 내려받은 뒤 확인해야 한다. |

## 수집 후보 변경 근거

채택된 케일·깻잎 대체 근거는 다음과 같다.

| 이전 후보 | 2026-09-28 채택 | 이유 |
|---|---|---|
| 케일 | 가지 | 정상·병해 2,944장이 한 공개자료에 있고 단일 페이지에서 일괄 다운로드 가능 |
| 깻잎 | 오이 | 정상·병해 2,159장이 같은 형식으로 제공되어 가지와 전처리 절차를 공유 가능 |

당시 검토한 대안 순서는 콜리플라워, 감자, 딸기였다. 콜리플라워는 같은 Mendeley 자료에 1,598장이 있으며, 감자와 딸기는 PlantVillage와 PlantDoc에 모두 등장한다. 화분 시연에 쓰는 작물과 실제 학습에 사용한 자료는 각각 출처와 용도를 기록한다.

## 가장 쉬운 내려받기

원본 이미지는 공개 Git 저장소에 커밋하지 않고, 이 저장소의 무시 대상인 `data/raw/` 아래에 둔다.

```powershell
# PlantVillage 전체 복제
git clone --depth 1 https://github.com/spMohanty/PlantVillage-Dataset.git data/raw/plantvillage

# PlantDoc 분류 자료 전체 복제
git clone --depth 1 https://github.com/pratikkayal/PlantDoc-Dataset.git data/raw/plantdoc-classification
```

PlantVillage는 공식 저장소가 안내하는 Hugging Face 방식도 사용할 수 있다.

```python
from datasets import load_dataset

dataset = load_dataset("mohanty/PlantVillage", "color")
```

가지·오이 자료는 Mendeley Data 상세 페이지에서 `Download All`을 누른 뒤 압축을 `data/raw/mendeley_leaf_freshness/`에 푼다. 다운로드 파일명과 해시는 `data/catalog/`에 별도로 기록한다.

## 학습·평가 적용 규칙

- 공개자료는 RGB 사전학습·기본 모델 후보에 사용한다. 공개 사진에 센서값을 임의로 붙이지 않는다.
- 정상 폴더는 `healthy`, 병해·손상 폴더는 `suspected_abnormal`로 먼저 통합할 수 있다. 세부 병명은 충분한 라벨 검토가 끝난 클래스에만 유지한다.
- PlantVillage의 비슷한 잎 사진은 같은 개체 그룹이 train/test에 섞이지 않도록 공식 leaf grouping 기반 분할을 사용한다.
- PlantDoc과 자체 휴대폰 사진은 배경·조명 차이를 확인하는 별도 개발시험에 우선 사용한다.
- 최종 독립시험에는 학습·튜닝에 쓰지 않은 자체 개체·과실을 사용한다. 공개자료 성능과 자체 독립 성능을 따로 보고한다.
- 중복 사진, 깨진 파일, 극단적 저해상도, 워터마크, 잘못된 작물·라벨을 검사한 뒤 manifest를 만든다.

## 공개자료 사용 전 확인

1. 사용할 공개자료의 작물·부위·라벨이 수집 목적에 맞는지 확인하고 [출처 목록](catalog/sources.csv)에 자료별 검토 상태를 기록한다.
2. 자료를 실제로 내려받아 폴더별 파일 수와 손상 파일을 검사한다.
3. 데이터셋 이름·버전·URL·라이선스·확인일·해시를 manifest와 모델 카드에 남긴다.
4. 원본은 변경하지 않고 파생본의 전처리 코드와 생성 이력을 기록한다.
5. 학교 제출본의 수집 후보는 프로젝트에서 확정한 목록과 대조한다.
