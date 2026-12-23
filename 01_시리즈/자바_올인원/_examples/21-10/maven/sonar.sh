#!/usr/bin/env bash
# ⑦ SonarQube를 도커로 띄우고 ../src의 Buggy.java를 분석한 뒤, 찾은 문제와 품질 게이트를 조회하고 지워요. (도커·Maven·python3 필요, 약 2분)
set -euo pipefail
cd "$(dirname "$0")"
PORT=${PORT:-19000}; S="http://127.0.0.1:$PORT"; NAME=java-lab-sonar; PW="JavaLab-$RANDOM-aA1"
trap 'docker rm -f $NAME >/dev/null 2>&1; rm -rf sonar-src' EXIT
docker run -d --rm --name $NAME -p "127.0.0.1:$PORT:9000" -e SONAR_ES_BOOTSTRAP_CHECKS_DISABLE=true sonarqube:community >/dev/null
until curl -s --noproxy '*' "$S/api/system/status" | grep -q '"UP"'; do sleep 2; done
api() { curl -s --noproxy '*' -u "admin:$PW" "$@"; }
curl -s --noproxy '*' -u admin:admin -X POST "$S/api/users/change_password" -d login=admin -d previousPassword=admin -d "password=$PW"
TOKEN=$(api -X POST "$S/api/user_tokens/generate" -d name=lab | python3 -c 'import json,sys; print(json.load(sys.stdin)["token"])')
cp -r ../src sonar-src       # 분석할 소스는 pom.xml이 있는 폴더 안에 있어야 해요
mvn -q compile org.sonarsource.scanner.maven:sonar-maven-plugin:5.7.0.6970:sonar -Dsrc=sonar-src \
    -Dsonar.host.url="$S" -Dsonar.token="$TOKEN" -Dsonar.projectKey=lab -Dhttp.nonProxyHosts='127.0.0.1|localhost' ${MVN_OPTS_EXTRA:-} >/dev/null 2>&1
until api "$S/api/ce/component?component=lab" | grep -q '"status":"SUCCESS"'; do sleep 1; done
sleep 3
api "$S/api/issues/search?components=lab&ps=100" | python3 -c '
import json, sys
d = json.load(sys.stdin)
print("찾은 문제 %d개" % d["total"])
for i in sorted(d["issues"], key=lambda i: i.get("line", 0)):
    m = i["impacts"][0]
    print("%s행 %s [%s %s] %s" % (i.get("line"), i["rule"], m["softwareQuality"], m["severity"], i["message"]))'
api "$S/api/qualitygates/project_status?projectKey=lab" | python3 -c 'import json,sys; print("품질 게이트:", json.load(sys.stdin)["projectStatus"]["status"])'
api "$S/api/qualitygates/show?name=Sonar%20way" | python3 -c '
import json, sys
print("게이트 \"Sonar way\"의 조건:", ", ".join("%s %s %s" % (c["metric"], {"GT": ">", "LT": "<"}[c["op"]], c["error"]) for c in json.load(sys.stdin)["conditions"]))'
