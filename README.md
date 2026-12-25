# AirCheck Server 🌤️

[오늘공기](https://github.com/choidev2026/aircheck) 앱의 백엔드 서버

> **Spring Boot 3.4** + **Kotlin** + **헥사고날 아키텍처**

---

## 역할

```
앱 ──▶ aircheck-server ──▶ 에어코리아 API (대기질)
                       ──▶ 기상청 API (날씨)
```

- **API 프록시**: 앱에서 직접 호출하지 않고 서버 경유
- **캐싱**: 동일 요청 1시간 캐시 → API 할당량 절약
- **데이터 통합**: 날씨 + 대기질 한 번에 응답

---

## 아키텍처

### 멀티모듈 + 헥사고날 (Port-Adapter)

> 아래 모듈 목록은 **2026-11-29 기준 예시**다. 의존 구조를 설명하려는 것이라 모듈이 바뀌어도 따로 고치지 않는다.
> 현재 모듈 목록과 각 모듈의 역할은 `settings.gradle.kts` 주석을 본다.

의존 방향은 `→`로 쓴다 (왼쪽이 오른쪽을 사용한다).

- `:app` → 모든 `:feature:*`, `:adapter:*`, `:core:*` (부트스트랩, 빈 조립)
- `:feature:weather`, `:feature:app-version`, `:feature:admin` → `:core:domain`
- `:adapter:kma`, `:adapter:airkorea`, `:adapter:persistence`, `:adapter:bjd` → `:core:domain`
- `:adapter:kma` → `:util:kma-region`
- `:core:domain` → `:util:logging`
- `:adapter:kma`, `:adapter:airkorea` → `:infra:redis-cache`
- `:app` → `:infra:app-check`

핵심 규칙:
- `:app`을 뺀 모든 모듈은 다른 `:adapter`/`:feature` 모듈을 쓰지 않고 `:core:domain`(Port 인터페이스, 도메인 모델, UseCase)만 바라본다.
- 어댑터끼리, feature끼리는 서로 의존하지 않는다.
- `:util:*`는 프레임워크 없는 순수 유틸이라 domain도 쓸 수 있다. Spring에 기대는 기술 부품은 `:infra:*`에 두고
  어댑터나 `:app`만 쓴다 (domain을 몰라도 되면 infra, 알아야 하면 adapter).
- `:adapter:*`는 `:core:domain`의 Port를 구현하고, feature는 UseCase를 호출한다. 둘을 이어 붙이는 곳은 `:app`뿐이다.

---

## API 문서 (Swagger)

엔드포인트 목록과 요청/응답 형식은 Swagger UI에서 본다. 코드의 어노테이션에서 만들어지므로 따로 고칠 필요가 없다.

| 경로 | 내용 |
|------|------|
| `/swagger-ui.html` | Swagger UI |
| `/api-docs` | OpenAPI JSON |

- 서버 주소 앞에 붙여 쓴다 (주소는 아래 "배포 > 환경", 로컬은 `http://localhost:8080`).
- prod는 App Check 필터 때문에 Swagger도 401이 난다. dev나 로컬에서 본다.
- Admin API는 `X-Admin-Key: {ADMIN_API_KEY}` 헤더가 필요하다. 관리 웹 페이지는 `/admin`.

---

## 캐싱 전략

외부 API 원본 응답을 Redis에 캐시한다 (`infra:redis-cache`의 `RedisJsonCache`).

| 키 | TTL | 설명 |
|------|-----|------|
| `kma:ultra-srt-ncst:{격자}:{발표시각}` | 1시간 | 초단기실황 |
| `kma:vilage-fcst:{격자}:{발표시각}` | 3시간 (그날 첫 발표는 24시간) | 단기예보 |
| `kma:mid-land-fcst:{구역}:{발표시각}`, `kma:mid-ta:{구역}:{발표시각}` | 24시간 | 중기육상·중기기온 |
| `airkorea:stations` | 24시간 | 측정소 목록 |
| `airkorea:measure:{측정소명}` | 30분 | 측정소별 측정값 |

- 키에 발표시각이 들어가 새 발표는 새 키가 된다. TTL은 지난 키가 언제 지워지는지만 정한다.

---

## 환경 변수

앱이 읽는 환경변수는 모두 `app/src/main/resources/application.yml`에 `${이름:기본값}` 형식으로 있다. 목록은 거기서 본다.

- `${DB_USER}`처럼 기본값이 없으면 필수, `${APPCHECK_ENABLED:false}`처럼 `:` 뒤에 값이 있으면 생략 가능하다.
- 값을 넣는 곳: 로컬은 `local.properties`(아래 "로컬 실행"), 서버는 배포 때 GitHub Environment 시크릿으로 `/opt/aircheck/aircheck.env`를 만든다 (`.github/workflows/deploy-common.yml`).

---

## 배포

### 환경

| 환경 | 주소 | 배포 시점 | compose 파일 |
|------|------|-----------|--------------|
| prod | `https://api.todaygonggi.com` | `master` 푸시 | `docker-compose.prod.yml` |
| dev | `https://dev-api.todaygonggi.com` | `main` 푸시 (PR 머지) | `docker-compose.dev.yml` |

### 현재 구성

서버는 환경마다 AWS Lightsail 인스턴스 하나이고, 모든 것을 Docker Compose로 띄운다. dev와 prod 구조는 같다.

```
앱 ──HTTPS──▶ Cloudflare(프록시) ──HTTPS──▶ nginx 컨테이너 ──▶ app 컨테이너 ──▶ db 컨테이너
```

- nginx 설정은 `deploy/nginx/default.conf`, 인증서는 Cloudflare Origin 인증서다 (#158, #159).
- 외부에 열린 포트는 nginx 80/443뿐이고, 방화벽에서 Cloudflare IP만 허용한다. 방화벽 규칙은 AWS CloudShell에서 `deploy/firewall/lightsail_firewall.py`로 맞춘다 (#159).

### CI/CD

- **PR** → 테스트 (`test.yml`)
- **main 푸시** → 테스트 → 이미지 빌드(`:dev`) → dev 배포 (`deploy-dev.yml`)
- **master 푸시** → 테스트 → 이미지 빌드(`:latest`) → prod 배포 (`deploy.yml`)
- 배포 단계는 `deploy-common.yml`을 같이 쓴다. 시크릿(환경변수, 인증서)은 GitHub Environment(`dev`/`prod`)에서 배포 때마다 서버에 다시 쓴다.

---

## 로컬 실행

### 1. 환경변수: `local.properties`

프로젝트 루트의 `local.properties`(`.gitignore`에 포함, 커밋하지 않는다)에 적으면 `bootRun`이 환경변수로 넘겨준다.
(`app/build.gradle.kts`의 `bootRun` 설정)

```properties
DB_USER=aircheck
DB_PASSWORD=aircheck
AIRKOREA_API_KEY=your-key
ADMIN_API_KEY=your-key
```

DB 계정은 `docker-compose.yml`의 `db` 서비스와 같은 값(`aircheck` / `aircheck`)을 쓴다.

### 2. DB·Redis 실행

`bootRun`은 DB와 Redis를 띄워주지 않는다. MariaDB와 Redis를 도커로 먼저 실행한다.

```bash
docker compose up db redis -d
```

### 3. 서버 실행

```bash
./gradlew :app:bootRun
```

로그에 `Started AircheckServerApplication`이 나오면 정상이다.

---

## 테스트

```bash
# 단위 테스트 (Docker 불필요)
./gradlew test

# 통합 테스트 (Docker 필요, 느림)
./gradlew :app:integrationTest
```

- 통합 테스트는 `app/src/integrationTest`에 있다. MariaDB 컨테이너(Testcontainers)와 기상청/에어코리아 가짜 서버(WireMock)로 서버 전체를 띄워 API를 호출한다.

---

## 라이선스

MIT License

---

**개발:** seriouschoi
