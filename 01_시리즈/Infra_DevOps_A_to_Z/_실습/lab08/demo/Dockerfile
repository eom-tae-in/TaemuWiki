FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --chown=10001:10001 target/ride-api.jar /app/ride-api.jar
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java","-XX:MaxRAMPercentage=50","-jar","/app/ride-api.jar"]
