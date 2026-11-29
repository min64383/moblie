# 푸앙이 대학생활 배경음악·효과음

기준 저장소: https://github.com/min64383/moblie

기준 main 커밋: `3d2642643402a290ec711870bdeda2bf6b47e179`

## 사용 방법

음원 11개가 `app/src/main/res/raw/`에 포함되어 있습니다. 추가 다운로드나 Gradle 의존성 변경은 필요 없습니다.

타이틀 화면의 **소리 설정**, 또는 홈 화면의 **메뉴 → 소리 설정**에서 배경음악·효과음을 각각 켜고 끄거나 음량을 조절합니다. 설정은 기기에 저장되며 게임 저장/클라우드 데이터와 분리되어 있습니다. 초기 음량은 배경음악 20%, 효과음 65%이며 각 효과음에 개별 감쇠를 적용합니다.

## 음원 배치

| 리소스 | 선택한 음원 | 적용 |
| --- | --- | --- |
| bgm_main | Cartoon Relaxing Music | 앱 화면 사이에서 이어지는 메인 BGM, 전체 곡 반복 |
| sfx_tap | Soft App Button Tap #2 | 공통 버튼·아이콘 버튼·퀴즈 보기 |
| sfx_select | Button Click | 시간표 칸·활동 팔레트·선택 칩·진행 방식 선택 |
| sfx_pop | Soft Pop | 수강신청·시간표·루틴·생활 등 패널 화면 진입 |
| sfx_complete | Soft Treble Fast Collect | 이벤트 선택 결과·복권 구매·방학 활동·수강신청 완료 |
| sfx_success | Level Complete | 좋은 시험 결과·미니게임 성공 |
| sfx_celebrate | Success Fanfare Trumpets | 새 학기 결산·졸업 화면 최초 진입 |
| sfx_failure | Playful Failure | 아쉬운 시험 결과·미니게임 실패·늦잠 도전 실패 |
| sfx_denied | UI Error Denied #2 | 비활성 공통 버튼·자금 부족 선택지·칠할 수 없는 시간표 칸 |
| sfx_notice | Bloop 3 | 새 이벤트·미니게임·늦잠 도전·고백·조별과제 발생 |
| sfx_day_end | Marimba Bloop 3 | 새 날짜 결과 진입; 한 주 자동 모드에서는 일요일 결과에서 한 번 |

시험 결과는 실제 과목 점수 평균 70점 이상일 때 성공음으로 구분합니다. 미니게임은 게임 종류별 성공/보상 상태를 사용합니다. 시작하기 전에 건너뛴 미니게임에는 실패음을 재생하지 않습니다.

## 재생 수명과 중복 방지

- MainActivity가 플레이어를 한 개 소유합니다. 화면마다 BGM을 새로 생성하지 않습니다.
- `onPause`에서 음악을 일시정지하고 재생 중인 효과음을 중지합니다. `onResume`에서 포커스를 확보한 뒤 음악을 이어 재생합니다. Activity 종료 시 MediaPlayer·SoundPool·콜백·수신기를 해제합니다.
- 다른 앱의 오디오 포커스 요청을 존중하고, 이어폰 분리 시 멈춥니다. 이어폰 분리 후에는 소리 설정을 변경하거나 앱을 다시 활성화하면 재개할 수 있습니다.
- 완료·성공·실패·축하 효과음이 재생되는 동안 BGM을 현재 음량의 25%로 낮춥니다.
- `GameAudioCueTracker`가 같은 결과/이벤트/날짜의 재생을 기억합니다. 재구성·결과 화면 재진입·저장 데이터 복원만으로 과거 결과음을 재생하지 않습니다.
- 한 주 자동 진행은 중간 날짜 완료음을 생략합니다. 입력이 필요한 사건과 미니게임의 알림/결과음은 유지합니다.
- 빠른 탭은 65ms 간격으로 제한하고 같은 효과음의 중첩을 막습니다. 로딩 대기 중인 오래된 효과음은 재생하지 않습니다.
- 비활성 버튼은 시각·접근성의 비활성 상태와 기존 실행 제한을 유지하면서 터치에 선택 불가 소리만 냅니다.

## 코드 위치

- `audio/AndroidGameAudio.kt`: MediaPlayer, SoundPool, 오디오 포커스, 음량·설정 저장
- `audio/GameAudioFeedback.kt`: 게임 상태 변화에서 의미 있는 효과음 선택
- `audio/AudioUi.kt`: 공통 클릭 처리, 소리 설정창, 미리보기용 무음 기본값
- `MainActivity.kt`: 생명주기 연결 및 상태 관찰
- `ui/components/Buttons.kt`, `PooangSheet.kt`, `Indicators.kt` 등: 사용자 조작음

## 음원 준비와 출처

효과음은 원본의 앞뒤 여백을 정리하고, 44.1kHz 모노 MP3로 변환하여 피크를 약 -4dBFS로 맞췄습니다. BGM은 원본 그대로 포함합니다. 원본 다운로드 파일은 변경하지 않았습니다. 한 번에 메모리에 올라가는 효과음은 각각 1MiB 이하의 디코딩 크기입니다.

같은 파일을 다시 준비하려면 ffmpeg가 설치된 환경에서 다음을 실행합니다. 다운로드 이름 뒤의 `(1)` 등은 자동으로 처리합니다.

```bash
python tools/prepare_audio.py --source-dir /path/to/downloaded/mp3s
```

모든 선택 음원은 Pixabay의 다운로드 페이지에서 제공된 파일입니다. 아래 원본 페이지와 [Pixabay Content License](https://pixabay.com/service/license-summary/)를 보관합니다.

| 제작자/배포자 표기 | 원본 페이지 |
| --- | --- |
| 33370286 | https://pixabay.com/music/cartoons-cartoon-relaxing-music-276248/ |
| Vadim_Makes_Sound | https://pixabay.com/sound-effects/technology-soft-app-button-tap-sound-2-547872/ |
| freesoundeffects | https://pixabay.com/sound-effects/film-special-effects-button-click-289742/ |
| mikeaveloo | https://pixabay.com/sound-effects/film-special-effects-soft-pop-538611/ |
| xmer | https://pixabay.com/sound-effects/film-special-effects-soft-treble-fast-collect-fade-out-ending-sound-effect-416828/ |
| Universfield | https://pixabay.com/sound-effects/film-special-effects-level-complete-143022/ |
| freesound_community | https://pixabay.com/sound-effects/film-special-effects-success-fanfare-trumpets-6185/ |
| Universfield | https://pixabay.com/sound-effects/musical-playful-failure-310480/ |
| Vadim_Makes_Sound | https://pixabay.com/sound-effects/technology-ui-error-denied-sound-2-547856/ |
| floraphonic | https://pixabay.com/sound-effects/film-special-effects-bloop-3-186532/ |
| floraphonic | https://pixabay.com/sound-effects/film-special-effects-marimba-bloop-3-188151/ |

## 검증

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
```

실기기에서는 타이틀→홈→시간표 이동 중 BGM 유지, 배경 이동/복귀, 효과음과 음악의 개별 끄기, 시험/미니게임 결과, 한 주 자동 진행, 이어폰 분리와 다른 앱의 음악 재생을 확인합니다. MP3 전체 곡을 반복하므로 원곡의 시작·끝 연출은 그대로 유지됩니다.
