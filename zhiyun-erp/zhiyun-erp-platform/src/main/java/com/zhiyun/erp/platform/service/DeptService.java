package com.zhiyun.erp.platform.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhiyun.erp.common.api.ResultCode;
import com.zhiyun.erp.common.exception.BusinessException;
import com.zhiyun.erp.platform.dto.DeptSaveDTO;
import com.zhiyun.erp.platform.entity.SysDept;
import com.zhiyun.erp.platform.mapper.SysDeptMapper;
import com.zhiyun.erp.platform.mapper.SysUserMapper;
import com.zhiyun.erp.platform.vo.DeptTreeVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 部门服务：树查询、增删改、启停。
 */
@Service
@RequiredArgsConstructor
public class DeptService {

    private final SysDeptMapper deptMapper;
    private final SysUserMapper userMapper;

    /**
     * 查询部门树（含停用）。
     */
    public List<DeptTreeVO> tree() {
        LambdaQueryWrapper<SysDept> wrapper = new LambdaQueryWrapper<SysDept>()
                .orderByAsc(SysDept::getSort)
                .orderByAsc(SysDept::getId);
        return buildTree(deptMapper.selectList(wrapper));
    }

    /**
     * 启用部门下拉树。
     */
    public List<DeptTreeVO> listEnabled() {
        LambdaQueryWrapper<SysDept> wrapper = new LambdaQueryWrapper<SysDept>()
                .eq(SysDept::getStatus, 1)
                .orderByAsc(SysDept::getSort)
                .orderByAsc(SysDept::getId);
        return buildTree(deptMapper.selectList(wrapper));
    }

    /**
     * 新增部门。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long save(DeptSaveDTO dto) {
        checkParent(dto.getParentId(), null);
        checkNameUnique(dto.getParentId(), dto.getDeptName(), null);

        SysDept dept = new SysDept();
        dept.setParentId(dto.getParentId() == null ? 0L : dto.getParentId());
        dept.setDeptName(dto.getDeptName().trim());
        dept.setLeader(dto.getLeader());
        dept.setPhone(dto.getPhone());
        dept.setSort(dto.getSort() == null ? 0 : dto.getSort());
        dept.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
        deptMapper.insert(dept);
        return dept.getId();
    }

    /**
     * 修改部门：不能把 parentId 指向自己。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(DeptSaveDTO dto) {
        if (dto.getId() == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "修改部门时 id 不能为空");
        }
        SysDept existing = deptMapper.selectById(dto.getId());
        if (existing == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "部门不存在或已删除");
        }
        checkParent(dto.getParentId(), dto.getId());
        checkNameUnique(dto.getParentId(), dto.getDeptName(), dto.getId());

        SysDept dept = new SysDept();
        dept.setId(dto.getId());
        dept.setParentId(dto.getParentId() == null ? 0L : dto.getParentId());
        dept.setDeptName(dto.getDeptName().trim());
        dept.setLeader(dto.getLeader());
        dept.setPhone(dto.getPhone());
        dept.setSort(dto.getSort());
        dept.setStatus(dto.getStatus());
        deptMapper.updateById(dept);
    }

    /**
     * 启用 / 停用部门。
     */
    public void changeStatus(Long id, Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "状态只能是 0（停用）或 1（启用）");
        }
        if (deptMapper.selectById(id) == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "部门不存在或已删除");
        }
        SysDept update = new SysDept();
        update.setId(id);
        update.setStatus(status);
        deptMapper.updateById(update);
    }

    /**
     * 删除部门：逻辑删除。有下级部门或用户引用时禁止。
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        if (deptMapper.selectById(id) == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "部门不存在或已删除");
        }
        long childCount = deptMapper.selectCount(new LambdaQueryWrapper<SysDept>()
                .eq(SysDept::getParentId, id));
        if (childCount > 0) {
            throw new BusinessException(ResultCode.CONFLICT, "该部门下还有 " + childCount + " 个下级部门，请先调整");
        }
        long userCount = userMapper.selectCount(new LambdaQueryWrapper<com.zhiyun.erp.platform.entity.SysUser>()
                .eq(com.zhiyun.erp.platform.entity.SysUser::getDeptId, id));
        if (userCount > 0) {
            throw new BusinessException(ResultCode.CONFLICT, "已有 " + userCount + " 个用户属于该部门，不能删除");
        }
        deptMapper.deleteById(id);
    }

    // ==================== 私有方法 ====================

    private List<DeptTreeVO> buildTree(List<SysDept> all) {
        Map<Long, DeptTreeVO> nodeMap = new LinkedHashMap<>();
        for (SysDept dept : all) {
            DeptTreeVO node = new DeptTreeVO();
            node.setId(dept.getId());
            node.setParentId(dept.getParentId());
            node.setDeptName(dept.getDeptName());
            node.setLeader(dept.getLeader());
            node.setPhone(dept.getPhone());
            node.setSort(dept.getSort());
            node.setStatus(dept.getStatus());
            node.setCreateTime(dept.getCreateTime());
            node.setUpdateTime(dept.getUpdateTime());
            node.setChildren(new ArrayList<>());
            nodeMap.putIfAbsent(dept.getId(), node);
        }

        List<DeptTreeVO> roots = new ArrayList<>();
        for (SysDept dept : all) {
            DeptTreeVO node = nodeMap.get(dept.getId());
            Long parentId = dept.getParentId();
            DeptTreeVO parent = (parentId == null || parentId == 0) ? null : nodeMap.get(parentId);
            if (parent == null || parent == node) {
                roots.add(node);
            } else {
                parent.getChildren().add(node);
            }
        }
        return roots;
    }

    private void checkParent(Long parentId, Long selfId) {
        if (parentId == null || parentId == 0) {
            return;
        }
        if (selfId != null && parentId.equals(selfId)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "上级部门不能是自己");
        }
        if (deptMapper.selectById(parentId) == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "上级部门不存在或已删除");
        }
    }

    private void checkNameUnique(Long parentId, String deptName, Long selfId) {
        LambdaQueryWrapper<SysDept> wrapper = new LambdaQueryWrapper<SysDept>()
                .eq(SysDept::getParentId, parentId == null ? 0L : parentId)
                .eq(SysDept::getDeptName, deptName.trim());
        if (selfId != null) {
            wrapper.ne(SysDept::getId, selfId);
        }
        if (deptMapper.selectCount(wrapper) > 0) {
            throw new BusinessException(ResultCode.CONFLICT, "同层级下部门名称 " + deptName + " 已存在");
        }
    }
}
