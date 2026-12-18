FROM gradle:8.7-jdk19 AS build
WORKDIR /workspace
COPY --chown=gradle:gradle . .
RUN gradle :app:bootJar --no-daemon

FROM eclipse-temurin:19-jre
WORKDIR /app
COPY --from=build /workspace/app/build/libs/*.jar app.jar
EXPOSE 8081
ENTRYPOINT ["sh", "-c", "java -Dserver.port=${PORT:-8081} -jar /app/app.jar"]
