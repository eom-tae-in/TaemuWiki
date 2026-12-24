FROM eclipse-temurin:21-jre-alpine AS unpack
WORKDIR /work
COPY build/libs/spring-cafe-*.jar app.jar
RUN java -Djarmode=tools -jar app.jar extract --layers --destination out

FROM eclipse-temurin:21-jre-alpine
RUN adduser -S -D -H -u 1001 cafe
WORKDIR /app
COPY --from=unpack /work/out/dependencies/ ./
COPY --from=unpack /work/out/spring-boot-loader/ ./
COPY --from=unpack /work/out/snapshot-dependencies/ ./
COPY --from=unpack /work/out/application/ ./
USER 1001
EXPOSE 8080 8081
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=70", "-jar", "app.jar"]
