# 17장: 가상 네트워크의 길과 문을 진짜 리눅스 네트워크로 만들어 봐요. NAT, 기억하는 문과 기억 못 하는 문, 더 좁은 길
. "$(dirname "$0")/../common.sh"; docker image inspect lab/linux:24.04 > /dev/null 2>&1 || docker build -q -t lab/linux:24.04 "$LAB/images/linux" > /dev/null
C=if-17-$$; undo "docker rm -fv $C"
docker run -d --name "$C" --privileged -v "$LAB/scripts/inside:/inside:ro" lab/linux:24.04 sleep infinity > /dev/null
docker exec "$C" bash /inside/17-paths.sh > "$TMP/out" 2>&1; table < "$TMP/out"
