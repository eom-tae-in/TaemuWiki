# netlab:1에 HTTP/2 조각을 하나씩 보여 주는 도구(nghttp)를 더해요
FROM netlab:1
RUN apt-get update -qq \
 && apt-get install -y -qq --no-install-recommends nghttp2-client > /dev/null \
 && rm -rf /var/lib/apt/lists/*
