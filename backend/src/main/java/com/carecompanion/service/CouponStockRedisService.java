package com.carecompanion.service;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.carecompanion.entity.Coupon;
import com.carecompanion.mapper.CouponMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;

import javax.annotation.PostConstruct;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 抢券高并发 Redis 层：Hash结构库存 + 抢券成功队列 + 抢券同步队列
 * <p>
 * Key 设计：
 * coupon:stock Hash {couponId: remainCount} 活动库存
 * coupon:grab:success:{id} Hash {userId: 1} 该活动已被哪些用户抢到（限领校验）
 * coupon:grab:sync Hash {userId: couponId} 待同步到DB的抢券记录
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CouponStockRedisService {

    private final StringRedisTemplate redis;
    private final CouponMapper couponMapper;

    public static final String KEY_STOCK = "coupon:stock";
    public static final String KEY_SYNC = "coupon:grab:sync";
    public static final String KEY_ACTIVE_LIST = "coupon:grab:active";
    public static final String KEY_META_PREFIX = "coupon:meta:";

    public static String successKey(Long couponId) {
        return "coupon:grab:success:" + couponId;
    }

    @PostConstruct
    public void syncStocks() {
        List<Coupon> list = couponMapper.selectList(new LambdaQueryWrapper<Coupon>()
                .eq(Coupon::getStatus, 1).eq(Coupon::getGrabMode, 1));
        for (Coupon c : list) {
            redis.opsForHash().putIfAbsent(KEY_STOCK,
                    String.valueOf(c.getId()), String.valueOf(c.getRemainCount()));
        }
        preHeat();
        log.info("[抢券Redis] 预热完成，库存{}个活动，可抢列表已初始化", list.size());
    }

    public void preloadStock(Long couponId) {
        Coupon c = couponMapper.selectById(couponId);
        if (c != null) {
            redis.opsForHash().putIfAbsent(KEY_STOCK,
                    String.valueOf(couponId), String.valueOf(c.getRemainCount()));
        }
    }


    private final DefaultRedisScript<Long> grabScript = new DefaultRedisScript<>();
    @PostConstruct
    public void initGrabScript() {
        grabScript.setLocation(new ClassPathResource("lua/coupon_grab.lua"));
        grabScript.setResultType(Long.class);
        grabScript.afterPropertiesSet();
    }

    /**
     * 原子抢券
     *
     * @return -1~-5 失败原因; 正数=couponId 成功
     */
    public int tryGrab(Long userId, Long couponId) {
        
        Long r = redis.execute(grabScript,
                Arrays.asList(KEY_SYNC, KEY_STOCK, successKey(couponId)),//3个key coupon:grab:sync   coupon:stock    coupon:grab:success:
                String.valueOf(couponId), String.valueOf(userId));// 优惠券ID  用户ID
        return r == null ? -5 : r.intValue();
    }




















    public Map<Object, Object> getSyncEntries() {
        return redis.opsForHash().entries(KEY_SYNC);
    }

    /**
     * 4\删除redis内对应同步队列数据
     * @param userId
     */
    public void removeSyncEntry(Long userId) {
        redis.opsForHash().delete(KEY_SYNC, String.valueOf(userId));
    }

    /**
     * 回滚 Redis：库存+1，删除成功队列和同步队列中的记录
     */
    public void rollbackGrab(Long userId, Long couponId) {
        redis.opsForHash().increment(KEY_STOCK, String.valueOf(couponId), 1);
        redis.opsForHash().delete(successKey(couponId), String.valueOf(userId));
        redis.opsForHash().delete(KEY_SYNC, String.valueOf(userId));
        log.warn("[抢券Redis] 回滚: userId={}, couponId={}", userId, couponId);
    }

    /**
     * 活动预热：将满足条件的优惠券同步到 Redis 中等待抢券
     * SELECT * FROM coupon WHERE status=1 AND grab_mode=1
     * AND start_time <= NOW() AND end_time >= NOW()
     * ORDER BY create_time DESC
     */
    public void preHeat() {
        LocalDateTime now = LocalDateTime.now();
        List<Coupon> list = couponMapper.selectList(new LambdaQueryWrapper<Coupon>()
                .eq(Coupon::getStatus, 1)
                .eq(Coupon::getGrabMode, 1)
                .le(Coupon::getStartTime, now)
                .ge(Coupon::getEndTime, now)
                .orderByDesc(Coupon::getCreateTime));

        if (CollUtil.isEmpty(list)) {
            list = new ArrayList<>();
        }

        String jsonStr = JSONUtil.toJsonStr(list);
        redis.opsForValue().set(KEY_ACTIVE_LIST, jsonStr);

        Set<String> activeIds = list.stream()
                .map(c -> String.valueOf(c.getId()))
                .collect(Collectors.toSet());

        for (Coupon c : list) {
            redis.opsForHash().putIfAbsent(KEY_STOCK,
                    String.valueOf(c.getId()), String.valueOf(c.getRemainCount()));

            String metaKey = KEY_META_PREFIX + c.getId();
            Map<String, String> meta = new HashMap<>();
            meta.put("status", String.valueOf(c.getStatus()));
            meta.put("startTime", c.getStartTime().toString());
            meta.put("endTime", c.getEndTime().toString());
            redis.opsForHash().putAll(metaKey, meta);
            redis.expire(metaKey, 120, TimeUnit.SECONDS);
        }

        Map<Object, Object> stockEntries = redis.opsForHash().entries(KEY_STOCK);
        for (Object key : stockEntries.keySet()) {
            if (!activeIds.contains(key.toString())) {
                redis.opsForHash().delete(KEY_STOCK, key.toString());
                redis.delete(KEY_META_PREFIX + key);
            }
        }

        log.info("[抢券缓存] 预热完成，共 {} 条可抢券，库存+元信息已同步", list.size());
    }

    /**
     * 从 Redis 缓存读取可抢券分页列表
     */
    public List<Coupon> getActiveCoupons(int page, int size) {
        // 1、从缓存查询优惠卷
        String jsonStr = redis.opsForValue().get(KEY_ACTIVE_LIST);// coupon:grab:active
        if (jsonStr == null || jsonStr.isEmpty()) {
            return Collections.emptyList();
        }

        List<Coupon> all = JSONUtil.toList(jsonStr, Coupon.class);
        // 2、从缓存查询库存
        List<Object> stocks = redis.opsForHash().multiGet(KEY_STOCK,
                all.stream().map(c -> (Object) String.valueOf(c.getId())).collect(Collectors.toList()));
        // 3、查询可抢数量
        for (int i = 0; i < all.size(); i++) {

            Object stock = stocks.get(i);

            if (stock != null) {
                // 剩余可抢数量
                all.get(i).setRemainCount(Integer.parseInt(String.valueOf(stock)));
            }

        }
        // 4、分页返回
        int start = (page - 1) * size;//计算当前下表
        int end = Math.min(start + size, all.size());//计算当前结束下表
        if (start >= all.size()) {
            return Collections.emptyList();
        }
        // 5、返回优惠卷
        return all.subList(start, end);
    }

    public long getActiveCouponCount() {
        String jsonStr = redis.opsForValue().get(KEY_ACTIVE_LIST);
        if (jsonStr == null || jsonStr.isEmpty()) {
            return 0;
        }
        return JSONUtil.toList(jsonStr, Coupon.class).size();
    }

    public void removeFromCache(Long couponId) {
        String id = String.valueOf(couponId);
        redis.opsForHash().delete(KEY_STOCK, id);
        redis.delete(KEY_META_PREFIX + id);
        log.info("[抢券缓存] 删除优惠券 {} 的库存缓存，已抢用户的券不受影响", couponId);
    }


    /**
     * 从 Redis 缓存读取优惠券详情
     */
    public Map<Object, Object> getMeta(Long couponId) {
        return redis.opsForHash().entries(KEY_META_PREFIX + couponId);//coupon:meta:couponId
    }
}
