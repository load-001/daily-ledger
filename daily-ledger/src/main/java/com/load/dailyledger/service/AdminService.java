package com.load.dailyledger.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.load.dailyledger.domain.AdminAuditLog;
import com.load.dailyledger.domain.Users;
import com.load.dailyledger.mapper.AdminAuditLogMapper;
import com.load.dailyledger.mapper.ExpensesMapper;
import com.load.dailyledger.mapper.UserMapper;
import com.load.dailyledger.vo.AdminOverview;
import com.load.dailyledger.vo.AdminUserView;
import com.load.dailyledger.vo.PageResult;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;

// 管理员业务：平台概览、用户列表、启用/禁用；全部只提供聚合或公共元数据，不暴露别人的流水
@Service
public class AdminService {

    private final UserMapper userMapper;
    private final ExpensesMapper expensesMapper;
    private final AdminAuditLogMapper adminAuditLogMapper;

    public AdminService(UserMapper userMapper, ExpensesMapper expensesMapper,
                        AdminAuditLogMapper adminAuditLogMapper) {
        this.userMapper = userMapper;
        this.expensesMapper = expensesMapper;
        this.adminAuditLogMapper = adminAuditLogMapper;
    }

    public AdminOverview overview() {
        long userCount = orZero(userMapper.selectCount(new LambdaQueryWrapper<>()));
        long enabledUserCount = orZero(userMapper.selectCount(
            new LambdaQueryWrapper<Users>().eq(Users::getEnabled, true)));
        long expenseCount = expensesMapper.countAll();
        BigDecimal totalExpense = expensesMapper.sumAllAmount();
        return new AdminOverview(userCount, enabledUserCount, expenseCount,
            totalExpense == null ? BigDecimal.ZERO : totalExpense);
    }

    public PageResult<AdminUserView> listUsers(String keyword, int page, int size) {
        if (page < 1 || size < 1 || size > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "page 必须 >= 1，size 必须在 1~100");
        }

        String kw = keyword == null ? "" : keyword.trim();
        LambdaQueryWrapper<Users> query = new LambdaQueryWrapper<>();
        if (!kw.isEmpty()) {
            query.and(w -> w.like(Users::getEmail, kw).or().like(Users::getDisplayName, kw));
        }

        long total = orZero(userMapper.selectCount(query));
        query.orderByAsc(Users::getId).last("LIMIT " + size + " OFFSET " + ((long) (page - 1) * size));
        List<AdminUserView> records = userMapper.selectList(query).stream()
            .map(AdminUserView::of)
            .toList();
        return PageResult.of(records, total, page, size);
    }

    // 启用/禁用：校验不能禁自己、不能禁用最后一个启用中的 ADMIN，成功写审计日志
    @Transactional
    public AdminUserView changeStatus(Long adminId, Long targetId, boolean enabled) {
        Users target = userMapper.selectById(targetId);
        if (target == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "用户不存在");
        }

        boolean currentlyEnabled = Boolean.TRUE.equals(target.getEnabled());
        if (!enabled && targetId.equals(adminId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "不能禁用自己");
        }
        if (!enabled && currentlyEnabled && "ADMIN".equals(target.getRole())) {
            long otherAdmins = orZero(userMapper.selectCount(new LambdaQueryWrapper<Users>()
                .eq(Users::getRole, "ADMIN")
                .eq(Users::getEnabled, true)
                .ne(Users::getId, targetId)));
            if (otherAdmins == 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "不能禁用最后一个管理员");
            }
        }

        if (currentlyEnabled != enabled) {
            int updated = userMapper.update(null, new LambdaUpdateWrapper<Users>()
                .eq(Users::getId, targetId)
                .set(Users::getEnabled, enabled));
            if (updated == 0) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "用户不存在");
            }

            AdminAuditLog audit = new AdminAuditLog();
            audit.setAdminUserId(adminId);
            audit.setAction(enabled ? "USER_ENABLE" : "USER_DISABLE");
            audit.setTargetUserId(targetId);
            audit.setDetail("enabled=" + enabled + ", email=" + target.getEmail());
            audit.setCreatedAt(new java.util.Date());
            adminAuditLogMapper.insert(audit);

            target.setEnabled(enabled);
        }
        return AdminUserView.of(target);
    }

    private long orZero(Long value) {
        return value == null ? 0L : value;
    }
}
