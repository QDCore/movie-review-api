# ============================================
# 1단계: 빌드 (JDK + Gradle 필요)
# ============================================
FROM eclipse-temurin:21-jdk-alpine AS builder

WORKDIR /build

# 의존성 정보만 먼저 복사한다.
# 소스만 바뀌었을 때 라이브러리를 다시 내려받지 않도록 레이어를 분리하는 것이 목적이다.
COPY gradle gradle
COPY gradlew build.gradle settings.gradle ./
RUN chmod +x gradlew && ./gradlew dependencies --no-daemon

# 소스는 그 다음에 복사한다.
COPY src src
RUN ./gradlew bootJar --no-daemon -x test

# ============================================
# 2단계: 실행 (JRE 만 있으면 된다)
# ============================================
FROM eclipse-temurin:21-jre-alpine

WORKDIR /app

# root 로 실행하지 않는다. 컨테이너가 뚫려도 권한이 제한된다.
RUN addgroup -S spring && adduser -S spring -G spring

# COPY 후에 RUN chown 을 하면 72MB jar 가 레이어에 한 벌 더 복제된다.
# --chown 옵션으로 복사와 동시에 소유자를 지정해 중복을 없앤다.
COPY --from=builder --chown=spring:spring /build/build/libs/*.jar app.jar

USER spring

EXPOSE 8080

ENV JAVA_OPTS="-XX:MaxRAMPercentage=75.0 -Duser.timezone=Asia/Seoul"

# sh -c 를 써야 JAVA_OPTS 안의 값이 여러 인자로 풀린다.
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
