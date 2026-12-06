FROM maven:3.9-eclipse-temurin-21 AS build
COPY deploy/maven-settings.xml /root/.m2/settings.xml
WORKDIR /workspace

COPY pom.xml ./
COPY pinmall-common/pom.xml pinmall-common/pom.xml
COPY pinmall-pojo/pom.xml pinmall-pojo/pom.xml
COPY pinmall-server/pom.xml pinmall-server/pom.xml

RUN mvn -B -q -DskipTests dependency:go-offline || true

COPY pinmall-common/src pinmall-common/src
COPY pinmall-pojo/src pinmall-pojo/src
COPY pinmall-server/src pinmall-server/src

RUN mvn -B -DskipTests package

FROM eclipse-temurin:21-jre
WORKDIR /app

RUN groupadd --system app \
    && useradd --system --gid app app \
    && mkdir -p /app/data/uploads \
    && chown -R app:app /app

COPY --from=build /workspace/pinmall-server/target/pinmall-server-0.0.1-SNAPSHOT.jar /app/app.jar

USER app
EXPOSE 8080
ENV TZ=Asia/Shanghai

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
