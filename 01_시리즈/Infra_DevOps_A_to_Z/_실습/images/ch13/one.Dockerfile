FROM maven:3.9.11-eclipse-temurin-21
WORKDIR /src
COPY . .
RUN mvn -B -ntp package -DskipTests
CMD ["java","-jar","target/ride-api.jar"]
