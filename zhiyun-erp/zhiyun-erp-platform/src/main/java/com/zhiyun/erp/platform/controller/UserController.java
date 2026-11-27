package com.zhiyun.erp.platform.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import com.zhiyun.erp.common.api.PageResult;
import com.zhiyun.erp.common.api.Result;
import com.zhiyun.erp.platform.dto.UserQuery;
import com.zhiyun.erp.platform.dto.UserSaveDTO;
import com.zhiyun.erp.platform.service.UserService;
import com.zhiyun.erp.platform.vo.UserDetailVO;
import com.zhiyun.erp.platform.vo.UserVO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 用户接口：用户档案维护、状态变更、密码重置、角色分配。
 */
@RestController
@RequestMapping("/api/platform/user")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    /**
     * 分页查询用户列表。
     */
    @SaCheckPermission("system:user:list")
    @GetMapping("/page")
    public Result<PageResult<UserVO>> page(@Valid UserQuery query) {
        return Result.ok(userService.page(query));
    }

    /**
     * 用户详情。
     */
    @GetMapping("/{id}")
    public Result<UserDetailVO> detail(@PathVariable("id") Long id) {
        return Result.ok(userService.detail(id));
    }

    /**
     * 新增用户。
     */
    @SaCheckPermission("system:user:add")
    @PostMapping
    public Result<Long> create(@Valid @RequestBody UserSaveDTO dto) {
        return Result.ok(userService.save(dto));
    }

    /**
     * 修改用户信息。
     */
    @SaCheckPermission("system:user:edit")
    @PutMapping
    public Result<Void> update(@Valid @RequestBody UserSaveDTO dto) {
        userService.update(dto);
        return Result.ok();
    }

    /**
     * 启用 / 停用用户。
     */
    @SaCheckPermission("system:user:edit")
    @PutMapping("/{id}/status")
    public Result<Void> changeStatus(@PathVariable("id") Long id,
                                     @RequestParam("status") Integer status) {
        userService.changeStatus(id, status);
        return Result.ok();
    }

    /**
     * 重置用户密码。
     */
    @SaCheckPermission("system:user:edit")
    @PutMapping("/{id}/password")
    public Result<Void> resetPassword(@PathVariable("id") Long id,
                                      @RequestBody Map<String, String> body) {
        String newPassword = body.get("password");
        userService.resetPassword(id, newPassword);
        return Result.ok();
    }

    /**
     * 分配用户角色。
     */
    @SaCheckPermission("system:user:edit")
    @PutMapping("/{id}/roles")
    public Result<Void> changeRoles(@PathVariable("id") Long id,
                                    @RequestBody List<Long> roleIds) {
        userService.changeRoles(id, roleIds);
        return Result.ok();
    }

    /**
     * 删除用户。
     */
    @SaCheckPermission("system:user:delete")
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable("id") Long id) {
        userService.delete(id);
        return Result.ok();
    }
}
