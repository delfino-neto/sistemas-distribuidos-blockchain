FROM maven:3.9-eclipse-temurin-21 AS builder
WORKDIR /build

COPY pom.xml .
COPY src/blockchain-common/pom.xml src/blockchain-common/
COPY src/services/blockchain-node/pom.xml src/services/blockchain-node/
COPY src/services/web-app/pom.xml src/services/web-app/

COPY src/blockchain-common/src src/blockchain-common/src
COPY src/services/blockchain-node/src src/services/blockchain-node/src

RUN mvn -B -pl src/services/blockchain-node -am clean package -DskipTests

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

RUN mkdir -p /data/blockchain
COPY --from=builder /build/src/services/blockchain-node/target/blockchain-node-*.jar app.jar

EXPOSE 8081
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
