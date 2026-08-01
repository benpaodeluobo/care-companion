package com.carecompanion.controller.client;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.carecompanion.common.api.R;
import com.carecompanion.common.exception.BusinessException;
import com.carecompanion.entity.BizOrder;
import com.carecompanion.entity.RefundRecord;
import com.carecompanion.mapper.BizOrderMapper;
import com.carecompanion.mapper.RefundRecordMapper;
import com.carecompanion.service.ClientRefundApplicationService;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/client/refund")
@RequiredArgsConstructor
public class ClientRefundController {

    private final RefundRecordMapper refundMapper;
    private final BizOrderMapper orderMapper;
    private final ClientRefundApplicationService refundApplicationService;

    private Long uid(Authentication a) {
        return (Long) a.getPrincipal();
    }

    /**
     * 申请退款
     *
     * @param auth
     * @param b
     * @return
     */
    @PostMapping("/apply")
    public R<?> apply(Authentication auth, @RequestBody ApplyBody b) {
        try {
            refundApplicationService.apply(uid(auth), b.getOrderId(), b.getReason());
            return R.ok();
        } catch (BusinessException e) {
            return R.fail(e.getMessage());
        }
    }

    @GetMapping("/list")
    public R<List<RefundRecord>> list(Authentication auth) {
        List<Long> ids = orderMapper.selectList(new LambdaQueryWrapper<BizOrder>().eq(BizOrder::getUserId, uid(auth)))
                .stream().map(BizOrder::getId).collect(Collectors.toList());
        if (ids.isEmpty()) return R.ok(Collections.emptyList());
        List<RefundRecord> list = refundMapper.selectList(new LambdaQueryWrapper<RefundRecord>()
                .in(RefundRecord::getOrderId, ids).orderByDesc(RefundRecord::getCreateTime));
        for (RefundRecord r : list) {
            if (r.getOrderId() == null) {
                continue;
            }
            BizOrder o = orderMapper.selectById(r.getOrderId());
            if (o != null) {
                r.setOrderNo(o.getOrderNo());
            }
        }
        return R.ok(list);
    }

    @Data
    public static class ApplyBody {
        private Long orderId;
        private String reason;
    }
}
