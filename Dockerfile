## Builder stage: compile the Spring Boot application with Maven and Java 25
FROM maven:3.9-eclipse-temurin-25 AS build

WORKDIR /app

COPY pom.xml .
COPY src ./src

RUN mvn -q -DskipTests package

## Runtime stage: run the fat jar on a slim JRE, non-root user
FROM eclipse-temurin:25-jre

WORKDIR /app

COPY --from=build /app/target/*.jar app.jar

RUN useradd -u 1000 spring && chown -R spring /app
USER spring

EXPOSE 8080

# Use SPRING_PROFILES_ACTIVE to switch between H2 (default) and docker profile.
ENV JAVA_OPTS=""

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]

