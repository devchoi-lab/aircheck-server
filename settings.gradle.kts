pluginManagement {
    // 모듈이 같이 쓰는 빌드 설정(convention plugin)을 붙인다 (#245)
    includeBuild("build-logic")
}

rootProject.name = "aircheck-server"

// 모듈을 추가·삭제할 때 여기 역할 주석도 같이 고친다. (README에 따로 표를 두지 않는다)

// Core modules
include(":core:domain")              // Port 인터페이스, 도메인 모델, UseCase

// Adapter modules (domain의 Port를 구현해 바깥과 잇는다)
include(":adapter:airkorea")         // 에어코리아 API (대기질)
include(":adapter:kma")              // 기상청 API (초단기/단기예보)
include(":adapter:persistence")      // JPA + MariaDB
include(":adapter:bjd")              // 좌표 → 법정동 매칭

// Feature modules (REST API)
include(":feature:weather")          // 날씨/대기질
include(":feature:app-version")      // 앱 버전 확인
include(":feature:admin")            // 관리자 API (사용량, 버전)
include(":feature:location")         // 위치 (법정동 검색)

// Util modules (프레임워크 없는 순수 유틸리티. domain도 의존할 수 있다)
include(":util:geo")                 // 위경도 좌표와 거리 계산
include(":util:kma-region")          // 기상청 예보구역 코드 매핑
include(":util:logging")             // 로깅 확장 (에러 ID 부여)

// Infra modules (Spring 등 프레임워크에 기대는 기술 부품. domain은 의존하지 않는다)
include(":infra:redis-cache")        // 원본 API 응답 Redis 캐시 (조회 → 없으면 로드 → 저장)
include(":infra:app-check")          // Firebase App Check 필터

// App (composition root) — Spring Boot 진입점, 설정, 빈 조립
include(":app")
