package com.carecompanion.controller.client;

import com.carecompanion.common.api.R;
import com.carecompanion.common.constants.OrderStatus;
import com.carecompanion.entity.BizOrder;
import com.carecompanion.entity.BizProvider;
import com.carecompanion.entity.BizReview;
import com.carecompanion.entity.ServiceType;
import com.carecompanion.mapper.BizProviderMapper;
import com.carecompanion.mapper.ServiceTypeMapper;
import com.carecompanion.service.OrderService;
import com.carecompanion.service.ReviewDisplayService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import javax.validation.constraints.NotNull;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/client/order")
@RequiredArgsConstructor
public class ClientOrderController {

    private final OrderService orderService;
    private final ServiceTypeMapper serviceTypeMapper;
    private final BizProviderMapper providerMapper;
    private final ReviewDisplayService reviewDisplayService;

    private Long uid(Authentication a) {
        return (Long) a.getPrincipal();
    }

    /**
     * 创建订单
     *
     * @param auth
     * @param b
     * @return
     */
    @PostMapping("/create")
    public R<BizOrder> create(Authentication auth, @RequestBody CreateBody b) {
        BizOrder o = orderService.createOrder(uid(auth), b.getServiceTypeId(),
                b.getServiceTime(), b.getDurationMinutes() == null ? 120 : b.getDurationMinutes(),
                b.getHospitalName(), b.getServiceCity(), b.getServiceAddressDetail(),
                b.getContactPhone(), b.getRemark(), b.getUserCouponId(), b.getAddonItemIds());
        return R.ok(o);
    }

    @GetMapping("/page")
    public R<?> page(Authentication auth,
                     @RequestParam(required = false) Integer status,
                     @RequestParam(defaultValue = "1") int page,
                     @RequestParam(defaultValue = "10") int size) {
        return R.ok(orderService.pageUser(uid(auth), status, page, size));
    }

    /**
     * 用户端「我的」订单统计
     */
    @GetMapping("/stats")
    public R<Map<String, Object>> stats(Authentication auth) {
        return R.ok(orderService.mineOrderStats(uid(auth)));
    }

    /**
     * 加载订单详情
     *
     * @param auth
     * @param id
     * @return
     */
    @GetMapping("/{id}")
    public R<Map<String, Object>> detail(Authentication auth, @PathVariable Long id) {
        //1、加载订单详情
        BizOrder o = orderService.getById(id);
        if (o == null || !o.getUserId().equals(uid(auth)))
            return R.fail("订单不存在");

        Map<String, Object> m = new HashMap<>();
        m.put("order", o);
        m.put("statusLabel", OrderStatus.labelOf(o.getStatus()));// 订单状态标签
        //2、加载服务类型
        ServiceType st = serviceTypeMapper.selectById(o.getServiceTypeId());// 服务
        m.put("serviceType", st);
        if (o.getProviderId() != null) {
            BizProvider p = providerMapper.selectById(o.getProviderId());
            if (p != null) {
                p.setPassword(null);
                p.setIdCard(null);
            }
            m.put("provider", p);// 服务者
        }
        //3、加载评论
        BizReview review = orderService.findReviewByOrderId(id);
        if (review != null) {
            reviewDisplayService.enrich(Collections.singletonList(review));
        }
        m.put("review", review);
        m.put("reviewed", review != null);
        //4、加载服务证明URL列表
        m.put("serviceProofUrls", OrderService.parseStoredProofUrls(o.getServiceProofUrls()));
        return R.ok(m);
    }

    /**
     * 取消订单接口
     *
     * @param auth
     * @param b
     * @return
     */
    @PostMapping("/cancel")
    public R<?> cancel(Authentication auth, @RequestBody CancelBody b) {
        orderService.cancelOrderUser(b.getOrderId(), uid(auth), b.getReason() == null ? "用户取消" : b.getReason());
        return R.ok();
    }

    /**
     * 订单评价
     * @param auth
     * @param b
     * @return
     */
    @PostMapping("/review")
    public R<?> review(Authentication auth, @RequestBody ReviewBody b) {
        orderService.submitReview(uid(auth), b.getOrderId(), b.getScore(), b.getContent());
        return R.ok();
    }

    /**
     * 创建订单请求体
     *
     * @author
     * @date
     */
    @Data
    public static class CreateBody {
        @NotNull
        private Long serviceTypeId;// 服务类型ID
        @NotNull
        private LocalDateTime serviceTime;// 服务时间
        private Integer durationMinutes;// 服务时长（分钟）
        private String hospitalName;// 医院名称
        private String serviceCity;// 服务城市
        private String serviceAddressDetail;// 地址
        @NotNull
        private String contactPhone;// 联系电话
        private String remark;// 备注
        private Long userCouponId;// 优惠券ID
        private List<Long> addonItemIds;// 附加服务ID列表
    }

    @Data
    public static class CancelBody {
        @NotNull
        private Long orderId;
        private String reason;
    }

    @Data
    public static class ReviewBody {
        @NotNull
        private Long orderId;
        private int score;
        private String content;
    }
}
