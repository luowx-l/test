package com.shiguang.takeout.service;

import com.shiguang.takeout.common.BusinessException;
import com.shiguang.takeout.common.JwtUtil;
import com.shiguang.takeout.common.ResultCode;
import com.shiguang.takeout.dto.AdminLoginDTO;
import com.shiguang.takeout.dto.PasswordDTO;
import com.shiguang.takeout.entity.Employee;
import com.shiguang.takeout.mapper.EmployeeMapper;
import com.shiguang.takeout.vo.AdminLoginVO;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 管理端账号业务：登录、新增账号、改密码
 *
 * 练习 2：登录失败次数限制 —— 同一账号 5 分钟内失败 5 次锁定，成功登录后清零。
 */
@Service
@RequiredArgsConstructor
public class EmployeeService {

    /** 新增账号时的默认密码 */
    private static final String DEFAULT_PASSWORD = "123456";

    /** 窗口内允许的最大失败次数 */
    private static final int MAX_FAIL = 5;

    /** 失败计数窗口：5 分钟（毫秒） */
    private static final long LOCK_WINDOW_MS = 5 * 60 * 1000L;

    private final EmployeeMapper employeeMapper;
    private final BCryptPasswordEncoder passwordEncoder;
    private final JwtUtil jwtUtil;

    /** 账号 -> 连续失败次数 */
    private final Map<String, Integer> failCount = new ConcurrentHashMap<>();
    /** 账号 -> 第一次失败的时间戳（用来判断是否还在 5 分钟窗口内） */
    private final Map<String, Long> firstFailAt = new ConcurrentHashMap<>();

    /**
     * 登录：锁定检查 → 查账号 → 校验密码 → 校验状态 → 签发令牌
     *
     * 注意：账号不存在和密码错误的文案故意写成一样，防止「账号枚举」。
     */
    public AdminLoginVO login(AdminLoginDTO dto) {
        String username = dto.getUsername().trim();

        // ⓪ 锁定检查：窗口内失败次数达到上限，直接拒绝，不再查库
        if (isLocked(username)) {
            throw new BusinessException(ResultCode.LOGIN_FAILED, "账号已锁定，请 5 分钟后再试");
        }

        // ① 查账号。trim() 去掉用户误输入的首尾空格
        Employee employee = employeeMapper.getByUsername(username);
        if (employee == null) {
            recordFail(username);
            throw new BusinessException(ResultCode.LOGIN_FAILED, "账号或密码错误");
        }

        // ② 校验密码：不是解密比对，而是把明文再算一遍哈希，比较结果
        if (!passwordEncoder.matches(dto.getPassword(), employee.getPassword())) {
            recordFail(username);
            throw new BusinessException(ResultCode.LOGIN_FAILED, "账号或密码错误");
        }

        // ③ 校验状态：密码对了，但账号可能已被管理员停用
        if (employee.getStatus() != null && employee.getStatus() == 0) {
            throw new BusinessException(ResultCode.LOGIN_FAILED, "该账号已被禁用，请联系管理员");
        }

        // ④ 登录成功：清零失败记录，签发令牌
        clearFail(username);
        String token = jwtUtil.createAdminToken(employee.getId(), employee.getUsername(), employee.getName());
        return new AdminLoginVO(token, employee.getId(), employee.getUsername(), employee.getName(), employee.getRole());
    }

    /** 是否已被锁定：达到最大失败次数，且仍在 5 分钟窗口内 */
    private boolean isLocked(String username) {
        Integer count = failCount.get(username);
        if (count == null || count < MAX_FAIL) {
            return false;
        }
        Long first = firstFailAt.get(username);
        if (first == null) {
            return false;
        }
        return System.currentTimeMillis() - first < LOCK_WINDOW_MS;
    }

    /** 记录一次登录失败；距上次首次失败已超过 5 分钟，则重新计数 */
    private void recordFail(String username) {
        long now = System.currentTimeMillis();
        Long first = firstFailAt.get(username);
        if (first == null || now - first >= LOCK_WINDOW_MS) {
            firstFailAt.put(username, now);
            failCount.put(username, 1);
        } else {
            failCount.put(username, failCount.getOrDefault(username, 0) + 1);
        }
    }

    /** 登录成功后清空该账号的失败记录 */
    private void clearFail(String username) {
        failCount.remove(username);
        firstFailAt.remove(username);
    }

    /** 查当前登录人。返回前把密码哈希抹掉，避免跟着响应泄露出去 */
    public Employee getById(Long id) {
        Employee e = employeeMapper.getById(id);
        if (e != null) {
            e.setPassword(null);
        }
        return e;
    }

    /**
     * 条件列表查询：name（姓名模糊）、status（状态）都可选。
     * 传了哪个条件就按哪个筛，两个都不传就是全查；返回前统一抹掉密码哈希。
     */
    public List<Employee> list(String name, Integer status) {
        List<Employee> list = employeeMapper.list(name, status);
        list.forEach(e -> e.setPassword(null));
        return list;
    }

    /**
     * 新增账号（管理端的「注册」）
     *
     * 三个关键动作：
     *   1. 查重 —— 应用层先挡一次
     *   2. encode —— 明文转哈希，绝不明文入库
     *   3. 兜底 —— 数据库唯一索引 uk_employee_username 挡住并发插入
     */
    public void save(Employee employee) {
        if (!StringUtils.hasText(employee.getUsername())) {
            throw new BusinessException("请输入登录账号");
        }
        if (!StringUtils.hasText(employee.getName())) {
            throw new BusinessException("请输入姓名");
        }
        if (employeeMapper.countByUsername(employee.getUsername().trim(), null) > 0) {
            throw new BusinessException("账号已存在，请更换");
        }

        // 没填密码就用默认密码
        String raw = StringUtils.hasText(employee.getPassword()) ? employee.getPassword() : DEFAULT_PASSWORD;

        employee.setUsername(employee.getUsername().trim());
        // ★ 核心：明文 → BCrypt 哈希。同一个密码每次 encode 结果都不同（因为盐随机）
        employee.setPassword(passwordEncoder.encode(raw));
        employee.setRole(StringUtils.hasText(employee.getRole()) ? employee.getRole() : "EMPLOYEE");
        employee.setStatus(employee.getStatus() == null ? 1 : employee.getStatus());

        employeeMapper.insert(employee);
    }

    /**
     * 修改密码
     *
     * 必须先验原密码，否则令牌被盗后攻击者可以直接改密占号。
     */
    public void changePassword(Long id, PasswordDTO dto) {
        Employee employee = employeeMapper.getById(id);
        if (employee == null) {
            throw new BusinessException("账号不存在");
        }
        if (!passwordEncoder.matches(dto.getOldPassword(), employee.getPassword())) {
            throw new BusinessException("原密码不正确");
        }
        if (dto.getNewPassword().length() < 6) {
            throw new BusinessException("新密码至少 6 位");
        }

        Employee update = new Employee();
        update.setId(id);
        update.setPassword(passwordEncoder.encode(dto.getNewPassword()));
        employeeMapper.update(update);
    }

    /**
     * 批量停用：把 status 置 0。
     * 两个容易漏的边界：空数组（不挡会拼出 in () 报 500）、
     * 编号全不存在（影响行数为 0，要给出提示而不是假装成功）。
     */
    public int disable(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new BusinessException("请选择要停用的账号");
        }
        int rows = employeeMapper.disableByIds(ids);
        if (rows == 0) {
            throw new BusinessException("编号不存在，或这些账号已经是停用状态");
        }
        return rows;
    }
}
