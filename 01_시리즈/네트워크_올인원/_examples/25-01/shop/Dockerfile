# 실습용 작은 앱. 네트워크 명령은 Alpine에 들어 있는 것(BusyBox의 ip, wget, nslookup, ping, nc)뿐이에요
FROM python:3.13-alpine
COPY app.py /app.py
EXPOSE 8080
CMD ["python3", "-u", "/app.py"]
