# . ../13-08/names.sh   (13-01의 lib.sh 다음에)
DC="docker compose -f compose.yaml -f ../13-08/names.yaml"
at() { $DC exec -T pc bash -c ". /w8/peek.sh; $*"; }
log() { $DC logs web --no-log-prefix | grep '^이름' | tail -"$1"; }        # 서버의 접속 기록 끝 몇 줄
build() { docker run --rm --network none -v "$PWD/../13-08/ech:/e" -w /e -e CGO_ENABLED=0 golang:1.27 go build -o ech .; }
