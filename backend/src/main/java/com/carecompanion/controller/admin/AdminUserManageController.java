package com.carecompanion.controller.admin;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.carecompanion.common.api.R;
import com.carecompanion.entity.BizUser;
import com.carecompanion.mapper.BizUserMapper;
import com.carecompanion.service.FileUploadService;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 用户管理
 */
@RestController
@RequestMapping("/admin/user")
@RequiredArgsConstructor
public class AdminUserManageController {
    private final BizUserMapper mapper;
    private final PasswordEncoder encoder;
    private final FileUploadService fileUploadService;

    /**
     *  上传头像
     * @param file
     * @return
     * @throws IOException
     */
    @PostMapping("/upload-avatar")
    public R<String> uploadAvatar(@RequestParam("file") MultipartFile file) throws IOException {
        return R.ok(fileUploadService.store(file, "user-avatar"));
    }

    @GetMapping("/page")
    public R<?> page(@RequestParam(required = false) String phone,
                     @RequestParam(required = false) Integer status,
                     @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime registerBegin,
                     @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime registerEnd,
                     @RequestParam(defaultValue = "1") int page,
                     @RequestParam(defaultValue = "11") int size) {
        LambdaQueryWrapper<BizUser> q = userQuery(phone, status, registerBegin, registerEnd);
        Page<BizUser> p = mapper.selectPage(new Page<>(page, size), q);
        p.getRecords().forEach(u -> u.setPassword(null));
        return R.ok(p);
    }

    @GetMapping(value = "/export", produces = "text/csv;charset=UTF-8")
    public void exportCsv(@RequestParam(required = false) String phone,
                          @RequestParam(required = false) Integer status,
                          @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime registerBegin,
                          @RequestParam(required = false) @DateTimeFormat(pattern = "yyyy-MM-dd HH:mm:ss") LocalDateTime registerEnd,
//                          @RequestParam(defaultValue = "8000") int limit,
                          HttpServletResponse response) throws IOException {
//        int lim = Math.min(Math.max(limit, 1), 20000);
        LambdaQueryWrapper<BizUser> q = userQuery(phone, status, registerBegin, registerEnd);
//        q.last("LIMIT " + lim);
        List<BizUser> list = mapper.selectList(q);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType("text/csv;charset=UTF-8");
        response.setHeader(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"users-export.csv\"");

        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        PrintWriter w = response.getWriter();
        w.write('\uFEFF');
        w.println("ID,手机号,邮箱,昵称,状态,头像,注册时间");
        for (BizUser u : list) {
            w.print(u.getId());
            w.print(',');
            w.print(csv(u.getPhone()));
            w.print(',');
            w.print(csv(u.getEmail()));
            w.print(',');
            w.print(csv(u.getNickname()));
            w.print(',');
            w.print(u.getStatus() != null && u.getStatus() == 1 ? "正常" : "禁用");
            w.print(',');
            w.print(csv(u.getAvatar()));
            w.print(',');
            w.println(u.getCreateTime() == null ? "" : csv(u.getCreateTime().format(fmt)));
        }
        w.flush();
    }

    @GetMapping("/detail/{id}")
    public R<BizUser> one(@PathVariable Long id) {
        BizUser u = mapper.selectById(id);
        if (u != null) u.setPassword(null);
        return R.ok(u);
    }

    @PostMapping
    public R<?> save(@RequestBody BizUser u) {
        if (u.getId() == null) {
            if (u.getEmail() == null || u.getEmail().isBlank()) {
                return R.fail("邮箱不能为空");
            }
            if (mapper.selectCount(new LambdaQueryWrapper<BizUser>().eq(BizUser::getEmail, u.getEmail().trim())) > 0) {
                return R.fail("邮箱已存在");
            }
            u.setEmail(u.getEmail().trim());
            u.setPassword(encoder.encode(u.getPassword() != null ? u.getPassword() : "123456"));
            if (u.getAvatar() != null) {
                u.setAvatar(u.getAvatar().trim());
            }
            mapper.insert(u);
        } else {
            BizUser old = mapper.selectById(u.getId());
            if (u.getPassword() != null && !u.getPassword().isEmpty()) {
                old.setPassword(encoder.encode(u.getPassword()));
            }
            old.setNickname(u.getNickname());
            old.setStatus(u.getStatus());
            if (u.getAvatar() != null) {
                old.setAvatar(u.getAvatar().trim());
            }
            if (u.getEmail() != null && !u.getEmail().isBlank()) {
                String ne = u.getEmail().trim();
                Long cnt = mapper.selectCount(new LambdaQueryWrapper<BizUser>().eq(BizUser::getEmail, ne).ne(BizUser::getId, old.getId()));
                if (cnt != null && cnt > 0) {
                    return R.fail("邮箱已被其他账号使用");
                }
                old.setEmail(ne);
            }
            mapper.updateById(old);
        }
        return R.ok();
    }

    /**
     * 删除用户
     * @param id
     * @return
     */
    @DeleteMapping("/{id}")
    public R<?> del(@PathVariable Long id) {
        mapper.deleteById(id);
        return R.ok();
    }

    private static LambdaQueryWrapper<BizUser> userQuery(String phone, Integer status,
                                                         LocalDateTime registerBegin, LocalDateTime registerEnd) {
        LambdaQueryWrapper<BizUser> q = new LambdaQueryWrapper<BizUser>().orderByDesc(BizUser::getCreateTime);
        if (phone != null && !phone.isEmpty()) {
            q.like(BizUser::getPhone, phone);
        }
        if (status != null) {
            q.eq(BizUser::getStatus, status);
        }
        if (registerBegin != null) {
            q.ge(BizUser::getCreateTime, registerBegin);
        }
        if (registerEnd != null) {
            q.le(BizUser::getCreateTime, registerEnd);
        }
        return q;
    }

    private static String csv(String s) {
        if (s == null || s.isEmpty()) {
            return s == null ? "" : s;
        }
        boolean need = s.indexOf(',') >= 0 || s.indexOf('"') >= 0 || s.indexOf('\n') >= 0 || s.indexOf('\r') >= 0;
        String t = s.replace("\"", "\"\"");
        return need ? "\"" + t + "\"" : t;
    }
}
