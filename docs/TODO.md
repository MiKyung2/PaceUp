# PaceUp — 할 일 (TODO)

> 살아있는 작업 문서. 완료 시 `[x]` 체크. 상세 설계는 [`../PRD.md`](../PRD.md),
> 구현 순서는 [`../IMPLEMENTATION_PLAN.md`](../IMPLEMENTATION_PLAN.md) 참고.

## 현재 상태 (2026-06-22)
- [x] Android Studio로 베이스 프로젝트 생성 (Empty Activity / Compose)
- [x] 빌드 성공 확인 (`BUILD SUCCESSFUL`, JBR 17)
- [x] 에뮬레이터(`Pixel_3a_API_34`)에서 앱 실행 확인 ("Hello Android!")
- 결정 사항: 하이브리드 멀티 모듈(`:app` + `:core:*` + `:feature:*`), build-logic 포함
- [x] **Phase 0 완료** — 멀티 모듈 뼈대 + build-logic 구성, `./gradlew build` 전체 성공
- 환경 메모: CLI 기본 JDK가 23이라 `gradle.properties`에 `org.gradle.java.home`=Android Studio JBR 17 고정. KSP+Room 채택(kapt 대신).

---

## Phase 0 — 하네스(멀티 모듈 뼈대) 구성  ✅ 완료

### 0.1 정리
- [x] 패키지명 `com.example.paceup` → `com.paceup` 변경
- [x] minSdk 24 → **26**, compileSdk/targetSdk 34 확인
- [x] `.gitignore`에 `local.properties`, `/build`, `/.gradle` 포함 확인

### 0.2 build-logic (관례 플러그인)
- [x] `build-logic/` 모듈 생성, `settings.gradle.kts`에 `includeBuild` 포함
- [x] 관례 플러그인 작성 (Gradle 8.4 한계로 모듈에서 `id(...)`로 적용):
  - [x] `paceup.android.application`
  - [x] `paceup.android.library`
  - [x] `paceup.android.library.compose`
  - [x] `paceup.android.hilt`
  - [x] `paceup.kotlin.library`

### 0.3 버전 카탈로그
- [x] `gradle/libs.versions.toml`에 의존성 추가: Hilt(2.48), Room(2.6.1),
      Coroutines(1.7.3), Lifecycle(2.7.0), Navigation-Compose(2.7.7), Media3(1.2.1), KSP

### 0.4 모듈 생성 (각 build.gradle.kts + 최소 스텁)
- [x] `:core:model` (순수 Kotlin) — Segment / Block / PaceColor / Training.flatten() + 단위 테스트
- [x] `:core:database` — Room DB 스텁 (placeholder 엔티티/DAO로 KSP 검증)
- [x] `:core:audio` — SoundEngine 스텁
- [x] `:core:timing` — PrecisionTimer 스텁
- [x] `:core:service` — PlaybackService 스텁 (+ `<service>` 매니페스트)
- [x] `:core:designsystem` — Theme/Color/Type 이동
- [x] `:feature:metronome` — 화면/ViewModel 스텁
- [x] `:feature:training` — 화면/ViewModel 스텁
- [x] `:feature:settings` — 화면/ViewModel 스텁
- [x] `:app` — Hilt Application, NavHost로 모듈 조립

### 0.5 권한 / 매니페스트
- [x] `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK`
- [x] `POST_NOTIFICATIONS`, `WAKE_LOCK`, `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`
- [x] `<service android:foregroundServiceType="mediaPlayback">`

### 0.6 검증
- [x] `./gradlew build` 멀티 모듈 전체 성공 (839 tasks, 단위 테스트 통과)
- [x] 에뮬레이터에서 앱 실행 + 화면 간 네비게이션 동작 확인 (Metronome → Training → Back)
- 환경 메모: 에뮬 렌더링 시 호스트 CPU 포화 주의 — Docker Desktop(8 CPU 예약) + AhnLab V3 실시간 검사가 빌드 산출물을 스캔하면 게스트가 CPU 기아로 시스템 앱 ANR("System UI/Messages isn't responding") 발생. V3 실시간 검사 일시중지하면 해소됨.

---

## 마일스톤 1 — 오디오/타이밍 토대 + 메트로놈
- [x] `:core:audio` 사운드 엔진(저지연 클릭/비프, 2종 구별음) — SoundPool + 런타임 WAV 합성(`ToneWavWriter`), CLICK 1000Hz·40ms / PACE_CUE 1600Hz·90ms
- [x] AudioFocus 요청 + 덕킹, focus 상실/회복 단일 처리 — `AudioFocusManager`(GAIN_TRANSIENT_MAY_DUCK, events Flow로 PAUSE/RESUME 단일화)
- [x] `:core:timing` 단조시계 기반 고정밀 타이머(절대시각 누적) — `PrecisionTimer.ticks()` + 단위 테스트
- [x] `:core:service` 포그라운드 서비스 + MediaSession + 알림 — `MetronomeEngine`(@Singleton, 재생 단일 소유) + `PlaybackService`(FGS mediaPlayback) + MediaSessionCompat + MediaStyle 알림 + MediaButtonReceiver(헤드셋 버튼)
- [x] 배터리 최적화 제외 요청 온보딩 — `onboarding/BatteryOptimizationOnboarding.kt`(첫 실행 시 AlertDialog 안내 → `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` 직접 요청, `PowerManager.isIgnoringBatteryOptimizations`로 게이트, SharedPreferences로 "나중에"/거부 시 1회만 노출). `:app:compileDebugKotlin` 성공 — 실기기 다이얼로그 동작은 아래 실기기 검증 항목에서 확인
- [x] 메트로놈 화면: 120~220spm(기본 180), +/− · 슬라이더 · 탭템포, 실시간 변경, 시각 펄스 — `MetronomeViewModel`(엔진 위임)/`MetronomeScreen`
- [ ] **실기기 검증**: 화면 끔/Doze, 음악 덕킹, 전화 자동 일시정지, 잠금화면 컨트롤  ← 실기기 필요(에뮬 불충분)
- 에뮬 검증 완료: FGS isForeground=true(type=mediaPlayback) / MediaSession addSession+Pushing to top / 알림 Pause→state=PAUSED + abandonAudioFocus / requestAudioFocus req=3(덕킹).
- 알림 권한: 앱 시작 시 POST_NOTIFICATIONS 요청(MainActivity). 정식 온보딩은 다음 항목에서.

## 마일스톤 2 — 트레이닝 입력 & 저장
- 진행: **데이터 레이어 완료** — Room 엔티티(`pace_color`/`training`/`block`/`segment`, FK CASCADE + position 정렬), `PaletteDao`/`TrainingDao`(@Relation @Transaction), 매퍼, `PaletteRepository`/`TrainingRepository`(저장 시 `withPaceSnapshots` 박제, 복제는 스냅샷 보존), `DatabaseModule`(Hilt), 첫 실행 시 `PaceUpApplication`에서 기본 팔레트 시드. 단위 테스트: 스냅샷 보존 + 매퍼 position 정렬/평탄화. `:core:database:test`/`:core:model:test`/`:app:compileDebugKotlin` 통과. **UI는 아래 항목에서.**
- [x] 전역 팔레트 CRUD(5~6 슬롯 + 쉼색) — `:feature:settings` `PaletteScreen`/`PaletteViewModel`(색 프리셋·페이스 mm:ss·라벨·쉼 토글·추가/삭제, 통째 교체 저장). 설정에서 진입.
- [x] 블록 빌더: 단일/반복 블록, 시간(mm:ss + ±15/30초), 색, 반복 횟수, 순서 이동 — `TrainingBuilderScreen`/`TrainingBuilderViewModel`. ⚠️ 순서 이동은 **▲▼ 버튼**으로 구현(드래그는 라이브러리 도입 시로 보류)
- [x] 색 타임라인 미리보기(비율 막대, 반복 펼침) — `TrainingTimeline` + `toTimelineSlices`
- [x] 삭제 "되돌리기" 스낵바 — 빌더에서 블록 삭제 시 `SnackbarResult.ActionPerformed`로 복원
- [x] Room 저장 — 라이브러리(저장/목록/불러오기/복제/삭제) — `TrainingLibraryScreen`/`TrainingLibraryViewModel`
- [x] 저장 시 페이스 스냅샷 박제 — `TrainingRepository.save`가 현재 팔레트로 `withPaceSnapshots`
- [x] 검증(자동): 스냅샷 보존 + 매퍼 position 정렬/평탄화 단위 테스트, `assembleDebug` 통과. 실기기 입력·재로딩 흐름은 실기기 검증에서.

## 마일스톤 3 — 트레이닝 실행
- [x] `Training.flatten()` + 실행 엔진(구간 경계 알림음) — `TrainingEngine`(@Singleton, 단조시계 1초 드리프트-프리 틱, 경계마다 PACE_CUE), `RunSegment`로 DB 비의존
- [x] 시작 전 카운트다운(설정값, 기본 5초, 매초 CLICK + 시작 시 PACE_CUE)
- [x] 실행 화면: 현재 구간(색·페이스·큰 시간) / 전체(경과·총시간 + 진행 바) / 다음 구간 — `TrainingRunnerScreen`
- [x] 일시정지·재개, 다음 구간 스킵(잠금화면/알림 포함), 종료 길게누르기 — `PlaybackService` 트레이닝 액션 + MediaSession `onSkipToNext`
- [x] 메트로놈 동시 실행 통합 — 러너 화면에서 메트로놈 토글/±, 두 엔진 독립 + 서비스가 상태 `combine`
- [x] **자동 재개 방식 결정** → **즉시 재개**(AudioFocus 회복 시 PAUSED였으면 자동 resume) 채택. 실기기서 위화감 있으면 재조정.
- [ ] 검증(실기기): 30분 인터벌 완주 + 메트로놈 동시, 잠금화면 일시정지/스킵 ← 실기기 필요

## 마일스톤 4 — 설정 & 마감
- [x] 설정 페이지 — `SettingsScreen`: 카운트다운 길이(3/5/10), 현재/전체 시간 표시(경과↔남음), 소리 미리듣기(클릭/페이스음), 팔레트 관리 진입. `UserPreferencesRepository`(SharedPreferences) + 러너 연동.
  - ⚠️ 소리 **선택**(후보음 다종)·볼륨/덕킹 **토글**은 보류(현재 합성음 2종 고정, 덕킹은 AudioFocus로 자동). 미리듣기만 제공.
- [x] 마감: 배터리 온보딩(M1 완료) 유지, 라이브러리/러너 빈 상태·not-found 처리, 앱 이름 `PaceUp`

---

## 마일스톤 5 — 사용 피드백 반영 (2026-06-29 그릴 합의)
> 실사용 후 9개 수정 요청. `/grill-me`로 설계 확정. 소→대 순서로 구현.

### 5.1 사용성 개선 (소) ✅ 구현 완료
- [x] **1. 메트로놈/페이스음 독립 볼륨** — `SoundEngine.setVolume(type, vol)`(종류별 0~1), `UserPreferences`에 `metronomeVolume`(기본 0.7)/`paceCueVolume`(기본 1.0) 저장, `PaceUpApplication`이 설정→엔진 단일 반영. 설정 화면 슬라이더 2종 + 미리듣기, 메트로놈 화면 빠른 볼륨.
- [x] **3. 세밀한 시간 조정** — 시간 탭 시 **분·초 휠 피커**(스냅) 다이얼로그 + 빠른 버튼에 **±5초** 추가(가로 스크롤 ±5/15/30).
- [x] **4. 현재 페이스 크게** — 러너에서 페이스 60sp + 남은시간 72sp 둘 다 큰 숫자.

### 5.2 팔레트/메트로놈 보강 (중) ✅ 구현 완료
- [x] **5·6. 팔레트** — ① 자유 색상 피커(HSV 슬라이더 다이얼로그, `ColorPickerDialog`) ② 기본 프리셋 8단계+쉼으로 확장(`DefaultPalette`), 슬롯 상한은 원래 없음 ③ 진입 동선: 빌더·라이브러리 상단 "팔레트" 버튼, 빌더는 `observePalette()`로 편집 후 색 즉시 반영 ④ 메트로놈 SPM 40~300으로 확대.

### 5.3 백그라운드 작은 화면 (중) ✅ 구현 완료
- [x] **2. Android PiP** — `MainActivity` `onUserLeaveHint`에서 트레이닝 활성 시 PiP 진입. 컴팩트 화면(`PipRunnerContent`: 현재 색 배경+큰 남은시간+페이스), RemoteAction 일시정지/다음은 기존 `PlaybackService` 액션 재사용. Manifest `supportsPictureInPicture`+`configChanges`. (실기기 검증 필요)

### 5.4 훈련 플랜/캘린더 (대, 7·8·9 통합) — 진행 중
> 새 서브시스템: 새 모듈 + Room 테이블 + 홈을 **월 달력**으로 교체. 슬라이스로 진행.
- [x] **9-a. 워크아웃 DSL 파서** — `WorkoutDsl.parse(dsl, palette)` (순수 `:core:model`). `이지 10:00; (인터벌 1:00 + 쉼 2:00) x8` → `List<Block>`. 미지 라벨/형식 오류는 사유 담은 `Failure`. 단위 테스트 7종 통과.
- [x] **9-b. CSV/.xlsx 리더** — `WorkoutImport.readCsv`(UTF-8/BOM·따옴표 필드) / `readXlsx`(zip+XML 경량, 외부 라이브러리 무). `RawImportRow`(원본 줄번호 보존). 단위 테스트(CSV·xlsx·검증) 통과.
- [x] **9-c(검증부). 검증/프리뷰 로직** — `WorkoutImport.validate(rows, palette)` → `ImportPreview`(성공 `ParsedPlanRow` + `ImportError` 행별). 날짜 형식·이름·DSL 검사.
- [x] **9-c(적용부). import 적용** — `PlanImportRepository.preview(bytes)`(매직바이트로 .xlsx/CSV 자동판별 → 검증 → diff: 신규/덮어쓸 날짜·새 트레이닝)/`apply`(이름으로 기존 참조 or 자동 생성+스냅샷 박제 후 배정). `ImportScreen`(SAF `OpenDocument` 파일 선택 → 미리보기 → 확인).
- [x] **7-a. 플랜 Room 레이어** — `plan_day` 엔티티/`PlanDao`/`PlanRepository`(배정·일괄배정·완주기록), DB v2 + 가산 마이그레이션 `MIGRATION_1_2`(기존 데이터 보존), Hilt 제공. 도메인 `PlanDay`/`PlanStatus`.
- [x] **7-b. 캘린더 홈 UI** — `:feature:calendar` 신설. 월 달력 = 새 홈(`startDestination=CalendarRoute`). 날짜별 예정 훈련 색 점 + 완주 ✓/부분 ◐, 선택일 상세(배정/실행/완료토글/비우기), 훈련 배정 다이얼로그. 메트로놈·라이브러리·설정은 상단 진입. 네비 재구성 + 러너에 `planDate` 인자.
- [x] **7-c. 완주 자동 기록** — 러너가 `planDate` 있으면 FINISHED 시 자동 DONE(100%), 중도 종료 시 PARTIAL(진행률%)·실제 소요시간 저장. 캘린더 수동 완료 토글도 제공.
- [x] **8. 패턴 빌더** — `PatternBuilderScreen`: 시작일(±1/±7일) + 기간(N주, 1~12) + 요일별 트레이닝/쉼 배정 → `assignAll`로 N×7일 생성. 캘린더 "패턴 만들기"로 진입. 생성 후 캘린더에서 날짜별 자유 편집.
- [x] **9-d. 팔레트 가져오기** — 파일 리더를 `TabularImport`(컬럼 범용, CSV/.xlsx)로 분리, `WorkoutImport`는 그 위에 위임. `PaletteImport.parse`(`라벨,페이스(mm:ss),색(#RRGGBB)`, 빈 페이스=쉼). `PaletteImportScreen`(설정→팔레트→가져오기, SAF→미리보기→**팔레트 전체 교체**). 단위 테스트 추가. → 훈련 import 전 팔레트 수동 세팅 불필요.

> **마일스톤 5 완료** — 9개 피드백 항목 전부 구현. `:app:assembleDebug` + 단위 테스트(`:core:model` 17종 등) 통과.

### 5.5 문서 갱신 ✅ 완료
- [x] PRD 갱신: F1.3 팔레트(슬롯 무제한·8단계·HSV 피커), F1.6 페이스+시간 둘 다 크게, F2 SPM 40~300, F3 독립 볼륨, **F4 훈련 플랜/캘린더** 신규 섹션, 변경 이력(§11) 추가.
- [x] 루트 `PaceUp-debug.apk` 최신 빌드로 갱신.

---

## 범위 밖 (2단계+)
- [ ] GPS 측정 → 실제 페이스/거리, 목표 대비 결과 리포트
- [ ] 지난 트레이닝 비교(스냅샷 활용)
- [ ] TTS 음성 안내 · 정식 Undo/Redo · 백업/동기화 · 강제종료 복구

## 열린 사안
- [x] 자동 재개 방식 → **즉시 재개**로 기본 채택(`TrainingEngine`의 AudioFocus RESUME 핸들러). 실기기 위화감 시 재개 카운트다운/수동으로 변경 검토.

## 남은 보류/후속 (코드 동작엔 영향 없음)
- [ ] 블록 **드래그** 재정렬(현재 ▲▼ 버튼) — reorderable 도입 시
- [ ] 후보 알림음 다종 + 선택 UI, 볼륨/덕킹 토글
- [ ] **실기기 검증(M1·M3 공통)**: 화면 끔/Doze 타이밍, 음악 덕킹, 전화 자동 일시정지/재개, 잠금화면 일시정지·스킵, 30분 완주
