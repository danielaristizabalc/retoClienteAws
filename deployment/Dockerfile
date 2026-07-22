FROM eclipse-temurin:21-jdk-alpine
VOLUME /tmp

# 1. Copiamos el certificado según tu estructura de carpetas
COPY deployment/certs/us-east-1-bundle.pem /tmp/us-east-1-bundle.pem

# 2. Importamos el certificado al cacerts usando el nuevo nombre
USER root
RUN keytool -importcert \
    -alias aws-rds \
    -file /tmp/us-east-1-bundle.pem \
    -keystore $JAVA_HOME/lib/security/cacerts \
    -storepass changeit \
    -noprompt

COPY applications/app-service/build/libs/*.jar retoClienteAws.jar
ENV JAVA_OPTS="-XX:+UseContainerSupport -XX:MaxRAMPercentage=70 -Djava.security.egd=file:/dev/./urandom"

RUN addgroup -S appgroup && adduser -S appuser -G appgroup
USER appuser

ENTRYPOINT [ "/bin/sh", "-c", "/opt/java/openjdk/bin/java $JAVA_OPTS -jar /retoClienteAws.jar" ]