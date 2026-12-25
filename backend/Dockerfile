FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY pom.xml ./
COPY src/main/java/ src/main/java/
COPY src/main/resources/application.yml src/main/resources/application.yml
RUN --mount=type=cache,target=/root/.m2/repository \
    mvn -B -ntp -DskipTests package \
    && test ! -f target/classes/application-default.yml

FROM eclipse-temurin:17-jre-alpine
ENV TZ=Asia/Shanghai
RUN test -f /usr/share/zoneinfo/Asia/Shanghai && command -v wget \
    && addgroup -S -g 10001 taskflow \
    && adduser -S -D -H -u 10001 -G taskflow taskflow
WORKDIR /app
COPY --from=build /build/target/taskflow-server-*.jar /app/app.jar
USER 10001:10001
EXPOSE 18080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
