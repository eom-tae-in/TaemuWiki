# 29-11에서 쓰는 상자. 가게 서버(29-01/Shop.java)와 부하 도구 wrk, JMeter를 담아요
FROM eclipse-temurin:25-jdk
RUN apt-get update -qq && DEBIAN_FRONTEND=noninteractive apt-get install -y -qq --no-install-recommends wrk curl unzip >/dev/null && rm -rf /var/lib/apt/lists/*
ADD https://archive.apache.org/dist/jmeter/binaries/apache-jmeter-5.6.3.zip /tmp/j.zip
RUN cd /opt && unzip -q /tmp/j.zip && mv apache-jmeter-5.6.3 jmeter && rm /tmp/j.zip
ENV PATH=/opt/jmeter/bin:$PATH LANG=C.UTF-8
CMD ["sleep", "infinity"]
