FROM maven:3.9.13-eclipse-temurin-21-noble AS build
WORKDIR /build

COPY pom.xml ./
COPY src/ ./src/
RUN --mount=type=secret,id=maven_ca \
    --mount=type=cache,id=logitrack-maven-repository,target=/root/.m2/repository,sharing=locked \
    if [ -f /run/secrets/maven_ca ]; then \
        cp "$JAVA_HOME/lib/security/cacerts" /tmp/maven-cacerts \
        && keytool -importcert -noprompt -alias maven-build-ca \
            -file /run/secrets/maven_ca -keystore /tmp/maven-cacerts -storepass changeit \
        || exit 1; \
        export MAVEN_OPTS="$MAVEN_OPTS -Djavax.net.ssl.trustStore=/tmp/maven-cacerts"; \
    fi \
    && mvn -B -DskipTests package \
    && rm -f /tmp/maven-cacerts \
    && cp target/*.jar /build/app.jar

FROM eclipse-temurin:21.0.11_10-jre-noble
WORKDIR /app

RUN groupadd --gid 10001 logitrack \
    && useradd --uid 10001 --gid 10001 --no-create-home --shell /usr/sbin/nologin logitrack \
    && install -d -m 0700 -o 10001 -g 10001 /var/lib/logitrack/jwt-keys

ENV LOGITRACK_JWT_KEY_DIR=/var/lib/logitrack/jwt-keys

COPY --from=build /build/app.jar /app/app.jar

USER 10001:10001
EXPOSE 8081
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
