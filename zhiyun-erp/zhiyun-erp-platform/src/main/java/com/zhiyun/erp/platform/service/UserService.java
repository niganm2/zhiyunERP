package com.zhiyun.erp.platform.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhiyun.erp.common.api.PageResult;
import com.zhiyun.erp.common.api.ResultCode;
import com.zhiyun.erp.common.exception.BusinessException;
import com.zhiyun.erp.platform.dto.UserQuery;
import com.zhiyun.erp.platform.dto.UserSaveDTO;
import com.zhiyun.erp.platform.entity.SysDept;
import com.zhiyun.erp.platform.entity.SysRole;
import com.zhiyun.erp.platform.entity.SysUser;
import com.zhiyun.erp.platform.entity.SysUserRole;
import com.zhiyun.erp.platform.mapper.SysDeptMapper;
import com.zhiyun.erp.platform.mapper.SysRoleMapper;
import com.zhiyun.erp.platform.mapper.SysUserMapper;
import com.zhiyun.erp.platform.mapper.SysUserRoleMapper;
import com.zhiyun.erp.platform.vo.UserDetailVO;
import com.zhiyun.erp.platform.vo.UserVO;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 用户服务：用户档案维护、角色分配、状态变更、密码重置。
 * erp_sys 为 master 默认库，不加 @DS。
 */
@Service
@RequiredArgsConstructor
public class UserService {

    private final SysUserMapper userMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SysRoleMapper roleMapper;
    private final SysDeptMapper deptMapper;

    /** BCrypt 密码编码器（Spring Security 提供，线程安全） */
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    // ======================= 查询 =======================

    /**
     * 分页查询用户列表。
     * keyword 同时模糊匹配 username / nickname；deptId、status 精确匹配；结果按 id 倒序。
     * 角色 / 部门名称均走批量查询，避免 N+1。
     */
    public PageResult<UserVO> page(UserQuery query) {
        LambdaQueryWrapper<SysUser> wrapper = new LambdaQueryWrapper<>();

        // keyword 同时匹配登录名和昵称，用 and(...) 包起来防止 OR 与后续 AND 优先级串掉
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = escapeLike(query.getKeyword().trim());
            wrapper.and(w -> w.like(SysUser::getUsername, keyword)
                    .or()
                    .like(SysUser::getNickname, keyword));
        }
        wrapper.eq(query.getDeptId() != null, SysUser::getDeptId, query.getDeptId())
                .eq(query.getStatus() != null, SysUser::getStatus, query.getStatus())
                .orderByDesc(SysUser::getId);

        IPage<SysUser> page = userMapper.selectPage(
                new Page<>(query.getPageNo(), query.getPageSize()), wrapper);
        List<SysUser> users = page.getRecords();

        // ---- 批量查 roleId -> List<roleName> ----
        Map<Long, List<String>> userId2RoleNames = buildUserRoleNameMap(users);

        // ---- 批量查 deptId -> deptName ----
        Map<Long, String> deptMap = buildDeptMap(users);

        List<UserVO> records = users.stream()
                .map(u -> toVO(u, userId2RoleNames.get(u.getId()), deptMap.get(u.getDeptId())))
                .toList();

        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), records);
    }

    /**
     * 用户详情：基础信息 + roleIds + roleNames。
     */
    public UserDetailVO detail(Long id) {
        SysUser user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "用户不存在或已删除");
        }

        // 查所有角色关联
        List<SysUserRole> urs = userRoleMapper.selectList(new LambdaQueryWrapper<SysUserRole>()
                .eq(SysUserRole::getUserId, id));

        List<Long> roleIds = urs.stream().map(SysUserRole::getRoleId).toList();
        List<String> roleNames;
        if (roleIds.isEmpty()) {
            roleNames = Collections.emptyList();
        } else {
            // 角色存在性 / 启用状态校验
            List<SysRole> roles = roleMapper.selectBatchIds(roleIds);
            Map<Long, String> id2Name = roles.stream()
                    .filter(r -> Integer.valueOf(1).equals(r.getStatus()))
                    .collect(Collectors.toMap(SysRole::getId, SysRole::getRoleName));
            roleNames = roleIds.stream()
                    .map(id2Name::get)
                    .filter(Objects::nonNull)
                    .toList();
        }

        SysDept dept = user.getDeptId() != null ? deptMapper.selectById(user.getDeptId()) : null;

        UserDetailVO vo = new UserDetailVO();
        copyBaseFields(user, vo);
        vo.setDeptName(dept != null ? dept.getDeptName() : null);
        vo.setRoleIds(roleIds);
        vo.setRoleNames(roleNames);
        return vo;
    }

    // ======================= 写操作 =======================

    /**
     * 新增用户。username 全局唯一；密码 BCrypt 加密；角色一次性写入关联表。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long save(UserSaveDTO dto) {
        // 新增必须有 username（修改时不传则保留原值，不在此校验）
        if (!StringUtils.hasText(dto.getUsername())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "新增用户时登录名不能为空");
        }
        // 登录名唯一校验
        ensureUsernameUnique(dto.getUsername().trim(), null);

        // 密码非空校验（新增必须有密码）
        if (!StringUtils.hasText(dto.getPassword())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "新增用户时密码不能为空");
        }

        SysUser user = new SysUser();
        user.setUsername(dto.getUsername().trim());
        user.setPassword(passwordEncoder.encode(dto.getPassword()));
        user.setNickname(dto.getNickname());
        user.setDeptId(dto.getDeptId());
        user.setEmail(dto.getEmail());
        user.setPhone(dto.getPhone());
        user.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
        user.setRemark(dto.getRemark());
        user.setCreateBy(0L);
        user.setUpdateBy(0L);
        userMapper.insert(user);

        // 分配角色
        assignRoles(user.getId(), dto.getRoleIds());

        return user.getId();
    }

    /**
     * 修改用户。username 不允许改（账号影响持久 session）；密码只有传了才更。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(UserSaveDTO dto) {
        if (dto.getId() == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "修改用户时 id 不能为空");
        }
        SysUser existing = userMapper.selectById(dto.getId());
        if (existing == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "用户不存在或已删除");
        }

        SysUser patch = new SysUser();
        patch.setId(dto.getId());
        patch.setNickname(dto.getNickname());
        patch.setDeptId(dto.getDeptId());
        patch.setEmail(dto.getEmail());
        patch.setPhone(dto.getPhone());
        patch.setStatus(dto.getStatus() == null ? existing.getStatus() : dto.getStatus());
        patch.setRemark(dto.getRemark());
        patch.setUpdateBy(0L);

        // 只有 dto 显式传了新密码才更新
        if (StringUtils.hasText(dto.getPassword())) {
            patch.setPassword(passwordEncoder.encode(dto.getPassword()));
        }
        userMapper.updateById(patch);

        // 先删后插角色关联
        userRoleMapper.delete(new LambdaQueryWrapper<SysUserRole>()
                .eq(SysUserRole::getUserId, dto.getId()));
        assignRoles(dto.getId(), dto.getRoleIds());
    }

    /**
     * 启用 / 停用用户。status 只能是 1 或 0。
     */
    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(Long id, Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "状态只能为 0（停用）或 1（启用）");
        }
        if (userMapper.selectById(id) == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "用户不存在或已删除");
        }
        SysUser patch = new SysUser();
        patch.setId(id);
        patch.setStatus(status);
        patch.setUpdateBy(0L);
        userMapper.updateById(patch);
    }

    /**
     * 重置用户密码（BCrypt 加密）。newPassword 必须非空。
     */
    @Transactional(rollbackFor = Exception.class)
    public void resetPassword(Long id, String newPassword) {
        if (!StringUtils.hasText(newPassword)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "新密码不能为空");
        }
        if (userMapper.selectById(id) == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "用户不存在或已删除");
        }
        SysUser patch = new SysUser();
        patch.setId(id);
        patch.setPassword(passwordEncoder.encode(newPassword));
        patch.setUpdateBy(0L);
        userMapper.updateById(patch);
    }

    /**
     * 变更角色：先按 userId 删干净，再批量插入新的 roleIds。
     * 所有 role 必须存在且 status=1。
     */
    @Transactional(rollbackFor = Exception.class)
    public void changeRoles(Long id, List<Long> roleIds) {
        if (userMapper.selectById(id) == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "用户不存在或已删除");
        }
        userRoleMapper.delete(new LambdaQueryWrapper<SysUserRole>()
                .eq(SysUserRole::getUserId, id));
        assignRoles(id, roleIds);
    }

    /**
     * 逻辑删除用户 + 清理 user_role 关联（SysUserRole 没有 @TableLogic，需物理删）。
     * admin 账号禁止删除。
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        SysUser user = userMapper.selectById(id);
        if (user == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "用户不存在或已删除");
        }
        if ("admin".equals(user.getUsername())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "管理员账号禁止删除");
        }

        // 先删关联表（无 @TableLogic，物理删）
        userRoleMapper.delete(new LambdaQueryWrapper<SysUserRole>()
                .eq(SysUserRole::getUserId, id));

        // 再逻辑删除用户主表
        userMapper.deleteById(id);
    }

    // ======================= 私有工具 =======================

    /**
     * 为指定用户批量分配角色。roleIds 可以为 null / 空。
     * 所有 role 必须存在且 status=1，否则抛 BAD_REQUEST。
     */
    private void assignRoles(Long userId, List<Long> roleIds) {
        if (roleIds == null || roleIds.isEmpty()) {
            return;
        }
        Set<Long> idSet = roleIds.stream().filter(Objects::nonNull).collect(Collectors.toSet());
        if (idSet.isEmpty()) {
            return;
        }
        // 查角色
        List<SysRole> roles = roleMapper.selectBatchIds(idSet);
        Map<Long, SysRole> existMap = roles.stream()
                .filter(r -> Integer.valueOf(1).equals(r.getStatus()))
                .collect(Collectors.toMap(SysRole::getId, r -> r));

        // 只要有一个 id 不在 existMap，就报错
        for (Long rid : idSet) {
            if (!existMap.containsKey(rid)) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "角色不存在或已停用");
            }
        }

        // 批量 insert
        for (Long rid : idSet) {
            SysUserRole ur = new SysUserRole();
            ur.setUserId(userId);
            ur.setRoleId(rid);
            userRoleMapper.insert(ur);
        }
    }

    /**
     * 校验 username 全表唯一（绕过逻辑删除，数据库层面 uk_username 是物理唯一）。
     */
    private void ensureUsernameUnique(String username, Long excludeId) {
        // QueryWrapper 走原生 SQL，不会注入 deleted=0 过滤，能看到已逻辑删除的历史账号
        com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<SysUser> qw =
                new com.baomidou.mybatisplus.core.conditions.query.QueryWrapper<SysUser>().eq("username", username);
        if (excludeId != null) qw.ne("id", excludeId);
        Long count = userMapper.selectCount(qw);
        if (count != null && count > 0) {
            throw new BusinessException(ResultCode.CONFLICT, "登录名 " + username + " 已存在");
        }
    }

    /**
     * 从当前页用户列表批量构建 userId -> roleNames Map，避免 N+1。
     * 关联表查 userId/roleId，角色实体再批量查一次并过滤 status=1。
     */
    private Map<Long, List<String>> buildUserRoleNameMap(List<SysUser> users) {
        Set<Long> userIds = users.stream().map(SysUser::getId).collect(Collectors.toSet());
        if (userIds.isEmpty()) {
            return Collections.emptyMap();
        }
        // 1) 先把所有 user_role 拉出
        List<SysUserRole> urs = userRoleMapper.selectList(new LambdaQueryWrapper<SysUserRole>()
                .in(SysUserRole::getUserId, userIds));

        // 2) 收集所有 roleId，批量查 SysRole
        Set<Long> roleIds = urs.stream().map(SysUserRole::getRoleId).collect(Collectors.toSet());
        Map<Long, String> roleId2Name = roleIds.isEmpty()
                ? Collections.emptyMap()
                : roleMapper.selectBatchIds(roleIds).stream()
                        .filter(r -> Integer.valueOf(1).equals(r.getStatus()))
                        .collect(Collectors.toMap(SysRole::getId, SysRole::getRoleName));

        // 3) 按 userId 分组，映射成 roleName，跳过空值（= 角色停用 / 不存在）
        return urs.stream()
                .collect(Collectors.groupingBy(
                        SysUserRole::getUserId,
                        Collectors.mapping(
                                ur -> roleId2Name.get(ur.getRoleId()),
                                Collectors.filtering(Objects::nonNull, Collectors.toList())
                        )
                ));
    }

    /**
     * 从当前页用户列表批量构建 deptId -> deptName Map。
     */
    private Map<Long, String> buildDeptMap(List<SysUser> users) {
        Set<Long> deptIds = users.stream()
                .map(SysUser::getDeptId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (deptIds.isEmpty()) {
            return Collections.emptyMap();
        }
        return deptMapper.selectBatchIds(deptIds).stream()
                .collect(Collectors.toMap(SysDept::getId, SysDept::getDeptName));
    }

    /**
     * 实体 → 列表 VO（不带 roleIds，带 roleNames + deptName）。
     */
    private UserVO toVO(SysUser user, List<String> roleNames, String deptName) {
        UserVO vo = new UserVO();
        copyBaseFields(user, vo);
        vo.setDeptName(deptName);
        vo.setRoleNames(roleNames != null ? roleNames : Collections.emptyList());
        return vo;
    }

    /**
     * 把 SysUser 的基础字段拷贝到 UserVO（UserDetailVO 继承自 UserVO，也能复用）。
     */
    private void copyBaseFields(SysUser user, UserVO vo) {
        vo.setId(user.getId());
        vo.setUsername(user.getUsername());
        vo.setNickname(user.getNickname());
        vo.setDeptId(user.getDeptId());
        vo.setEmail(user.getEmail());
        vo.setPhone(user.getPhone());
        vo.setStatus(user.getStatus());
        vo.setRemark(user.getRemark());
        vo.setCreateTime(user.getCreateTime());
        vo.setUpdateTime(user.getUpdateTime());
    }

    /**
     * LIKE 通配符转义：把用户输入中的 % _ \ 转成字面量。
     */
    private static String escapeLike(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return keyword;
        }
        return keyword.replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
    }
}
