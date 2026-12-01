FROM maven:3.9.16-eclipse-temurin-25 AS build
WORKDIR /workspace
COPY pom.xml ./
COPY src ./src
RUN mvn -B -Dmaven.test.skip=true package

FROM eclipse-temurin:25-jre
WORKDIR /app
RUN apt-get update \
  && apt-get install -y --no-install-recommends curl \
  && rm -rf /var/lib/apt/lists/*
COPY --from=build /workspace/target/shuji-backend-1.0.0-SNAPSHOT.jar /app/app.jar
ENV JAVA_TOOL_OPTIONS="-Xms128m -Xmx208m -XX:MaxMetaspaceSize=136m -XX:ReservedCodeCacheSize=48m -XX:MaxDirectMemorySize=32m -Xss256k -XX:+UseSerialGC -XX:+ExitOnOutOfMemoryError"
ENV LOCAL_STORAGE_ROOT=/var/lib/shuji/private
EXPOSE 10000
VOLUME ["/var/lib/shuji/private"]
HEALTHCHECK --interval=15s --timeout=5s --start-period=45s --retries=3 \
  CMD sh -c 'curl -fsS "http://127.0.0.1:${PORT:-10000}/actuator/health/liveness" >/dev/null 2>&1 || exit 1'
ENTRYPOINT ["sh", "-c", "exec java -Dserver.port=${PORT:-10000} -jar /app/app.jar"]
