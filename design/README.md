# 푸앙이 대학생활 – 화면 디자인 가이드

디자인 담당: 김상은

버튼, 카드, 말풍선, 스탯 바는 **이미지가 아니라 Compose 코드로 만듭니다**. 아래 색상과 화면 캡처를 보고 구현해 주세요.
이미지로 넣는 건 푸앙이 캐릭터, 배경, 아이콘뿐이에요.

## 폴더
| 위치 | 내용 |
|---|---|
| `design/screens/` | HTML 프로토타입 화면 캡처 (00 전체 흐름 ~ 12 엔딩) |
| `design/prototype/pooang-ui.html` | 직접 눌러볼 수 있는 프로토타입 (브라우저로 열기) |
| `app/src/main/res/drawable-nodpi/` | 푸앙이 PNG |
| `app/src/main/res/drawable/` | 아이콘·배경 벡터 (`pooang_ic_*`, `pooang_campus_*`) |

## 푸앙이 이미지 (drawable-nodpi)
| 리소스 | 쓰는 곳 |
|---|---|
| `pooang_title` | 시작(타이틀) 화면 |
| `pooang_main` | 홈 화면 가운데 메인 푸앙이 |
| `pooang_face` | 프로필 사진 |
| `pooang_grad` | 졸업 엔딩 기본 이미지 (GraduationScreen) |
| `pooang_senior` | 튜토리얼·게임 팁 말풍선의 푸앙이 선배 (과잠) |
| `pooang_ok` 외 16종 | 일간·주간 로그, 이벤트 결과의 감정 표정 (고화질 교체) |

| 리소스 | 표정 |
|---|---|
| `pooang_ok` | 안녕 (기본) |
| `pooang_happy` | 좋아 |
| `pooang_tired` | 졸려 |
| `pooang_sad` | 힝ㅠㅠ |
| `pooang_sick` | 멍~ |
| `pooang_proud` | 짝짝 |
| `pooang_love` | 쪽 |
| `pooang_angry` | 교수님 미워 |
| `pooang_study` | 시험 끝내자 (합격기원) |
| `pooang_shock` | 놀람 |
| `pooang_yum` | 냠냠 |
| `pooang_hehe` | 헤헷 |
| `pooang_fire` | 화남 |
| `pooang_home` | 집가고 싶다 |
| `pooang_yawn` | 하품 |
| `pooang_class` | 수업 그만해 (새로 추가) |

감정 표정은 약 160px 투명 PNG예요. **64~96dp**로 쓰면 선명해요.

## 화면별 참고 캡처
| 캡처 | 대응 화면 |
|---|---|
| 01_course_registration | CourseRegistrationScreen |
| 02_home | MainActivity 홈 |
| 03_timetable | WeeklyScheduleScreen / RoutineScreen |
| 04_daily_log | DayReportScreen |
| 05~06_dilemma | EventScreen |
| 07_weekly_log | DayReportScreen (주간 보기) |
| 08_minigame | MiniGameScreen |
| 09_exam | ExamScreen |
| 10_semester_report | SemesterSummaryScreen |
| 11_vacation | VacationScreen |
| 12_ending | GraduationScreen |

## 색상 (Color.kt에 추가 권장)
```kotlin
val PuangBg       = Color(0xFFF3DFC2) // 전체 배경
val PuangPanel    = Color(0xFFFFF4E4) // 패널 배경 (크림)
val PuangCard     = Color(0xFFFFFDF8) // 카드 배경
val PuangLine     = Color(0xFFEBD3B3) // 카드 테두리·그림자
val PuangAccent   = Color(0xFFE1B07A) // 말풍선·강조 테두리
val PuangText     = Color(0xFF5A3A1E) // 진한 글자
val CauBlue       = Color(0xFF0B4DA2) // 중앙대 블루
```

## 모양
- 카드: 모서리 18dp, 테두리 2dp `PuangLine`, 아래로 3dp 그림자
- 말풍선: 흰 배경, 모서리 16dp, 테두리 2.5dp `PuangAccent`

## 엔딩별 푸앙이 이미지 (drawable-nodpi)
캡처: `design/screens/endings/`

| 엔딩 | 리소스 | 캡처 |
|---|---|---|
| 대학원 진학 | `pooang_grad_school` (실험복, 빛 번짐은 반투명) | 01_grad_school |
| 대기업 취업 | `pooang_suit` (정장) | 02_big_company |
| 창업 | `pooang_startup` (지구본) | 03_startup |
| 개발자 취업 | `pooang_dev` (후드티·노트북) | 04_developer |
| 공기업 합격 | `pooang_public` (제복·서류) | 05_public_company |
| 중견기업 취업 | `pooang_midsize` (대시보드·노트북) | 06_midsize_company |
| 취업 준비생 | `pooang_jobseeker` (책 읽기) | 07_job_seeker |
| 번아웃, 졸업 유예 | `pooang_burnout` (노트북 앞 지친 모습) | 08_burnout, 09_graduation_delay |

모두 360×360 투명 PNG예요. 엔딩 카드에서는 약 120dp로 써요.

## 튜토리얼 · 게임 팁
Android 앱 구현 및 확인 방법: [앱 도움말과 튜토리얼](../docs/TUTORIAL.md).

캡처: `design/screens/tutorial/` · 동작은 프로토타입 HTML에서 직접 눌러 보면 돼요.

- 게임을 **처음 시작할 때** 화면별로 한 번씩 나와요. 말풍선을 **탭하면 다음 단계**로 넘어가요(버튼을 눌러야 넘어가는 단계 없음).
- 오른쪽 위 **스킵**: 그 장의 남은 단계를 건너뛰어요.
- 각 화면의 **? 버튼**: 그 화면의 단계만 다시 보여 줘요.
- 강조할 곳만 밝게 두고 나머지는 어둡게 덮어요.
- 본 튜토리얼·팁은 저장해서 다시 나오지 않게 해요.

| 단계 | 화면 (? 버튼 위치) | 강조할 곳 | 문구 |
|---|---|---|---|
| 1 | 수강신청 | 화면 전체 | 중앙대 입학 새학기를 축하해! / 난 솦 4학년 푸앙이야. / 4년 동안 내가 도와줄게. |
| 2 | 수강신청 | 과목 목록 | 먼저 이번 학기에 들을 / 수업 3개를 골라 수강신청 해 보자! |
| 3 | 수강신청 | 신청 버튼 | 고른 수업은 시간표에 고정 칸으로 들어가. / 이제 신청해 보자! |
| 4 | 홈 | 위쪽 스탯 바 | 체력,행복도,돈 / 모두 골고루 챙겨야 해! |
| 5 | 홈 | 공부 현황 카드 | 과목별 예상 점수야. / 공부할수록 올라가! |
| 6 | 홈 | 시간표 세우기 버튼 | 이제 이번 주 / 시간표를 짜 보자! |
| 7 | 시간표 | 활동 팔레트 + 시간표 | 하고 싶은 활동을 고르고 / 빈칸을 눌러 채워 봐. |
| 8 | 시간표 | 밤 칸 | 밤엔 꼭 자야 해! / 체력이 부족하면 늦잠 자. |
| 9 | 시간표 | 시간 보내기 버튼 | 다 채웠으면 / 일주일을 시작해 볼까? |
| 10 | 하루 결과 | 증감 표시(▲▼) | 오늘 뭐가 오르고 내렸는지 / 여기서 볼 수 있어. |
| 11 | 하루 결과 | 일간/주간 보기 버튼 | 하루씩 넘겨도 되고, / 한 주를 자동으로 봐도 돼! |
| 12 | 하루 결과 | 다음 날 버튼 | 좋아, 다음 날로 / 넘어가 보자! |

### 상황 팁 (처음 한 번 + 메뉴 → 게임 팁)
| 상황 | 말풍선 | 게임 팁 목록 설명 |
|---|---|---|
| 첫 딜레마 이벤트 | 대학 생활엔 고민이 생기기 마련이야. / 정답은 없으니 마음 가는 대로 골라! | 고민되는 선택지가 나와요. 결과는 고른 뒤에 알 수 있어요. |
| 첫 미니게임 | 앗, 미니게임이 시작됐어! / 잘하면 보너스를 받을 수 있어. | 활동 중에 가끔 열려요. 성공하면 보너스를 받아요. |
| 첫 늦잠 | 체력이 너무 낮으면 늦잠을 자. / 시간표에 휴식도 꼭 넣어 줘! | 체력이 40% 아래면 늦잠을 잘 수 있어요. |
| 시험 1주 전 | 다음 주는 시험이야! / 예상 점수를 미리 올려 두자. | 8주차는 중간고사, 16주차는 기말고사예요. |
| 첫 시험 화면 | 공부를 많이 했을수록 / 선택지가 줄어들어서 쉬워져! | 예상 점수가 높을수록 선택지가 적고 시간이 길어요. |
| 첫 학기 결산 | 한 학기 수고했어! / 성적과 상태를 확인해 봐. | 학기가 끝나면 성적과 평점을 확인해요. |
| 첫 방학 | 방학엔 활동 하나를 골라 / 다음 학기를 준비할 수 있어. | 2학년부터 어학연수, 3학년부터 인턴이 열려요. |
| 엔딩 직전 | 벌써 졸업이라니…! / 4년 동안 정말 멋졌어. | 4년 동안 쌓은 상태에 따라 엔딩이 달라져요. (졸업 전에는 ???로 잠김) |

- 늦잠·미니게임처럼 제한 시간이 있는 화면은 팁을 닫은 뒤에 타이머를 시작해요.

 
