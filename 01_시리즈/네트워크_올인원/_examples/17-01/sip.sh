# 한 바이트씩 읽을 때와 버퍼를 끼울 때: 걸린 시간(16MB)과 read를 부른 횟수(100,000바이트)
cd /tmp; head -c 16777216 /dev/zero > big; head -c 100000 /dev/zero > small
for how in plain buffered; do
  java /ex/17-01/Sip.java big $how
  strace -f -o c.txt -e trace=read -P /tmp/small java /ex/17-01/Sip.java /tmp/small $how > /dev/null; echo "  100,000바이트에 read $(grep -c 'read(' c.txt)번"
done
