# Quickstart: 공통 기반

001을 만든 뒤 실행하고 검증하는 안내다. 계약은 [contracts/](contracts/), 데이터는 [data-model.md](data-model.md)를 본다.
명령과 스크립트 이름이 바뀌면 이 문서를 함께 고친다.

## 1. 준비

| 도구 | 버전 | 쓰는 곳 |
|---|---|---|
| JDK | 21 | 서버 |
| Node.js | 26 | 웹, 앱, 공통 패키지 |
| pnpm | 최신 | 웹, 앱, 공통 패키지 |
| Docker | 아무 버전 | 개발용 PostgreSQL만. 테스트에는 필요 없다 |
| gitleaks | 최신 | 커밋할 때 비밀 정보 검사. 없으면 커밋이 막힌다 |
| Android 휴대폰 | | 앱 확인(에뮬레이터는 쓰지 않는다) |

## 2. 실행

개발 중에는 필요한 것만 띄운다(constitution "개발 환경 제약").
명령은 저장소 루트에서 실행한다. Windows와 Mac의 명령이 다르면 둘 다 적고, 하나만 있으면 양쪽에서 같다.

```shell
docker compose up -d postgres
```

```powershell
cd server; .\gradlew.bat bootRun
```

Mac:

```bash
cd server && ./gradlew bootRun
```

- 처음 한 번은 저장소 루트의 `.env.example`을 `.env`로 복사한다. `JWT_SECRET`과 `OTP_ENCRYPTION_KEY`가 비어 있으면 서버가 뜨지 않는다([002 quickstart](../002-operator-account/quickstart.md) 1장).
  주소 검색의 승인키도 넣거나 예시 주소로 바꾼다([006 quickstart](../006-program-schedule/quickstart.md) 1장).
  `bootRun`은 `local` 프로필로 뜨고 `.env`를 읽는다([research.md](research.md) R16).

```shell
pnpm install; pnpm --filter web dev
```

```shell
pnpm --filter mobile start
```

- `pnpm install`을 하면 git 훅도 함께 켜진다. 서버만 작업할 때는 직접 켠다([git-checks.md](../../docs/git-checks.md) 1장).
- 서버는 `localhost:8080`, 웹은 `localhost:3000`이다. 웹의 `/api/**` 요청은 서버로 넘어간다.
- 앱은 같은 네트워크의 Android 휴대폰에서 연다. 앱을 띄우기 전에 서버 주소를 PC IP로 바꾼다.
  Mac의 PC IP는 Wi-Fi라면 보통 `ipconfig getifaddr en0`으로 확인한다.

  ```powershell
  $env:EXPO_PUBLIC_API_URL = 'http://<PC IP>:8080'; pnpm --filter mobile start
  ```

  Mac:

  ```bash
  EXPO_PUBLIC_API_URL='http://<PC IP>:8080' pnpm --filter mobile start
  ```

- 휴대폰에서 사진을 보려면 `.env`의 `STORAGE_BASE_URL`도 `http://<PC IP>:8080`으로 바꾸고 서버를 다시 띄운다([research.md](research.md) R8).
  사진 주소는 `exp://<PC IP>:8081/--/dev/photo?url=<URL 인코딩한 사진 주소>`로 열어 확인한다.
- 앱의 공통 부품은 Expo Go에서 `exp://<PC IP>:8081/--/dev`를 열어 확인한다. `/dev` 화면은 개발 서버로 열었을 때만 보인다.
- 휴대폰 브라우저에서 웹을 볼 때는 빌드한 웹을 연다. 개발 서버는 다른 기기의 접속을 막는다.

  ```shell
  pnpm --filter web build; pnpm --filter web start
  ```

- OpenAPI 명세와 Swagger UI는 `local` 프로필(과 자동 테스트의 `test` 프로필)에서만 열린다.

## 3. 자동 테스트

```powershell
cd server; .\gradlew.bat test
```

Mac:

```bash
cd server && ./gradlew test
```

```shell
pnpm -r test
```

```powershell
$env:E2E_CHANNEL = 'msedge'; pnpm --filter web e2e --project=chromium
```

Mac:

```bash
E2E_CHANNEL=chrome pnpm --filter web e2e --project=chromium
```

- e2e는 웹을 빌드해 3100번 포트에, 실제 서버를 빈 내장 DB와 함께 8180번 포트에 띄운다(002 T046). 끝낼 때 쓰는 8181번 포트도 비어 있어야 한다. 개발 DB와 Docker는 쓰지 않는다. 대부분의 테스트는 서버 응답을 흉내 낸다. `E2E_CHANNEL`은 PC에 설치된 브라우저로 돌린다는 뜻이다. 빼면 Playwright가 받은 Chromium을 쓴다.
- GitHub 검사의 e2e는 Chromium과 WebKit을 함께 돌린다. PC에서 WebKit까지 돌리려면 `pnpm --filter web exec playwright install webkit`으로 먼저 받는다.
- 서버 테스트는 공통 테스트 기반 클래스가 `test` 프로필을 켜고 내장 PostgreSQL로 돌아서 Docker가 꺼져 있어도 된다.
- 서버 API를 바꾼 뒤에는 `pnpm gen:api`로 `packages/api-types`를 다시 만든다. 서버 테스트로 명세를 내보낸 뒤 타입을 만들므로 Docker DB가 필요 없다([research.md](research.md) R4).

코드 검사(ESLint, 타입)는 다음으로 돌린다.

```shell
pnpm lint; pnpm -r typecheck
```

## 4. 검증 시나리오

001만으로는 계정·예약 화면이 아직 없다. 그래서 권한·동시 수정·사진 검사는 서버 테스트의 시험용 API로 확인한다.
로그인은 테스트 코드에만 있는 인증 수단과 가짜 계정 상태로 흉내 낸다([research.md](research.md) R5). 실제 로그인으로는 002·004를 만들 때 다시 확인한다.
spec의 수용 시나리오 1·4처럼 다른 spec이 있어야 하는 흐름은 그 spec을 만들 때 다시 확인한다.

| 확인할 것 | 근거 | 방법 | 기대 결과 |
|---|---|---|---|
| 규칙에 없는 API는 막힌다 | FR-002, SC-001 | 서버 테스트: 경로 규칙에 없는 요청을 로그인 없이, 로그인해서 보내기 | 로그인 없이는 401 `UNAUTHENTICATED`, 로그인하면 403 `FORBIDDEN`. 둘 다 `ApiResult` 실패 형식 |
| 다른 영역의 로그인은 받지 않는다 | FR-003, SC-001, 수용 시나리오 4 | 서버 테스트: 회원으로 `/api/admin/**`, 운영자로 `/api/host/**`. 같은 ID(예: 5번)의 회원 토큰과 운영자 토큰을 바꿔 보내기 | 모두 401 `UNAUTHENTICATED` |
| 로그인 없이 여는 경로 | R5 | 서버 테스트: `test` 프로필에서 `GET /files/…`, `/v3/api-docs`, 상태 확인 부르기. 명세 공개 설정을 끈 테스트 설정으로 `/v3/api-docs` 다시 부르기 | 셋 다 로그인 없이 열린다. 명세 설정을 끄면 `/v3/api-docs`는 막힌다. Docker DB를 쓰는 `local` 프로필은 자동 테스트에서 켜지 않는다 |
| 방문자는 허용한 API만 쓴다 | FR-023 | 서버 테스트: 로그인 없이 허용 목록에 없는 손님 API 부르기 | 401 `UNAUTHENTICATED`. 허용 목록의 실제 API는 007·010·003·004를 만들 때 확인한다 |
| 역할이 모자라면 막힌다 | FR-003, FR-016, SC-001 | 서버 테스트: 호스트가 아닌 회원과 그만둔 호스트로 `/api/host/**` | 403 `FORBIDDEN` |
| 역할 변경은 다음 요청부터 적용된다 | 002 FR-006, 005 | 서버 테스트: 같은 토큰으로 요청 → DB에서 역할·호스트 상태 변경 → 같은 토큰으로 다시 요청 | 두 번째 요청은 바뀐 역할로 판단된다 |
| 쿠키 인증 요청은 CSRF 토큰이 있어야 한다 | tech-stack 4.2 | 서버 테스트: 쿠키로 인증한 `POST`를 CSRF 토큰 없이 보내기 | 403 `CSRF_INVALID` (`FORBIDDEN`이 아님) |
| 처리하지 못한 예외 | FR-015 | 서버 테스트: 시험용 API에서 예외 발생 | 500 `TEMPORARY_ERROR` (401·403으로 바뀌지 않음), `error.traceId`가 있고 서버 로그에 같은 값이 남는다 |
| Spring이 내는 4xx는 원래 상태를 지킨다 | FR-015, api-common 2장 | 서버 테스트: 지원하지 않는 메서드, 지원하지 않는 형식, 읽을 수 없는 JSON, 없는 API 경로 | 405 `METHOD_NOT_ALLOWED`, 415 `UNSUPPORTED_MEDIA_TYPE`, 400 `BAD_REQUEST`, 404 `NOT_FOUND`. 모두 `ApiResult` 실패 형식이고 500이 아니다 |
| 업로드 크기 초과(CSRF 헤더 있음) | FR-021, api-common 2장 | 서버 테스트: CSRF 헤더를 넣은 쿠키 인증 요청으로 10MB 넘는 사진 보내기 | 413 `IMAGE_TOO_LARGE`, `ApiResult` 실패 형식 |
| 업로드 크기 초과(필터 단계) | FR-021, api-common 2장 | 서버 테스트: CSRF 헤더 없이 10MB 넘는 사진 보내기 | 필터 순서에 따라 403 `CSRF_INVALID` 또는 413이며, 어느 쪽이든 `ApiResult` 실패 형식이고 500이 아니다 |
| 내용 없는 성공과 목록 형식 | api-common 2·3장 | 서버 테스트: 시험용 삭제 API, 관리 목록 API(`page=1`, `sort=createdAt,desc`) | 삭제는 200과 `data: null`. 목록은 `items`·`page`(1부터)·`totalPages`이고 `content`·`pageable`이 없다 |
| 남의 데이터는 없는 것처럼 보인다 | FR-016, 수용 시나리오 2 | 서버 테스트: 다른 회원 소유 데이터 조회 | 404 `NOT_FOUND` |
| 역할에 없는 메뉴는 권한 없음 | FR-016, 수용 시나리오 3 | 서버 테스트: 콘텐츠 담당으로 백오피스 메뉴 API | 403 `FORBIDDEN` |
| 먼저 바뀐 데이터는 덮어쓰지 않는다 | FR-022, SC-003, 수용 시나리오 7 | 서버 테스트: 같은 `version`으로 두 번 수정 | 두 번째는 409 `CONFLICT_MODIFIED`이고 첫 번째 변경이 남는다 |
| 이미 처리된 건은 다시 처리하지 않는다 | FR-022 | 서버 테스트: 같은 처리 요청 두 번 | 두 번째는 409 `ALREADY_PROCESSED`와 `error.details.currentStatus` |
| 사진 조건 | FR-021 | 서버 테스트: GIF, 확장자만 바꾼 파일, 10MB를 넘는 JPG, 가로 8,001픽셀 PNG, 정확히 10MB인 JPG, 정상 PNG·WEBP | GIF·확장자는 400 `IMAGE_INVALID_TYPE`, 10MB 초과는 413 `IMAGE_TOO_LARGE`(연결 끊김 없음), 8,001픽셀은 400 `IMAGE_TOO_LARGE_DIMENSION`. 나머지는 201과 가로·세로이고 저장 형식이 올린 형식과 같다 |
| 사진 메타데이터 제거 | FR-021, research R8 | 서버 테스트: GPS와 방향 정보가 있는 JPG 올리기 | 저장된 파일에 EXIF가 없고, 방향이 반영된 가로·세로가 응답된다 |
| 손님은 사진을 올릴 수 없다 | FR-002, research R8 | 서버 테스트: 호스트가 아닌 회원으로 `POST /api/host/images` | 403 `FORBIDDEN` |
| 여러 장 중 실패한 것만 거절 | FR-021 | 웹: 정상 2장과 형식이 틀린 1장을 함께 고르기 | 틀린 1장만 이유와 함께 거절되고 2장은 올라간다 |
| 10MB에 가까운 사진이 웹 전달 단계를 통과한다 | FR-021, research R2·R8 | 웹: 9.9MB JPG를 웹 주소(`localhost:3000/api/...`)로 올리기 | 201 |
| 동시 수정 안내(화면) | FR-022, 수용 시나리오 7 | 웹 Playwright: 수정 양식에서 409 `CONFLICT_MODIFIED` 응답을 흉내 내기 | 안내가 보이고 입력이 남으며, 다시 불러오기로 최신 내용을 받는다 |
| 일시·금액 표기 | FR-005, FR-006 | `packages/shared` 단위 테스트(기기 시간대를 KST가 아닌 값으로 두고도 실행) | 올해 일시는 "12월 20일 (일) 오후 2:00", 다른 해는 연도 붙음, 관리 형식 "2026-12-20 14:00", "45,000원". 기기 시간대와 관계없이 같다 |
| 손님 목록 결과 건수 | FR-019 | 서버 테스트: 커서 없이 부른 첫 응답과 다음 응답 | 첫 응답에만 `totalElements`가 있다 |
| 오류 화면 | FR-015 | 웹 Playwright: 영역마다 없는 주소, 403·500 응답을 흉내 낸 화면 | E-01, E-02, E-03이 영역 레이아웃 안에 보이고 가는 수단이 있다 |
| 래퍼가 아닌 응답과 CSRF 실패 | FR-015, FR-016 | `packages/shared` 단위 테스트: 본문 없는 413·502, HTML 본문의 404, `CSRF_INVALID` 응답을 응답 해석 함수에 넣기 | 413은 용량 이유, 502는 E-03, 404는 E-01. `CSRF_INVALID`는 E-02가 아니라 다시 보내기로 이어진다 |
| 다른 영역 로그인 | FR-003 | 웹 Playwright: 회원 로그인 상태로 `/admin` 열기 | 관리자 콘솔의 로그인 화면이 보인다 |
| 화면 모드 | FR-020, 수용 시나리오 5 | 웹 Playwright: 다크 모드 쿠키를 두고 로그인 없이 손님 웹 열기. `/admin` 열기 | 손님 웹은 처음부터 다크, 관리자 콘솔은 라이트 |
| 이탈 경고 | FR-012, 수용 시나리오 6 | 웹 Playwright: 입력한 양식에서 다른 화면으로 이동 | 경고가 보이고 머무르기·나가기를 고를 수 있다 |
| 로그인 복귀의 `next` 검사 | FR-009 | 웹 단위 테스트: 외부 주소, 다른 영역 경로를 `next`로 넘기기 | 영역 첫 화면으로 간다 |
| 앱 오류 화면 | FR-015 | Android 실기기: 비행기 모드에서 화면 열기 | 일시 오류와 다시 시도가 보인다 |
