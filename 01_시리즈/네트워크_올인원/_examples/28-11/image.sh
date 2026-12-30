# 이미지를 만들 때 쓴 비밀이 이미지에 남는지 세 가지 방법으로 만들어 찾아봐요. 비밀은 실습용 글자예요.
# 이미지를 통째로 꺼내 설정과 층 안의 모든 파일에서 그 글자가 든 파일을 세요
d=$(mktemp -d); key="lab-secret-$(date +%s)"; printf %s "$key" > "$d/repo.key"
cp "$1"/Dockerfile.* "$d"/
docker build -q -f "$d/Dockerfile.arg" --build-arg REPO_KEY="$key" -t lab-secret:arg "$d" >/dev/null 2>&1
docker build -q -f "$d/Dockerfile.copy" -t lab-secret:copy "$d" >/dev/null 2>&1
docker build -q -f "$d/Dockerfile.secret" --secret id=repo,src="$d/repo.key" -t lab-secret:secret "$d" >/dev/null 2>&1
for how in arg copy secret; do docker save lab-secret:$how -o "$d/$how.tar"; python3 -I - "$how" "$key" "$d/$how.tar" <<'P'
import gzip, io, sys, tarfile
how, key, path = sys.argv[1], sys.argv[2].encode(), sys.argv[3]; found = set()
t = tarfile.open(path)
for m in t.getmembers():
    if not m.isfile(): continue
    raw = t.extractfile(m).read(); raw = gzip.decompress(raw) if raw[:2] == b"\x1f\x8b" else raw
    try: layer = tarfile.open(fileobj=io.BytesIO(raw)); found |= {"층 안의 " + i.name for i in layer.getmembers() if i.isfile() and key in layer.extractfile(i).read()}
    except tarfile.ReadError: found |= {"이미지 설정"} if key in raw else set()
print(f"{how}: {', '.join(sorted(found)) or '없음'}")
P
done
docker rmi -f lab-secret:arg lab-secret:copy lab-secret:secret >/dev/null 2>&1; rm -r "$d"
