# Builds and runs toggleboard-api.
#
# docker build -t toggleboard-api .
# docker run -p 8080:8080 toggleboard-api

FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml ./
COPY toggleboard-api/pom.xml toggleboard-api/pom.xml
COPY toggleboard-client-sdk/pom.xml toggleboard-client-sdk/pom.xml
COPY toggleboard-api/src toggleboard-api/src
COPY toggleboard-client-sdk/src toggleboard-client-sdk/src
RUN mvn -B -pl toggleboard-api -am package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /build/toggleboard-api/target/toggleboard-api-*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
