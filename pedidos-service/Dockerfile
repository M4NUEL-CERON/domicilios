# Build stage: Maven + JDK, thrown away after building the jar
FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /app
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
COPY --from=build /app/target/pedidos-service-*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
