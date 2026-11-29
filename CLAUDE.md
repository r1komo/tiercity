# tiercity — 작업 안내 (Claude Code용)

Forge 1.20.1 월드 생성 모드. 소녀종말여행(Girls' Last Tour)의 층상 도시를 재현한다.
사용자는 마인크래프트 모딩/빌드 지식이 없다. 설치, 빌드, 로그 확인은 단계별로 쉽게 안내한다.

## 응답 규칙 (사용자 지정)
- 항상 한국어로 답한다.
- 코드를 보여줄 때 파일 전체가 아니라 바뀐 부분만, 나머지는 `// ... 기존 코드 ...`로 생략한다.
- "설명해 줘"라는 요청이 없으면 코드 동작 설명은 생략한다.
- 여러 파일이나 수백 줄 이상을 작성할 때는 먼저 파일 목록과 핵심 로직을 요약하고, "진행해" 승인을 받은 뒤 진행한다.

## 빌드 / 배포
- 로컬 빌드: `gradlew.bat build` (Windows) 또는 `./gradlew build`. JDK 17 필요(없으면 `winget install EclipseAdoptium.Temurin.17.JDK`).
  결과 jar: `build/libs/tiercity-<버전>.jar` → 사용자의 마인크래프트 `mods` 폴더에 복사.
- 테스트 실행: `gradlew.bat runClient` (개발용 클라이언트가 바로 뜸).
- CI: `main`에 push하면 GitHub Actions(`.github/workflows`)가 빌드하고 `tiercity-jar` 아티팩트를 올린다.
- 버전은 `build.gradle`과 `src/main/resources/META-INF/mods.toml` 두 곳을 함께 올린다. 커밋 메시지는 `v0.xx: 변경 요약`(한국어).
- 커밋 작성자: r1komo.

## 생성 로직 검증 하네스 (마인크래프트 없이)
- `python tools/harness/run.py Phase1 FxCheck DiagChk` — 순수 생성 함수만 스텁(MC 클래스 최소 구현)과 함께 컴파일해 통계를 출력한다.
- 공유 소스: CityLayout, DistrictLayout, FacilityLayout, Fixtures, Landmarks, StartComplex, TierCityConfig (run.py가 src에서 복사).
- 새 `Blocks.XXX`를 쓰면 `tools/harness/stubs/net/minecraft/world/level/block/Blocks.java`에 필드를 추가해야 컴파일된다(`python tools/harness/sync_stubs.py`가 공유 소스를 훑어 빠진 필드를 넣어 줌). 방향 같은 속성이 필요한 블록은 `Fixtures`의 주입 칸(+ 시험용 대체 블록)으로.
- 주요 테스트: BaseGap(판 표면 높이 차, 랜드마크 기초와 둘레 땅 높이 차: 비탈 뒤 사원·기지 2, 시설 1),
  Phase1(건물·침범·성능), FxCheck(배관·전선이 벽에 붙는지), DiagChk(전봇대 높이·완목·연결 통계), Walk(시작 배관 공간에서 출구까지 걸어갈 수 있는지 BFS), PoleDbg, Seeds, Mem, Vox(+iso.py/render.py 렌더).
- 시설층(layers=4 필요): FacCheck(종류별 칸 수, 위층/광장 침범, 철로·열차, 속도. 인자 `x z N`을 주면 위에서 본 글자 지도), FacSec(공장 홀·야적장 단면 글자 그림). Phase1/FxCheck는 layers=3이라 시설층을 안 봄.
- 하네스 출력이 깨져 보이면(한국어) 숫자만 보면 된다. Phase1 기준(v0.38): 위층 침범 0, 광장 침범 0, 건물 속 빈틈 0. FacCheck 기준: 위층 침범 0, 광장 침범 0.
- 변경 후 Phase1과 FxCheck의 침범/벽 미접촉 수치가 늘지 않았는지 확인한다.

## 구조 요약
- `LayeredCityChunkGenerator`: 커스텀 청크 생성기. 컬럼 단위 순수 함수(CityLayout, DistrictLayout, Landmarks, StartComplex)를 호출. ThreadLocal 캐시 사용.
- 상수: LEVEL_BASE 224, LAYER_SPACING 160, 높이 768. k0 = 폐허층, k1 = 도시층(밝은 주거), 마지막 층 = 눈 덮인 최상층(검은 모노리스).
- 시작: 0층 판 아래 400×400 배관 공간(StartComplex). 바닥 없음, 어두움(PipeFog, TierCityEffects). 배관을 갈아타며 오르면 정비 발판 → 나선 통로 → 지상 오두막. WindHint가 출구 방향을 "바람" 문구로 알려 줌.
- 커스텀 블록은 정적 홀더(Landmarks.statue*, Fixtures.*)에 `TierCityMod.injectStatueBlocks()`로 주입. 방향 인덱스: 0 S, 1 N, 2 E, 3 W.
- 전선: `pole_crossarm`/`wire_anchor`의 `WireBlockEntity`(`long[] Targets`)를 월드젠이 `setBlockEntityNbt`로 기록, 클라이언트 `WireRenderer`가 현수선 리본으로 그림. 대상이 허공이면 늘어진(끊어진) 전선.
- 전봇대(v0.37): 높이 24~45, 완목은 꼭대기에 1~3개(2칸 간격). 완목 0은 같은 줄 다음 + 가끔 길 건너 뒤, 1은 길 건너 앞, 2는 길 건너 더 먼 앞. 끊어진 선 2층 8%, 1층 30%.
- 시설층(v0.38, `FacilityLayout`): 4층 구성의 k2. 도로망은 휘지 않는 격자(outskirt 0), 전봇대 없음, 가로등은 대부분 꺼짐. 구획마다 서쪽·북쪽 가장자리에 고가 배관 랙(Rack), 군데군데 길을 건너는 배관 다리(Span, `Overhead`라서 아래 도로가 그대로 남음). 안쪽은 공장(Hall: 톱날 지붕·크레인·기계) / 탱크 단지(Tank+PipeRun) / 화물 야적장(Yard+창고) / 컨테이너(Boxes) 중 하나 + 작은 탱크·굴뚝(Stack). 큰길 40%는 복선 철로(RailCol, 선로 lat ±2, 교차로 사이 구간마다 35% 확률로 멈춘 열차). 화차 모델은 `carBlock`(CAR=10칸: 9칸 차체 + 연결기). 철로 블록은 `Fixtures.rail`에 주입.
- 시설층 랜드마크(v0.39, `FacilityLayout.FacSite`): 사원/공군 기지처럼 768 탑 격자 칸 한가운데에 놓인다(칸마다 발전소 14%, 사물함 묘지 12%, 기차역 14%). 발전소 = 냉각탑(`Cooling`, 쌍곡면, 아래 다리 사이로 출입, 바닥 냉각수) 2~4기 + 터빈 홀 + 배관 랙 + 굴뚝 2. 사물함 묘지 = 십자 통로, 줄지은 사물함(일부 쓰러짐), 검은 기념비. 기차역(`Station`, `Overhead`) = 철로 큰길 위에 걸친 승강장·선로 지붕·시계탑 역사(도로·선로·열차는 그대로). 구획 시설은 `overlapsSite`로 랜드마크를 피한다. `/tiercity locate powerplant|lockers|station`.
- v0.40 추가 랜드마크(칸마다 박물관 8%, 수조 시설 8%, 잠수함 독 7%, 코어 탑 3%, `FacSite.lu/lv` 지역 좌표, ux로 회전): 박물관(기단·현관 기둥·박공, 가운데 홀 뼈 블록 공룡 골격, 전시실 유리 덮개 진열대), 수조 시설(유리 수조 8개: 모래·수중등·가짜 잉어·금속 수초, 둘레 통로), 잠수함 독(높은 부두 안 물, 반쯤 잠긴 검은 잠수함·위 해치로 출입, 문형 크레인), 코어 탑(빛나는 코어, 세로 틈, 바깥 나선 경사로, 위층 아랫면 바로 아래까지 닿음 → 침범 검사에서 제외). locate: museum|aquarium|submarine|core.
- 하네스 FacSites: 기본 설정(4층)에서 랜드마크 개수, 발전소 위층 침범, 냉각탑·역 단면, 사물함 묘지 평면.
- 자원·루트(v0.41): 아이템 전투식량(`ration`, 음식 8/0.8), 연료통(`fuel_can`, 탈것 연료). 생성 코드가 `Fixtures.barrel()`(위를 본 통)을 놓으면 생성기가 층별 루트 테이블(`data/tiercity/loot_tables/chests/ruins|city|facility|summit`)을 블록 엔티티에 기록. 통 자리: 1·2층 건물 1층 내부, 공장 홀 벽가, 사물함 묘지 일부 사물함, 유개 화차 짐칸. `DistrictLayout.lootSpot`(4칸 격자에 하나). 하네스 LootCheck: 층별 통 수와 공중에 뜬 통.
- 탈것(v0.42): `HalftrackEntity`(케텐크라트풍, 2인: 운전석 + 뒤를 보는 뒷좌석). 보트처럼 운전자 클라이언트가 움직이고(W/S, A/D, 한 칸 턱 넘기), 서버는 연료(연료통 1개 = 6000틱, 최대 4개)와 전조등(`DynamicLights.beam`, 키 = 엔티티 UUID)을 처리. 아이템 `halftrack`(남은 연료를 NBT로 유지), 시작 지급품(v0.50부터 제작법·루트 없음). 모양·텍스처는 `tools/textures/make_halftrack.py` 하나가 정함(v0.52~, 아래 참고). 루트 테이블은 `tools/loot/make_loot.py`로 다시 만든다.
- 템플릿 구조물(v0.43): `data/tiercity/structures/{ruins|city|facility|summit}/*.nbt`(층 역할 = `LayeredCityChunkGenerator.lootTable`)를 `TemplateSites`(순수, 176칸 격자의 30%, ±7 발자국이 빈 땅이고 높이 차 ≤1)에 `TemplatePlacer`가 `applyBiomeDecoration` 단계에서 청크별로 잘라 놓는다(공기 무시, 회전 무작위, 15x15 넘으면 건너뜀). 기본 템플릿은 `tools/structures/make_templates.py`가 만든다(야영지, 전차 잔해, 자판기, 망루, 돌무덤). 사용자가 구조물 블록으로 저장한 .nbt를 같은 폴더에 넣으면 자동으로 섞인다. 하네스 TplCheck.
- 실행 확인: `gradlew.bat runGameTestServer`(창 없음, EULA 불필요)로 등록·루트 테이블·제작법 로딩 오류를 볼 수 있다. 월드 생성은 하지 않음.
- 주의: 회색 콘크리트(GRAY_CONCRETE) 맨 위에는 눈이 안 쌓인다(비행기 동체 블록과 같은 상태라 `structSnowBlocked`에 걸림). 눈이 쌓여야 할 지붕은 다른 블록을 쓸 것.
- 클라이언트 연출: TierCityEffects(환경광 낮 0.3/밤 0.1, 판 아래 하늘 숨김), PipeFog, SkyWindowRenderer, 손전등(FlashlightItem + DynamicLights).

## 로드맵 (사용자와 합의한 순서)
1. ~~3층 시설층 기본: 공장 홀, 고가 배관 랙, 철로와 화물열차, 어두운 조명~~ (v0.38 완료, 게임 안 확인은 아직)
2. ~~3층 랜드마크: 발전소 냉각탑, 사물함 묘지, 기차역 + `/tiercity locate`~~ (v0.39 완료). ~~이후 박물관, 수조 시설, 잠수함, 코어 탑~~ (v0.40 완료). 게임 안 확인은 모든 요소 완성 후 사용자가 한꺼번에 한다.
3. ~~자원·루트~~ (v0.41) → 4. ~~케텐크라트풍 탈것(DynamicLights 헤드라이트)~~ (v0.42) → 5. ~~템플릿 구조물~~ (v0.43) → 6. 마무리 다듬기(v0.44: 전선·철로. 게임 안 확인 뒤 나온 문제를 여기서 계속)

## 다듬기(v0.44)
- 끊어진 전선 끝이 벽 속에 박히던 것(28/2935) 수정: 끝이 블록 속이면 짧게 줄이고 안 되면 생략. 골목 전선은 배관/다리와 끝이 겹치면 생략. 하네스 WireEnd(박힘 0이어야 함). FxCheck 2층 전선 수 311 → 269는 이 때문.
- 시설층 철로를 광산 수레로 탈 수 있게: 선로 높이 = 앞뒤 5칸 판 높이 - 거리의 최댓값(둑, 자갈로 메움), 한 칸 높은 이웃 쪽으로 오르막 철로(`Fixtures.railUp`). 하네스 RailRide: 끊김(2칸 이상) 335 → 36, 이어진 구간 평균 293칸.

## 1차 게임 확인 반영(v0.45)
- 끊어진 전선: 상대가 완목/연결점이 아니면 `WireRenderer`가 `Dangle`로 그림(끊긴 쪽으로 조금 뻗다 아래로 늘어지고, 땅에 닿으면 남는 길이는 눕고, 공중 부분은 바람에 흔들림. 매 프레임 다시 계산).
- 박물관·수조 시설: 지붕이 뚫린 칸에는 매달린 등을 두지 않음.
- 시설층 랜드마크 비율: 발전소 12, 사물함 10, 기차역 14(근처 철로 큰길이 없으면 잠수함 독/코어 탑), 박물관 8, 수조 8, 잠수함 독 10, 코어 탑 10(%). locate는 반경 40칸(768) 탐색, 결과를 누르면 `/tp` 명령이 채워짐, 못 찾으면 진단(칸 수, 종류별 개수, seed)을 채팅과 로그에 출력. 하네스에서는 모든 시드에서 찾아졌으나 사용자 게임에서 "없습니다"가 나왔음(원인 미확인 → 다음 확인 때 진단 줄을 받을 것). 하네스 LocSim.
- 1·2층 공터 줄임(빈 부지 확률: 2층 밀집 0, 성김 4%, 열린 구역 18% / 1층 0, 8%, 25%), 건물 사이 틈은 붙은 건물 없이 2~11칸(`gapWidth`).
- 골목 전봇대(시험, Fx type 5, `alleyPoles`): 폭 5칸 이상 골목 가운데 줄, 16~21칸 간격, 양옆 건물보다 낮게, 완목 1~2개를 이웃 전봇대와 골목을 따라 연결(배관·다리·전선·가로등과 걸리면 생략, 끊어짐 1층 30%/2층 8%). 하네스 AlleyPoles.
- 조명 전용 블록 12종(`LampBlocks`, 상태는 `Fixtures.streetLamp/floodLight/pendantLamp/wallLight/ceilingLight(lit)`, `headlight/underwaterLight/coreLight/runwayLight/floorLight/wallSconce/postLantern()`; 눈 판정은 `Fixtures.isLamp`). 텍스처·모델·블록 상태는 `tools/textures/make_lamps.py`로 다시 만든다. 개구리불은 박물관 전시품에만 남음.
- 2층 아파트 불 켜진 창: 창은 그냥 유리, 창 칸(3칸) 단위 10%가 켜진 방이고 그 창 바로 안쪽 천장에 형광등(`litBay`/`litBehind`).
- 하네스 기준(v0.45): FxCheck 벽 미접촉 1층 1/368, 2층 14/2993(골목이 늘어 배관 수가 늘었고 비율은 그대로), WireEnd 박힘 0, Phase1 침범 0.

## 2차 게임 확인 반영(v0.46)
- locate core 실패 원인: 사용자 게임의 판이 작음(진단: 3층 전체에 랜드마크 16개 → 반지름 약 2000 설정). 작은 판에서는 드문 종류가 0개일 수 있었음.
  → `FacilityLayout.forced`: 세계마다 한 번, 판 가운데에서 가까운 칸부터 7종을 하나씩 '반드시 이 종류'로 정함(큰 것부터). 반지름 2000~15000 모두 7종 확인(LocSim). 진단 줄에 radius/r3도 출력.
- 끊어진 전선: 연결점에서 곧장 아래로 늘어짐(옆으로 0.45칸 이하). 길이는 땅까지 높이의 55~125%라 일부는 끝이 땅에 닿아 눕는다(최대 3칸).
- 케텐크라트: 가속 시 최고 속도에 빠르게 붙고(0.11 비율), 손을 떼면 땅에서 매 틱 0.8배(1초 안에 정지), 뒤로 키는 브레이크 후 후진, 제자리 선회.
- 길가 전봇대 정돈: 길 한쪽 줄마다 높이(26~39)와 완목 수(2~3)를 정하고 전봇대마다 0~3칸만 흔들림. 완목 0·1은 같은 줄 다음 전봇대로 나란히, 2는 30%만 길 건너. 맨 아래 완목은 입구가 ±16칸 안인 골목의 길 쪽 끝 전봇대로 이어짐(`alleyPoleNear`, 배관·다리·건물에 걸리면 생략). 하네스 AlleyPoles의 street->alley(약 200/1400x1400).
- 볼트액션 소총(`RifleItem`, 우클릭 즉시 판정 96칸, 피해 14, 1.2초 재장전, 소총탄 소모, 반동·연기·노리쇠 소리), 소총탄(구리+화약+쇳조각+종이 → 6발), 빈 깡통(`CanBlock`, 세워 두고 쏘면 튕겨 날아가 아이템이 됨, 쇳조각 3 → 2개). 루트: 탄은 1·2·3층, 깡통은 1·2층. 텍스처·모델은 `tools/textures/make_rifle.py`.

## 소총 조작·모델(v0.47)
- 조작: 우클릭을 누르고 있으면 조준(`RifleItem.use` → startUsingItem, UseAnim.SPYGLASS, 시야 0.55배 `client/RifleClient.onFov`), 왼쪽 클릭으로 사격.
  조준 중에는 바닐라가 왼쪽 클릭을 버리므로 `RifleClient.onTick`(틱 시작)에서 클릭을 먼저 꺼내 반동·연기를 보이고 `TierCityNetwork.FireRifle`을 서버로 보냄 → 서버 `RifleItem.fire`가 판정. 소총을 든 채 왼쪽 버튼은 블록을 캐지 않음.
- 모델: `models/item/rifle.json`은 separate_transforms(인벤토리 2D `textures/item/rifle.png`, 그 밖에는 3D `models/item/rifle_3d.json` + `textures/item/rifle_3d.png`).
  rifle_3d는 사용자가 Blockbench(Java Block/Item)로 직접 다시 만든다. `make_rifle.py`는 rifle_3d.json이 없거나 `--3d`일 때만 기본 모델을 다시 씀(사용자 작업 덮어쓰기 방지).

## 소총 조준·사용자 모델(v0.48)
- `rifle_3d.json`은 사용자가 Blockbench로 만든 모델(66개 요소). UV·텍스처는 `tools/textures/rifle_uv.py`가 요소 이름(handguard/wrist/butt = 나무, charging = 밝은 쇠, trigger*/butt_plate = 검은 쇠, 나머지 = 청색 쇠)으로 다시 펴고 256x256 `rifle_3d.png`를 그린다(나뭇결은 z 방향으로 이어짐). 모양을 고친 뒤 이 스크립트를 다시 돌리면 됨. 모양·display는 건드리지 않음.
- 1인칭 조준(`client/RifleHand`, `IClientItemExtensions.applyForgeHandTransform`): 가늠자 홈(REAR 8, 9.025, 10.375)과 가늠쇠(FRONT 8, 9.0, -10) 선을 눈앞 0.32블록에서 화면 가운데로 맞춤. 모델의 firstperson 표시값을 실행 중에 읽어 되돌리므로 Display를 바꿔도 조준선 유지. 4틱에 걸쳐 평소 자세와 보간, 조준 중 십자선 숨김, 쏠 때 총이 살짝 뒤로 튐. 가늠자·가늠쇠 위치를 옮기면 REAR/FRONT만 고칠 것.

## 소총 자세·블록 아이템·최적화(v0.49)
- 소총: 인벤토리도 3D(`rifle.json` = parent rifle_3d, gui 표시값 [90,-45,90] 0.5배, `gui_light: front`). 1인칭 평소 자세는 `RifleHand.hip`(오른쪽 아래에서 비스듬히, GRIP/HIP_POS/HIP_DIR/HIP_UP), 모델의 firstperson 표시값은 무시됨. 3인칭은 조준하지 않으면 등에 멤(`client/RifleBackLayer`: 플레이어 렌더 레이어 + 소총 모델을 감싸 3인칭 손 위치에서 빈 모델, 팔은 `getArmPose` EMPTY). 조준 중 마우스 민감도 절반(설정값을 잠시 바꿨다가 되돌림, 로그아웃 때도 복원).
- 모드 블록 37종 모두 BlockItem + 자기 자신을 떨구는 루트 테이블(`loot_tables/blocks`), 아이템 모델은 블록 상태의 첫 모델(등은 켜진 것). 켜고 끄는 등 5종은 우클릭으로 전환. 크리에이티브 전용 탭 `itemGroup.tiercity`(아이콘 소총, 모든 아이템), 바닐라 탭에서는 뺌.
- 최적화(WireRenderer): 밝기를 1초마다만 읽음(캐시), 64칸 밖은 마디 5개짜리 거친 전선·끊어진 선은 흔들지 않음, 상대 청크가 없어 덜 만든 전선은 매 프레임이 아니라 1초마다 다시 만듦, 렌더 상자 캐시. 월드 생성은 청크당 약 2~3.4ms(하네스 Phase1)로 병목 아님.

## 루트·시작 지급(v0.50)
- 소총·손전등·케텐크라트는 통에서 나오지 않음. 처음 들어올 때 한 번(`TierCityEvents.giveStartKit`, 영구 태그 `tiercity_kit`): 소총, 손전등, 케텐크라트(연료 0), 소총탄 5, 전투식량 2, 빈 깡통 3, 연료통 4. 케텐크라트 제작법 삭제, 소총탄 제작법에 종이 추가.
- 루트: 석탄 → 화약(1층 1~2, 3층 1~3), 썩은 살점·철로·사슬·광산 수레 제외(레드스톤은 손전등 제작용으로 남김).
## 케텐크라트 짐칸(v0.51)
- (v0.52) 모델을 원작 사진(넨도로이드 모어·피규어) 기준으로 다시 만듦: 모래색 차체, 앞 오토바이 바퀴(살)·포크·둥근 전조등·흙받이, 운전석·그릴 엔진 덮개, 뒤 짐칸 난간·담요, 궤도 위 양옆 수납함(회색 드럼·수통), 엇갈린 큰 바퀴(구멍/살, 궤도 바깥면은 고리만 칠하고 가운데 투명), 뒤 받침대 검은 드럼 2개. `make_halftrack.py`가 상자 목록(`client/HalftrackShape.java`, 자동 생성)과 256x352 텍스처를 함께 만든다(텍스처 2배 해상도 → 모델 K=2배, 렌더러가 1/K). 3D 위치로 칠하므로 상자를 옮겨도 무늬가 따라감. `--preview 파일.png`로 4방향 미리보기. 연료 부품 fuel1~4 = 뒤 드럼 2 → 양옆 수납함 드럼. 짐칸 바닥 0.8125, 운전석 탑승 높이 0.52.
- (v0.53) 텍스처 겹침 정리: 모든 상자 좌표는 0.5 단위(K=2에서 텍셀 경계와 맞음), 같은 평면에서 겹치는 면을 없앰(겹칠 수밖에 없는 궤도 판 옆면은 한 색). 무한궤도는 위·아래 판 + 앞뒤 둥근 끝 5조각씩(`tread`), 바퀴는 x 층을 나눔(안쪽 살 7.5~8 / 바깥 구멍 8.5~9.5 + 축 머리 / 기동륜·유동륜 9.5~10), 뒤에 어두운 판. 렌더러가 0.02 띄워 땅과 깜빡임 방지. (v0.55) 앞바퀴 네모 테두리 제거(타이어 = 둥근 12조각 `tire`), 궤도 끝 조각을 2.5로 줄여 서로 안 겹치게, 바퀴 축 머리와 유동륜 층 분리(기동륜·유동륜 x 10~10.5).
- `interactAt`: 중심에서 뒤로 0.3칸 넘게 누르면 짐칸. 우클릭 = 보관함 27칸(`ChestMenu.threeRows`), 웅크려 우클릭 = 잠(밤·근처 몬스터 검사 → `startSleeping(차 위치)` 후 짐칸으로 옮김, `updateSleepingPlayerList`). 침대 검사는 `SleepingLocationCheckEvent`에서 근처 차가 있으면 ALLOW, 깨면 `standUp`(차 뒤/옆 빈자리). 누운 방향은 클라이언트 `HalftrackRenderer.SleepPose`가 차 방향으로 돌림.
- 보이는 짐: 보관함 앞쪽 6개(1개씩)를 `CARGO_SHOWN`(CompoundTag)으로 보내 짐칸 위 2x3 자리에 그림(블록은 작은 상자, 아이템은 눕힘). 회수하면 짐은 아이템 NBT `Cargo`에 남고, 부서지면 쏟아짐. 뒷사람은 짐칸 위(0.3 높게).
## 카메라(v0.54)
- `CameraItem`(사진 번호 목록 NBT `Photos`, 최대 32), `PhotoItem`(NBT `Photo`), `PhotoStore`(서버, 월드 폴더 `tiercity_photos/<16진수>.png`).
- 클라이언트 `CameraClient`: 우클릭 = 뷰파인더(손·HUD 숨김, 검은 테두리의 4:3 틀, 모서리 표시, 배율·장수), 휠 = 줌 1~6배(FOV), 왼쪽 클릭 = 셔터 → `RenderGuiEvent.Pre`(세계만 그려진 때)에 `Screenshot.takeScreenshot`으로 틀 안을 160x120 PNG(가장자리 살짝 어둡게)로 만들어 `PhotoPart` 30000바이트 조각으로 올림 → 서버가 저장하고 든 카메라에 번호 추가. 웅크려 우클릭 = `CameraScreen`(넘겨 보기, 인화 = 종이 1장 → 사진 아이템, 지우기는 목록에서만 빼고 파일은 남김). 엔티티(액자·차)를 보고 있으면 우클릭을 가로채지 않음. 누르고 있을 때 반복 방지는 `useWasDown`.
- 사진 이미지는 `PhotoTextures`가 필요할 때 `PhotoRequest`로 받아 DynamicTexture로 등록(로그아웃 때 해제). 사진 아이템은 `builtin/entity` + `PhotoItemRenderer`(BEWLR: 인화지 + 사진, 뒷면 흰 종이) → 인벤토리 썸네일·손·액자(fixed 1.6배)에 보임. 우클릭 = `PhotoScreen`.
- 모델·텍스처: `tools/textures/make_camera.py`(레인지파인더풍 3D 카메라, 빈 인화지). 제작법: 구리 1 + 유리판 1 + 철 5. 2층 통에서 드물게.
- (v0.55) 원작 설정화 기준 카메라 모델(회녹색 몸통·나사 앞판 위 45도 마름모 덮개와 렌즈·윗면 다이얼과 버튼·끈·뒷면 화면/뷰파인더/月 로고). 1인칭 `CameraHand`: 평소 오른쪽 아래, 우클릭하면 0.25초에 눈앞으로 올린 뒤 뷰파인더(`CameraClient.raise`, 다 올라가야 셔터·줌). 3인칭 `CameraLayer`: 손에 든 모습은 숨기고 평소 가슴에 멘 모습(팔 내림), 뷰파인더 중 얼굴 앞 + 두 팔 모은 `CameraHand.RAISED` 자세. 다른 사람 상태는 `CameraMode`(C2S) → `CameraPose`(S2C, 추적 중인 사람에게).
- 뷰파인더 UI(원작 화면 참고): 16:9 틀 모서리, 가운데 십자, 왼쪽 위 플래시(빗금 = 꺼짐, 번개 = 켜짐, 가운데 버튼으로 전환, 켜면 어두운 사진을 가운데부터 밝게), 오른쪽 위 남은 필름 수, 오른쪽 아래 7획 숫자 날짜(기기 시각, 년+1200.월.일.시.분), 왼쪽 아래 배율. 사진은 192x108(16:9), 예전 4:3 사진도 제 비율로 보임(`PhotoTextures.size`).
- 액자: `RenderItemInFrameEvent`에서 직접 그림(테두리보다 0.02 앞, 액자를 거의 채움) → 깜빡임 없음. 사진 목록은 카메라 뒷면 모양 화면.

## 3차 게임 확인 반영(v0.56)
- 세계 유형: 새 세계 만들기 화면을 처음 열 때 '층상 도시'로 골라 둠(`client/DefaultWorldType`, 기본값일 때만). 전용 서버는 server.properties `level-type=tiercity:layered_city`.
- 구조물 둘레 비탈(`DistrictLayout.apronTop`, `Landmarks.Piece.apronY`): 구획 건물(구획 전체가 가장 높은 땅에 맞춘 기초)·시설(홀·탱크·굴뚝·야적장·컨테이너)·사원/기지·시설층 랜드마크(역 제외) 둘레 12칸을 1칸에 1칸씩 내려가는 돌무더기로 메움(`Decor.pile`, 재질 `Decor.fill`). 골목 바닥은 구획 기초-1로 평평하게(2층 포장, 시설층 자갈). 사원·기지 둘레 높이 차 최대 10 → 2.
- 전봇대: 길가 간격 20 → 26, 골목 전봇대 10~14칸 간격(폭 4 이상, 빠짐 6/18%), 길가 → 골목 연결 범위 ±28, 골목 양끝 전봇대가 다른 방향 골목 전봇대(6~24칸)와 이어짐(`linkAlleys`, `Fx.to[j]`는 좌표 3개씩 여러 개). 광장·판 구멍·랜드마크 위에는 골목 전봇대 없음. 하네스 AlleyPoles: 골목 전봇대 약 3.3배, 연결 8배, 대상 없는 전선 0.
- 가로등: 큰길 `LIGHT_STEP` 12 → 30, 골목 가로등 10/14 → 26/30칸.
- 템플릿: 격자 112칸·45%, 칸마다 자리 후보 6곳(`TemplateSites.TRIES`). 큰길 위 차량 잔해(`roadSpot`, 교차로 사이 구간마다 55%, 차선에 길 방향으로) = 폴더 `{층}_road`(트럭·승용차). 새 템플릿: 트럭·승용차·검문소·야포(1층)·보급 상자·배관 토막(3층)·정류장(2층), 전차 다듬음.
- locate: 사원/기지는 정면 계단 앞 바깥 땅, 시설층은 서쪽 가장자리 앞의 실제 서 있을 높이로 이동(`TierCityCommands.standY`).
- 카메라: 1인칭 들어 올리기는 눈앞 0.48 거리에서 멈추고(가까이 오면 원근으로 늘어나 보였음) 끝 무렵 화면이 어두워졌다 뷰파인더가 밝아짐. 3인칭 평소 = 두 손으로 배 앞에 받쳐 듦(`CameraHand.HOLD`), 뷰파인더 = 손이 얼굴 앞 카메라 양옆(팔 xRot 머리-2.3). 플래시는 틱 시작에서 블록 고르기 키를 먼저 꺼내 씀(바라보는 블록이 없어도 됨).
- 음식: 전투식량 12(6칸)/0.6, 개량어 날것 4(2칸) / 구운 것 9(4.5칸), 따뜻한 수프 10(그릇 + 전투식량이나 개량어 + 물 양동이).
- 개량어(`ImprovedFish`, 떼 짓는 물고기, 양동이·생성 알): 수조 시설 수조·잠수함 독 물에 생성 때 놓임(`spawnOriginalMobs`, 사라지지 않음), 바이옴 water_ambient로도 드물게. 모델·렌더러 `client/ImprovedFishRenderer`, 텍스처 `tools/textures/make_furniture.py`.
- 잠수함 가구(`FurnitureBlocks`): 2층 침대(두 칸), 철제 캐비닛·탄약 상자(보관함 27칸 `LockerBlockEntity`, 생성기가 `chests/submarine` 루트를 넣음: 탄약·전투식량 많음), 식탁, 의자, 조종 패널. 모양·텍스처 `make_furniture.py`. 잠수함 안(`subInterior`): 뒤에서부터 기관실·침실·해치 사다리(이제 밖으로 나갈 수 있음)·식당·조종실(잠망경)·창고·어뢰실, 천장 배관과 형광등.
- 박물관: 지붕 난간, 가운데 홀 위 청동 갈빗대 유리 돔(첨탑, 매단 등), 정문 위 이름판, 기둥 회랑, 앞뒤 2층 회랑과 반 블록 계단, 공룡 둘레 차단 기둥과 긴 의자, 천장에 매단 고래 골격, 전시실 진열대 종류(유리 덮개·흉상·항아리·광물), 벽 설명판과 벽등.
- 열차: 맨 앞 기관차를 증기 기관차로(`locomotive`: 배장기·붉은 완충 보·전조등·연실·보일러 청동 띠·굴뚝·증기 돔·큰 동륜·운전실), 바로 뒤는 석탄차(`TENDER`).

## 게임 안 확인 목록(모든 요소 완성 후 사용자가 한꺼번에)
- 3층: 공장 홀 안 크레인·등, 톱날 지붕 눈, 철로를 광산 수레로 달리기(오르막·둑), 열차, 기차역 승강장 높이, 랜드마크 7종(`/tiercity locate ...`), 잠수함 해치, 코어 탑 경사로.
- 전리품 통이 열리고 층별 물건이 나오는지, 전투식량 먹기, 케텐크라트(놓기·타기·주유·전조등·턱 넘기·회수), 템플릿 구조물이 땅에 맞게 놓이는지.
- 끊어진 전선과 골목 전선이 블록에 박히지 않는지(하네스로는 0).
- v0.45: 늘어진 전선 흔들림, 조명 블록 12종 모양·밝기, 아파트 불 켜진 방, 골목 전봇대, locate 7종(실패 시 진단 줄).
- v0.56: 구조물 둘레 비탈 모양, 골목·길가 전봇대 망, 도로 위 차량 잔해 방향, 카메라 자세(1·3인칭), 개량어 모양·헤엄, 잠수함 가구 방향·사다리, 박물관 돔·회랑·고래, 증기 기관차.
