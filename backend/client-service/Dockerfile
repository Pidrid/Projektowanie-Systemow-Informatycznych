FROM maven:3.9-eclipse-temurin-25 AS build

WORKDIR /workspace
COPY . .
RUN mvn -B -ntp -pl client-service -am clean verify

FROM eclipse-temurin:25-jre-alpine

WORKDIR /app
COPY --from=build /workspace/client-service/target/client-service-0.1.0-SNAPSHOT.jar app.jar
EXPOSE 8081
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
