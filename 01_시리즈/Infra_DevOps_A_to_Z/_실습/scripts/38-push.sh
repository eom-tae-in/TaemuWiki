# 38장: 올리는 역할과 받는 역할을 나눠요. 창고 앞의 문이 역할마다 할 수 있는 일을 막아요 (G05)
. "$(dirname "$0")/../common.sh"; n=roles-$$; docker network create $n > /dev/null; undo "docker network rm $n"
for u in ci cluster; do docker run --rm --entrypoint htpasswd httpd:2.4-alpine -Bbn $u "lab-only-$u" 2>/dev/null; done | grep . > "$TMP/all"; grep '^ci:' "$TMP/all" > "$TMP/push"; chmod 644 "$TMP/all" "$TMP/push"
cat > "$TMP/door.conf" <<'N'
server {
  listen 80; client_max_body_size 0;
  location /v2/ {
    auth_basic "lab"; auth_basic_user_file /etc/nginx/all;       # 받는 것은 둘 다
#region push
    limit_except GET HEAD {                                      # 올리는 것은 ci만
      auth_basic "lab"; auth_basic_user_file /etc/nginx/push;
    }
#endregion push
    proxy_pass http://store:5000; proxy_set_header Host $http_host; proxy_set_header Authorization "";
  }
}
N
sed '/^#/d' "$TMP/door.conf" > "$TMP/default.conf"
docker run -d --name store-$$ --network $n --network-alias store registry:2 > /dev/null; undo "docker rm -f -v store-$$"
docker run -d --name door-$$ --network $n -p 127.0.0.1::80 -v "$TMP/default.conf:/etc/nginx/conf.d/default.conf:ro" -v "$TMP/all:/etc/nginx/all:ro" -v "$TMP/push:/etc/nginx/push:ro" nginx:1.26.3 > /dev/null; undo "docker rm -fv door-$$"
R=127.0.0.1:$(docker port door-$$ 80 | cut -d: -f2); until_ok 60 "curl -s http://$R/v2/"; for u in ci cluster nobody; do docker tag busybox:1.37 $R/ride-api:$u; undo "docker rmi $R/ride-api:$u"; done
for u in ci cluster nobody; do mkdir "$TMP/$u"; done; for u in ci cluster; do echo "lab-only-$u" | docker --config "$TMP/$u" login -u $u --password-stdin $R > /dev/null 2>&1; done
said() { grep -oE 'no basic auth credentials|401 Unauthorized|403 Forbidden|unauthorized|authorization failed|authentication required' <<< "$1" | head -1 | sed 's/^/막힘: /'; }
try() { local o; if o=$(docker --config "$TMP/$1" "${@:2}" 2>&1); then echo 됨; else r=$(said "$o"); echo "${r:-막힘: $(tail -1 <<< "$o" | cut -c1-60)}"; fi; }
cl=$(try cluster push -q $R/ride-api:cluster); no=$(try nobody push -q $R/ride-api:nobody); ci=$(try ci push -q $R/ride-api:ci); docker rmi $R/ride-api:ci > /dev/null 2>&1
{ printf '누가\t올리기\t받기\n'
  printf 'CI의 올리는 역할\t%s\t%s\n' "$ci" "$(try ci pull -q $R/ride-api:ci)"; printf '클러스터의 받는 역할\t%s\t%s\n' "$cl" "$(try cluster pull -q $R/ride-api:ci)"; printf '신분증 없음\t%s\t%s\n' "$no" "$(try nobody pull -q $R/ride-api:ci)"; } | table
