# CLAUDE.md

이 저장소의 진입 문서다. 규칙의 본문은 아래 원천 문서에 있으며, 여기서는 위치만 안내한다.
단, 주석 규칙은 이 문서가 원천이다.

## 기준 문서

| 문서 | 범위 |
|---|---|
| [.specify/memory/constitution.md](.specify/memory/constitution.md) | 개발 원칙 (Spec Kit constitution) |
| [docs/README.md](docs/README.md) | 프로젝트 문서 목록. 필요한 상세 문서만 골라 읽는다 |
| [docs/git-convention.md](docs/git-convention.md) | 커밋·브랜치·워크트리·PR 규칙 |
| [docs/git-checks.md](docs/git-checks.md) | git 규칙과 코드를 확인하는 훅과 PR 검사 |

- 프로젝트 이름은 가치북(GachiBook)이다. 같이(함께) + 가치(value) + book(예약)을 겹친 이름이다.
- 기능 작업은 Spec Kit 흐름(`/speckit-specify` → `/speckit-clarify` → `/speckit-plan` →
  `/speckit-tasks` → `/speckit-analyze` → `/speckit-implement`)을 따른다.
  plan과 tasks 사이의 독립 검토는 constitution "개발 절차"가 원천이다. Claude는 이 대화의 맥락을 넘기지 않고
  `plan-reviewer` 하위 에이전트([.claude/agents/plan-reviewer.md](.claude/agents/plan-reviewer.md))에게 맡긴다.
  주요 결정과 위험 후보를 적은 메모를 함께 넘길 수 있으며, 넘긴 메모는 결과와 함께 사용자에게 보인다.
  결과는 원문과 대조해 확인한 뒤 반영한다.
  tasks와 구현 사이의 `/speckit-analyze`도 constitution "개발 절차"가 원천이다.
- 화면이 있는 기능의 plan, tasks, 구현은 [docs/ui/README.md](docs/ui/README.md)의 "문서, 시안, 화면 코드의 관계"를 따른다.
- Claude는 PR을 만들 때와 병합하기 전에 [docs/git-checks.md](docs/git-checks.md)의 "e2e 판단"을 따른다.
- Claude는 전체 테스트를 PC에서 돌리지 않고 PR 검사에 맡긴다. [docs/git-checks.md](docs/git-checks.md)의 "코드 검사"를 따른다.
- Claude는 PR을 병합한 뒤와 브랜치를 정리할 때 [docs/git-convention.md](docs/git-convention.md)의 "6. 워크트리"에 따라
  지울 때가 된 워크트리가 있는지 확인하고, 있으면 사용자에게 알린다.
- Claude는 `tasks.md`의 체크 표시를 바꾼 커밋을 만들면 [docs/git-checks.md](docs/git-checks.md)의 "진척도 보기"에 따라 진척도를 알린다.

## 주석 규칙

1. 언어: 한국어. 식별자(변수·함수·클래스 이름)는 영어.

2. 언제 쓰는가
   - 코드만으로 알 수 없는 "왜"를 적는다: 업무 규칙의 근거, 제약 조건, 임시 처리나 우회의 이유,
     외부 연동의 특이사항.
   - 코드가 하는 일을 그대로 반복하는 주석은 쓰지 않는다.

3. 문체
   - 한 줄 주석은 명사형으로 끝낸다. 예: `// 동시 예약 시 정원 초과 방지용 잠금`
   - 두 문장 이상의 설명은 평서문(~한다)으로 쓴다.

4. 문서 주석(Javadoc, TSDoc)
   - 공개 API(컨트롤러, 서비스의 공개 메서드, 외부 연동 인터페이스)에만 단다.
   - 첫 줄 요약은 명사형으로 끝낸다. 예: `/** 예약 취소 처리 */`

5. 근거 표시
   - 업무 규칙을 구현한 곳에는 spec 번호와 요구사항 번호를 남긴다. FR 번호는 spec마다 FR-001부터 매기기 때문이다.
     예: `// 008 FR-006: 확정 예약은 첫 회차 시작 24시간 전까지만 취소 가능`
   - 할 일은 `TODO: <내용> (<spec 경로 또는 작업 번호>)` 형식으로 쓴다.

6. 금지
   - 주석 처리한 옛 코드를 남기지 않는다. 기록은 git이 한다.
   - 작성자, 수정 날짜, 변경 이력 주석을 달지 않는다. 기록은 git이 한다.
