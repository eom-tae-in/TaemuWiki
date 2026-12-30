# PART 19 실습에서 더 쓰는 짧은 이름들.  17-01/lib.sh 다음에 . ../19-01/more.sh
# app 19-02/news [--설정=값]   스프링 앱을 (다시) 켜요
app() { local jar=$1; shift; box bash /ex/19-01/app.sh "/ex/$jar/target/app.jar" "$@"; }
# page 19-02/page.mjs         진짜 크롬으로 각본을 돌려요. 상자 안의 localhost를 함께 봐요
page() { docker run --rm --init --shm-size 1g --network container:soclab -v "$(cd .. && pwd):/ex:ro" \
  -v "$(cd .. && pwd)/14-01/see.mjs:/lab/see.mjs:ro" netlab-browser:1 node "/ex/$1" "${@:2}"; }
# front 19-02/nginx.conf      앱 앞에 nginx를 세워요(8090번)
front() { docker rm -f front >/dev/null 2>&1; docker run -d --rm --name front --network container:soclab \
  -v "$(cd .. && pwd)/$1:/etc/nginx/nginx.conf:ro" -v "$(cd .. && pwd):/ex:ro" nginx:1.29.8 >/dev/null; sleep 1; }
