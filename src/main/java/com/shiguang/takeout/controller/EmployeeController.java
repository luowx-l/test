package com.shiguang.takeout.controller;

import com.shiguang.takeout.common.Result;
import com.shiguang.takeout.entity.Employee;
import com.shiguang.takeout.service.EmployeeService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 管理端账号创建接口
 *
 * 这就是管理端的「注册」入口：由已登录的管理员在后台新增一个员工账号。
 * 和用户端的自助注册不同 —— 管理端不允许自己注册自己，
 * 只能由已有管理员开通，这是权限上的基本要求。
 *
 * 这个接口需要令牌（不在 excludePathPatterns 里），
 * 所以它也顺带演示了「带令牌才能调用受保护接口」。
 */
@RestController
@RequestMapping("/admin")
@RequiredArgsConstructor
public class EmployeeController {

    private final EmployeeService employeeService;

    /**
     * 新增员工账号
     *
     * 请求体示例：
     * {
     *   "username": "wangwu",
     *   "password": "123456",
     *   "name": "王五",
     *   "phone": "13800000002",
     *   "role": "EMPLOYEE"
     * }
     */
    @PostMapping("/employee")
    public Result<Void> save(@RequestBody Employee employee) {
        employeeService.save(employee);
        return Result.success("账号创建成功", null);
    }

    /**
     * 员工条件列表查询。
     *
     * name、status 都用 @RequestParam(required = false)：
     *   不传就是 null，Service / XML 里的 <if> 自动跳过该条件，实现「传了就筛，不传全查」。
     *
     * 示例：
     *   GET /admin/employees                       全查
     *   GET /admin/employees?name=店长             按姓名模糊筛
     *   GET /admin/employees?status=0              按状态筛
     *   GET /admin/employees?name=管理员&status=1   两个条件同时生效
     */
    @GetMapping("/employees")
    public Result<List<Employee>> list(
            @RequestParam(required = false) String name,
            @RequestParam(required = false) Integer status) {
        return Result.success(employeeService.list(name, status));
    }

    /**
     * 按编号查账号。
     * id 不存在时 data 返回 null，而不是抛异常：调用方拿 null 就代表「没有这个人」，
     * 少一个 HTTP 状态码分支，接口语义也更稳。
     */
    @GetMapping("/employee/{id}")
    public Result<Employee> getById(@PathVariable Long id) {
        return Result.success(employeeService.getById(id));
    }

    /**
     * 批量停用。请求体是 id 数组，例如 [3,4]。
     * 空数组要在 Service 里挡掉，否则 XML 的 foreach 会拼出 in () —— SQL 语法错误变成 500。
     */
    @PutMapping("/employees/disable")
    public Result<Void> disable(@RequestBody List<Long> ids) {
        int rows = employeeService.disable(ids);
        return Result.success("已停用 " + rows + " 个账号", null);
    }
}
