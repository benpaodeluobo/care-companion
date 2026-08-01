package com.carecompanion.controller.admin;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.carecompanion.common.api.R;
import com.carecompanion.entity.ServiceType;
import com.carecompanion.entity.ServiceTypeItem;
import com.carecompanion.mapper.ServiceTypeItemMapper;
import com.carecompanion.mapper.ServiceTypeMapper;
import com.carecompanion.service.FileUploadService;
import com.carecompanion.service.HomeCacheService;
import lombok.RequiredArgsConstructor;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

/**
 * 服务管理
 */
@RestController
@RequestMapping("/admin/service-type")
@RequiredArgsConstructor
public class AdminServiceTypeController {

    private final ServiceTypeMapper mapper;
    private final ServiceTypeItemMapper itemMapper;
    private final HomeCacheService homeCacheService;
    private final FileUploadService fileUploadService;

    @PostMapping("/upload-cover")
    public R<String> uploadCover(@RequestParam("file") MultipartFile file) throws IOException {
        return R.ok(fileUploadService.store(file, "service-type-cover"));
    }

    @GetMapping("/page")
    public R<?> page(@RequestParam(required = false) String name,
                     @RequestParam(required = false) Integer status,
                     @RequestParam(defaultValue = "1") int page,
                     @RequestParam(defaultValue = "8") int size) {
        LambdaQueryWrapper<ServiceType> q = new LambdaQueryWrapper<ServiceType>().orderByDesc(ServiceType::getCreateTime);
        if (name != null && !name.isBlank()) {
            q.like(ServiceType::getName, name.trim());
        }
        if (status != null) {
            q.eq(ServiceType::getStatus, status);
        }

        return R.ok(mapper.selectPage(new Page<>(page, size), q));
    }


    /**
     * 新增、编辑服务
     *
     * @param t
     * @return
     */
    @PostMapping
    public R<?> save(@RequestBody ServiceType t) {
        boolean isNew = t.getId() == null;
        if (isNew) {
            mapper.insert(t);
        } else {
            mapper.updateById(t);
        }
        //删除热门服务TOP3、全部启动的服务列表，单个服务详情
        homeCacheService.refreshServiceHotAndAllAndSingle(t.getId());
        return R.ok();
    }

    @PutMapping("/{id}/status")
    public R<?> updateStatus(@PathVariable Long id, @RequestParam Integer status) {
        ServiceType existing = mapper.selectById(id);
        if (existing == null) {
            return R.fail("服务不存在");
        }
        existing.setStatus(status);
        mapper.updateById(existing);
        homeCacheService.onServiceTypeSaved(existing);
        return R.ok();
    }

    /**
     * 删除服务
     *
     * @param id
     * @return
     */
    @DeleteMapping("/{id}")
    @Transactional
    public R<?> del(@PathVariable Long id) {
        itemMapper.delete(new LambdaQueryWrapper<ServiceTypeItem>()
                .eq(ServiceTypeItem::getServiceTypeId, id));
        mapper.deleteById(id);
//        重置缓存
        homeCacheService.refreshServiceHotAndAllAndSingle(id);
        return R.ok();
    }

    /**
     * 根据服务ID查找子项
     *
     * @param serviceTypeId
     * @return
     */
    @GetMapping("/item/list")
    public R<?> itemList(@RequestParam Long serviceTypeId) {
        return R.ok(itemMapper.selectList(new LambdaQueryWrapper<ServiceTypeItem>()
                .eq(ServiceTypeItem::getServiceTypeId, serviceTypeId)
                .orderByAsc(ServiceTypeItem::getSortOrder)));
    }

    /**
     * 新增、编辑服务子项
     *
     * @param it
     * @return
     */
    @PostMapping("/item")
    public R<?> saveItem(@RequestBody ServiceTypeItem it) {
        if (it.getId() == null) {
            itemMapper.insert(it);
        } else {
            itemMapper.updateById(it);
        }
//        清除服务详情缓存
        homeCacheService.evictServiceDetail(it.getServiceTypeId());
        return R.ok();
    }

    @DeleteMapping("/item/{id}")
    public R<?> delItem(@PathVariable Long id) {
        ServiceTypeItem item = itemMapper.selectById(id);
        if (item != null) {
            itemMapper.deleteById(id);
            homeCacheService.evictServiceDetail(item.getServiceTypeId());
        } else {
            itemMapper.deleteById(id);
        }
        return R.ok();
    }
}