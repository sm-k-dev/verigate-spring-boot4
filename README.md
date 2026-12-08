# VERIGATE — Spring Boot 4.2 (2단계, Java 25)

`verigate_unified_product_prototype_concept_c_high_contrast_editorial.html` 디자인 시안(High-Contrast Editorial)을 그대로 쓰는 VERIGATE 스타터 프로젝트입니다.

- 스택: Spring Boot 4.2 (Framework 7 · Security 7 · Jakarta EE 11) · Thymeleaf · JdbcClient · Jackson 3 · Java 25 (ScopedValue, Virtual Threads)
- Spring Framework 6.2로 만든 1단계 버전(`verigate-spring-framework`, 별도 프로젝트)을 Boot 4로 옮긴 것입니다. 화면·URL·보안 모델·DB 스키마·API 계약은 같고, 바뀐 것은 "누가 빈을 조립하느냐"입니다 (아래 비교표).

## 실행

JDK 25가 필요합니다.

```powershell
.\gradlew.bat bootRun   # http://localhost:8080
.\gradlew.bat test
.\gradlew.bat bootJar; java -jar build\libs\verigate-spring-boot4-0.1.0-SNAPSHOT.jar
```

**데모 계정** (로컬 전용, `verigate.demo.enabled=true`일 때만 생성 — 비밀번호 `verigate-demo-1234`)

| 역할 | 이메일 | 로그인 후 이동 |
|---|---|---|
| ORG_ADMIN | jihoon.seo@acme-fintech.kr | /portal |
| DEVELOPER | minsu.kim@acme-fintech.kr | /portal |
| PLATFORM_OPS | ops@verigate.io | /admin |

로그인 화면 왼쪽의 DEMO QUICK LOGIN 버튼으로 바로 로그인할 수 있습니다.

**외부 API 호출 예시** (시드된 테스트 키)

```powershell
curl.exe -X POST http://localhost:8080/v1/secret/scan -H "X-API-Key: vg_test_localdemo_0000000000000000" -H "Content-Type: application/json" -d '{\"content\":\"aws = AKIAIOSFODNN7EXAMPLE\"}'
```

## 화면 ↔ URL ↔ 파일

프로토타입의 탭 8개가 각각 URL 하나, 템플릿 하나, JS 파일 하나가 됐습니다. 페이지 JS는 `src/main/resources/static/js/pages/`에 있습니다.

| 프로토타입 탭 | URL | 접근 | 템플릿 (`src/main/resources/`) | 페이지 JS |
|---|---|---|---|---|
| 01 브랜드 & 랜딩 | `/` | 공개 | `templates/brand.html` | `brand.js` |
| 02 아키텍처 & 격리 | `/architecture` | 공개 | `templates/architecture.html` | `architecture.js` |
| 03 개발자 포털 | `/portal?tab=keys` | 로그인 | `templates/portal.html` | `keys.js` + `portal.js` |
| 04 회원 & 결제 | `/member` | 로그인 | `templates/member.html` | `keys.js` + `member.js` |
| 05 관리자 콘솔 | `/admin` | PLATFORM_OPS | `templates/admin.html` | `admin.js` |
| 06 로그인/가입 | `/auth/login`, `?mode=signup` | 공개 | `templates/auth.html` | `auth.js` |
| 07 로드맵 | `/roadmap` | 공개 | `templates/roadmap.html` | `roadmap.js` |
| 08 상태 & SLA | `/status` | 공개 | `templates/status.html` | `status.js` |

공통 리소스:

- `css/verigate.css` — 디자인 토큰(`:root`의 `--vg-paper`, `--vg-signal` …) + 공통 스타일 (오프화이트 바탕 + 세로 컬럼 라인, 파란 `tab-active`, 패킷 시뮬레이터 하이라이트 …)
- `css/verigate-utilities.css` — 화면에서 쓰는 유틸리티 클래스(`flex`, `px-4`, `md:grid-cols-12` …)만 담은 순수 CSS (아래 "스타일" 참고)
- `js/common.js` — 토스트·복사, 페이지 이동, 세션 바, 약관 모달, CSRF 포함 `VG.api()` fetch 헬퍼
- 레이아웃 `templates/layout/base.html`, 모달 `templates/fragments/modals.html`

## 구조

패키지 구조·URL·DB 스키마·JS는 Spring Framework 버전(1단계)과 같습니다. Boot로 바뀌면서 달라진 파일:

```
src/main/java/io/verigate
├─ VerigateApplication          web.xml + RootConfig + WebMvcConfig 대체
├─ config/
│  ├─ VerigateProperties        @ConfigurationProperties record (verigate.*)
│  ├─ SecurityConfig            Security 7, @EnableMethodSecurity 같은 컨텍스트
│  └─ WebConfig                 TenantContextFilter 순서 등록, SSRF 인터셉터 달린 RestClient
├─ common/tenant/TenantContext  ThreadLocal → ScopedValue
├─ common/ssrf/SsrfGuardInterceptor   RestClient ClientHttpRequestInterceptor
├─ common/web/Problems          RFC 9457 ProblemDetail
├─ account/AccountRepository    MyBatis 매퍼 → JdbcClient
└─ apikey/ApiKeyRepository      〃  (ApiKey는 record)
src/main/resources/
├─ application.yml              DataSource, SQL init, virtual threads, verigate.*
├─ templates/                   Thymeleaf: layout/base.html, fragments/modals.html, 페이지 8개
└─ static/                      css/verigate.css, css/verigate-utilities.css, js/common.js, js/pages/*.js
```

H2 콘솔이 필요하면 `spring.h2.console.enabled: true` 후 `/h2-console` (시큐리티 permitAll 추가 필요).

H2 콘솔이 필요하면 `spring.h2.console.enabled: true` 후 `/h2-console` (시큐리티 permitAll 추가 필요).

## 스타일 (순수 CSS, Tailwind 없음)

Tailwind CDN·빌드 도구 없이 정적 CSS 두 개만 씁니다. 템플릿의 클래스 이름(`px-4`, `hover:bg-signalHover`, `md:col-span-5` …)은 시안 그대로 두고, 그 클래스들을 순수 CSS 규칙으로 직접 정의해 둡니다. Tailwind 시절과 계산 스타일이 같은지 1280px 8개 화면 + 375px 7개 화면에서 요소별로 비교해 확인했습니다.

- 색·폰트·그림자를 바꾸려면 `verigate.css`의 `:root` 변수(`--vg-*`)만 고치면 됩니다.
- 템플릿/JS에 새 유틸리티 클래스를 쓰면 `verigate-utilities.css`에 규칙을 직접 추가합니다. 작성 규칙은 파일 맨 위 주석에 있습니다. 요약:

```css
/* 특수문자는 이스케이프: md:px-6 → .md\:px-6, bg-ink/60 → .bg-ink\/60, w-[360px] → .w-\[360px\] */
.mt-7 { margin-top: 1.75rem; }                         /* 간격 1 = 0.25rem */
.text-cobaltOp { color: var(--vg-cobalt-op); }         /* 색은 --vg-* 토큰 */
.hover\:bg-ink:hover { background-color: var(--vg-ink); }
@media (min-width: 1024px) {                           /* sm 640 / md 768 / lg 1024 블록 안에 */
  .lg\:grid-cols-5 { grid-template-columns: repeat(5, minmax(0, 1fr)); }
}
```

같은 속성을 건드리는 클래스끼리는 **파일에서 아래에 있는 규칙이 이깁니다** (예: `hidden`은 display 규칙들 뒤). 새 규칙은 같은 종류 규칙 옆에 넣으세요.

CDN 스크립트가 사라지면서 CSP에서 `'unsafe-eval'`과 `cdn.tailwindcss.com`도 뺐습니다.

## DB 설계

스키마는 `src/main/resources/db/schema.sql`. ERD와 테이블·컬럼 설명, 앞으로 추가할 테이블 설계안은 [docs/ERD.md](docs/ERD.md)에 있습니다.

## 실제로 서버에 연결된 것 vs 아직 데모 데이터인 것

**서버 연결됨**

- 로그인 / 로그아웃 / 회원가입 (테넌트 생성 + ORG_ADMIN 계정 + 스타터 API Key를 한 트랜잭션으로)
- 상단 세션 바 (SecurityContext의 사용자, 조직, 테넌트, 역할, 플랜)
- API Key 발급·폐기·로테이션 (`/portal/api/keys`, 원문은 발급 직후 1회만, DB에는 SHA-256 해시만)
- 외부 API `/v1/**` — `X-API-Key` 인증, 스코프 검사(403), 폐기/만료(401), 분당 호출 한도(429), SSRF 차단(422)
  - `POST /v1/domain/inspect` — DNS(A/SPF/DMARC/CAA) + TLS 핸드셰이크 (검증된 IP로 직접 연결, DNS rebinding 차단)
  - `POST /v1/secret/scan` — 키·토큰 패턴 탐지, 마스킹 결과만 반환, 저장 안 함
  - `POST /v1/reliability/probe` — 대상 URL HEAD 응답코드·지연시간 (리다이렉트 미추적)
- 테넌트 격리 — 모든 키 조회/수정 쿼리에 `tenant_id` 조건, 다른 테넌트 키는 404

**아직 프로토타입 데모 데이터 (JS 배열)** — 대시보드 지표, 감사 로그 화면, 모듈 리포트, 샌드박스 응답, 팀/결제/세션, 관리자 콘솔, 로드맵, 상태 페이지. `keys.js`가 `VG.api()`로 REST를 호출하는 방식을 그대로 따라 하나씩 서버로 옮기면 됩니다.

**아직 미구현 (TODO)**: 2FA TOTP 검증, 비밀번호 찾기 메일, GitHub/Google SSO(OAuth2 Client), 나머지 3개 모듈(webhook/sentinel/security), Redis 기반 분산 Rate Limit, PostgreSQL 전환.

## 마이그레이션 비교표 (Spring Framework 6.2 → Spring Boot 4.2)

왼쪽 열이 별도 프로젝트 `verigate-spring-framework`, 이 프로젝트가 오른쪽 열입니다.

| 주제 | Spring Framework 6.2 | Spring Boot 4.2 | 파일 |
|---|---|---|---|
| 진입점 | `web.xml` + `ContextLoaderListener`(루트) + `DispatcherServlet`(자식) | `@SpringBootApplication` 하나 | `web.xml` → `VerigateApplication` |
| 컨텍스트 | 루트/서블릿 2단 계층. 컨트롤러를 루트에서 스캔하면 빈이 두 번 생김 → include/exclude 필터로 분리 | 단일 컨텍스트 | `RootConfig`, `WebMvcConfig` |
| 설정값 | `@PropertySource` + `PropertySourcesPlaceholderConfigurer` + `@Value` | `@ConfigurationProperties` record | `VerigateProperties` |
| DataSource/TX | `HikariDataSource`, `DataSourceTransactionManager`, `DataSourceInitializer` 수동 등록 | `spring.datasource.*`, `spring.sql.init.*` | `PersistenceConfig` → `application.yml` |
| 데이터 접근 | MyBatis 애노테이션 매퍼 + `SqlSessionFactoryBean` | `JdbcClient` + record 매핑 | `*Mapper` → `*Repository` |
| JSON | Jackson 2 `MappingJackson2HttpMessageConverter` 수동 등록 | Jackson 3 (`tools.jackson`) 자동 구성 | `WebMvcConfig`, `ApiErrorWriter` |
| 에러 응답 | 커스텀 `ApiError` record | RFC 9457 `ProblemDetail` (`code` 확장 필드) | `ApiError` → `Problems` |
| 시큐리티 필터 등록 | `DelegatingFilterProxy`를 `web.xml`에 선언, 순서 = filter-mapping 순서 | Boot가 등록, 순서는 `FilterRegistrationBean` | `web.xml` → `WebConfig` |
| 경로 매칭 | 루트 컨텍스트에서 `MvcRequestMatcher` 불가 → `PathPatternRequestMatcherBuilderFactoryBean` 등록 필요 | Security 7 기본이 PathPattern | `SecurityConfig` |
| 메서드 보안 | `@EnableMethodSecurity`를 **자식** 컨텍스트(`WebMvcConfig`)에 둬야 컨트롤러에 적용 | 아무 `@Configuration`에나 | `WebMvcConfig` → `SecurityConfig` |
| 테넌트 컨텍스트 | `ThreadLocal` + `finally clear()` (빠뜨리면 다음 요청에 누수) | `ScopedValue` (Java 25) — 범위를 벗어나면 자동 해제 | `TenantContext(Filter)` |
| 외부 호출 SSRF | `HttpClient` 호출 전에 `SsrfGuard`를 직접 호출 | `RestClient` + `ClientHttpRequestInterceptor` — 호출자가 빠뜨릴 수 없음 | `ReliabilityProbeController`, `SsrfGuardInterceptor` |
| 시드 데이터 | `SmartInitializingSingleton` (자식 컨텍스트 refresh 이벤트가 부모로 전파돼 리스너가 두 번 도는 문제 회피) | `ApplicationRunner` | `DemoDataInitializer` |
| 뷰 | JSP + JSTL, 정적 include(`.jspf`), CSRF hidden input 직접 작성 | Thymeleaf fragment, `th:action`이 CSRF 자동 삽입 | `layout/*` |
| 스레드 | 플랫폼 스레드 | `spring.threads.virtual.enabled=true` | `application.yml` |
| 테스트 | `@ContextHierarchy`로 루트/자식 재현 + 필터 수동 추가 | `@SpringBootTest` + `@AutoConfigureMockMvc` | `ApiSecurityIntegrationTest` |
| 실행 | WAR → Jetty/Tomcat (`mvnw jetty:run`) | 실행 가능 JAR (`gradlew bootRun`) | `build.gradle` |

마이그레이션 중 실제로 걸린 차이: Security 7은 로그인 리다이렉트를 상대경로(`/auth/login`)로 보냅니다 (6.5는 절대 URL). 두 프로젝트의 `ApiSecurityIntegrationTest`에서 해당 assertion을 비교해 보세요.

## 테스트

```powershell
.\gradlew.bat test
```

25개: SSRF 차단 대역 16개 + 보안 통합 9개 (키 없음 401, 잘못된 키 401, 스코프 부족 403, 내부망 대상 422, 비로그인 포털 리다이렉트, ORG_ADMIN의 /admin 403, CSRF 없는 쓰기 403, 발급한 키가 폐기 직후 401 KEY_REVOKED).
