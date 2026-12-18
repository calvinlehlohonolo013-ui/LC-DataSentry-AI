FROM gradle:8.14-jdk21 AS build
WORKDIR /workspace
ENV DATASENTRY_BUILD_JAVA=21
COPY --chown=gradle:gradle . .
RUN gradle :app:bootJar --no-daemon

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /workspace/app/build/libs/*.jar app.jar
EXPOSE 8081
ENTRYPOINT ["sh", "-c", "java -Dserver.port=${PORT:-8081} -jar /app/app.jar"]
COPY --from=build /workspace/datasets ./datasets
