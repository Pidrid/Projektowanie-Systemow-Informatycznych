FROM maven:3.9-eclipse-temurin-25 AS build

WORKDIR /workspace
COPY . .
RUN mvn -B -ntp -pl kitchen-service -am clean verify

FROM eclipse-temurin:25-jre-alpine

WORKDIR /app
COPY --from=build /workspace/kitchen-service/target/kitchen-service-0.1.0-SNAPSHOT.jar app.jar
EXPOSE 8082
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
