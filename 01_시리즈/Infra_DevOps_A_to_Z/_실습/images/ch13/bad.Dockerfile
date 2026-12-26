FROM eclipse-temurin:latest
COPY . /app
RUN apt-get update && apt-get install curl
RUN cd /app
EXPOSE 80800
CMD java -jar /app/target/ride-api.jar
