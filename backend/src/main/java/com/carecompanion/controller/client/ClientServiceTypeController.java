package com.carecompanion.controller.client;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.carecompanion.common.api.R;
import com.carecompanion.entity.ServiceType;
import com.carecompanion.entity.ServiceTypeItem;
import com.carecompanion.mapper.ServiceTypeItemMapper;
import com.carecompanion.mapper.ServiceTypeMapper;
import com.carecompanion.service.HomeCacheService;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 用户服务
 */
@RestController
@RequestMapping("/client/service-type")
@RequiredArgsConstructor
public class ClientServiceTypeController {

    private final ServiceTypeItemMapper itemMapper;
    private final ServiceTypeMapper serviceTypeMapper;
    private final HomeCacheService homeCacheService;

    /**
     * 用户端首页热门hot服务
     *
     * @return
     */
    @Cacheable(value = "clientHotServices")
    @GetMapping("/hot")
    public R<List<ServiceType>> hotServices() {
        List<ServiceType> list = serviceTypeMapper.selectList(new LambdaQueryWrapper<ServiceType>()
                .eq(ServiceType::getStatus, 1)
                .orderByAsc(ServiceType::getSortOrder)
                .last("LIMIT 4"));
        return R.ok(list);
    }

    /**
     * 全部服务列表
     */
    @GetMapping("/list")
    public R<List<ServiceType>> list() {
        List<ServiceType> list = serviceTypeMapper.selectList(new LambdaQueryWrapper<ServiceType>()
                .eq(ServiceType::getStatus, 1)
                .orderByAsc(ServiceType::getSortOrder));
        return R.ok(list);
    }

    /**
     * 预约页面专用：返回当前服务详情及子项
     */
    @GetMapping("/booking-data")
    public R<Map<String, Object>> bookingData(@RequestParam Long sid) {
        Map<String, Object> detail = homeCacheService.getServiceTypeById(sid);
        return R.ok(detail);
    }

    @GetMapping("/{id}/items")
    public R<List<ServiceTypeItem>> items(@PathVariable Long id) {
        // 1. 先从 serviceDetail 缓存取
        Map<String, Object> detail = homeCacheService.getServiceTypeById(id);
        // 2. 缓存命中 → 直接返回 items
        if (detail != null && detail.get("items") != null) {
            @SuppressWarnings("unchecked")
            List<ServiceTypeItem> cached = (List<ServiceTypeItem>) detail.get("items");
            return R.ok(cached);
        }
        // 3. 缓存未命中 → 降级查 MySQL
        List<ServiceTypeItem> list = itemMapper.selectList(new LambdaQueryWrapper<ServiceTypeItem>()
                .eq(ServiceTypeItem::getServiceTypeId, id)
                .eq(ServiceTypeItem::getStatus, 1)
                .orderByAsc(ServiceTypeItem::getSortOrder));
        return R.ok(list);
    }
}
