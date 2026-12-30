# . ./check.sh 로 읽어요. 사용법: check apex   (wrong/apex.zone을 example.com 구역으로 검사)
check() {
  docker run --rm -v "$PWD/wrong:/z:ro" --entrypoint named-checkzone \
    internetsystemsconsortium/bind9:9.20 -D -s full example.com "/z/$1.zone" 2>&1
}
