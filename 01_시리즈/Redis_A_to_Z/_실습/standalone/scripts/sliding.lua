-- 이동 시간창: 지금부터 거꾸로 창 하나만큼을 봐요. KEYS[1] 기록, ARGV 한도, 창(ms), 요청 번호
local t = redis.call("TIME")
local now = t[1] * 1000 + math.floor(t[2] / 1000)
local limit, window = tonumber(ARGV[1]), tonumber(ARGV[2])
redis.call("ZREMRANGEBYSCORE", KEYS[1], "-inf", now - window)
if redis.call("ZCARD", KEYS[1]) >= limit then return 0 end
redis.call("ZADD", KEYS[1], now, ARGV[3])
redis.call("PEXPIRE", KEYS[1], window)
return 1
