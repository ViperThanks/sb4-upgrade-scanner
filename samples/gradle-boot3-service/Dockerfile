# Build image: Gradle 8.5 on JDK 17 matches the toolchain declared in build.gradle.kts
FROM gradle:8.5-jdk17 AS build
WORKDIR /workspace
COPY . .
RUN gradle --no-daemon bootJar

# Runtime image: moved from JDK 11 to 17 during the Boot 3 upgrade and never revisited
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /workspace/build/libs/gradle-boot3-service-1.4.0-SNAPSHOT.jar app.jar

# ZGC switched on after the latency review, without the generational flag
ENV JAVA_OPTS="-Xmx512m -XX:+UseZGC"

EXPOSE 8080
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
