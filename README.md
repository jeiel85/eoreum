<img src="docs/icon.webp" width="112" align="right" alt="얼음 깨기 아이콘">

# 얼음 깨기 — 무너뜨리기 액션 게임

빙하에 매달린 얼음덩어리의 약한 목을 눈덩이로 끊어 통째로 무너뜨리는 게임입니다. 맨 위에 얼어 있는 유물을 꺼내면 카드를 골라 더 세진 채로 다음 빙하로 갑니다.

**[소개 페이지](https://jeiel85.github.io/eoreum/)** · [Play 비공개 테스트 참여](https://play.google.com/apps/testing/com.jeiel85.eoreum)([테스터 그룹](https://groups.google.com/g/sitdory-tester) 가입 후) · [개인정보처리방침](https://jeiel85.github.io/eoreum/privacy.html)

| 영어 이름 | 장르 | 기기 | 기술 | 상태 |
|---|---|---|---|---|
| Ice Breaker | 무너뜨리기 액션 게임 | Android 8.0 이상 | Kotlin · libGDX | Google Play 비공개 테스트 |

- 패키지: `com.jeiel85.eoreum` (디버그는 `.debug`). Google Play 비공개 테스트에 올립니다([docs/PLAY_RELEASE.md](docs/PLAY_RELEASE.md)). GitHub에는 소스만 있고 APK는 내지 않습니다.
- 0.2.1까지는 널빤지로 눈덩이를 받아 치는 벽돌깨기였습니다. 0.3.0에서 규칙·그림·소리·엔진을 모두 새로 만들었습니다([docs/DECISIONS.md](docs/DECISIONS.md)).

![화면](docs/screens.jpg)

## 놀이

- 화면을 끌어 겨누고 손을 떼면 가진 눈덩이를 한 번에 던집니다. 벽에 튕깁니다. 아래로 끌어 내리면 던지지 않습니다.
- **목**(하얗게 금 간 곳)은 약하고 덩어리는 단단합니다. 목을 끊으면 그 아래에 달린 얼음이 모두 떨어집니다. 위쪽 목일수록 크게 무너지고, 점수는 칸 수의 제곱으로 커집니다.
- 던질 때마다 빙하가 한두 줄 내려옵니다. 주황 점선을 넘으면 기지가 묻힙니다. 광고를 보고(광고를 없앤 사람은 바로) 한 번 이어 할 수 있습니다.
- **발구르기**: 얼음을 떨어뜨리면 찹니다. 가득 차면 눌러서 보이는 목을 한꺼번에 끊습니다.
- 얼음 속: 다이너마이트(폭발), 묶인 눈덩이(셋으로 갈라짐), 리본 눈덩이(눈덩이 +1), 물고기, 신호총(가로세로 한 줄).
- **카드** 12종은 빙하마다 하나(큰 빙하와 묵은 빙하는 둘) 고릅니다. 두 카드가 3단계가 되면 **융합** 5종 가운데 맞는 것이 나옵니다.
- **빙하의 성격**: 다섯 번째마다 큰 빙하(덩어리 다섯). 그 밖에 폭약 창고, 물고기 떼, 묵은 빙하가 섞여 나옵니다.
- **도둑갈매기**: 둘째 빙하부터 가끔 짐을 물고 얼음 밑을 지나갑니다. 한 번에 던진 눈덩이가 셋에 둘 넘게 맞으면 물고기나 눈덩이를 떨어뜨립니다. 두 번 던지는 동안만 머뭅니다.
- **기지**에서 물고기로 영구 강화 5종을 사고, **전시관**에 유물 18개를 모읍니다.
- **과제** 30개가 셋씩 걸립니다. 놀던 중에 끝내면 바로 보상을 받고, 새 과제는 그 판이 끝난 뒤에 옵니다.

## 구조

규칙과 화면을 나눈 두 층입니다. 놀이 화면은 규칙(`Run`)이 내놓는 사건(`Event`)만 듣고 그림·소리·진동으로 바꿉니다. 규칙은 화면 없이 시험하고, 봇이 화면 없이 수천 판을 둘 수 있습니다. 안드로이드에 관한 것은 `Host`·`Trade` 인터페이스 너머에 있어, 같은 게임이 PC 창에서도 그대로 돌고 그 창에서 화면을 찍습니다.

| 모듈 / 꾸러미 | 책임 |
| --- | --- |
| `game` `core/Rules.kt` | 균형을 정하는 숫자 전부 |
| `game` `core/Glacier.kt` | 얼음 칸, 빙하 깎기, 매달리지 않은 덩어리 찾기 |
| `game` `core/Run.kt` | 한 번의 탐험: 눈덩이·낙하·발구르기·카드 효과, 사건 내놓기 |
| `game` `core/Cards.kt`, `Save.kt`, `Breaks.kt` | 카드와 융합 / 판 사이에 남는 것(기지·전시관·기록) / 전면 광고 간격 |
| `game` `core/Goals.kt` | 과제 목록과 세는 법, 놀이를 지켜보며 세기(`Watch`) |
| `game` `core/Bots.kt` | 겨냥 실력이 다른 봇 셋으로 균형 재기 |
| `game` `view/Game.kt` | 어느 화면이 떠 있는지와 그 단추들, 저장 |
| `game` `view/Field.kt`, `Bits.kt` | 놀이 화면과 손맛(멈춤·느림·흔들림), 파편과 눈 |
| `game` `view/Ice.kt` + `assets/shaders` | 빙하를 한 덩어리 얼음으로 그리는 셰이더 |
| `game` `view/Tasks.kt` | 과제 줄과, 끝냈을 때 내려오는 알림 |
| `game` `view/Ui.kt`, `Kit.kt`, `Ears.kt`, `Words.kt` | 단추와 판 / 그림·글자·도형 / 소리와 음악 / 이름과 설명 |
| `app` | 안드로이드 껍데기, 광고(`shop/Ads.kt`)와 결제(`shop/Shop.kt`) |
| `desktop` | PC 창, 스스로 노는 모습과 모든 화면을 찍는 도구 |

저장(`glacier` SharedPreferences)은 `save`(`2;최고 점수;가장 멀리 간 빙하;나간 횟수;물고기;기지…;유물…`), `run`(하던 탐험), `goals`(`1;끝냈는지…;걸린 셋;얼마나 했는지`), `sound`, `music`, `feel`입니다. 광고를 없앴는지는 `play`의 `noads`에 있습니다.

## 만들고 확인하기

```powershell
.\gradlew.bat :game:test                       # 규칙과 저장, 봇 순서(아무 데나 < 조금 겨냥 < 잘 겨냥)
.\gradlew.bat :game:balance -Pruns=30          # 봇 셋의 결과를 숫자로
.\gradlew.bat :desktop:play                    # PC 창에서 해 보기
.\gradlew.bat :app:assembleDebug
```

- `tools/film.sh <seed> <부터> <까지> <간격> [빙하]`, `tools/film.sh pages`: 화면 없이 찍어 `build/film/sheet.jpg`로 모읍니다. 먼저 `:desktop:path`를 빌드합니다.
- `.\gradlew.bat :desktop:play --args="monkey <seed> <분>"`: 창 없이 아무 단추나 누르고 아무 데나 끌며 그만큼 논 뒤, 멈추거나 없는 소리를 찾거나 누를 것이 없어지면 마지막에 한 일과 함께 오류로 끝납니다.
- `tools/play.py`: 에뮬레이터에서 처음부터 끝까지 눌러 봅니다. GitHub Actions `check`가 돌립니다.
- 그림: `art/STYLE.md`가 기준이고 `art/new/`가 원본입니다(이미지 생성 도구로 그림). `tools/art.py`가 오려 `assets/gfx`에 넣습니다. `tools/ice_texture.py`는 얼음 결, `tools/brush.py`는 단추·판·제목 글자를 만듭니다.
- 소리: `tools/sound.py`가 전부 합성합니다(녹음이나 외부 음원 없음).
- 글꼴: Black Han Sans, Pretendard의 일부(SIL OFL 1.1, `assets/fonts/OFL-*.txt`).
