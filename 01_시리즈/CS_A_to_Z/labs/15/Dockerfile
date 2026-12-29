# 만드는 층과 실행하는 층을 나눠요. 실행 이미지에는 컴파일러가 없어요
FROM eclipse-temurin:25-jdk AS build
WORKDIR /src
COPY lib/ lib/
COPY Rental.java .
RUN javac -cp 'lib/*' -d classes Rental.java

FROM eclipse-temurin:25-jre
WORKDIR /app
COPY --from=build /src/lib lib/
COPY --from=build /src/classes classes/
# root가 아닌 사용자로 실행해요
USER 10001
ENTRYPOINT ["java", "-cp", "classes:lib/*", "Rental"]
