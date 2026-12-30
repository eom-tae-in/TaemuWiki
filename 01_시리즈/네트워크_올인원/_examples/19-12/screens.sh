# mina는 화면을 보고 있고, jun은 붙어 있지만 화면이 멈췄고, boss는 앱을 닫았어요.  box bash /ex/19-12/screens.sh
at=localhost:8080
curl -sN "$at/events?user=mina" | while read -r line; do case $line in id:*) curl -s -X POST "$at/seen?id=${line#id:}";; esac; done &
curl -sN "$at/events?user=jun" > /dev/null &
sleep 1; curl -s -X POST $at/start
for who in mina jun boss; do curl -s -X POST "$at/ready?user=$who"; done
sleep 4; grep '초 ' /tmp/app.log; pkill curl
