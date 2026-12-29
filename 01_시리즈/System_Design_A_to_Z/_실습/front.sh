# 앱 앞에 진짜 프록시를 세워요.  . ./front.sh 로 불러 써요. 설정 속의 주소는 127.0.0.1로 적어요
# 리눅스는 컨테이너가 내 컴퓨터의 네트워크를 함께 쓰고, Docker Desktop(맥, 윈도우)은 host.docker.internal로 돌아 나와요
FRONT_IDS=""
front_up() { # front_up 이미지 설정파일 컨테이너안의설정자리 포트…
  local image=$1 conf=$2 at=$3 net=(--network host) p; shift 3
  if [ "$(uname)" != Linux ]; then net=(); for p in "$@"; do net+=(-p "127.0.0.1:$p:$p"); done
    sed -i.bak -E '/bind|listen/!s/127\.0\.0\.1/host.docker.internal/g; /bind|listen/s/127\.0\.0\.1/0.0.0.0/g' "$conf"; fi
  FRONT=$(docker run -d --rm --label sd-lab="${BOX:-box}" "${net[@]}" -v "$PWD/$conf:$at:ro" "$image") || exit 1; FRONT_IDS="$FRONT_IDS $FRONT"
}
front_down() { [ -z "$FRONT_IDS" ] || docker rm -f $FRONT_IDS > /dev/null 2>&1; FRONT_IDS=""; }
