local limit = 3
local window = 10000
local value = redis.call("GET", KEYS[1])
if not value then
  redis.call("SET", KEYS[1], "1", "PX", window)
  return {1, 1}
end
if value ~= "1" and value ~= "2" and value ~= "3" then
  return redis.error_reply("BAD_COUNTER")
end
if redis.call("PTTL", KEYS[1]) < 0 then
  return redis.error_reply("BAD_TTL")
end
if tonumber(value) >= limit then return {0, limit} end
local n = redis.call("INCR", KEYS[1])
return {1, n}
