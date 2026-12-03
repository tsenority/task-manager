FROM eclipse-temurin:21-jdk AS build

WORKDIR /workspace

COPY pom.xml mvnw ./
COPY .mvn/wrapper/maven-wrapper.properties .mvn/wrapper/maven-wrapper.properties
COPY src ./src

RUN chmod +x ./mvnw && ./mvnw -B clean package

FROM eclipse-temurin:21-jre-alpine AS runtime

WORKDIR /app

RUN addgroup -S spring && adduser -S -G spring spring

COPY --from=build --chown=spring:spring /workspace/target/task-manager-0.0.1-SNAPSHOT.jar /app/app.jar

USER spring:spring

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
