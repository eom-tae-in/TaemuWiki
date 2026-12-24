local op = ARGV[1]
local raw = ARGV[2]
local function valid(x)
  return x and #x <= 10 and string.match(x, "^%d+$")
    and (#x == 1 or string.sub(x, 1, 1) ~= "0")
    and tonumber(x) <= 2147483647
end
if #KEYS ~= 2 or KEYS[1] == KEYS[2] or not valid(raw) then
  return "BAD_INPUT"
end
if op == "fill" then
  if #ARGV ~= 3 or (ARGV[3] ~= "AVAILABLE" and ARGV[3] ~= "HELD") then
    return "BAD_INPUT"
  end
elseif (op ~= "seed" and op ~= "advance") or #ARGV ~= 2 then
  return "BAD_INPUT"
end

local current = redis.call("GET", KEYS[1])
if not current then
  if op ~= "seed" then return "NEED_REBUILD" end
  redis.call("SET", KEYS[1], raw)
  redis.call("DEL", KEYS[2])
  return "SEEDED"
end
if not valid(current) then return "BAD_REV" end
if op == "seed" then return "ALREADY_SEEDED" end
if tonumber(raw) < tonumber(current) then return "STALE" end

if op == "advance" then
  if raw == current then return "UNCHANGED" end
  redis.call("SET", KEYS[1], raw)
  redis.call("DEL", KEYS[2])
  return "ADVANCED"
end
if raw ~= current then return "AHEAD" end
local candidate = raw .. ":" .. ARGV[3]
local old = redis.call("GET", KEYS[2])
if old and old ~= candidate then return "CONFLICT" end
if old then return "UNCHANGED" end
redis.call("SET", KEYS[2], candidate, "EX", 30)
return "FILLED"
