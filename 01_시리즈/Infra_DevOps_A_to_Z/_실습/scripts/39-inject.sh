# 39장: PR의 제목이 명령이 돼요. 남이 적은 글자를 스크립트에 끼워 넣으면 안 되는 까닭
. "$(dirname "$0")/../common.sh"; mkdir -p "$TMP/r/.github/workflows"; cp ci/inject.yml "$TMP/r/.github/workflows/"; (cd "$TMP/r"; lgit init -q; lgit add .; lgit commit -qm x)
echo '{ "pull_request": { "title": "오타 고침\"; echo \"남이 적은 명령이 돌았어요: $(id -un)" } }' > "$TMP/event.json"
say "PR 제목: $($PY -c "import json,sys; print(json.load(open(sys.argv[1]))['pull_request']['title'])" "$TMP/event.json")"; say
act_ "$TMP/r" pull_request -W .github/workflows/inject.yml -e "$TMP/event.json" > "$TMP/log" 2>&1
$PY - "$TMP/log" <<'P'
import json, sys
now = ''
for l in open(sys.argv[1]):
    try: r = json.loads(l)
    except ValueError: continue
    if r.get('raw_output') and r.get('stage') == 'Main':
        if r['step'] != now: now = r['step']; print(f'[{now}]')
        print('  ' + r['msg'].rstrip())
P
say; say "actionlint의 말: $(actionlint -no-color ci/inject.yml 2>&1 | grep -oE '"github.event.pull_request.title" is potentially untrusted' | head -1)"
