# 13장: 빌드에 보내는 폴더, 층에 남는 비밀, 크기와 아키텍처
. "$(dirname "$0")/../common.sh"; cd "$TMP"; jar > /dev/null
#region context
mkdir ctx; cp -r "$LAB08/demo/target" ctx/
head -c 60M /dev/zero > ctx/dump.sql; echo 'token=NOT-A-REAL-TOKEN' > ctx/.env
printf 'FROM busybox:1.37\nCOPY . /all\n' > ctx/Dockerfile
cp -r ctx ctx-some; printf '*\n!target/ride-api.jar\n' > ctx-some/.dockerignore
docker build --no-cache --progress=plain -t lab/if-13c:all ctx > all.log 2>&1
docker build --no-cache --progress=plain -t lab/if-13c:some ctx-some > some.log 2>&1
#endregion context
undo "docker rmi -f lab/if-13c:all lab/if-13c:some lab/if-13c:leak"
sent() { grep -oE 'transferring context: [0-9.]+[kMG]?B' $1 | tail -1 | grep -oE '[0-9.]+[kMG]?B'; }
say "[COPY . . 이 담는 것]"; { printf '.dockerignore\t보낸 크기\t이미지에 들어간 것\n'; printf '없음\t%s\t%s\n' "$(sent all.log)" "$(docker run --rm lab/if-13c:all ls -A /all | paste -sd' ')"; printf '있음\t%s\t%s\n' "$(sent some.log)" "$(docker run --rm lab/if-13c:some find /all -type f | paste -sd' ')"; } | table
#region leak
mkdir leak; echo 'NOT-A-REAL-KEY' > leak/key; printf 'FROM busybox:1.37\nCOPY key /key\nRUN rm /key\n' > leak/Dockerfile
docker build -q -t lab/if-13c:leak leak > /dev/null
docker save lab/if-13c:leak | tar -x -C "$(mkdir -p layers; echo layers)"
#endregion leak
say; say "[지운 비밀 파일]"; say "  컨테이너 안에서: $(docker run --rm lab/if-13c:leak ls /key 2>&1)"
for f in $(find layers -type f -size +0); do for z in "" z; do tar -xO${z}f $f key 2>/dev/null | grep -a NOT-A && break; done; done | sort -u | sed 's/^/  층에서 꺼내면:  /'
say; say "[바탕 이미지의 크기]"; { for i in "eclipse-temurin:21-jdk|JDK" "eclipse-temurin:21-jre|JRE, 우분투" "eclipse-temurin:21-jre-alpine|JRE, 알파인(musl)" "gcr.io/distroless/java21-debian12:nonroot|JRE, 셸 없음"; do printf '%s\t%s\t%s\t%s\n' "${i%|*}" "$(docker save --platform "linux/$(docker version -f '{{.Server.Arch}}')" "${i%|*}" | wc -c | awk '{printf "%.0fMB",$1/1e6}')" "${i#*|}" "$(docker run --rm --entrypoint sh "${i%|*}" -c 'echo 셸 있음' 2>/dev/null || echo 셸 없음)"; done; } | table | sed 's/^/  /'
say; say "[같은 태그, CPU마다 다른 이미지]"; docker buildx imagetools inspect --raw eclipse-temurin:21-jre 2>/dev/null | $PY -c "
import json,sys
for m in json.load(sys.stdin)['manifests']:
    p=m['platform']
    if p['architecture']!='unknown' and p['os']=='linux': print('  %s/%s  %s…' % (p['os'], p['architecture'], m['digest'][:19]))"
docker pull -q --platform linux/arm64 busybox:1.36 > /dev/null; say "  이 컴퓨터($(uname -m))에서 arm64 이미지를 켜면: $(docker run --rm --platform linux/arm64 busybox:1.36 uname -m 2>&1 | grep -oE 'exec format error|aarch64' | head -1)"
