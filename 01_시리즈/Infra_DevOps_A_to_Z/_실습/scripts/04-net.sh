# 04장: 컴퓨터 셋과 공유기 둘을 한 컨테이너 안에 만들어, 요청이 어디서 멈추는지 봐요
. "$(dirname "$0")/../common.sh"; docker image inspect lab/linux:24.04 > /dev/null 2>&1 || docker build -q -t lab/linux:24.04 "$LAB/images/linux" > /dev/null
C=if-net-$$; undo "docker rm -fv $C"
docker run -d --name "$C" --privileged -v "$LAB/scripts/inside:/inside:ro" lab/linux:24.04 sleep infinity > /dev/null
docker exec "$C" bash /inside/04-net.sh > "$TMP/out"; table < "$TMP/out"
