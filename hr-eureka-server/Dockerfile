FROM maven:3.9-eclipse-temurin-21-alpine AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN --mount=type=cache,target=/root/.m2 mvn -B clean package -DskipTests

FROM eclipse-temurin:21-jre-alpine
VOLUME /tmp
EXPOSE 8761
COPY --from=build /app/target/*.jar hr-eureka-server.jar
ENTRYPOINT ["java", "-jar", "/hr-eureka-server.jar"]