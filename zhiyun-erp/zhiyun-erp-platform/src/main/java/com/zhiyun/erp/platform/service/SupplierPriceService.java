package com.zhiyun.erp.platform.service;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhiyun.erp.api.dto.SupplierPriceDefaultDTO;
import com.zhiyun.erp.common.api.PageResult;
import com.zhiyun.erp.common.api.ResultCode;
import com.zhiyun.erp.common.exception.BusinessException;
import com.zhiyun.erp.platform.dto.SupplierPriceQuery;
import com.zhiyun.erp.platform.dto.SupplierPriceSaveDTO;
import com.zhiyun.erp.platform.entity.Material;
import com.zhiyun.erp.platform.entity.Supplier;
import com.zhiyun.erp.platform.entity.SupplierPrice;
import com.zhiyun.erp.platform.entity.Unit;
import com.zhiyun.erp.platform.mapper.MaterialMapper;
import com.zhiyun.erp.platform.mapper.SupplierMapper;
import com.zhiyun.erp.platform.mapper.SupplierPriceMapper;
import com.zhiyun.erp.platform.mapper.UnitMapper;
import com.zhiyun.erp.platform.vo.SupplierPriceVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 供应商价格服务。
 * 一方面为 MRP 提供「物料 → 默认供应商 + 建议单价 + 税率」；
 * 另一方面提供供应商价格档案的分页、新增、修改、启停与删除。
 */
@Service
@RequiredArgsConstructor
@DS("md")
public class SupplierPriceService {

    private final SupplierPriceMapper supplierPriceMapper;
    private final SupplierMapper supplierMapper;
    private final MaterialMapper materialMapper;
    private final UnitMapper unitMapper;

    /**
     * 分页查询供应商价格。
     * 关键字只针对物料编码 / 名称，先查出匹配的物料 ID 再作为 in 条件，
     * 避免在价格表上做 JOIN 或全表扫描。
     */
    public PageResult<SupplierPriceVO> page(SupplierPriceQuery query) {
        LambdaQueryWrapper<SupplierPrice> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(query.getSupplierId() != null, SupplierPrice::getSupplierId, query.getSupplierId())
                .eq(query.getStatus() != null, SupplierPrice::getStatus, query.getStatus());

        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = escapeLike(query.getKeyword().trim());
            List<Long> materialIds = materialMapper.selectList(new LambdaQueryWrapper<Material>()
                            .select(Material::getId)
                            .and(w -> w.like(Material::getMaterialCode, keyword)
                                    .or()
                                    .like(Material::getMaterialName, keyword)))
                    .stream()
                    .map(Material::getId)
                    .toList();
            // 没有匹配物料时直接返回空页，省掉一次无意义的 COUNT
            if (materialIds.isEmpty()) {
                return PageResult.of(0, query.getPageNo(), query.getPageSize(), List.of());
            }
            wrapper.in(SupplierPrice::getMaterialId, materialIds);
        }

        // 生效日期倒序：最近生效的价格排在最前，便于人工核对
        wrapper.orderByDesc(SupplierPrice::getEffectiveDate)
                .orderByDesc(SupplierPrice::getId);

        IPage<SupplierPrice> page = supplierPriceMapper.selectPage(
                new Page<>(query.getPageNo(), query.getPageSize()), wrapper);
        List<SupplierPrice> records = page.getRecords();
        if (records.isEmpty()) {
            return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), List.of());
        }

        // 供应商、物料、单位都按当前页涉及的 ID 批量查询，避免 N+1
        Map<Long, Supplier> supplierMap = supplierMap(records);
        Map<Long, Material> materialMap = materialMap(records);
        Map<Long, String> unitNames = unitNameMap(materialMap.values());

        List<SupplierPriceVO> list = records.stream()
                .map(price -> toVO(price,
                        supplierMap.get(price.getSupplierId()),
                        materialMap.get(price.getMaterialId()),
                        unitNames))
                .toList();
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), list);
    }

    /**
     * 新增供应商价格。新增时状态不传默认启用。
     */
    @Transactional(rollbackFor = Exception.class)
    public Long save(SupplierPriceSaveDTO dto) {
        checkSupplierAndMaterial(dto.getSupplierId(), dto.getMaterialId());
        checkDateRange(dto);
        ensureUnique(dto.getSupplierId(), dto.getMaterialId(), dto.getEffectiveDate(), null);

        SupplierPrice price = new SupplierPrice();
        copyEditableFields(dto, price);
        price.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
        price.setCreateBy(0L);
        price.setUpdateBy(0L);

        supplierPriceMapper.insert(price);
        return price.getId();
    }

    /**
     * 修改供应商价格。状态不传时保留库中原值。
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(SupplierPriceSaveDTO dto) {
        if (dto.getId() == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "修改供应商价格时 id 不能为空");
        }
        SupplierPrice existing = supplierPriceMapper.selectById(dto.getId());
        if (existing == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "供应商价格不存在或已删除");
        }

        checkSupplierAndMaterial(dto.getSupplierId(), dto.getMaterialId());
        checkDateRange(dto);
        ensureUnique(dto.getSupplierId(), dto.getMaterialId(), dto.getEffectiveDate(), dto.getId());

        SupplierPrice patch = new SupplierPrice();
        patch.setId(dto.getId());
        copyEditableFields(dto, patch);
        patch.setStatus(dto.getStatus() == null ? existing.getStatus() : dto.getStatus());
        patch.setUpdateBy(0L);
        supplierPriceMapper.updateById(patch);
    }

    /**
     * 启用 / 停用。停用后该价格不再被 MRP 选为默认供应商价格。
     */
    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(Long id, Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "状态只能为 0（停用）或 1（启用）");
        }
        if (supplierPriceMapper.selectById(id) == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "供应商价格不存在或已删除");
        }

        SupplierPrice patch = new SupplierPrice();
        patch.setId(id);
        patch.setStatus(status);
        patch.setUpdateBy(0L);
        supplierPriceMapper.updateById(patch);
    }

    /**
     * 删除供应商价格（物理删除，原因见 Mapper 注释）。
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        if (supplierPriceMapper.selectById(id) == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "供应商价格不存在或已删除");
        }
        supplierPriceMapper.deletePhysically(id);
    }

    /**
     * 精确匹配某供应商对某物料在指定日期的有效价格：启用、已生效且未失效、生效日期最新的一条。
     * 查不到返回 null，由前端决定是否提示人工填价。
     */
    public SupplierPriceVO match(Long supplierId, Long materialId, LocalDate date) {
        LocalDate queryDate = date == null ? LocalDate.now() : date;
        List<SupplierPrice> prices = supplierPriceMapper.selectList(new LambdaQueryWrapper<SupplierPrice>()
                .eq(SupplierPrice::getSupplierId, supplierId)
                .eq(SupplierPrice::getMaterialId, materialId)
                .eq(SupplierPrice::getStatus, 1)
                .le(SupplierPrice::getEffectiveDate, queryDate)
                .and(w -> w.isNull(SupplierPrice::getExpireDate)
                        .or()
                        .ge(SupplierPrice::getExpireDate, queryDate))
                .orderByDesc(SupplierPrice::getEffectiveDate)
                .orderByDesc(SupplierPrice::getId)
                .last("LIMIT 1"));
        if (prices.isEmpty()) {
            return null;
        }
        SupplierPrice price = prices.get(0);
        List<SupplierPrice> single = List.of(price);
        Map<Long, Supplier> supplierMap = supplierMap(single);
        Map<Long, Material> materialMap = materialMap(single);
        Map<Long, String> unitNames = unitNameMap(materialMap.values());
        return toVO(price, supplierMap.get(price.getSupplierId()), materialMap.get(price.getMaterialId()), unitNames);
    }

    /**
     * 查询每个物料在指定日期的最新有效供应商价格；停用供应商的价格会被过滤。
     */
    public List<SupplierPriceDefaultDTO> listMrpDefaults(LocalDate date) {
        LocalDate queryDate = date == null ? LocalDate.now() : date;
        List<SupplierPrice> prices = supplierPriceMapper.selectList(new LambdaQueryWrapper<SupplierPrice>()
                .eq(SupplierPrice::getStatus, 1)
                .le(SupplierPrice::getEffectiveDate, queryDate)
                .and(wrapper -> wrapper.isNull(SupplierPrice::getExpireDate)
                        .or()
                        .ge(SupplierPrice::getExpireDate, queryDate))
                .orderByDesc(SupplierPrice::getEffectiveDate)
                .orderByDesc(SupplierPrice::getId));
        if (prices.isEmpty()) {
            return List.of();
        }

        // 同一物料可能有多家供应商，取生效日期最新的一条作为默认供应商
        Map<Long, SupplierPrice> latestPriceMap = new LinkedHashMap<>();
        prices.forEach(price -> latestPriceMap.putIfAbsent(price.getMaterialId(), price));

        Map<Long, Supplier> supplierMap = supplierMapper.selectBatchIds(latestPriceMap.values().stream()
                        .map(SupplierPrice::getSupplierId)
                        .distinct()
                        .toList())
                .stream()
                .filter(supplier -> Integer.valueOf(1).equals(supplier.getStatus()))
                .collect(Collectors.toMap(Supplier::getId, Function.identity()));

        return latestPriceMap.values().stream()
                .filter(price -> supplierMap.containsKey(price.getSupplierId()))
                .map(price -> toDTO(price, supplierMap.get(price.getSupplierId())))
                .toList();
    }

    /**
     * 校验供应商与物料存在且处于启用状态，停用的主数据不允许被新价格引用。
     */
    private void checkSupplierAndMaterial(Long supplierId, Long materialId) {
        Supplier supplier = supplierMapper.selectById(supplierId);
        if (supplier == null || !Integer.valueOf(1).equals(supplier.getStatus())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "供应商不存在或已停用");
        }
        Material material = materialMapper.selectById(materialId);
        if (material == null || !Integer.valueOf(1).equals(material.getStatus())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "物料不存在或已停用");
        }
    }

    /**
     * 校验日期区间：失效日期为空表示长期有效，非空时不得早于生效日期。
     */
    private void checkDateRange(SupplierPriceSaveDTO dto) {
        if (dto.getExpireDate() != null && dto.getExpireDate().isBefore(dto.getEffectiveDate())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "失效日期不能早于生效日期");
        }
    }

    /**
     * 校验同一供应商 + 物料 + 生效日期不重复。excludeId 非空时排除自身（修改场景）。
     * 数据库唯一键是最终保障，这里提前校验是为了给出可读的错误提示。
     */
    private void ensureUnique(Long supplierId, Long materialId, LocalDate effectiveDate, Long excludeId) {
        Long count = supplierPriceMapper.selectCount(new LambdaQueryWrapper<SupplierPrice>()
                .eq(SupplierPrice::getSupplierId, supplierId)
                .eq(SupplierPrice::getMaterialId, materialId)
                .eq(SupplierPrice::getEffectiveDate, effectiveDate)
                .ne(excludeId != null, SupplierPrice::getId, excludeId));
        if (count != null && count > 0) {
            throw new BusinessException(ResultCode.CONFLICT,
                    "该供应商 + 物料在生效日期 " + effectiveDate + " 已有价格记录");
        }
    }

    /**
     * 复制前端可编辑字段；deleted、createBy、createTime 不在此处赋值。
     */
    private void copyEditableFields(SupplierPriceSaveDTO dto, SupplierPrice price) {
        price.setSupplierId(dto.getSupplierId());
        price.setMaterialId(dto.getMaterialId());
        price.setPrice(dto.getPrice());
        price.setTaxRate(dto.getTaxRate());
        price.setEffectiveDate(dto.getEffectiveDate());
        price.setExpireDate(dto.getExpireDate());
    }

    /**
     * 批量取供应商。
     */
    private Map<Long, Supplier> supplierMap(List<SupplierPrice> records) {
        Set<Long> ids = records.stream()
                .map(SupplierPrice::getSupplierId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (ids.isEmpty()) {
            return Collections.emptyMap();
        }
        return supplierMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(Supplier::getId, Function.identity(), (a, b) -> a));
    }

    /**
     * 批量取物料。
     */
    private Map<Long, Material> materialMap(List<SupplierPrice> records) {
        Set<Long> ids = records.stream()
                .map(SupplierPrice::getMaterialId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (ids.isEmpty()) {
            return Collections.emptyMap();
        }
        return materialMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(Material::getId, Function.identity(), (a, b) -> a));
    }

    /**
     * 批量取单位名称。
     */
    private Map<Long, String> unitNameMap(Collection<Material> materials) {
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
     * 实体转展示对象，补充供应商、物料与单位信息。
     */
    private SupplierPriceVO toVO(SupplierPrice price, Supplier supplier, Material material,
                                 Map<Long, String> unitNames) {
        SupplierPriceVO vo = new SupplierPriceVO();
        vo.setId(price.getId());
        vo.setSupplierId(price.getSupplierId());
        if (supplier != null) {
            vo.setSupplierCode(supplier.getSupplierCode());
            vo.setSupplierName(supplier.getSupplierName());
        }
        vo.setMaterialId(price.getMaterialId());
        if (material != null) {
            vo.setMaterialCode(material.getMaterialCode());
            vo.setMaterialName(material.getMaterialName());
            vo.setSpec(material.getSpec());
            vo.setUnitName(unitNames.get(material.getUnitId()));
        }
        vo.setPrice(price.getPrice());
        vo.setTaxRate(price.getTaxRate());
        vo.setEffectiveDate(price.getEffectiveDate());
        vo.setExpireDate(price.getExpireDate());
        vo.setStatus(price.getStatus());
        vo.setCreateTime(price.getCreateTime());
        vo.setUpdateTime(price.getUpdateTime());
        return vo;
    }

    /**
     * 实体转契约 DTO，日期统一转 yyyy-MM-dd 字符串。
     */
    private SupplierPriceDefaultDTO toDTO(SupplierPrice price, Supplier supplier) {
        SupplierPriceDefaultDTO dto = new SupplierPriceDefaultDTO();
        dto.setMaterialId(price.getMaterialId());
        dto.setSupplierId(price.getSupplierId());
        dto.setSupplierCode(supplier.getSupplierCode());
        dto.setSupplierName(supplier.getSupplierName());
        dto.setPrice(price.getPrice());
        dto.setTaxRate(price.getTaxRate());
        dto.setEffectiveDate(price.getEffectiveDate() == null ? null : price.getEffectiveDate().toString());
        return dto;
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
