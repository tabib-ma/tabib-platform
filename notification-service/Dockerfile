# Image d'exécution : JRE 25, utilisateur non root (contrôle Trivy de la CI)
FROM eclipse-temurin:25-jre-alpine
# apk upgrade : correctifs de sécurité de l'OS de base (contrôle Trivy de la CI)
RUN apk upgrade --no-cache && addgroup -S app && adduser -S app -G app
WORKDIR /app
COPY target/notification-service-*.jar app.jar
USER app
EXPOSE 8080
HEALTHCHECK --interval=15s --timeout=3s --retries=5 \
  CMD wget -qO- http://localhost:8080/actuator/health/liveness || exit 1
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]

