# Data Model: 기준 데이터(카테고리·약관·가격 구간)

공통 열(`id`, `version`, `created_at`, `updated_at`)과 두 상위 엔티티는 [001 data-model](../001-common-foundation/data-model.md) 2장을 따른다.
마이그레이션 번호는 구현할 때 develop의 다음 번호를 쓴다.

## 1. 카테고리 `category` (FR-001)

수정하는 데이터용 상위 엔티티(`MutableEntity`)를 쓴다.

| 열 | 타입 | 규칙 |
|---|---|---|
| `name` | `varchar(20)` | 앞뒤 공백을 지운 뒤 1~20자. 숨긴 카테고리를 포함해 겹칠 수 없다. `lower(name)`에 고유 인덱스 |
| `icon` | `varchar(30)` | 아래 2장의 값 |
| `display_order` | `integer` | 작은 값이 먼저. 같으면 `id` 순 |
| `hidden` | `boolean` | 기본 `false` |

- 이름의 20자 상한은 plan의 기본값이다.
- 삭제하면 행을 지운다. 프로그램이 쓰는 카테고리의 삭제 거절은 006이 더한다([research.md](research.md) "다른 plan에 넘기는 것").
- 손님용 조회는 `hidden = false`만 돌려준다.

## 2. 카테고리 아이콘 `CategoryIcon`

DB 테이블이 아니라 서버 코드의 값이다. 이름은 Lucide 아이콘에 하나씩 대응한다. 값마다 Lucide 1.96.0에 있는 것을 확인했다(2026-12-24).

| 값 | Lucide | 값 | Lucide | 값 | Lucide |
|---|---|---|---|---|---|
| `AMPHORA` | amphora | `PENCIL` | pencil | `MUSIC` | music |
| `CHEF_HAT` | chef-hat | `SCISSORS` | scissors | `DUMBBELL` | dumbbell |
| `COOKING_POT` | cooking-pot | `HAMMER` | hammer | `BOOK_OPEN` | book-open |
| `CROISSANT` | croissant | `GEM` | gem | `COFFEE` | coffee |
| `CAKE_SLICE` | cake-slice | `SHIRT` | shirt | `WINE` | wine |
| `PALETTE` | palette | `FLOWER` | flower-2 | `CAMERA` | camera |
| `BRUSH` | brush | `SPROUT` | sprout | `SPARKLES` | sparkles |
| `LEAF` | leaf | `FLAME` | flame | `SHAPES` | shapes |

처음 넣는 카테고리의 아이콘: 공예 `AMPHORA`, 요리 `CHEF_HAT`, 베이킹 `CROISSANT`, 드로잉·미술 `PALETTE`.

## 3. 약관 버전 `terms_version` (FR-002)

수정하는 데이터용 상위 엔티티를 쓴다. `created_at`이 게시 시각이다.

| 열 | 타입 | 규칙 |
|---|---|---|
| `type` | `varchar(20)` | `TERMS_OF_SERVICE`(이용약관), `PRIVACY_CONSENT`(개인정보 수집·이용 동의문), `PRIVACY_POLICY`(개인정보처리방침) |
| `version_no` | `integer` | 종류마다 1부터. `(type, version_no)`는 겹칠 수 없다. 동시 수정용 `version`과 다른 값이다 |
| `body` | `text` | 마크다운 원문. 비어 있을 수 없고 50,000자 이하(plan의 기본값) |
| `effective_date` | `date` | 시행일. 그날 0시(KST)부터 시행 |

- DB 제약: `effective_date`는 게시한 날(KST) + 7일 이후여야 한다. 고칠 때의 7일 규칙은 서비스가 확인한다. 이 제약에 걸린 경우의 응답은 [research.md](research.md) R2에 있다.
- 종류와 버전 번호는 만든 뒤 바꾸지 않는다.

상태는 저장하지 않고 오늘(KST)로 정한다([research.md](research.md) R1).

```mermaid
stateDiagram-v2
  [*] --> UPCOMING: 게시
  UPCOMING --> UPCOMING: 수정 (시행일은 고친 날 + 7일 이후)
  UPCOMING --> [*]: 삭제
  UPCOMING --> CURRENT: 시행일 0시
  CURRENT --> PREVIOUS: 다음 버전의 시행일 0시
```

| 상태 | 화면 이름 | 할 수 있는 일 |
|---|---|---|
| `UPCOMING` | 시행 예정 | 수정, 삭제 |
| `CURRENT` | 현재 | 읽기, 가입 동의 대상 |
| `PREVIOUS` | 이전 | 읽기(관리자 콘솔만) |

## 4. 약관 동의 기록 `terms_consent` (FR-002)

기록 데이터용 상위 엔티티(`RecordEntity`)를 쓴다. `created_at`이 동의한 시각이다.

| 열 | 타입 | 규칙 |
|---|---|---|
| `member_id` | `bigint` | 동의한 회원. 외래 키는 004가 더한다 |
| `terms_version_id` | `bigint` | `terms_version`의 외래 키 |

- `(member_id, terms_version_id)`는 겹칠 수 없다.
- 이용약관과 개인정보 수집·이용 동의문만 기록한다. 개인정보처리방침은 동의를 받지 않는다.

## 5. 가격 구간 `price_range` (FR-003)

수정하는 데이터용 상위 엔티티를 쓴다.

| 열 | 타입 | 규칙 |
|---|---|---|
| `lower_bound` | `integer` | 원 단위, 0 이상. 이 값을 포함한다 |
| `upper_bound` | `integer`, 비울 수 있음 | 하한보다 크다. 이 값은 포함하지 않는다. 비우면 상한 없음 |
| `display_order` | `integer` | 작은 값이 먼저. 같으면 `id` 순 |

- DB 제약: `int4range(lower_bound, upper_bound)`가 서로 겹칠 수 없다(배타 제약).
- 빈틈은 저장하지 않고 조회할 때 계산한다([research.md](research.md) R9).

## 6. 처음 넣는 데이터

[research.md](research.md) R3의 표를 따른다. 가격 구간의 표시 순서는 하한이 작은 것부터다.
