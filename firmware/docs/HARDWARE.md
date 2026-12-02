# 한 대의 UNO에 연결하는 센서 구성

검토 기준: 2026-09-20 제조사 문서와 판매 페이지. 아래는 전압·주소·단자 규격상 가능한 배선이며 실물 조립, 휴대폰 USB 전원/통신 시험, 작물 진단 유효성 검증을 대신하지 않는다.

![VisionMachine 센서 조립 및 배선도](assets/hardware-wiring.svg)

연결을 한 장에 몰아보지 않도록 아래 그림도 함께 사용한다.

- [전체 구성도 PNG](assets/hardware-01-overall.png)
- [핀·포트 연결도](assets/hardware-pin-map.svg) / [PNG](assets/hardware-02-pin-map.png)
- [실제 화분 주변 배치도](assets/hardware-physical-placement.svg) / [PNG](assets/hardware-03-physical-placement.png)
- [조립·검사 순서](assets/hardware-assembly-order.svg) / [PNG](assets/hardware-04-assembly-order.png)
- [초기 분산형 배치](assets/hardware-05-concept.png): 케이블과 센서가 흩어져 현장 사용성이 낮아 채택하지 않는다.
- [권장 휴대형 통합안](assets/hardware-06-handheld-concept.png): 휴대폰 거치대·손잡이형 본체·통합 측정 헤드·분리형 토양 프로브.
- [휴대형 측정 순서](assets/hardware-handheld-workflow.svg) / [PNG](assets/hardware-07-handheld-workflow.png)
- [공구 없이 조립한 시제품 예상 모습](assets/hardware-08-tool-free-prototype.png): 치수 검토 전 만든 이전 U-Grip 시각화이며 구매·장착 근거로 사용하지 않는다.
- [실제 치수 대조](HARDWARE_FIT_CHECK.md) / [PNG](assets/hardware-fit-check.png) / [SVG](assets/hardware-fit-check.svg): U-Grip 제외 이유, U-Rig Pro·EVA 하드 케이스·보드·센서판의 mm 계산과 실물 통과 조건.
- [공구 없는 조립·장착 상세 안내](HARDWARE_ASSEMBLY_GUIDE.md): 부품 확인부터 센서 배선·케이스 수납·그립 장착·측정까지 5단계 그림과 점검표.

## 사용성 개선 권장 구조

초기 분산형 배치처럼 센서 보드를 각각 케이블 끝에 매달지 않는다. 사용자가 한 장치로 같은 대상의 사진과 실측을 순서대로 얻을 수 있도록 다음 기구 구성을 권장한다.

- 휴대폰은 가장자리 클램프로 고정하고 후면 카메라를 가리지 않는다. 본체와는 짧은 USB-C 데이터 케이블 하나만 연결한다.
- UNO R4 Minima·DFR0265·DFR0759는 U-Rig Pro 아래 가로대에 묶은 EVA 하드 케이스 안에 고정한다. 케이스 내부가 166×84×45 mm 이상일 때만 사용한다.
- SEN0364 광학과 SEN0206 표면온도는 전면 측정 헤드에 나란히 고정한다. 짧은 차광 후드와 교체 가능한 거리 스페이서를 사용하되 최종 길이는 반복성 시험 뒤 확정한다.
- SEN0334 온습도는 본체 옆 통풍구 안쪽에 두어 외기와 통하게 하고 물방울·직사광은 막는다.
- SEN0308 토양수분 프로브는 한 개만 사용한다. 이동 중에는 230 mm 폭 케이스 바깥에 175 mm 프로브를 가로로 묶고, 측정할 때 분리해 흙에 삽입한다. 전자부와 커넥터는 흙·물 밖에 둔다.
- 센서 케이블은 본체 안이나 보호 슬리브 한 줄로 정리하고 각 출구에 당김 방지를 둔다.

권장 사용 순서는 `앱에서 대상 선택 → 후면 카메라로 사진 촬영 → 같은 잎/과실에 전면 헤드를 맞춰 광학·표면온도 측정 → 토양 프로브 삽입 측정 → 같은 검사 ID로 저장·전송`이다. 토양 측정이 필요 없는 시험에서는 앱이 해당 값을 `null`로 기록하며 임의로 0을 넣지 않는다.

이 휴대형 외형은 기구 설계 초안이다. 공개 치수 계산은 [HARDWARE_FIT_CHECK](HARDWARE_FIT_CHECK.md)에 기록했다. 휴대폰 케이스 포함 폭, EVA 케이스 내부, 아래 가로대의 실제 스트랩 위치를 재고 통과한 뒤 조립한다. 핀·전압·주소는 아래 전기 연결표를 그대로 따른다.

### 공구 없이 직접 만드는 시제품 구조

위 그림의 매끈한 권총형 외장은 사용 형태를 보여 주는 개념도이며 그대로 제작하는 설계도가 아니다. 제출 기간 안에 직접 조립할 시제품은 드라이버·드릴·납땜 없이 다음 순서로 만든다.

1. 휴대폰 케이스 포함 폭이 50.8~88.9 mm인지 잰 뒤 Ulanzi U-Rig Pro의 내장 클램프에 끼운다.
2. UNO에 DFR0265를 핀 위치에 맞춰 손으로 수직 장착한다. UNO·확장판과 DFR0759는 절연판에 벨크로로 고정하고, 절연판과 EVA 하드 케이스 안쪽만 듀얼락으로 고정한다.
3. 내부가 166×84×45 mm 이상인 케이스를 U-Rig Pro 아래 가로대의 뒤/아래에 T형 벨크로 타이 두 개로 감아 고정한다. 중앙 촬영 공간 안에 억지로 끼우지 않는다. 전용 케이블 구멍이 없으므로 뚫지 않고 지퍼를 케이블 두께만큼만 열어 USB와 센서 케이블을 빼낸다.
4. U-Rig Pro 위 콜드슈에 미니 볼헤드를 끼우고 손노브로 조인다. 그 위에 PT-3 확장판을 손으로 돌려 고정한다.
5. SEN0364와 SEN0206 뒷면을 PT-3 위에 듀얼락으로 나란히 붙인다. 측정 창과 커넥터를 막지 않는다. 두 센서는 같은 잎이나 과실을 향하게 볼헤드 각도를 손으로 조정한다.
6. SEN0334는 케이스 밖의 벨크로 고리에 고정해 공기가 통하게 한다. SEN0308은 마른 상태에서 케이스 바깥 전면에 가로로 타이 두 개를 사용해 보관하고 측정할 때만 풀어 화분마다 옮긴다.
7. Gravity 완성 케이블은 편조 슬리브 한 줄로 묶는다. 슬리브 끝은 재사용 벨크로 타이로 잡아당김을 막는다.

이 구성에는 십자드라이버·드릴·리머·볼트·납땜이 필요하지 않다. 듀얼락 접착면을 닦을 마른 천과 가위만 있으면 되며, 벨크로 타이가 맞는 길이면 가위도 필요 없다. 케이스는 지퍼 틈으로 케이블을 빼므로 방수 장치로 간주하지 않는다. 센서 보드가 밖으로 노출되는 시제품이므로 물을 주는 동안에는 장치를 떼어 둔다. 구매 상한과 링크는 [PURCHASE_PLAN](../../docs/PURCHASE_PLAN.md)에 정리했다.

| 구성 | 연결 | 전원/주소 |
|---|---|---|
| UNO R4 Minima + DFR0265 | UNO에 확장판 장착 | 5V 보드, 외부 전원을 임의로 중복 연결하지 않음 |
| SEN0308 토양수분 | 확장판 A0/VCC/GND, 추가 GND선은 제조사 배선 준수 | 공급 3.3–5.5V, 출력 0–2.9V |
| DFR0759 | 확장판 I2C 단자에 Gravity 완성 케이블 | 전원/GND/SCL/SDA 분배, 주소 변환기 아님 |
| SEN0334 온습도 | 분배판 | 3.3–5.5V, 주소 0x44 또는 0x45. 현재 펌웨어는 두 주소를 탐색하며 2026-11-13 실물은 0x45에서 응답 |
| SEN0364 광학 | 같은 분배판 | 3.3–5V, 주소 0x39 |
| SEN0206 표면온도 | 같은 분배판 | 3.3–5V, 기본 주소 0x5A |

세 I2C 센서의 주소는 중복되지 않는다. 센서는 각 1개를 연결하며 같은 모델을 추가할 때는 주소 충돌을 다시 검토한다. 완제품 Gravity 모듈·해당 연결 케이블을 사용한다. 헤더 없는 유사 breakout 제품으로 바꾸고 납땜을 요구하지 않는다. 공급품 버전·케이블 양 끝과 VCC/GND/SCL/SDA 순서를 주문/조립 전에 대조한다.

휴대폰은 USB host 역할로 UNO에 연결하고 앱이 USB 데이터와 사진을 묶어 서버로 전송한다. 무선통신은 휴대폰이 담당한다. UNO에 Wi-Fi 모듈이나 두 번째 제어보드를 추가하지 않는다. 센서 펌웨어와 Android USB 수신 코드는 개발해야 하며 케이블만 연결하면 앱 결과가 나오는 단계가 아니다.

## 구현/실물 확인 순서

1. 휴대폰과 모든 전원을 분리한 상태에서 UNO R4 Minima의 핀과 DFR0265 소켓을 한 줄씩 맞춘 뒤 수직으로 눌러 적층한다. 핀이 한 칸 밀리거나 휘지 않았는지 옆에서 확인한다.
2. DFR0265 전압 선택을 5V로 맞춘다. DFR0265의 I²C 단자 전원은 제조사 문서상 5V이며 SEN0334·SEN0364·SEN0206의 허용 공급 범위 안이다. 휴대폰 USB와 별도 외부전원을 임의로 동시에 연결하지 않는다.
3. SEN0308은 빨강을 VCC 5V, 노랑을 A0, 제조사 배선도에 있는 검정 두 가닥을 모두 GND에 연결한다. 방수 프로브만 흙에 넣고 커넥터와 전자부는 물·흙 밖에 둔다.
4. DFR0265 I²C 단자와 DFR0759 입력을 Gravity 완성 케이블로 연결한다. DFR0759는 USB 허브나 주소 변환기가 아니라 VCC/GND/SDA/SCL을 나누는 수동 분배판이다.
5. DFR0759 출력에 SEN0334, SEN0364, SEN0206을 하나씩 연결한다. 커넥터의 VCC/GND/SDA/SCL 표기를 양쪽에서 확인하고 맞지 않는 방향으로 힘주어 꽂지 않는다.
6. 내부 실측을 통과한 케이스에 UNO·DFR0265·DFR0759를 절연판과 벨크로로 고정한다. SEN0334는 물방울과 직사광을 피하면서 공기가 통하는 바깥 고리에 두고, SEN0364와 SEN0206은 PT-3 위에서 같은 잎이나 과실을 향하게 한다.
7. 지퍼 틈으로 나온 USB-C·센서 케이블에 벨크로 타이로 당김 방지를 만들고, 케이블이 지퍼에 눌리지 않게 한다. 케이블 출구는 실물 배치 뒤 정한다.
8. 휴대폰을 마지막에 연결한다. 먼저 I²C scan에서 0x39, 0x44 또는 0x45, 0x5A를 확인하고 센서를 하나씩 읽은 뒤 전체 동시 읽기를 시험한다.
9. USB host 지원 휴대폰에서 권한, 실제 수신, 총 소비전류, 분리·재연결을 시험한다. 전원이 불안정하면 임의 부품을 추가하기 전에 소비전류와 USB 역할 협상을 기록한다.
10. 보정 전 `soil_index`는 null이다. 광학 게인·적분시간·조명·거리와 표면온도 측정 거리를 기록하고, 같은 조건의 반복성 결과가 나온 뒤 데이터 계약을 확장한다.

전자저울·당도계·별도 유료 서버/저장소는 현재 필수 구매항목이 아니다. 서버의 DB/사진 저장 기능은 필요하며 로컬 PC 저장부터 개발할 수 있다. 추가 IR 광원을 검증된 필수품으로 간주하지 않는다. SEN0364의 내장 LED로 시작하되 근적외선 측정의 유효성이 확보됐다고 쓰지 않는다.

v0.1.0 USB/검사 계약은 기본 토양수분·온습도만 정의한다. 추가 센서를 실측으로 포함하기 전 계약의 확장 필드·단위·결측·측정조건을 합의하고 버전을 올리며 앱/서버/AI를 함께 갱신한다.

## 제조사 근거

- [UNO R4 Minima](https://docs.arduino.cc/hardware/uno-r4-minima/)
- [DFR0265](https://wiki.dfrobot.com/dfr0265/), [DFR0759](https://www.dfrobot.com/product-2179.html), [Gravity 케이블](https://www.dfrobot.com/product-1581.html)
- [SEN0308](https://wiki.dfrobot.com/sen0308/), [SEN0334](https://wiki.dfrobot.com/sen0334/), [SEN0364](https://wiki.dfrobot.com/sen0364/), [SEN0206](https://wiki.dfrobot.com/sen0206/)
- [I2C 주소 목록](https://github.com/DFRobot/I2C_Addresses), [MLX90614 기본 주소](https://github.com/DFRobot/DFRobot_MLX90614/blob/master/DFRobot_MLX90614.h)
- [Android USB host](https://developer.android.com/develop/connectivity/usb/host)
- [U-Rig Pro 치수와 클램프 범위](https://www.bhphotovideo.com/c/product/1487529-REG/ulanzi_0673_u_rig_pro_smartphone_video.html/specs), [U-Grip Pro 구성 확인](https://www.herogear.com.au/ulanzi-u-grip-pro-camera-handle-grip-with-1-4-20-t)
