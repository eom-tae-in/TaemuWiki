# 41장: 같은 앱을 Helm으로. 값만 바꿔 보고, 따옴표를 빼먹었을 때와 이름을 틀렸을 때를 봐요
. "$(dirname "$0")/../common.sh"; cp -r "$LAB/k8s/chart" "$TMP/"; cd "$TMP"
show "helm template ride-api chart --set mapEnabled=false | grep -E 'MAP_ENABLED|checksum'" | sed -E 's/(checksum.config: .{12}).*/\1…/'
show "helm template ride-api chart | grep -E 'MAP_ENABLED|checksum'" | sed -E 's/(checksum.config: .{12}).*/\1…/'
head_ "실수 셋"
{ printf '실수\tHelm의 답\t그다음\n'
  helm template ride-api chart --set mapEnable=false > out.yaml 2> err; printf '값의 이름을 틀림 (mapEnable)\t%s\tMAP_ENABLED는 %s 그대로\n' "$([ -s err ] && echo 멈춤 || echo '오류 없음')" "$(awk '/MAP_ENABLED/{print $2}' out.yaml | tr -d '"')"
  sed -i 's/mapEnabled | quote/mapEnabled/' chart/templates/config.yaml; helm template ride-api chart > out.yaml 2> err; printf '따옴표를 빼먹음 (quote)\t%s\t검사기: %s\n' "$([ -s err ] && echo 멈춤 || echo '오류 없음')" "$(kubeconform -strict -summary out.yaml 2>&1 | grep -oE 'got boolean, want null or string|got boolean, want string|expected string or null, but got boolean' | head -1)"
  helm template ride-api chart --set image= > out.yaml 2> err; printf 'image를 비움 (required)\t%s\t%s\n' "$([ -s err ] && echo 멈춤 || echo '오류 없음')" "$(grep -oE 'image를 적으세요' err)"; } | table
