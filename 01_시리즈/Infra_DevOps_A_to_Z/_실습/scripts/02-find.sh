# 02장: 주소만 아는 프로그램을 찾아가기, 출력과 종료 코드, 권한. 리눅스 컨테이너 안에서 해요
. "$(dirname "$0")/../common.sh"; J=$(jar); docker image inspect lab/linux:24.04 > /dev/null 2>&1 || docker build -q -t lab/linux:24.04 "$LAB/images/linux" > /dev/null
C=if-linux-$$; undo "docker rm -fv $C"
docker run -d --name "$C" --hostname box --cap-add SYS_PTRACE -v "$J:/opt/ride/ride-api.jar:ro" -v "$LAB/scripts/inside:/inside:ro" lab/linux:24.04 sleep infinity > /dev/null
docker exec "$C" bash /inside/02-find.sh
