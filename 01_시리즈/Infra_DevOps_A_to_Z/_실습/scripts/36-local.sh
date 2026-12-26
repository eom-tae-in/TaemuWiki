# 36장: PR 검사를 내 컴퓨터에서 끝까지 돌려요. 그다음 코드를 깨뜨려 봐요 (G01, G02, G03)
. "$(dirname "$0")/../common.sh"
mkdir "$TMP/ok"; cp -r "$LAB08/.github" "$TMP/ok/"; mkdir "$TMP/ok/demo"; cp -r "$LAB08/demo/"{Dockerfile,pom.xml,src} "$TMP/ok/demo/"
(cd "$TMP/ok"; lgit init -q; lgit add .; lgit commit -qm "지도 API")
cp -r "$TMP/ok" "$TMP/bad"; sed -i 's/AVAILABLE v7/AVAILABLE v8/' "$TMP/bad/demo/src/main/java/lab/RideApp.java"; (cd "$TMP/bad"; lgit commit -qam "글자를 바꿨는데 시험은 안 고침")
(cd "$LAB08"; actionlint .github/workflows/ci.yml); say "actionlint ci.yml: 끝낸 코드 $?"
one() { act_ "$TMP/$1" push -W .github/workflows/ci.yml > "$TMP/$1.log" 2>&1; echo $? > "$TMP/$1.code"; }
one ok; one bad      # 컨테이너 이름이 겹치니 하나씩
for w in ok bad; do undo "docker rmi lab/ride-api:$(git -C "$TMP/$w" rev-parse HEAD)"; done
head_ "같은 워크플로를 커밋 둘에"
{ printf 'job\tstep\t첫 커밋\t시험을 깬 커밋\n'; $PY scripts/inside/steps.py "$TMP/ok.log" "$TMP/bad.log" | sed -E "s/(@[0-9a-f]{12})[0-9a-f]{28}/\1…/"; printf '\t모두\t끝낸 코드 %s\t끝낸 코드 %s\n' "$(cat "$TMP/ok.code")" "$(cat "$TMP/bad.code")"; } | table
say; say "깨진 시험의 말: $(sed 's/\\u003c/</g; s/\\u003e/>/g' "$TMP/bad.log" | grep -oE 'expected: <[^>]*> but was: <[^>]*>' | head -1)"
say "이미지가 남았나: 첫 커밋 $(docker image inspect "lab/ride-api:$(git -C "$TMP/ok" rev-parse HEAD)" > /dev/null 2>&1 && echo 있음 || echo 없음), 시험을 깬 커밋 $(docker image inspect "lab/ride-api:$(git -C "$TMP/bad" rev-parse HEAD)" > /dev/null 2>&1 && echo 있음 || echo 없음)"
