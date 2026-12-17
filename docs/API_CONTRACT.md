# VERIGATE API 계약 — 오류 응답 (Stage 2: Spring Boot)

오류는 **RFC 9457 `application/problem+json`** 으로 내려간다. (구현: `common/web/Problems`, `ErrorCode`,
`ApiExceptionHandler`, `FrameworkExceptionHandler`, 보안 필터 구간은 `ApiErrorWriter`)

```json
{
  "type": "https://docs.verigate.io/errors/validation-failed",
  "title": "VALIDATION_FAILED",
  "status": 400,
  "detail": "email: 올바른 이메일 형식이어야 합니다",
  "instance": "/portal/api/keys",
  "code": "VALIDATION_FAILED",
  "timestamp": "2026-12-14T12:00:00+09:00",
  "requestId": "b3f1c2e4-...",
  "errors": [{ "field": "email", "message": "올바른 이메일 형식이어야 합니다" }]
}
```

| 필드 | 설명 |
|---|---|
| `code` | **기계가 읽는 오류 코드(아래 표). 클라이언트는 이 값으로 분기한다.** `title`에도 같은 값이 들어간다 |
| `detail` | 사람이 읽는 설명. 문구는 바뀔 수 있으니 분기에 쓰지 않는다 |
| `status` / `instance` | HTTP 상태 / 요청 경로 |
| `type` | 오류 설명 문서 주소 (코드를 소문자-하이픈으로 바꾼 형태) |
| `timestamp` | ISO-8601 (오프셋 포함) |
| `requestId` | 요청 추적 번호. 응답 헤더 `X-Request-Id`와 같은 값이고 서버 로그에도 찍힌다. 문의 시 이 번호를 알려 주면 로그를 바로 찾는다. 클라이언트가 `X-Request-Id`를 보내면(영문·숫자·`._-`, 64자 이하) 그대로 쓰고, 아니면 서버가 새로 만든다 |
| `errors` | 입력 검증 실패 시에만 존재. 필드별 위반 목록 |

## Stage 1(Framework)과의 차이

| | Stage 1 | Stage 2 (이 문서) |
|---|---|---|
| 본문 | 자체 형식 `ApiError` (`error`, `message`, `path`) | RFC 9457 ProblemDetail (`code`, `detail`, `instance`) |
| 코드 값 | `ErrorCode` | **같은 `ErrorCode`, 같은 이름** (`error` ↔ `code`) |

코드 이름은 단계가 바뀌어도 그대로여야 클라이언트가 깨지지 않는다. 새 코드는 **반드시 `ErrorCode` enum에만 추가**한다.

## 오류 코드

| 코드 | HTTP | 의미 | 발생 위치 |
|---|---|---|---|
| MISSING_API_KEY | 401 | `X-API-Key` 헤더 없음 | 보안 필터 |
| INVALID_API_KEY | 401 | 존재하지 않는 키 | 보안 필터 |
| KEY_REVOKED | 401 | 폐기된 키로 호출. (키 로테이션 시도에서는 409 — 아래 참고) | 보안 필터 / ApiKeyService |
| KEY_EXPIRED | 401 | 만료된 키 | 보안 필터 |
| TENANT_SUSPENDED | 403 | 정지된 테넌트 | 보안 필터 |
| INSUFFICIENT_SCOPE | 403 | 키에 해당 모듈 스코프 없음 | 보안 설정 / 처리기 |
| FORBIDDEN | 403 | 그 밖의 권한 없음 | 처리기 |
| RATE_LIMITED | 429 | 분당 호출 한도 초과 | 보안 필터 |
| VALIDATION_FAILED | 400 | 요청 본문/파라미터 검증 실패 (`errors[]` 포함) | 처리기 |
| MALFORMED_JSON | 400 | JSON 파싱 불가 | 처리기 |
| MISSING_PARAMETER | 400 | 필수 쿼리 파라미터 없음 | 처리기 |
| INVALID_PARAMETER | 400 | 파라미터 타입 불일치 | 처리기 |
| INVALID_URL | 400 | URL 형식 오류 | ReliabilityProbeController |
| SSRF_TARGET_BLOCKED | 422 | 내부망 등 차단 대상 | 처리기 |
| NOT_FOUND | 404 | 없는 API 경로 | 처리기 |
| METHOD_NOT_ALLOWED | 405 | 허용되지 않는 HTTP 메서드 (`Allow` 헤더 포함) | 처리기 |
| UNSUPPORTED_MEDIA_TYPE | 415 | 지원하지 않는 Content-Type | 처리기 |
| NOT_ACCEPTABLE | 406 | 제공할 수 없는 Accept | 처리기 |
| KEY_NOT_FOUND | 404 | API Key 없음 | ApiKeyService |
| EMAIL_TAKEN | 409 | 이미 가입된 이메일 | SignupService |
| ORG_TAKEN | 409 | 이미 쓰는 조직 이름 | SignupService |
| INTERNAL_ERROR | 500 | 예기치 못한 서버 오류 (내부 메시지는 노출하지 않음) | 처리기 |

### 알려진 예외: KEY_REVOKED
같은 코드가 "폐기된 키로 호출(401)"과 "폐기된 키를 로테이션하려 함(409)" 두 곳에서 쓰인다. 기존 동작을 유지하려고
`new ApiException(ErrorCode.KEY_REVOKED, HttpStatus.CONFLICT, ...)`로 상태를 덮어썼다.

## 처리 구조
- 보안 필터 구간(컨트롤러 앞): `ApiErrorWriter`가 직접 쓴다.
- Spring MVC 표준 예외(검증·파라미터·JSON·404/405/415/406): `FrameworkExceptionHandler`. Boot의
  `ResponseEntityExceptionHandler`가 만든 ProblemDetail에 `code` 등을 덧붙인다. 가장 먼저 실행되도록 순서를 앞에 둔다
  (마지막 안전망이 표준 4xx를 500으로 바꾸지 않게).
- 우리가 만든 예외(업무·SSRF·권한)와 예상 못 한 오류: `ApiExceptionHandler` (`@RestController`에서 난 예외만).

## 아직 다루지 않는 것 (후속 작업)
- 감사 로그 강화는 별도 PR.
