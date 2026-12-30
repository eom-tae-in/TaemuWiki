# 상자 안에서 앱 하나를 켜요.  bash start.sh 이름 포트 [--설정=값]
name=$1 port=$2; shift 2
pkill -9 -f "server.port=$port "; sleep 0.5
java -Xmx300m -jar /ex/19-09/rooms/target/app.jar --server.port=$port --name=$name "$@" > /tmp/app-$name.log 2>&1 &
until curl -s -o /dev/null localhost:$port/hello; do sleep 0.2; done
