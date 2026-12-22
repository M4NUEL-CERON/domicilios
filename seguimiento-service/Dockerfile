# Build stage: Maven + JDK, thrown away after building the jar
FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /app
# optional Maven Central mirror; CI passes one because Maven Central rate-limits GitHub's runners (429)
ARG MAVEN_MIRROR
RUN if [ -n "$MAVEN_MIRROR" ]; then mkdir -p /root/.m2 && printf '<settings><mirrors><mirror><id>espejo</id><url>%s</url><mirrorOf>central</mirrorOf></mirror></mirrors></settings>' "$MAVEN_MIRROR" > /root/.m2/settings.xml; fi
# dependencies in their own layer: rebuilt only when pom.xml changes, not on every code change
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src src
# the tests run in CI with Testcontainers; the image only packages
RUN mvn -q -B package -DskipTests

# Runtime stage: JRE only, no Maven, no sources
FROM eclipse-temurin:25-jre
RUN useradd --system --uid 10001 app
USER app
WORKDIR /app
COPY --from=build /app/target/seguimiento-service-*.jar app.jar
EXPOSE 8081
ENTRYPOINT ["java", "-jar", "app.jar"]
