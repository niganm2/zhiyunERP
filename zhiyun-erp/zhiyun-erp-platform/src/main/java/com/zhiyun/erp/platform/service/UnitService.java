package com.zhiyun.erp.platform.service;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhiyun.erp.common.api.PageResult;
import com.zhiyun.erp.common.api.ResultCode;
import com.zhiyun.erp.common.exception.BusinessException;
import com.zhiyun.erp.platform.dto.UnitQuery;
import com.zhiyun.erp.platform.dto.UnitSaveDTO;
import com.zhiyun.erp.platform.entity.Material;
import com.zhiyun.erp.platform.entity.Unit;
import com.zhiyun.erp.platform.mapper.MaterialMapper;
import com.zhiyun.erp.platform.mapper.UnitMapper;
import com.zhiyun.erp.platform.vo.UnitVO;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * 计量单位服务：下拉列表 + 分页 + 增删改。
 * 单位被物料引用时不允许删除，避免物料失去计量单位。
 */
@Service
@RequiredArgsConstructor
@DS("md")
public class UnitService {

    private final UnitMapper unitMapper;
    private final MaterialMapper materialMapper;

    /**
     * 查询全部启用单位，按编码排序保证下拉顺序稳定。
     * 停用单位不返回：新单据不允许选用已停用的单位。
     */
    @Cacheable(cacheNames = "unitOptions", key = "'all'")
    public List<UnitVO> listEnabled() {
        return new ArrayList<>(unitMapper.selectList(new LambdaQueryWrapper<Unit>()
                        .eq(Unit::getStatus, 1)
                        .orderByAsc(Unit::getUnitCode))
                .stream()
                .map(this::toVO)
                .toList());
    }

    /**
     * 单位分页查询。
     */
    public PageResult<UnitVO> page(UnitQuery query) {
        LambdaQueryWrapper<Unit> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = escapeLike(query.getKeyword().trim());
            // 用 and 包住 OR，避免与后面的 status 条件优先级混乱
            wrapper.and(w -> w.like(Unit::getUnitCode, keyword).or().like(Unit::getUnitName, keyword));
        }
        if (query.getStatus() != null) {
            wrapper.eq(Unit::getStatus, query.getStatus());
        }
        wrapper.orderByAsc(Unit::getUnitCode);

        Page<Unit> page = new Page<>(query.getPageNo(), query.getPageSize());
        IPage<Unit> result = unitMapper.selectPage(page, wrapper);
        List<UnitVO> vos = result.getRecords().stream().map(this::toVO).toList();
        return PageResult.of(result.getTotal(), result.getCurrent(), result.getSize(), vos);
    }

    /**
     * 新增单位。
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(cacheNames = "unitOptions", allEntries = true)
    public Long save(UnitSaveDTO dto) {
        checkCodeUnique(dto.getUnitCode(), null);

        Unit unit = new Unit();
        unit.setUnitCode(dto.getUnitCode().trim());
        unit.setUnitName(dto.getUnitName().trim());
        unit.setQtyScale(dto.getQtyScale());
        unit.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
        unit.setCreateBy(0L);
        unit.setUpdateBy(0L);
        unitMapper.insert(unit);
        return unit.getId();
    }

    /**
     * 修改单位。
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(cacheNames = "unitOptions", allEntries = true)
    public void update(UnitSaveDTO dto) {
        if (dto.getId() == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "修改单位时 id 不能为空");
        }
        if (unitMapper.selectById(dto.getId()) == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "单位不存在或已删除");
        }
        checkCodeUnique(dto.getUnitCode(), dto.getId());

        Unit unit = new Unit();
        unit.setId(dto.getId());
        unit.setUnitCode(dto.getUnitCode().trim());
        unit.setUnitName(dto.getUnitName().trim());
        unit.setQtyScale(dto.getQtyScale());
        unit.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
        unit.setUpdateBy(0L);
        unitMapper.updateById(unit);
    }

    /**
     * 删除单位：已被物料引用时禁止删除。
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(cacheNames = "unitOptions", allEntries = true)
    public void delete(Long id) {
        if (unitMapper.selectById(id) == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "单位不存在或已删除");
        }
        long materialCount = materialMapper.selectCount(new LambdaQueryWrapper<Material>()
                .eq(Material::getUnitId, id));
        if (materialCount > 0) {
            throw new BusinessException(ResultCode.CONFLICT, "已有 " + materialCount + " 个物料使用该单位，不能删除");
        }
        unitMapper.deleteById(id);
    }

    /**
     * 启用 / 停用单位。
     */
    @CacheEvict(cacheNames = "unitOptions", allEntries = true)
    public void changeStatus(Long id, Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "状态只能是 0（停用）或 1（启用）");
        }
        if (unitMapper.selectById(id) == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "单位不存在或已删除");
        }
        Unit update = new Unit();
        update.setId(id);
        update.setStatus(status);
        update.setUpdateBy(0L);
        unitMapper.updateById(update);
    }

    /**
     * 编码唯一校验，修改时排除自身。
     */
    private void checkCodeUnique(String unitCode, Long selfId) {
        LambdaQueryWrapper<Unit> wrapper = new LambdaQueryWrapper<Unit>().eq(Unit::getUnitCode, unitCode.trim());
        if (selfId != null) {
            wrapper.ne(Unit::getId, selfId);
        }
        if (unitMapper.selectCount(wrapper) > 0) {
            throw new BusinessException(ResultCode.CONFLICT, "单位编码 " + unitCode + " 已存在");
        }
    }

    /**
     * 只输出前端需要的字段，不暴露 deleted / createBy 等内部字段。
     */
    private UnitVO toVO(Unit unit) {
        UnitVO vo = new UnitVO();
        vo.setId(unit.getId());
        vo.setUnitCode(unit.getUnitCode());
        vo.setUnitName(unit.getUnitName());
        vo.setQtyScale(unit.getQtyScale());
        vo.setStatus(unit.getStatus());
        return vo;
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
