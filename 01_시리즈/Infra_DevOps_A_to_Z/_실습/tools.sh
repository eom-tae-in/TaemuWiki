#!/usr/bin/env bash
# 실습에 쓰는 도구를 .tools/에만 받아요. 컴퓨터의 다른 곳에는 아무것도 안 깔아요. 지울 때는 .tools 폴더를 지우면 돼요
#   ./tools.sh            모두 (풀면 1.3GB)
#   ./tools.sh kubectl kind   고른 것만
#   ./tools.sh check      무엇이 있고 버전이 맞나
# 받은 파일의 해시가 tools.lock과 다르면 멈춰요. 리눅스와 Mac, Intel과 ARM의 주소가 들어 있어요
set -euo pipefail; cd "$(dirname "$0")"; T=${TOOLS_DIR:-$PWD/.tools}; mkdir -p "$T"
os=$(uname -s | tr A-Z a-z); case $(uname -m) in x86_64|amd64) me=$os-amd64;; aarch64|arm64) me=$os-arm64;; *) echo "모르는 컴퓨터예요: $(uname -m)"; exit 1;; esac
sha() { if command -v sha256sum > /dev/null; then sha256sum "$1"; else shasum -a 256 "$1"; fi | cut -d' ' -f1; }
ALL="kubectl kind helm argocd terraform trivy syft cosign act actionlint hadolint kubeconform prometheus otel-agent.jar nginx"
one() {      # 이름 → tools.lock의 줄을 읽어 받고, 해시를 보고, 풀어요
  local name=$1 ver plat want url tmp f
  read -r _ ver plat want url < <(awk -v n="$name" -v p="$me" '$1 == n && ($3 == p || $3 == "any")' tools.lock) || { echo "이 컴퓨터용이 없어요: $name"; return 1; }
  [ "$(cat "$T/.ver-$name" 2> /dev/null)" = "$ver" ] && [ -s "$T/$name" ] && { echo "있어요  $name $ver"; return 0; }
  tmp=$(mktemp -d); f=$tmp/${url##*/}; curl -fsSL -o "$f" "$url" || { echo "못 받았어요: $url"; rm -r "$tmp"; return 1; }
  [ "$(sha "$f")" = "$want" ] || { echo "해시가 달라요. 쓰지 않아요: $name"; rm -r "$tmp"; return 1; }
  case $f in
    *.tar.gz) tar xzf "$f" -C "$tmp"; for x in $name $([ "$name" = prometheus ] && echo promtool); do mv "$(find "$tmp" -type f -name "$x" | head -1)" "$T/$x"; chmod +x "$T/$x"; done;;
    *.zip) (cd "$tmp" && python3 -m zipfile -e "$f" .); mv "$tmp/$name" "$T/$name"; chmod +x "$T/$name";;
    *) mv "$f" "$T/$name"; chmod +x "$T/$name";; esac
  rm -r "$tmp"; echo "$ver" > "$T/.ver-$name"; echo "받았어요 $name $ver"; }
helm_() { local v=3.19.2 tmp f; [ -x "$T/helm" ] && { echo "있어요  helm"; return 0; }; tmp=$(mktemp -d); f=helm-v$v-$me.tar.gz      # helm은 자기 주소에서만 나눠 줘요
  if curl -fsSL -o "$tmp/$f" "https://get.helm.sh/$f" && [ "$(sha "$tmp/$f")" = "$(curl -fsSL "https://get.helm.sh/$f.sha256sum" | cut -d' ' -f1)" ]; then tar xzf "$tmp/$f" -C "$tmp"; mv "$tmp/$me/helm" "$T/helm"; echo "받았어요 helm $v"
  elif command -v go > /dev/null; then GOBIN=$T go install "helm.sh/helm/v3/cmd/helm@v$v" && echo "소스로 만들었어요 helm $v"; else echo "못 받았어요: helm"; rm -r "$tmp"; return 1; fi; rm -r "$tmp"; }
nginx_() { [ -x "$T/nginx" ] && { echo "있어요  nginx"; return 0; }; command -v nginx > /dev/null && { ln -s "$(command -v nginx)" "$T/nginx"; echo "깔린 것을 써요 $(nginx -v 2>&1)"; return 0; }      # 깔린 것이 없으면 소스로 만들어요 (gcc, make, pcre2, zlib, openssl)
  local v=1.26.3 tmp; tmp=$(mktemp -d); curl -fsSL -o "$tmp/n.tgz" "https://github.com/nginx/nginx/releases/download/release-$v/nginx-$v.tar.gz"; [ "$(sha "$tmp/n.tgz")" = 69ee2b237744036e61d24b836668aad3040dda461fe6f570f1787eab570c75aa ] || { echo "해시가 달라요: nginx"; return 1; }
  tar xzf "$tmp/n.tgz" -C "$tmp"; (cd "$tmp/nginx-$v" && ./configure --prefix="$T/nginx-$v" --with-http_ssl_module --with-http_v2_module --with-http_stub_status_module > /dev/null && make -j4 > /dev/null 2>&1 && make install > /dev/null) || { echo "못 만들었어요: nginx. 패키지로 깔고 다시 해요(apt install nginx, brew install nginx)"; return 1; }
  ln -s "$T/nginx-$v/sbin/nginx" "$T/nginx"; rm -r "$tmp"; echo "만들었어요 nginx $v"; }
if [ "${1:-}" = check ]; then
  for n in $ALL; do [ -s "$T/$n" ] && echo "있음  $n $(cat "$T/.ver-$n" 2> /dev/null || true)" || echo "없음  $n"; done
  for n in docker java mvn python3 curl git openssl; do command -v $n > /dev/null && echo "있음  $n" || echo "없음  $n"; done; exit 0; fi
bad=0; for n in ${*:-$ALL}; do case $n in helm) helm_;; nginx) nginx_;; *) one "$n";; esac || bad=1; done; exit $bad
