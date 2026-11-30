# Etapa 1: compila el jar con Maven
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /src
COPY pom.xml .
RUN mvn -B -ntp dependency:go-offline
COPY src src
RUN mvn -B -ntp package -DskipTests

# Etapa 2: imagen chica solo con el JRE, corriendo con un usuario sin privilegios
FROM eclipse-temurin:17-jre
WORKDIR /app
RUN useradd --system --uid 10001 --no-create-home app
COPY --from=build /src/target/mini-calypso.jar app.jar
COPY data data
USER app
ENV COOKIE_SECURE=true
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
