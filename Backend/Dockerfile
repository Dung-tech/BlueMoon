# ---------- Giai đoạn build / build stage (Maven + JDK 25 LTS) ----------
FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src src
RUN mvn -q -B -DskipTests package && cp target/bluemoon.jar /tmp/app.jar

# ---------- Giai đoạn chạy / runtime stage (Temurin 25 LTS JRE) ----------
FROM eclipse-temurin:25-jre
WORKDIR /app
RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/* \
    && useradd --system --uid 1001 bluemoon
COPY --from=build /tmp/app.jar /app/app.jar
USER bluemoon
EXPOSE 8080
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75 -Duser.timezone=UTC -Dfile.encoding=UTF-8"
HEALTHCHECK --interval=10s --timeout=5s --retries=15 --start-period=60s \
  CMD curl -fsS http://127.0.0.1:8080/actuator/health || exit 1
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
