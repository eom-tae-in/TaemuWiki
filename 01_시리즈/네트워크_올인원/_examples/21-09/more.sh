# 21-09에서 더 쓰는 짧은 이름들.  21-01/lib.sh 다음에 . ../21-09/more.sh
# small 64m 21-09/files [--설정]   자바의 메모리(힙)를 64MB로 묶어 켜요
small() { local m=$1 j=$2; shift 2; srv sh -c 'pkill -9 -x java; sleep 0.3; m=$1; shift; java -Xmx$m -jar "$@" > /tmp/app.log 2>&1 &
  until grep -q "Started\|APPLICATION FAILED" /tmp/app.log 2>/dev/null; do sleep 0.3; done' - "$m" "/ex/$j/target/app.jar" "$@"; }
file() { srv sh -c "mkdir -p /tmp/files; head -c $2 /dev/urandom > /tmp/files/$1"; me sh -c "head -c $2 /dev/urandom > /tmp/$1"; }    # file big.bin 200M   서버와 손님에 파일을 만들어요(서로 다른 내용)
# store_on   S3와 말이 통하는 저장소(versitygw)를 7070번에 켜고 photos라는 통을 만들어요
store_on() { docker rm -f net2101-store >/dev/null 2>&1; docker run -d --name net2101-store --network "container:$($DC ps -q srv-line)" --tmpfs /data \
  -e ROOT_ACCESS_KEY=lab-key -e ROOT_SECRET_KEY=lab-secret-for-study versity/versitygw:latest posix /data >/dev/null; sleep 1
  me curl -s -X PUT --aws-sigv4 aws:amz:us-east-1:s3 --user lab-key:lab-secret-for-study http://storage.example.com:7070/photos; }
# resume     200MB를 올리다 1초 만에 끊고, 서버에 자리를 물어 나머지를 보내요
resume() { me sh -c 'U=http://api.example.com:8080; at() { curl -s -I $U$L | grep -i ^upload-offset | tr -dc 0-9; }
  L=$(curl -s -D - -o /dev/null -X POST $U/uploads | grep -i ^location | tr -d "\r" | cut -d" " -f2); echo "시작 $L"
  curl -s --max-time 1 --limit-rate 50M -X PATCH -H "Upload-Offset: 0" -H "Upload-Complete: ?1" -T /tmp/big.bin $U$L; sleep 0.3; echo "끊김, 서버가 받은 자리 $(at)"
  curl -s -o /dev/null -w "처음부터 또 보내면 %{http_code}\n" -X PATCH -H "Upload-Offset: 0" -H "Upload-Complete: ?1" -d x $U$L
  N=$(at); tail -c +$((N+1)) /tmp/big.bin | curl -s -o /dev/null -w "나머지 %{http_code} %{size_upload}바이트\n" -X PATCH -H "Upload-Offset: $N" -H "Upload-Complete: ?1" -T - $U$L
  echo "손님 $(sha256sum /tmp/big.bin | cut -c1-16)"'; echo "서버 $(srv sh -c 'sha256sum $(ls -t /tmp/files/upload-* | head -1)' | cut -c1-16)"; }
