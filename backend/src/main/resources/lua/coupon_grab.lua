-- 抢券 Lua 脚本
-- KEYS[1]=coupon:grab:sync  KEYS[2]=coupon:stock  KEYS[3]=coupon:grab:success:{id}
-- ARGV[1]=couponId          ARGV[2]=userId
--
-- 返回值：
--   -1 限领一张（已在成功队列中）
--   -2 已抢光（库存为空）
--   -3 写入成功队列失败
--   -4 已抢光（库存扣为负数）
--   -5 写入同步队列失败
--   正数=couponId 表示抢券成功

local couponNum = redis.call('HGET', KEYS[3], ARGV[2])
if couponNum ~= false and tonumber(couponNum) >= 1 then
    return -1
end



local stockNum = redis.call('HGET', KEYS[2], ARGV[1])
if stockNum == false or tonumber(stockNum) < 1 then
    return -2
end
local listNum = redis.call('HSET', KEYS[3], ARGV[2], 1)
if listNum == false or tonumber(listNum) < 1 then
    return -3
end
stockNum = redis.call('HINCRBY', KEYS[2], ARGV[1], -1)
if tonumber(stockNum) < 0 then
    redis.call('HINCRBY', KEYS[2], ARGV[1], 1)
    redis.call('HDEL', KEYS[3], ARGV[2])
    return -4
end
local result = redis.call('HSETNX', KEYS[1], ARGV[2], ARGV[1])
if result > 0 then
    return tonumber(ARGV[1])
end
redis.call('HINCRBY', KEYS[2], ARGV[1], 1)
redis.call('HDEL', KEYS[3], ARGV[2])
return -5
