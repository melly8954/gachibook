# 화면 설계(UI)

화면 목록, 디자인 규칙, 시안을 모아 둔 폴더다. 웹과 앱에 함께 적용한다.

| 문서 | 답하는 질문 | 성격 |
|---|---|---|
| [screens.md](screens.md) | 어떤 화면이 있고, 어느 spec이 담당하나 | 기준 |
| [ui-design.md](ui-design.md) | 화면이 공통으로 어떤 모양이어야 하나 (색, 글꼴, 배치, 컴포넌트, 문구 말투) | 기준 |
| [mockups/](mockups/README.md) | 그리면 어떤 모습인가 | 참고 자료 |

## 화면 하나를 볼 때

1. `screens.md`에서 화면 ID와 담당 spec을 찾는다.
2. 담당 spec의 "화면별 요구사항"에서 무엇을 보이고 어떻게 동작하는지 확인한다.
3. `ui-design.md`에서 모양을 확인한다.
4. 필요하면 시안에서 합친 모습을 본다. 시안이 위 문서와 다르면 문서를 따른다.

시안을 보려면 저장소 루트에서 `python docs/ui/mockups/build.py`를 실행하고, 생긴 `docs/ui/mockups/index.html`을 브라우저로 연다.

## 어디에 적나

| 정할 내용 | 적는 곳 | 예 |
|---|---|---|
| 여러 화면에 공통인 모양 | `ui-design.md` | 확인 창의 폭 |
| 여러 화면에 공통인 동작 | [001 공통 기반](../../specs/001-common-foundation/spec.md) | 빈 목록일 때 안내를 보임 |
| 한 화면의 내용과 동작 | 담당 spec | 홈 추천 프로그램의 개수 |

## 화면이 바뀔 때

문서를 먼저 고치고 시안을 맞춘다.

| 바뀌는 것 | 고치는 문서 |
|---|---|
| 화면 추가·삭제 | `screens.md`(목록과 화면 수), 담당 spec |
| 화면의 내용·동작 | 담당 spec |
| 화면의 이름·유형·담당 spec | `screens.md`, 담당 spec |
| 공통 모양 | `ui-design.md` |

- 화면 ID를 정하는 규칙은 `screens.md`를 따른다.
- 화면을 추가·삭제하거나 이름을 바꾸면 그 화면 ID를 저장소에서 검색해, 언급하는 다른 spec과 plan, tasks도 맞춘다.
- 시안을 고치는 범위는 [mockups/README.md](mockups/README.md)를 따른다.
