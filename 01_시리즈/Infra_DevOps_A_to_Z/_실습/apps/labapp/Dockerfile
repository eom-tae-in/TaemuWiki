FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --chown=10001:10001 target/labapp.jar /app/labapp.jar
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java","-XX:MaxRAMPercentage=50","-jar","/app/labapp.jar"]
