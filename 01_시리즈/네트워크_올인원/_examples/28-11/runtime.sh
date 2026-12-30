# 켠 컨테이너에 비밀을 환경 변수로 줄 때와 파일로 줄 때, 어디에서 보이는지 봐요
key=lab-secret-run; f=$(mktemp); printf %s "$key" > "$f"; chmod 644 "$f"
docker run -d --rm --name lab-env -e DB_PASSWORD="$key" alpine:3.23 sleep 60 >/dev/null
docker run -d --rm --name lab-file -v "$f":/run/secrets/db_password:ro alpine:3.23 sleep 60 >/dev/null
for c in lab-env lab-file; do
  echo "$c: 컨테이너 설정 $(docker inspect $c | grep -c "$key")곳, 새로 켠 프로그램의 환경 $(docker exec $c sh -c 'env' | grep -c "$key")곳, 비밀 파일 $(docker exec $c cat /run/secrets/db_password 2>/dev/null | grep -c "$key")곳"
done
docker rm -f lab-env lab-file >/dev/null; rm -f "$f"
