# 41장: 설정 한 줄을 바꾸면 완성본에서 무엇이 달라지나 (H02, H03, H04)
. "$(dirname "$0")/../common.sh"; cp -r "$LAB08/deploy" "$TMP/"; cd "$TMP"; build() { kubectl kustomize "deploy/overlays/$1"; }
lines() { grep -c . "$1"; }
build lab > r1.yaml; build scale > scale.yaml
{ printf '파일\t손으로 쓴 줄\t완성본의 줄\n'
  printf '공통(base)\t%s\t\n' "$(cat deploy/base/*.yaml | grep -c .)"; printf 'lab에만 있는 것\t%s\t%s\n' "$(cat deploy/overlays/lab/*.yaml | grep -c .)" "$(lines r1.yaml)"; printf 'scale에만 있는 것\t%s\t%s\n' "$(cat deploy/overlays/scale/*.yaml | grep -c .)" "$(lines scale.yaml)"; } | table
head_ "RELEASE_ID와 MAP_ENABLED를 바꾼 뒤 완성본의 차이"
sed -i 's/RELEASE_ID=r1/RELEASE_ID=r2/; s/MAP_ENABLED=true/MAP_ENABLED=false/' deploy/overlays/lab/kustomization.yaml; build lab > r2.yaml
diff r1.yaml r2.yaml | grep '^[<>]' | sed 's/^/  /'
head_ "git에 되돌림 커밋을 만들고 검사까지"
$PY "$LAB08/review.py" | sed 's/^/  /'
