# 연습용 ACME 인증 기관. Let's Encrypt가 만든 시험용 서버예요. 진짜 인증서는 못 만들어요
FROM golang:1.27 AS build
ENV CGO_ENABLED=0 P=github.com/letsencrypt/pebble/v2
RUN go install $P/cmd/pebble@v2.10.3 && cp -r /go/pkg/mod/$P@v2.10.3/test /test
FROM debian:13-slim
COPY --from=build /go/bin/pebble /usr/bin/pebble
COPY --from=build /test /test
CMD ["pebble", "-config", "/conf/pebble.json"]
