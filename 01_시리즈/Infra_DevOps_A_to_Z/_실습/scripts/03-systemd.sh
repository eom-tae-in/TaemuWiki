# 03장: 진짜 systemd로 죽은 앱 되살리기, 정상 종료, 메모리·파일 수·디스크 한도
. "$(dirname "$0")/../common.sh"; J=$(jar); docker image inspect lab/linux:24.04 > /dev/null 2>&1 || docker build -q -t lab/linux:24.04 "$LAB/images/linux" > /dev/null
C=if-systemd-$$; undo "docker rm -fv $C"
docker run -d --name "$C" --hostname box --privileged --cgroupns=private --tmpfs /run --tmpfs /tmp --tmpfs /var/small:size=4m \
  -v "$J:/opt/ride/ride-api.jar:ro" -v "$LAB/scripts/inside:/inside:ro" lab/linux:24.04 > /dev/null
until_ok 60 'docker exec "$C" systemctl is-system-running | grep -E "running|degraded"'
docker exec "$C" bash /inside/03-systemd.sh > "$TMP/out"; table < "$TMP/out"
