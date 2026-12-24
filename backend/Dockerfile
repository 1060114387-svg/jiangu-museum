FROM maven:3.9-eclipse-temurin-17 AS builder
WORKDIR /build
COPY pom.xml .
COPY src ./src
RUN mvn -B -ntp package
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=builder /build/target/museum-1.0.0.jar /app/museum.jar
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java","-jar","museum.jar"]
