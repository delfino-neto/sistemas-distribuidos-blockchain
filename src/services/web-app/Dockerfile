FROM maven:3.9-eclipse-temurin-21 AS builder
WORKDIR /build

COPY pom.xml .
COPY src/blockchain-common/pom.xml src/blockchain-common/
COPY src/services/blockchain-node/pom.xml src/services/blockchain-node/
COPY src/services/web-app/pom.xml src/services/web-app/

COPY src/blockchain-common/src src/blockchain-common/src
COPY src/services/web-app/src src/services/web-app/src

RUN mvn -B -pl src/services/web-app -am clean package -DskipTests

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

COPY --from=builder /build/src/services/web-app/target/web-app-*.jar app.jar

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
