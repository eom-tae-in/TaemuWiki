# 37장: 앱의 CI는 통과했는데 배포 설정이 틀려요. 배포할 조합 그대로 켜서 막아요 (G04)
. "$(dirname "$0")/../common.sh"; cp -r "$LAB08/deploy" "$TMP/good"; cp -r "$LAB08/deploy" "$TMP/bad"
sed -i 's/RELEASE_ID=r1/RELEASE_ID=r2/; s/MAP_ENABLED=true/MAP_ENABLED=false/' "$TMP/bad/overlays/lab/kustomization.yaml"; img=$(image ride)
ask() { docker run -d --read-only --tmpfs /tmp -p 127.0.0.1::8080 "${@:2}" $img > "$TMP/id"; local id; id=$(cat "$TMP/id"); undo "docker rm -fv $id"; local u=http://127.0.0.1:$(docker port "$id" 8080 | cut -d: -f2); until_ok 100 "curl -sf $u/readyz"; printf '%s\t%s\t%s\n' "$1" "$(curl -s -o /dev/null -w '%{http_code}' $u/readyz)" "$(curl -s -w ' %{http_code}' $u/api/bikes/B17)"; }
#region candidate
settings() {                       # 그 환경의 최종 설정을 꺼내요
  kubectl kustomize "$1/overlays/lab" |
    $PY -c "import sys, yaml
for r in yaml.safe_load_all(sys.stdin):
    if r['kind'] == 'ConfigMap':
        for k, v in r['data'].items(): print(f'{k}={v}')"
}
settings "$TMP/good" > "$TMP/good.env"; settings "$TMP/bad" > "$TMP/bad.env"
#endregion candidate
printf '무엇으로 켰나\t준비 검사\t지도 API\n' > "$TMP/rows"
ask "이미지의 기본값 (앱의 CI)" >> "$TMP/rows"; ask "지금 운영의 설정" --env-file "$TMP/good.env" >> "$TMP/rows"; ask "배포하려는 설정" --env-file "$TMP/bad.env" >> "$TMP/rows"; table < "$TMP/rows"
head_ "배포하려는 설정에서 달라진 것"; diff "$TMP/good.env" "$TMP/bad.env" | grep '^[<>]' | sed 's/^</  지금: /; s/^>/  후보: /'
head_ "켜 보기 전에 글자로 거르기"; $PY "$LAB08/review.py" 2>/dev/null | sed 's/^/  /'
