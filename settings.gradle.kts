rootProject.name = "aircheck-server"

// 모듈을 추가·삭제할 때 여기 역할 주석도 같이 고친다. (README에 따로 표를 두지 않는다)

// Core modules
include(":core:domain")              // Port 인터페이스, 도메인 모델, UseCase
include(":core:service")             // 비즈니스 로직
include(":core:airkorea-adapter")    // 에어코리아 API (대기질)
include(":core:kma-adapter")         // 기상청 API (초단기/단기예보)
include(":core:persistence-adapter") // JPA + MariaDB
include(":core:bjd-matcher")         // 좌표 → 법정동 매칭
include(":core:fcm-adapter")         // Firebase FCM 푸시
include(":core:firebase-adapter")    // Firebase 초기화, App Check 필터

// Feature modules (REST API)
include(":feature:weather")          // 날씨/대기질
include(":feature:push")             // 푸시 구독
include(":feature:app-version")      // 앱 버전 확인
include(":feature:admin")            // 관리자 API (사용량, 버전)

// Util modules (헥사고날 계층과 무관한 기술적 유틸리티)
include(":util:kma-region")          // 기상청 예보구역 코드 매핑
include(":util:logging")             // 로깅 확장 (에러 ID 부여)
include(":util:redis-cache")         // 원본 API 응답 Redis 캐시 (조회 → 없으면 로드 → 저장)

// App (composition root) — Spring Boot 진입점, 설정, 빈 조립
include(":app")
