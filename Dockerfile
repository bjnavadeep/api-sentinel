FROM maven:3.10.2-eclipse-temurin-27 AS build
WORKDIR /project
COPY pom.xml .
COPY src src
COPY maven-settings.xml /tmp/maven-settings.xml
RUN mvn -s /tmp/maven-settings.xml --batch-mode --no-transfer-progress -U -C clean package

FROM eclipse-temurin:17-jre
WORKDIR /app
RUN groupadd --system --gid 10001 sentinel && useradd --system --uid 10001 --gid 10001 sentinel
COPY --from=build --chown=10001:10001 /project/target/api-sentinel-3.0.0.jar /app/app.jar
COPY --chown=10001:10001 deploy/start.sh /app/start.sh
USER 10001:10001
ENV SPRING_PROFILES_ACTIVE=production
EXPOSE 8080
ENTRYPOINT ["/bin/sh","/app/start.sh"]
