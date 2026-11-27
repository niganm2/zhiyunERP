package com.zhiyun.erp.platform.service;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhiyun.erp.common.api.PageResult;
import com.zhiyun.erp.common.api.ResultCode;
import com.zhiyun.erp.common.exception.BusinessException;
import com.zhiyun.erp.platform.dto.MaterialQuery;
import com.zhiyun.erp.platform.dto.MaterialSaveDTO;
import com.zhiyun.erp.platform.entity.BomLine;
import com.zhiyun.erp.platform.entity.Material;
import com.zhiyun.erp.platform.entity.MaterialCategory;
import com.zhiyun.erp.platform.entity.Unit;
import com.zhiyun.erp.platform.mapper.BomLineMapper;
import com.zhiyun.erp.platform.mapper.MaterialCategoryMapper;
import com.zhiyun.erp.platform.mapper.MaterialMapper;
import com.zhiyun.erp.platform.mapper.UnitMapper;
import com.zhiyun.erp.platform.vo.CategoryNodeVO;
import com.zhiyun.erp.platform.vo.MaterialOptionVO;
import com.zhiyun.erp.platform.vo.MaterialVO;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 物料档案服务。
 * 类级 @DS("md")：本类所有查询/写入都走 erp_md 数据源（物料、分类、单位、BOM 均在该库）。
 */
@Service
@RequiredArgsConstructor
@DS("md")
public class MaterialService {

    private final MaterialMapper materialMapper;
    private final MaterialCategoryMapper categoryMapper;
    private final UnitMapper unitMapper;
    private final BomLineMapper bomLineMapper;

    /**
     * 分页查询物料。
     * keyword 同时匹配编码与名称；其余条件按需精确匹配；结果按编码升序。
     * <p>
     * 物料属于低频变更的主数据，分页结果按查询条件缓存，任何写操作都会清空该缓存。
     */
    @Cacheable(cacheNames = "materialPage",
            key = "#p0.keyword + ':' + #p0.categoryId + ':' + #p0.materialType + ':'"
                    + " + #p0.status + ':' + #p0.pageNo + ':' + #p0.pageSize")
    public PageResult<MaterialVO> page(MaterialQuery query) {
        LambdaQueryWrapper<Material> wrapper = new LambdaQueryWrapper<>();

        // 关键字条件必须用 and(...) 包起来：
        // 如果直接写 like(code).or().like(name).eq(categoryId)，
        // SQL 会变成 code like ? or name like ? and category_id = ?，
        // 而 AND 优先级高于 OR，分类条件只会作用于 name 分支，
        // 导致「按编码搜到但分类不符」的数据被错误带出。
        // 包一层后生成 (code like ? or name like ?) AND category_id = ?，语义正确。
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = escapeLike(query.getKeyword().trim());
            wrapper.and(w -> w.like(Material::getMaterialCode, keyword)
                    .or()
                    .like(Material::getMaterialName, keyword));
        }

        // 条件为 null 时不拼进 SQL，即「不筛选」；orderByAsc 保证分页结果稳定，
        // 否则 MySQL 的物理顺序可能变化，导致翻页出现重复或遗漏记录。
        wrapper.eq(query.getCategoryId() != null, Material::getCategoryId, query.getCategoryId())
                .eq(query.getMaterialType() != null, Material::getMaterialType, query.getMaterialType())
                .eq(query.getStatus() != null, Material::getStatus, query.getStatus())
                .orderByAsc(Material::getMaterialCode);

        // 分页插件会在这里自动追加 LIMIT 并执行 COUNT；
        // 返回值中的 total/current/size 是插件回填的真实值，不是入参。
        IPage<Material> page = materialMapper.selectPage(
                new Page<>(query.getPageNo(), query.getPageSize()), wrapper);

        // 分类名、单位名只针对当前页的 id 批量查一次，
        // 避免 N+1（每行都查一次字典）和全表扫描（分类/单位量小但没必要每次全取）。
        Map<Long, String> categoryNames = categoryNameMap(page.getRecords());
        Map<Long, String> unitNames = unitNameMap(page.getRecords());
        // 转成 ArrayList：缓存反序列化要求可实例化的集合类型，
        // Stream.toList() 得到的是不可变实现，Jackson 无法还原。
        List<MaterialVO> records = new ArrayList<>(page.getRecords().stream()
                .map(material -> toVO(material, categoryNames, unitNames))
                .toList());

        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), records);
    }

    /**
     * 查询物料详情。逻辑删除的记录由 @TableLogic 自动过滤，查不到即视为不存在。
     */
    @Cacheable(cacheNames = "materialDetail", key = "#p0")
    public MaterialVO getDetail(Long id) {
        // selectById 的 SQL 会自动带 AND deleted = 0（@TableLogic 生效），
        // 所以已删除的物料在这里一定查不到，统一按「不存在」处理。
        Material material = materialMapper.selectById(id);
        if (material == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "物料不存在或已删除");
        }
        List<Material> single = List.of(material);
        return toVO(material, categoryNameMap(single), unitNameMap(single));
    }

    /**
     * 下拉选项：只返回启用状态的物料，供 BOM 选料、单据选料使用。
     * 该接口被库存 / 交易 / 生产服务通过 Feign 高频调用，缓存收益最大。
     */
    @Cacheable(cacheNames = "materialOptions", key = "'all'")
    public List<MaterialOptionVO> listOptions() {
        // 刻意不过滤 deleted：@TableLogic 已让 selectList 自动排除已删除行，
        // 只额外限制 status=1，目的是停用物料不允许被新单据选用。
        List<Material> materials = materialMapper.selectList(
                new LambdaQueryWrapper<Material>()
                        .eq(Material::getStatus, 1)
                        .orderByAsc(Material::getMaterialCode));

        Map<Long, String> unitNames = unitNameMap(materials);
        return new ArrayList<>(materials.stream().map(material -> {
            MaterialOptionVO vo = new MaterialOptionVO();
            vo.setId(material.getId());
            vo.setMaterialCode(material.getMaterialCode());
            vo.setMaterialName(material.getMaterialName());
            vo.setSpec(material.getSpec());
            vo.setUnitName(unitNames.get(material.getUnitId()));
            return vo;
        }).toList());
    }

    /**
     * 分类树：取启用状态的分类，按 parentId 递归组装。
     * parentId 指向不存在的节点（如分类被停用）时，该节点按根节点处理，避免整枝丢失。
     */
    @Cacheable(cacheNames = "categoryTree", key = "'all'")
    public List<CategoryNodeVO> categoryTree() {
        // orderByAsc(sort)：数据库按排序号返回，配合 LinkedHashMap 让同级节点保持该顺序。
        List<MaterialCategory> categories = categoryMapper.selectList(
                new LambdaQueryWrapper<MaterialCategory>()
                        .eq(MaterialCategory::getStatus, 1)
                        .orderByAsc(MaterialCategory::getSort));

        // 第一遍：把所有分类转成节点并放入 map，key 为 id，便于第二遍 O(1) 找到父节点。
        // 用 LinkedHashMap 而非 HashMap，是为了保留上面 sort 排序后的插入顺序。
        Map<Long, CategoryNodeVO> nodeMap = new LinkedHashMap<>();
        for (MaterialCategory category : categories) {
            CategoryNodeVO node = new CategoryNodeVO();
            node.setId(category.getId());
            node.setParentId(category.getParentId());
            node.setCategoryCode(category.getCategoryCode());
            node.setCategoryName(category.getCategoryName());
            node.setSort(category.getSort());
            nodeMap.put(node.getId(), node);
        }

        // 第二遍：父节点存在则挂到父节点的 children，不存在则视为根节点。
        // parent == node 的额外判断是防御脏数据（父 id 指向自己），否则会形成自引用且整枝不可见。
        List<CategoryNodeVO> roots = new ArrayList<>();
        for (CategoryNodeVO node : nodeMap.values()) {
            CategoryNodeVO parent = nodeMap.get(node.getParentId());
            if (parent == null || parent == node) {
                roots.add(node);
            } else {
                parent.getChildren().add(node);
            }
        }
        return roots;
    }

    /**
     * 新增物料，返回雪花 ID。
     * avg_cost 不接收，由库存核算回写；初始 version=0 供后续乐观锁使用。
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(cacheNames = {"materialPage", "materialDetail", "materialOptions", "categoryTree"},
            allEntries = true)
    public Long save(MaterialSaveDTO dto) {
        checkCodeUnique(dto.getMaterialCode(), null);
        checkCategoryEnabled(dto.getCategoryId());
        checkUnitEnabled(dto.getUnitId());

        Material material = new Material();
        material.setMaterialCode(dto.getMaterialCode().trim());
        material.setMaterialName(dto.getMaterialName().trim());
        material.setCategoryId(dto.getCategoryId());
        material.setUnitId(dto.getUnitId());
        material.setMaterialType(dto.getMaterialType());
        // 数据库这几列都是 NOT NULL：入参为 null 时补默认值，避免「清空即保留旧值」的歧义
        material.setSpec(dto.getSpec() == null ? "" : dto.getSpec().trim());
        material.setSafetyStock(dto.getSafetyStock() == null ? BigDecimal.ZERO : dto.getSafetyStock());
        material.setStandardCost(dto.getStandardCost() == null ? BigDecimal.ZERO : dto.getStandardCost());
        material.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
        material.setVersion(0);
        material.setRemark(dto.getRemark() == null ? "" : dto.getRemark().trim());
        material.setCreateBy(0L);
        material.setUpdateBy(0L);
        materialMapper.insert(material);
        return material.getId();
    }

    /**
     * 修改物料。
     * version 必传：MyBatis-Plus 乐观锁会把 version 拼进 WHERE，版本不一致时更新 0 行，
     * 说明已被他人改过，直接抛冲突让前端刷新，避免覆盖别人的修改。
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(cacheNames = {"materialPage", "materialDetail", "materialOptions", "categoryTree"},
            allEntries = true)
    public void update(MaterialSaveDTO dto) {
        if (dto.getId() == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "修改物料时 id 不能为空");
        }
        if (dto.getVersion() == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "修改物料时 version 不能为空");
        }
        if (materialMapper.selectById(dto.getId()) == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "物料不存在或已删除");
        }
        checkCodeUnique(dto.getMaterialCode(), dto.getId());
        checkCategoryEnabled(dto.getCategoryId());
        checkUnitEnabled(dto.getUnitId());

        // 不设置 avgCost：该字段只由库存核算回写，普通档案修改不能覆盖
        Material material = new Material();
        material.setId(dto.getId());
        material.setVersion(dto.getVersion());
        material.setMaterialCode(dto.getMaterialCode().trim());
        material.setMaterialName(dto.getMaterialName().trim());
        material.setCategoryId(dto.getCategoryId());
        material.setUnitId(dto.getUnitId());
        material.setMaterialType(dto.getMaterialType());
        material.setSpec(dto.getSpec() == null ? "" : dto.getSpec().trim());
        material.setSafetyStock(dto.getSafetyStock() == null ? BigDecimal.ZERO : dto.getSafetyStock());
        material.setStandardCost(dto.getStandardCost() == null ? BigDecimal.ZERO : dto.getStandardCost());
        material.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
        material.setRemark(dto.getRemark() == null ? "" : dto.getRemark().trim());
        material.setUpdateBy(0L);

        if (materialMapper.updateById(material) == 0) {
            throw new BusinessException(ResultCode.CONFLICT, "物料已被他人修改，请刷新后重试");
        }
    }

    /**
     * 启用 / 停用物料。停用物料不会出现在下拉选项中，但不能影响已有单据的历史数据。
     */
    @CacheEvict(cacheNames = {"materialPage", "materialDetail", "materialOptions", "categoryTree"},
            allEntries = true)
    public void changeStatus(Long id, Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "状态只能是 0（停用）或 1（启用）");
        }
        if (materialMapper.selectById(id) == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "物料不存在或已删除");
        }
        Material update = new Material();
        update.setId(id);
        update.setStatus(status);
        update.setUpdateBy(0L);
        materialMapper.updateById(update);
    }

    /**
     * 删除物料（逻辑删除）。
     * 表上 material_code 是唯一键，逻辑删除的行仍然占用编码，
     * 因此先把编码改写成 {code}_del_{时间戳} 释放唯一性，再交给 @TableLogic 标记删除。
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(cacheNames = {"materialPage", "materialDetail", "materialOptions", "categoryTree"},
            allEntries = true)
    public void delete(Long id) {
        Material material = materialMapper.selectById(id);
        if (material == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "物料不存在或已删除");
        }

        // 检查是否有 BOM 子件引用该物料
        Long lineCount = bomLineMapper.selectCount(
                new LambdaQueryWrapper<BomLine>().eq(BomLine::getMaterialId, id));
        if (lineCount != null && lineCount > 0) {
            throw new BusinessException(ResultCode.CONFLICT,
                    "该物料被 " + lineCount + " 条 BOM 明细引用，无法删除");
        }

        String suffix = "_del_" + System.currentTimeMillis();
        String code = material.getMaterialCode();
        // material_code 只有 64 位：超长时截断原编码，保留后缀（后缀是释放唯一键的关键）
        int maxBaseLength = 64 - suffix.length();
        if (code.length() > maxBaseLength) {
            code = code.substring(0, maxBaseLength);
        }

        Material rename = new Material();
        rename.setId(id);
        rename.setMaterialCode(code + suffix);
        rename.setUpdateBy(0L);
        materialMapper.updateById(rename);
        materialMapper.deleteById(id);
    }

    /**
     * 物料编码唯一校验，修改时排除自身。
     */
    private void checkCodeUnique(String materialCode, Long selfId) {
        LambdaQueryWrapper<Material> wrapper = new LambdaQueryWrapper<Material>()
                .eq(Material::getMaterialCode, materialCode.trim());
        if (selfId != null) {
            wrapper.ne(Material::getId, selfId);
        }
        if (materialMapper.selectCount(wrapper) > 0) {
            throw new BusinessException(ResultCode.CONFLICT, "物料编码 " + materialCode + " 已存在");
        }
    }

    /**
     * 校验物料分类存在且处于启用状态，停用的分类不允许被新物料或修改引用。
     */
    private void checkCategoryEnabled(Long categoryId) {
        MaterialCategory category = categoryMapper.selectById(categoryId);
        if (category == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "物料分类不存在或已删除");
        }
        if (!Integer.valueOf(1).equals(category.getStatus())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "物料分类已停用，请选择启用中的分类");
        }
    }

    /**
     * 校验计量单位存在且处于启用状态。
     */
    private void checkUnitEnabled(Long unitId) {
        Unit unit = unitMapper.selectById(unitId);
        if (unit == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "计量单位不存在或已删除");
        }
        if (!Integer.valueOf(1).equals(unit.getStatus())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "计量单位已停用，请选择启用中的单位");
        }
    }

    /**
     * 批量取分类名称，只查当前页涉及的 id。
     */
    private Map<Long, String> categoryNameMap(List<Material> materials) {
        Set<Long> ids = materials.stream()
                .map(Material::getCategoryId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        // 空集合提前返回：不同版本的 selectBatchIds 对空集合行为不一致（有的返回空、有的直接报错），
        // 提前挡掉可以避免无谓的 SQL 和潜在异常。
        if (ids.isEmpty()) {
            return Collections.emptyMap();
        }
        // toMap 的第三个参数是重复键的合并策略：正常 id 不会重复，
        // 但显式给 (a, b) -> a 可防止脏数据导致 IllegalStateException。
        return categoryMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(
                        MaterialCategory::getId,
                        MaterialCategory::getCategoryName,
                        (a, b) -> a));
    }

    /**
     * 批量取单位名称。
     */
    private Map<Long, String> unitNameMap(List<Material> materials) {
        Set<Long> ids = materials.stream()
                .map(Material::getUnitId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (ids.isEmpty()) {
            return Collections.emptyMap();
        }
        return unitMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(Unit::getId, Unit::getUnitName, (a, b) -> a));
    }

    /**
     * 实体转展示对象，补充分类名称与单位名称。
     * 注意不搬运 deleted / createBy / updateBy，这些属于内部字段，前端不需要。
     */
    private MaterialVO toVO(Material material, Map<Long, String> categoryNames, Map<Long, String> unitNames) {
        MaterialVO vo = new MaterialVO();
        vo.setId(material.getId());
        vo.setMaterialCode(material.getMaterialCode());
        vo.setMaterialName(material.getMaterialName());
        vo.setCategoryId(material.getCategoryId());
        // 分类被停用或数据异常时这里拿到 null，前端显示为空白，不阻断列表展示
        vo.setCategoryName(categoryNames.get(material.getCategoryId()));
        vo.setUnitId(material.getUnitId());
        vo.setUnitName(unitNames.get(material.getUnitId()));
        vo.setMaterialType(material.getMaterialType());
        vo.setSpec(material.getSpec());
        vo.setSafetyStock(material.getSafetyStock());
        vo.setAvgCost(material.getAvgCost());
        vo.setStandardCost(material.getStandardCost());
        vo.setStatus(material.getStatus());
        // version 必须回传：前端修改时要原样带回来做乐观锁比对
        vo.setVersion(material.getVersion());
        vo.setRemark(material.getRemark());
        vo.setCreateTime(material.getCreateTime());
        vo.setUpdateTime(material.getUpdateTime());
        return vo;
    }

    /**
     * LIKE 通配符转义：把用户输入中的 % _ \ 转成字面量，
     * 防止 keyword="%" 匹配全部记录或 "_" 被当作通配符。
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
