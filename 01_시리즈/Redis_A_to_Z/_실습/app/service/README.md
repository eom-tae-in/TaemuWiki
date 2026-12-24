# 공공자전거 서비스

44~47장의 서비스예요. MySQL이 원본이고, Redis는 지도와 자전거 화면의 사본과 보상 소식을 맡아요.

## 한 번에 보기

`_실습` 폴더에서요. JDK 21, 도커, curl, python3이 있어야 해요.

```bash
./gradlew -q -p app/service classpath     # 처음 한 번
app/service/demo.sh                        # 켜고, 묻고, 내리기까지. 1분쯤
```

비밀값과 포트는 스크립트가 그때그때 만들어요. 이미 켜 둔 서버에는 붙지 않아요.

## 켜 두고 써 보기

```bash
cd app/service
export BIKE_DB_PASSWORD="$(head -c 18 /dev/urandom | base64 | tr -d '/+=')"
export BIKE_DB_PORT=13306 BIKE_REDIS_PORT=16379 BIKE_PORT=18080    # 비어 있는 포트로 바꿔요
docker compose -p rd-bike up -d --wait
java -cp "$(cat build/run.path)" bike.BikeApplication --bike.sample=true
```

| 다른 창에서 | 하는 일 |
|---|---|
| `curl localhost:18080/A/bikes/B17` | 자전거 한 대 보기 |
| `curl "localhost:18080/A/map/counts?tiles=1883-6352"` | 지도 조각의 수량 |
| `curl -X POST localhost:18080/A/approvals -H "X-Rider: U1" -H "Idempotency-Key: k1" -H "Content-Type: application/json" -d '{"bike":"B17"}'` | 빌리기 |
| `docker compose -p rd-bike exec redis redis-cli MGET 'lab05:{A:B17}:rev' 'lab05:{A:B17}:snap'` | Redis에 남은 것. 이 서비스를 켠 창과 같은 환경 변수가 있어야 해요 |

끝나면 앱은 Ctrl+C, 컨테이너는 `docker compose -p rd-bike down -v`로 내려요. 자료도 함께 사라져요.

## 시험

```bash
app/service/test.sh      # _실습 폴더에서. 진짜 MySQL과 Redis로 다섯 가지 약속을 확인해요
```

`X-Rider`는 로그인을 대신하는 실습용 머리말이에요. 진짜 서비스에서는 세션이나 토큰에서 사람을 꺼내요.
