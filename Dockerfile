# Stage 1: Build Spring Boot JAR with Maven & Java 17
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app

COPY pom.xml .
RUN mvn dependency:go-offline -B

COPY src ./src
RUN mvn clean package -DskipTests

# Stage 2: Lightweight Java 17 runtime tuned for 512 MB free-tier containers
FROM eclipse-temurin:17-jre-jammy
WORKDIR /app

COPY --from=build /app/target/*.jar app.jar

ENV JAVA_TOOL_OPTIONS="-Xms256m -Xmx350m -XX:+UseSerialGC"
EXPOSE 5000

ENTRYPOINT ["java", "-jar", "app.jar"]
