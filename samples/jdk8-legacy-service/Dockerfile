# Runtime image of the billing service. Pinned to JDK 8 since 2019: the jar is compiled with target 1.8.
FROM openjdk:8u212-jre-alpine

WORKDIR /app
COPY target/legacy-billing-service-1.4.0-SNAPSHOT.jar app.jar

# Heap sized by hand when the pod limit was 1Gi and never revisited; CMS/PermGen flags from the JDK 8 runbook
ENV JAVA_OPTS="-Xmx768m -XX:+UseConcMarkSweepGC -XX:MaxPermSize=256m"

EXPOSE 8080
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
