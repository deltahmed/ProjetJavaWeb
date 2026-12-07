# Dockerfile unique pour les services des TP 2 a 5 :  docker build -f Dockerfile.tp --build-arg MODULE=tp5-resilience4j/service-client .
# Etape 1 : compilation Maven (JDK 17). Etape 2 : image finale avec JRE seulement.
FROM maven:3-eclipse-temurin-17 AS build
ARG MODULE
WORKDIR /src
COPY ${MODULE}/pom.xml .
COPY ${MODULE}/src ./src
RUN --mount=type=cache,target=/root/.m2 mvn -q -B -DskipTests package && cp target/*.jar /app.jar

FROM eclipse-temurin:17-jre
COPY --from=build /app.jar /app.jar
ENTRYPOINT ["java", "-jar", "/app.jar"]
