package com.carecompanion.controller.provider;

import com.carecompanion.common.api.R;
import com.carecompanion.common.constants.OrderStatus;
import com.carecompanion.common.exception.BusinessException;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.carecompanion.entity.*;
import com.carecompanion.mapper.BizUserMapper;
import com.carecompanion.mapper.ServiceTypeMapper;
import com.carecompanion.service.FileUploadService;
import com.carecompanion.service.OrderService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.math.BigDecimal;
import java.util.List;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

@RestController
@RequestMapping("/provider/order")
@RequiredArgsConstructor
public class ProviderOrderController {

    private final OrderService orderService;
    private final FileUploadService fileUploadService;
    private final ServiceTypeMapper serviceTypeMapper;
    private final BizUserMapper userMapper;
    private final com.carecompanion.mapper.ProviderEarningMapper earningMapper;
    private final com.carecompanion.mapper.BizProviderMapper providerMapper;

    private Long pid(Authentication a) {
        return (Long) a.getPrincipal();
    }


    /**
     * 抢单池订单
     *
     * @param auth
     * @param page
     * @param size
     * @return
     */
    @GetMapping("/grab/page")
    public R<?> grabPage(Authentication auth,
                         @RequestParam(defaultValue = "1") int page,
                         @RequestParam(defaultValue = "10") int size) {
        Long providerId = pid(auth);

        BizProvider pv = providerMapper.selectById(providerId);
        if (pv == null || pv.getCertStatus() != 1 || pv.getStatus() != 1) {
            throw new com.carecompanion.common.exception.BusinessException("请先完成认证");
        }
        //获取抢单池数据
        return R.ok(orderService.pageGrabPool(page, size));
    }

    /**
     * 抢单接口
     *
     * @param auth
     * @param b
     * @return
     */
    @PostMapping("/grab")
    public R<?> grab(Authentication auth, @RequestBody GrabBody b) {
        orderService.grabOrder(pid(auth), b.getOrderId());
        return R.ok();
    }

    @GetMapping("/page")
    public R<?> page(Authentication auth, @RequestParam(required = false) Integer status,
                     @RequestParam(defaultValue = "1") int page,
                     @RequestParam(defaultValue = "10") int size) {
        return R.ok(orderService.pageProvider(pid(auth), status, page, size));
    }

    @GetMapping("/{id}")
    public R<Map<String, Object>> detail(Authentication auth, @PathVariable Long id) {
        BizOrder o = orderService.getById(id);
        if (o == null)
            return R.fail("不存在");
        if (o.getProviderId() == null || !o.getProviderId().equals(pid(auth))) {
            throw new BusinessException("无权查看该订单");
        }
        Map<String, Object> m = new HashMap<>();
        m.put("order", o);
        orderService.attachProofListView(o);
        m.put("statusLabel", OrderStatus.labelOf(o.getStatus()));
        m.put("serviceType", serviceTypeMapper.selectById(o.getServiceTypeId()));
        if (o.getUserId() != null) {
            BizUser u = userMapper.selectById(o.getUserId());
            if (u != null)
                u.setPassword(null);
            m.put("user", u);
        }
        return R.ok(m);
    }

    @PostMapping("/start")
    public R<?> start(Authentication auth, @RequestBody IdBody b) {
        orderService.startService(pid(auth), b.getOrderId());
        return R.ok();
    }

    @PostMapping("/complete")
    public R<?> complete(Authentication auth, @RequestBody CompleteBody b) {
        orderService.completeService(pid(auth), b.getOrderId(), b.getProofUrls());
        return R.ok();
    }

    @PostMapping("/proof-upload")
    public R<String> proofUpload(Authentication auth, @RequestParam Long orderId,
                                 @RequestParam("file") MultipartFile file) throws Exception {
        String path = fileUploadService.store(file, "order-proof");
        orderService.appendServiceProofUrl(pid(auth), orderId, path);
        return R.ok(path);
    }

    @PostMapping("/progress-note")
    public R<?> progressNote(Authentication auth, @RequestBody ProgressNoteBody b) {
        orderService.updateServiceProgressNote(pid(auth), b.getOrderId(), b.getNote());
        return R.ok();
    }

    /**
     *
     * 陪诊师今日统计
     */
    @GetMapping("/stats/today")
    public R<Map<String, Object>> todayStats(Authentication auth) {
        Long p = pid(auth);
        LocalDate d = LocalDate.now();
        LocalDateTime dayStart = d.atStartOfDay();// 今日0点
        LocalDateTime monthStart = d.withDayOfMonth(1).atStartOfDay();// 本月1号
        // 今日已完成订单收益数据List
        List<ProviderEarning> todayList = earningMapper.selectList(
                new LambdaQueryWrapper<ProviderEarning>()
                        .eq(ProviderEarning::getProviderId, p)
                        .ge(ProviderEarning::getCreateTime, dayStart));
        // 统计今日已完成订单收益
        BigDecimal todayEarn = todayList.stream().map(ProviderEarning::getAmount)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Map<String, Object> m = new HashMap<>();
        m.put("todayEarning", todayEarn);// 今日已完成订单收益
        m.put("todayCompletedOrders", todayList.size());// 今日已完成订单数

        return R.ok(m);
    }

    @Data
    public static class GrabBody {
        private Long orderId;
    }

    @Data
    public static class IdBody {
        private Long orderId;
    }

    @Data
    public static class CompleteBody {
        private Long orderId;
        private List<String> proofUrls;
    }

    @Data
    public static class ProgressNoteBody {
        private Long orderId;
        private String note;
    }
}
