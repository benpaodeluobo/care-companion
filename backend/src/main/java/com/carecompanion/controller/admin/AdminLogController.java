package com.carecompanion.controller.admin;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.carecompanion.common.api.R;
import com.carecompanion.entity.OperationLog;
import com.carecompanion.entity.SysAdmin;
import com.carecompanion.mapper.OperationLogMapper;
import com.carecompanion.mapper.SysAdminMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/admin/log")
@RequiredArgsConstructor
public class AdminLogController {
    private final OperationLogMapper mapper;
    private final SysAdminMapper adminMapper;

    @GetMapping("/page")
    public R<?> page(@RequestParam(required = false) String module,
                     @RequestParam(required = false) String action,
                     @RequestParam(required = false) String adminName,
                     @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime beginTime,
                     @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime endTime,
                     @RequestParam(defaultValue = "1") int page,
                     @RequestParam(defaultValue = "20") int size) {
        LambdaQueryWrapper<OperationLog> q = new LambdaQueryWrapper<OperationLog>().orderByDesc(OperationLog::getCreateTime);
        if (module != null && !module.isEmpty()) q.eq(OperationLog::getModule, module);
        if (action != null && !action.isEmpty()) q.like(OperationLog::getAction, action);
        if (adminName != null && !adminName.isEmpty()) q.like(OperationLog::getAdminName, adminName);
        if (beginTime != null) q.ge(OperationLog::getCreateTime, beginTime);
        if (endTime != null) q.le(OperationLog::getCreateTime, endTime);
        Page<OperationLog> p = mapper.selectPage(new Page<>(page, size), q);
        refreshAdminNames(p.getRecords());
        return R.ok(p);
    }

    @PostMapping
    public R<?> add(Authentication auth, @RequestBody OperationLog log) {
        log.setAdminId((Long) auth.getPrincipal());
        mapper.insert(log);
        return R.ok();
    }

    private void refreshAdminNames(List<OperationLog> rows) {
        if (rows == null || rows.isEmpty()) {
            return;
        }
        List<Long> ids = rows.stream()
                .map(OperationLog::getAdminId)
                .filter(x -> x != null && x > 0)
                .distinct()
                .collect(Collectors.toList());
        if (ids.isEmpty()) {
            return;
        }
        Map<Long, SysAdmin> mp = new HashMap<>();
        for (SysAdmin a : adminMapper.selectBatchIds(ids)) {
            mp.put(a.getId(), a);
        }
        for (OperationLog r : rows) {
            if (r.getAdminId() == null) {
                continue;
            }
            SysAdmin a = mp.get(r.getAdminId());
            if (a == null) {
                continue;
            }
            String nick = a.getNickname() == null ? "" : a.getNickname();
            String user = a.getUsername() == null ? "" : a.getUsername();
            r.setAdminName((nick + "(" + user + ")").trim());
        }
    }
}
