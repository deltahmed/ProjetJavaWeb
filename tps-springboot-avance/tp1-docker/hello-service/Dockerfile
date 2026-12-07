# Etape 1 : construire le jar avec Maven (image volumineuse, jetee ensuite)
FROM maven:3-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN mvn -q -B -DskipTests package

# Etape 2 : image finale legere, avec seulement le JRE et le jar
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/target/hello-service-0.0.1-SNAPSHOT.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
