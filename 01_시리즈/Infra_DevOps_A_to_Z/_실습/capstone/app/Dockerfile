FROM eclipse-temurin:21-jre
WORKDIR /app
# CI가 시험을 마친 JAR를 그대로 담아요. 이미지 안에서 다시 빌드하지 않아요
COPY --chown=10001:10001 target/moduta.jar /app/moduta.jar
USER 10001:10001
EXPOSE 8080 9090
ENTRYPOINT ["java","-XX:MaxRAMPercentage=50","-jar","/app/moduta.jar"]
