# Build stage
FROM gradle:8.12-jdk17 AS build
WORKDIR /app
COPY . .
# --no-daemon: Gradle 데몬은 다음 빌드에서 재사용하려고 띄워두는 건데,
# Docker 빌드는 이 컨테이너가 끝나면 그 안 상태가 통째로 버려지는 일회성이라 의미가 없음
RUN gradle :app:bootJar -x test --no-daemon

# Run stage
FROM eclipse-temurin:17-jre
WORKDIR /app

# 보안: non-root 유저로 실행
RUN groupadd --system spring && useradd --system --gid spring spring
# 파일 로그 폴더 (logback-spring.xml의 LOG_DIR=logs → /app/logs)
# /app은 root 소유라 spring 유저가 logs를 직접 만들 수 없다 → 미리 만들어 소유권을 넘긴다 (#159)
# compose에서 named volume을 여기에 붙이면 Docker가 이 소유권을 그대로 가져가 배포 후에도 로그가 남는다.
RUN mkdir -p /app/logs && chown spring:spring /app/logs
USER spring:spring

COPY --from=build /app/app/build/libs/app.jar app.jar

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "app.jar"]
