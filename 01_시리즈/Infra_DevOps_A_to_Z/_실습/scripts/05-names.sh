# 05장: 뿌리부터 맡겨 내려가는 이름 찾기, 기억(TTL), 자바의 기억, 이어 둔 연결, 인증서
. "$(dirname "$0")/../common.sh"; docker image inspect lab/linux:24.04 > /dev/null 2>&1 || docker build -q -t lab/linux:24.04 "$LAB/images/linux" > /dev/null
C=if-names-$$; undo "docker rm -fv $C"
docker run -d --name "$C" --privileged -v "$LAB/scripts/inside:/inside:ro" -v "$LAB/java:/java:ro" -v "$LAB/.tools:/tools:ro" lab/linux:24.04 sleep infinity > /dev/null
docker cp -q "$(docker create coredns/coredns:1.12.4 | tee "$TMP/id"):/coredns" "$TMP/coredns"; docker rm "$(cat "$TMP/id")" > /dev/null; docker cp -q "$TMP/coredns" "$C:/usr/local/bin/coredns"
docker exec -e LC_ALL=C.UTF-8 "$C" bash "/inside/${1:-05-names}.sh" > "$TMP/out"; table < "$TMP/out"
