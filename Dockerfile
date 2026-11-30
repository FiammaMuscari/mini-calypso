# Etapa 1: compila core, custom y api con Maven
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /src
COPY pom.xml .
COPY core/pom.xml core/
COPY custom/pom.xml custom/
COPY api/pom.xml api/
COPY core/src core/src
COPY custom/src custom/src
COPY api/src api/src
RUN mvn -B -ntp -pl api -am package -DskipTests

# Etapa 2: imagen chica con el JRE, corriendo con un usuario sin privilegios
FROM eclipse-temurin:17-jre
WORKDIR /app
RUN useradd --system --uid 10001 --no-create-home app
COPY --from=build /src/api/target/mini-calypso-api.jar app.jar
USER app
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
