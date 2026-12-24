-- 토큰 버킷: 토큰이 일정한 빠르기로 차고, 요청마다 하나씩 써요. ARGV 통의 크기, 1초에 차는 수
local t = redis.call("TIME")
local now = t[1] * 1000 + math.floor(t[2] / 1000)
local size, rate = tonumber(ARGV[1]), tonumber(ARGV[2])
local old = redis.call("HMGET", KEYS[1], "tokens", "at")
local tokens = tonumber(old[1] or size)
local at = tonumber(old[2] or now)
tokens = math.min(size, tokens + math.max(0, now - at) * rate / 1000)
local ok = 0
if tokens >= 1 then ok = 1; tokens = tokens - 1 end
redis.call("HSET", KEYS[1], "tokens", tostring(tokens), "at", now)
redis.call("PEXPIRE", KEYS[1], math.ceil(size / rate * 1000))
return ok
