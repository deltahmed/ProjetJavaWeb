# Dockerfile unique et paramétré pour tous les services : --build-arg MODULE=<chemin du module Maven>
# Stage 1 : compilation avec le JDK 25 (aucun JDK n'est requis sur la machine de l'utilisateur)
FROM maven:3-eclipse-temurin-25 AS build
ARG MODULE
WORKDIR /src
COPY . .
# Le cache Maven est conservé entre les builds (BuildKit) ; -am construit aussi commun-core
RUN --mount=type=cache,target=/root/.m2 \
    mvn -q -B -DskipTests -pl "${MODULE}" -am package \
 && mkdir -p /out \
 && jar=$(ls ${MODULE}/target/*.jar | grep -v '\.original$' | grep -E 'exec\.jar$' || ls ${MODULE}/target/*.jar | head -1) \
 && cp "$jar" /out/app.jar

# Stage 2 : exécution avec un JRE 25 léger, utilisateur non-root
FROM eclipse-temurin:25-jre-alpine
RUN addgroup -S app && adduser -S app -G app
USER app
WORKDIR /app
COPY --from=build /out/app.jar app.jar
EXPOSE 8080
HEALTHCHECK --interval=5s --timeout=3s --start-period=20s --retries=12 \
  CMD wget -qO- http://localhost:8080/actuator/health | grep -q '"status":"UP"' || exit 1
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
