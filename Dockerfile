# Build stage
FROM maven:3.9.5-eclipse-temurin-8 AS build
WORKDIR /workspace
COPY pom.xml .
COPY src ./src
RUN mvn -B -DskipTests package

# Run stage
FROM eclipse-temurin:8-jre
WORKDIR /app
COPY --from=build /workspace/target/pdf-manager-1.0.0.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar", "--server.port=${PORT:-8080}"]
