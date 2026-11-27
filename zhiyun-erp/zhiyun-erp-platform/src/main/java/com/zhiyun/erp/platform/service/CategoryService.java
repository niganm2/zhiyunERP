package com.zhiyun.erp.platform.service;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhiyun.erp.common.api.ResultCode;
import com.zhiyun.erp.common.exception.BusinessException;
import com.zhiyun.erp.platform.dto.CategorySaveDTO;
import com.zhiyun.erp.platform.entity.Material;
import com.zhiyun.erp.platform.entity.MaterialCategory;
import com.zhiyun.erp.platform.mapper.MaterialCategoryMapper;
import com.zhiyun.erp.platform.mapper.MaterialMapper;
import com.zhiyun.erp.platform.vo.CategoryNodeVO;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 物料分类服务：树查询 + 增删改 + 启停。
 * 分类是树形结构，删除前必须保证「无下级分类」且「无物料引用」，否则会留下孤儿数据。
 */
@Service
@RequiredArgsConstructor
@DS("md")
public class CategoryService {

    private final MaterialCategoryMapper categoryMapper;
    private final MaterialMapper materialMapper;

    /**
     * 查询分类树。
     * 一次查全量后在内存组树：分类量级很小（通常几十条），比递归查库或写 XML 更简单。
     * 用 LinkedHashMap 保留按 sort 排序的顺序。
     *
     * @param onlyEnabled true 只返回启用分类（物料下拉场景）；false 返回全部（分类管理页）
     */
    public List<CategoryNodeVO> tree(boolean onlyEnabled) {
        LambdaQueryWrapper<MaterialCategory> wrapper = new LambdaQueryWrapper<MaterialCategory>()
                .orderByAsc(MaterialCategory::getSort)
                .orderByAsc(MaterialCategory::getId);
        if (onlyEnabled) {
            wrapper.eq(MaterialCategory::getStatus, 1);
        }
        List<MaterialCategory> all = categoryMapper.selectList(wrapper);

        Map<Long, CategoryNodeVO> nodeMap = new LinkedHashMap<>();
        for (MaterialCategory category : all) {
            CategoryNodeVO node = new CategoryNodeVO();
            node.setId(category.getId());
            node.setParentId(category.getParentId());
            node.setCategoryCode(category.getCategoryCode());
            node.setCategoryName(category.getCategoryName());
            node.setSort(category.getSort());
            node.setStatus(category.getStatus());
            node.setChildren(new ArrayList<>());
            // 同一 id 重复出现说明数据异常，保留先出现的节点，避免 Collectors 抛异常
            nodeMap.putIfAbsent(category.getId(), node);
        }

        List<CategoryNodeVO> roots = new ArrayList<>();
        for (MaterialCategory category : all) {
            CategoryNodeVO node = nodeMap.get(category.getId());
            Long parentId = category.getParentId();
            CategoryNodeVO parent = (parentId == null || parentId == 0) ? null : nodeMap.get(parentId);
            // 父节点不存在（父分类被删除）按根节点处理，避免整枝丢失；
            // parent == node 是脏数据（父指向自己），也按根处理
            if (parent == null || parent == node) {
                roots.add(node);
            } else {
                parent.getChildren().add(node);
            }
        }
        return roots;
    }

    /**
     * 新增分类。
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(cacheNames = {"categoryTree", "materialPage"}, allEntries = true)
    public Long save(CategorySaveDTO dto) {
        checkCodeUnique(dto.getCategoryCode(), null);
        checkParent(dto.getParentId(), null);

        MaterialCategory category = new MaterialCategory();
        category.setParentId(dto.getParentId() == null ? 0L : dto.getParentId());
        category.setCategoryCode(dto.getCategoryCode().trim());
        category.setCategoryName(dto.getCategoryName().trim());
        category.setSort(dto.getSort() == null ? 0 : dto.getSort());
        category.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
        category.setCreateBy(0L);
        category.setUpdateBy(0L);
        categoryMapper.insert(category);
        return category.getId();
    }

    /**
     * 修改分类：不允许把分类挂到自己或自己的下级，否则会形成环，树查询会丢节点。
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(cacheNames = {"categoryTree", "materialPage"}, allEntries = true)
    public void update(CategorySaveDTO dto) {
        if (dto.getId() == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "修改分类时 id 不能为空");
        }
        if (categoryMapper.selectById(dto.getId()) == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "分类不存在或已删除");
        }
        checkCodeUnique(dto.getCategoryCode(), dto.getId());
        checkParent(dto.getParentId(), dto.getId());

        MaterialCategory category = new MaterialCategory();
        category.setId(dto.getId());
        category.setParentId(dto.getParentId() == null ? 0L : dto.getParentId());
        category.setCategoryCode(dto.getCategoryCode().trim());
        category.setCategoryName(dto.getCategoryName().trim());
        category.setSort(dto.getSort() == null ? 0 : dto.getSort());
        category.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
        category.setUpdateBy(0L);
        categoryMapper.updateById(category);
    }

    /**
     * 删除分类：存在下级或已被物料引用时禁止，只能先清理引用。
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(cacheNames = {"categoryTree", "materialPage"}, allEntries = true)
    public void delete(Long id) {
        if (categoryMapper.selectById(id) == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "分类不存在或已删除");
        }
        long childCount = categoryMapper.selectCount(new LambdaQueryWrapper<MaterialCategory>()
                .eq(MaterialCategory::getParentId, id));
        if (childCount > 0) {
            throw new BusinessException(ResultCode.CONFLICT, "该分类下还有 " + childCount + " 个下级分类，请先删除或调整下级分类");
        }
        long materialCount = materialMapper.selectCount(new LambdaQueryWrapper<Material>()
                .eq(Material::getCategoryId, id));
        if (materialCount > 0) {
            throw new BusinessException(ResultCode.CONFLICT, "已有 " + materialCount + " 个物料使用该分类，不能删除");
        }
        categoryMapper.deleteById(id);
    }

    /**
     * 启用 / 停用分类。
     */
    @CacheEvict(cacheNames = {"categoryTree", "materialPage"}, allEntries = true)
    public void changeStatus(Long id, Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "状态只能是 0（停用）或 1（启用）");
        }
        if (categoryMapper.selectById(id) == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "分类不存在或已删除");
        }
        MaterialCategory update = new MaterialCategory();
        update.setId(id);
        update.setStatus(status);
        update.setUpdateBy(0L);
        categoryMapper.updateById(update);
    }

    /**
     * 编码唯一校验，修改时排除自身。
     */
    private void checkCodeUnique(String categoryCode, Long selfId) {
        LambdaQueryWrapper<MaterialCategory> wrapper = new LambdaQueryWrapper<MaterialCategory>()
                .eq(MaterialCategory::getCategoryCode, categoryCode.trim());
        if (selfId != null) {
            wrapper.ne(MaterialCategory::getId, selfId);
        }
        if (categoryMapper.selectCount(wrapper) > 0) {
            throw new BusinessException(ResultCode.CONFLICT, "分类编码 " + categoryCode + " 已存在");
        }
    }

    /**
     * 校验上级分类：不能是自己，不能是自己的下级（沿 parent 链向上追溯，遇到自己即说明成环）。
     */
    private void checkParent(Long parentId, Long selfId) {
        if (parentId == null || parentId == 0) {
            return;
        }
        if (selfId != null && parentId.equals(selfId)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "上级分类不能是自己");
        }
        if (categoryMapper.selectById(parentId) == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "上级分类不存在或已删除");
        }
        if (selfId == null) {
            return;
        }
        // 从父节点往上走，最多追溯 100 层，防御脏数据造成死循环
        Long cursor = categoryMapper.selectById(parentId).getParentId();
        int guard = 0;
        while (cursor != null && cursor != 0 && guard++ < 100) {
            if (cursor.equals(selfId)) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "不能把分类挂到自己的下级分类下");
            }
            MaterialCategory up = categoryMapper.selectById(cursor);
            if (up == null) {
                break;
            }
            cursor = up.getParentId();
        }
    }
}
