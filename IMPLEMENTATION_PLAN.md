# PaceUp — 구현 계획 (Implementation Plan)

> 대상: **Kotlin + Jetpack Compose** 안드로이드 단독 앱. MVVM 표준 구조.
> 개발자가 Kotlin 초심자이므로 **흔하고 검증된 패턴**만 사용한다.
> 빌드 순서: **메트로놈(인프라 검증) → 트레이닝 → 마감/설정**.

---

## 0. 프로젝트 셋업 & 아키텍처

### 기술 구성
- 언어/UI: **Kotlin, Jetpack Compose, Material 3**
- 아키텍처: **MVVM** (UI → ViewModel → Repository)
- DI: **Hilt** (표준)
- DB: **Room**
- 비동기: **Coroutines + Flow**
- 백그라운드: **Foreground Service + MediaSession**
- 오디오: **SoundPool**(짧은 효과음) 또는 **AudioTrack**(정밀 스케줄), **AudioManager**(focus/덕킹)

### 패키지 구조(제안)
```
com.paceup
 ├─ audio/        # 사운드 엔진, audio focus, 덕킹
 ├─ timing/       # 단조시계 기반 타이머/스케줄러
 ├─ service/      # 포그라운드 서비스 + MediaSession + 알림
 ├─ metronome/    # 기능2 (ViewModel/화면)
 ├─ training/
 │   ├─ model/    # 도메인 모델 (Block, Segment, RepeatBlock, Palette)
 │   ├─ data/     # Room 엔티티/DAO/Repository
 │   ├─ builder/  # 블록 빌더 화면
 │   └─ runner/   # 실행 화면
 ├─ palette/      # 전역 팔레트 관리
 └─ settings/     # 설정 페이지
```

### 핵심 도메인 모델(초안)
```kotlin
// 페이스↔색 매핑 (전역 팔레트 슬롯)
data class PaceColor(val id: String, val colorArgb: Int, val paceSecPerKm: Int?, val label: String)

// 트레이닝 구간 (실행 시 펼쳐지는 최소 단위)
data class Segment(val durationSec: Int, val paceColorId: String, val paceSnapshotSecPerKm: Int?)

// 블록: 단일 또는 반복
sealed interface Block {
    data class Single(val segment: Segment) : Block
    data class Repeat(val segments: List<Segment>, val times: Int) : Block
}

data class Training(val id: String, val name: String, val blocks: List<Block>) {
    // 실행용으로 평탄화: Repeat 를 times 만큼 펼침
    fun flatten(): List<Segment> = ...
}
```

---

## 마일스톤 1 — 핵심 오디오/타이밍 토대 + 메트로놈

> 가장 위험한 기술을 가장 단순한 기능으로 먼저 검증한다.

### 1.1 사운드 엔진 (`audio/`)
- 짧은 클릭/비프 재생(저지연). 페이스음·클릭음 **구별되는 2종** 이상.
- **AudioFocus 요청 + 덕킹**(`TRANSIENT_MAY_DUCK`). focus 상실/회복 콜백 단일 처리 지점.
- 후보음 리소스 + 미리듣기 API.

### 1.2 고정밀 타이머 (`timing/`)
- `System.nanoTime()`(단조시계) 기준 스케줄러. **목표 절대시각 누적 방식**(드리프트 방지).
- 메트로놈: 다음 비트 시각 = 시작시각 + n × 간격. setInterval식 누적 오차 금지.

### 1.3 포그라운드 서비스 (`service/`)
- 재생 중 서비스 시작/종료, 상단 알림(상태 표시).
- **MediaSession + 알림 액션**: 잠금화면 `[일시정지·재개]`.
- 첫 실행 시 **배터리 최적화 제외** 안내/요청.

### 1.4 메트로놈 화면 (`metronome/`)
- spm 범위 120~220(기본 180). +/− · 슬라이더 · **탭 템포** · 길게눌러 숫자입력.
- 재생 중 실시간 변경, 박자 **시각 펄스**.

### ✅ 마일스톤 1 검증 (실기기 필수)
- 화면 끄고/주머니/Doze에서 비트 타이밍 유지.
- 음악 재생 중 덕킹 동작.
- 전화 수신 → 자동 일시정지, 종료 후 재개.
- 잠금화면 일시정지/재개 동작.

---

## 마일스톤 2 — 기능1 트레이닝: 입력 & 저장

### 2.1 팔레트 (`palette/`)
- 전역 팔레트 CRUD(5~6 슬롯 + 쉼색). Room 저장.

### 2.2 블록 빌더 (`training/builder/`)
- 단일/반복 블록 추가·삭제, 구간 시간(mm:ss + ±15/30초)·색 편집, 반복 횟수, 순서 드래그.
- **색 타임라인 미리보기**(비율 막대, 반복 펼침). 삭제 "되돌리기" 스낵바.

### 2.3 라이브러리 & 저장 (`training/data/`)
- Room 엔티티/DAO/Repository. 저장·목록·불러오기·복제·삭제.
- **저장 시 페이스 스냅샷** 박제(`paceSnapshotSecPerKm`).

### ✅ 마일스톤 2 검증
- 인터벌(워밍업 + {빠르게/회복}×8 + 쿨다운) 입력·저장·재로딩 정확.
- 팔레트 페이스 변경 후에도 저장된 트레이닝 의미 보존(스냅샷).

---

## 마일스톤 3 — 기능1 트레이닝: 실행

### 3.1 실행 엔진 (`training/runner/`)
- `Training.flatten()` → 구간 시퀀스. 타이머/서비스 위에서 진행.
- 구간 경계마다 **페이스 알림음**. 시작 전 **카운트다운**.

### 3.2 실행 화면
- 현재 구간 색·페이스 + 시간(기본 **남음**), 전체 **경과/총시간 + 진행 바**, 다음 구간.
- 일시정지·재개, **다음 구간 스킵**(잠금화면/알림 포함), **종료 길게누르기**.
- **메트로놈 동시 실행** 통합.

### ✅ 마일스톤 3 검증
- 30분 인터벌 완주, 모든 경계 정확 + 메트로놈 동시 동작.
- 잠금화면 일시정지/스킵.

---

## 마일스톤 4 — 설정 & 마감

### 4.1 설정 페이지 (`settings/`)
- 시간 표시 방식(현재 구간/전체, 경과↔남음) — **F1.6 기본값 + 변경 저장**.
- 카운트다운 길이, 소리 선택(미리듣기), 볼륨/덕킹, 팔레트 관리 진입.

### 4.2 마감
- 권한/배터리 최적화 온보딩 정리, 빈 상태/에러 처리, 아이콘/이름.

### ✅ 마일스톤 4 검증
- 설정 변경이 실행 화면/소리에 반영·유지.

---

## 교차 관심사 (전 마일스톤 공통)
- **방해 처리**: AudioFocus 단일 지점 → 자동 일시정지/재개. *자동 재개 방식은 M3 실기기 테스트 후 확정(열린 사안).*
- **테스트**: 타이머/평탄화/스냅샷 = 단위 테스트. 오디오/포커스/타이밍 = **실기기 수동 테스트**(에뮬레이터 불충분).
- **범위 밖 유지**: GPS, TTS, 정식 Undo, 백업/동기화, 강제종료 복구.

## 위험 & 대응
| 위험 | 대응 |
|---|---|
| Doze/제조사 최적화로 타이밍 지연 | 포그라운드 서비스 + 배터리 최적화 제외 + 단조시계, 실기기 다기종 테스트 |
| 누적 타이밍 드리프트 | 절대 목표시각 기준 스케줄링 |
| 음악과 소리 충돌 | 덕킹 + 구별되는 2종 사운드 |
| 통화 후 갑작스런 재개 위화감 | 재개 방식 옵션화(열린 사안) |
| Kotlin 초심자 | 표준 패턴만, 영리한 추상화 지양 |

## 향후 (2단계+)
GPS 측정·결과 리포트, 지난 트레이닝 비교(스냅샷 활용), TTS, 정식 Undo/Redo, 백업/동기화.
