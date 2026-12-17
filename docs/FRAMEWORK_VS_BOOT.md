# Framework ↔ Boot 4 차이 정리 (이관 안내)

> **상태: 팀 합의 전 제안.** Framework(Spring Framework 6, Maven)에서 만든 기능을 Boot 4(Gradle)로 옮길 때 무엇이 달라지는지 정리했다.
> Framework 저장소의 `docs/BOOT_MIGRATION_WATCH.md`는 "Framework 작업 중 신경 쓸 점"이고, 이 문서는 "옮길 때 바꿀 것"이다.
> 이 표의 내용은 두 저장소의 코드를 비교해 확인한 것이다. 새로 알게 된 차이가 있으면 이 문서에 추가한다.

## 1. 한눈에 보는 차이
| 영역 | Framework | Boot 4 |
|---|---|---|
| 빌드 | Maven (`pom.xml`, `./mvnw verify`), WAR | Gradle (`build.gradle`, `./gradlew build`), 실행 가능한 JAR |
| 실행 | Jetty 등 컨테이너에 WAR 배포 (`web.xml`이 시작점) | `main`에서 `SpringApplication`이 시작, 내장 서버 |
| Java | 21 | 25 |
| 설정 | `application.properties`를 `RootConfig`의 `@PropertySource`로 읽음 (`db.url` 등) | `application.yml` (`spring.datasource.*`, `verigate.*`), 타입 있는 설정은 `VerigateProperties` |
| DB 연결 | `PersistenceConfig`가 DataSource·트랜잭션·MyBatis를 직접 등록 | `spring.datasource` 설정으로 자동 구성, 클래스 없음 |
| SQL 접근 | MyBatis 매퍼 (`ApiKeyMapper`, `@Mapper`) | `JdbcClient` (`ApiKeyRepository`, `AuditService`) |
| 화면 | JSP (`WEB-INF/views/*.jsp`) | Thymeleaf (`resources/templates/*.html`) |
| 정적 파일 | `webapp/resources/` | `resources/static/` |
| 필터 순서 | `web.xml`의 `filter-mapping` 순서 | `FilterRegistrationBean`의 order (`WebConfig`) |
| 오류 응답 | `ApiError` 본문, 코드는 `$.error` | RFC 9457 `ProblemDetail`, 코드는 `$.code` (`Problems`) |
| 표준 오류 처리 | `ApiExceptionHandler` + `ApiProtocolExceptionHandler` | `ApiExceptionHandler` + `FrameworkExceptionHandler` |
| 로그 패턴 | `logback.xml`의 패턴 | `application.yml`의 `logging.pattern.level` |
| JSON | Jackson 2 | Jackson 3 (패키지 `tools.jackson`) |
| 테스트 설정 | `@SpringJUnitWebConfig` + `@ContextHierarchy(RootConfig, WebMvcConfig)` | `@SpringBootTest` + `@AutoConfigureMockMvc` |

## 2. 똑같은 것 (옮길 때 바꾸지 않는다)
- 패키지 구조 (`io.verigate.account`, `apikey`, `common.*`, `module`, `web`)
- `ErrorCode` enum의 **이름**과 HTTP 상태
- `AuditAction`, `AuditResult`, 감사 로그의 동작(키 마스킹, 접속 IP, `recent`)
- `requestId` 규칙 (`X-Request-Id`, 허용 문자 `[A-Za-z0-9._-]` 64자 이내)
- `docs/API_CONTRACT.md`의 코드 이름, `schema.sql`의 테이블·컬럼

## 3. 옮길 때 바꾸는 방법
### 3-1. SQL 접근: MyBatis → JdbcClient
```java
// Framework: 인터페이스 + 어노테이션
@Mapper
public interface ApiKeyMapper {
    @Select("SELECT ... FROM api_key WHERE tenant_id = #{tenantId}")
    List<Row> findByTenant(String tenantId);
}

// Boot: 클래스 + JdbcClient (파라미터는 :이름)
jdbc.sql("SELECT ... FROM api_key WHERE tenant_id = :t")
    .param("t", tenantId)
    .query(rowMapper).list();
```
`#{x}`는 `:x`로 바꾸고, 매핑은 `RowMapper`나 `query(Record.class)`로 한다. 조직 조건(`tenant_id`)을 빠뜨리지 않는지가 옮길 때 가장 중요한 확인 항목이다.

### 3-2. 오류 응답: `ApiError` → `ProblemDetail`
- 예외를 던지는 쪽은 그대로다: `throw new ApiException(ErrorCode.X, HttpStatus.Y, "메시지")`.
- 응답을 직접 만드는 코드는 `Problems`를 쓴다. 보안 필터에서 직접 쓰는 곳은 `ApiErrorWriter(ErrorCode)`로 같다.
- 본문에는 `code`, `title`, `detail`, `instance`, `type`, `timestamp`, `errors`, `requestId`가 있다. 자세한 것은 `docs/API_CONTRACT.md`.

### 3-3. 필터 등록: `web.xml` → `WebConfig`
```java
@Bean
FilterRegistrationBean<RequestIdFilter> requestIdFilterRegistration() {
    var reg = new FilterRegistrationBean<>(new RequestIdFilter());
    reg.setOrder(Ordered.HIGHEST_PRECEDENCE);   // Spring Security보다 앞
    return reg;
}
```
Boot에서 Spring Security 필터의 order는 -100이다. 그보다 앞이면 보안 필터 오류에도 `requestId`가 붙고, 바로 뒤(-99)에 두면 인증 결과를 쓰는 필터가 된다. 새 필터는 **어디에 있어야 하는지**를 PR에 적는다.

### 3-4. 설정 읽기
- Framework `@Value("${verigate.x}")` → Boot는 `application.yml`의 `verigate.x`와 `VerigateProperties` 레코드에 추가한다.
- 새 설정은 `application.yml`에 적고, 값의 의미를 같은 줄 주석으로 남긴다.

### 3-5. 화면
JSP 태그(`<c:forEach>`, `${...}`)는 Thymeleaf(`th:each`, `th:text`)로 바꾼다. 화면은 이번 이관의 중심이 아니므로, 화면을 바꾸는 PR은 따로 나눈다.

### 3-6. 테스트
| Framework | Boot |
|---|---|
| `@SpringJUnitWebConfig` + `@ContextHierarchy(...)` | `@SpringBootTest` + `@AutoConfigureMockMvc` |
| `jsonPath("$.error").value("KEY_REVOKED")` | `jsonPath("$.code").value("KEY_REVOKED")` |
| `@Autowired ApiKeyService`처럼 서비스 주입 | 같음 |
| `new JdbcTemplate(dataSource)` | 주입된 `JdbcClient` 또는 `JdbcTemplate`을 쓴다 |

웹 테스트 환경은 요청 정보(`127.0.0.1`)를 자동으로 심어 둔다. "요청 밖"을 테스트하려면 `RequestContextHolder.resetRequestAttributes()`를 먼저 호출한다.

## 4. 흔한 함정
1. **`$.error`를 그대로 두어서 테스트가 실패한다.** Boot는 `$.code`다.
2. **`HttpStatus.UNPROCESSABLE_ENTITY` 대신 `HttpStatus.UNPROCESSABLE_CONTENT`를 쓴다.** Spring 7에서 이름이 바뀌었고, Boot 코드(`ErrorCode`)는 새 이름을 쓴다.
3. **Jackson 패키지가 다르다.** `com.fasterxml.jackson`이 아니라 `tools.jackson`이다 (애노테이션 일부는 예외이므로 컴파일러 안내를 따른다).
4. **표준 오류(404/405/415 등)는 `FrameworkExceptionHandler`가 `ProblemDetail`로 맞춘다.** 새 표준 예외를 처리할 때는 먼저 `ProblemDetail`이 어디서 만들어지는지(`handleExceptionInternal`) 확인하고, **`super`를 호출한 뒤에** `code` 같은 속성을 덧붙인다.
5. **DB 스키마만 바꾸고 다른 저장소를 잊는다.** `schema.sql`은 두 저장소 모두 고친다. 지금은 메모리 DB라 마이그레이션이 필요 없지만, 실제 DB를 쓰면 컬럼 추가에는 마이그레이션이 필요하다 (`CREATE TABLE IF NOT EXISTS`는 컬럼을 추가하지 않는다).

## 5. 이관 PR 체크리스트
- [ ] Framework의 어느 PR을 옮기는지 PR 본문에 적었다.
- [ ] `ErrorCode`/`AuditAction` 이름과 HTTP 상태가 Framework와 같다.
- [ ] 조직(`tenant_id`) 조건이 모든 쿼리에 들어 있다.
- [ ] 테스트가 Framework와 **같은 시나리오·같은 기대값**이고, `$.error`를 `$.code`로 바꿨다.
- [ ] `docs/API_CONTRACT.md`와 `docs/ERD.md`를 필요한 만큼 고쳤다.
- [ ] `./gradlew build`가 통과한다.
