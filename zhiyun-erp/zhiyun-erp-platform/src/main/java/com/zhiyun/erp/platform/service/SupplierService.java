package com.zhiyun.erp.platform.service;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhiyun.erp.api.dto.SupplierDTO;
import com.zhiyun.erp.common.api.PageResult;
import com.zhiyun.erp.common.api.ResultCode;
import com.zhiyun.erp.common.exception.BusinessException;
import com.zhiyun.erp.platform.dto.SupplierQuery;
import com.zhiyun.erp.platform.dto.SupplierSaveDTO;
import com.zhiyun.erp.platform.entity.Supplier;
import com.zhiyun.erp.platform.entity.SupplierPrice;
import com.zhiyun.erp.platform.mapper.SupplierMapper;
import com.zhiyun.erp.platform.mapper.SupplierPriceMapper;
import com.zhiyun.erp.platform.vo.SupplierVO;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * 供应商服务。
 * 下拉返回类型直接用 erp-api 里的 SupplierDTO，保证与 Feign 调用方的字段定义完全一致；
 * 档案维护用本服务的 SupplierVO。
 */
@Service
@RequiredArgsConstructor
@DS("md")
public class SupplierService {

    private final SupplierMapper supplierMapper;
    private final SupplierPriceMapper supplierPriceMapper;

    /**
     * 分页查询供应商。keyword 同时匹配编码与名称；结果按编码升序。
     */
    public PageResult<SupplierVO> page(SupplierQuery query) {
        LambdaQueryWrapper<Supplier> wrapper = new LambdaQueryWrapper<>();

        // 关键字条件用 and(...) 包起来，避免 OR 与后续 AND 的优先级问题
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = escapeLike(query.getKeyword().trim());
            wrapper.and(w -> w.like(Supplier::getSupplierCode, keyword)
                    .or()
                    .like(Supplier::getSupplierName, keyword));
        }

        wrapper.eq(query.getStatus() != null, Supplier::getStatus, query.getStatus())
                .orderByAsc(Supplier::getSupplierCode);

        IPage<Supplier> page = supplierMapper.selectPage(
                new Page<>(query.getPageNo(), query.getPageSize()), wrapper);
        List<SupplierVO> records = page.getRecords().stream().map(this::toVO).toList();
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), records);
    }

    /**
     * 新增供应商。编码全局唯一；状态不传默认启用。
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(cacheNames = "supplierOptions", allEntries = true)
    public Long save(SupplierSaveDTO dto) {
        ensureCodeUnique(dto.getSupplierCode(), null);

        Supplier supplier = new Supplier();
        copyEditableFields(dto, supplier);
        supplier.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
        supplier.setCreateBy(0L);
        supplier.setUpdateBy(0L);

        supplierMapper.insert(supplier);
        return supplier.getId();
    }

    /**
     * 修改供应商。状态不传时保留库中原值。
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(cacheNames = "supplierOptions", allEntries = true)
    public void update(SupplierSaveDTO dto) {
        if (dto.getId() == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "修改供应商时 id 不能为空");
        }
        Supplier existing = supplierMapper.selectById(dto.getId());
        if (existing == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "供应商不存在或已删除");
        }
        ensureCodeUnique(dto.getSupplierCode(), dto.getId());

        Supplier patch = new Supplier();
        patch.setId(dto.getId());
        copyEditableFields(dto, patch);
        patch.setStatus(dto.getStatus() == null ? existing.getStatus() : dto.getStatus());
        patch.setUpdateBy(0L);
        supplierMapper.updateById(patch);
    }

    /**
     * 启用 / 停用。停用后不允许被新采购单、新供应商价格选用；历史单据仍正常展示。
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(cacheNames = "supplierOptions", allEntries = true)
    public void changeStatus(Long id, Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "状态只能为 0（停用）或 1（启用）");
        }
        if (supplierMapper.selectById(id) == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "供应商不存在或已删除");
        }

        Supplier patch = new Supplier();
        patch.setId(id);
        patch.setStatus(status);
        patch.setUpdateBy(0L);
        supplierMapper.updateById(patch);
    }

    /**
     * 删除供应商（逻辑删除）。
     * 1. 存在供应商价格记录时禁止删除（价格档案依赖供应商展示），只能停用；
     * 2. 删除前把编码改写为 {code}_del_{时间戳}，释放唯一索引，使同一编码可以再次新建。
     * 注：采购订单在 erp_trade 库，跨库引用无法在此校验，靠停用来保护。
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(cacheNames = "supplierOptions", allEntries = true)
    public void delete(Long id) {
        Supplier supplier = supplierMapper.selectById(id);
        if (supplier == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "供应商不存在或已删除");
        }

        Long priceRef = supplierPriceMapper.selectCount(new LambdaQueryWrapper<SupplierPrice>()
                .eq(SupplierPrice::getSupplierId, id));
        if (priceRef != null && priceRef > 0) {
            throw new BusinessException(ResultCode.CONFLICT,
                    "该供应商存在 " + priceRef + " 条价格记录，不能删除，请改为停用");
        }

        // supplier_code 列长度 64，追加后缀前先截断，避免拼接后超长导致更新失败
        String suffix = "_del_" + System.currentTimeMillis();
        String base = supplier.getSupplierCode();
        if (base.length() + suffix.length() > 64) {
            base = base.substring(0, 64 - suffix.length());
        }

        Supplier patch = new Supplier();
        patch.setId(id);
        patch.setSupplierCode(base + suffix);
        patch.setUpdateBy(0L);
        supplierMapper.updateById(patch);

        supplierMapper.deleteById(id);
    }

    /**
     * 启用供应商列表：只返回 status=1，停用供应商不允许被新采购单选用。
     */
    @Cacheable(cacheNames = "supplierOptions", key = "'all'")
    public List<SupplierDTO> listEnabled() {
        return new ArrayList<>(supplierMapper.selectList(new LambdaQueryWrapper<Supplier>()
                        .eq(Supplier::getStatus, 1)
                        .orderByAsc(Supplier::getSupplierCode))
                .stream()
                .map(this::toDTO)
                .toList());
    }

    /**
     * 校验供应商编码唯一。excludeId 非空时排除自身（修改场景）。
     */
    private void ensureCodeUnique(String supplierCode, Long excludeId) {
        Long count = supplierMapper.selectCount(new LambdaQueryWrapper<Supplier>()
                .eq(Supplier::getSupplierCode, supplierCode)
                .ne(excludeId != null, Supplier::getId, excludeId));
        if (count != null && count > 0) {
            throw new BusinessException(ResultCode.CONFLICT, "供应商编码 " + supplierCode + " 已存在");
        }
    }

    /**
     * 复制前端可编辑字段；deleted、createBy、createTime 不在此处赋值。
     */
    private void copyEditableFields(SupplierSaveDTO dto, Supplier supplier) {
        supplier.setSupplierCode(dto.getSupplierCode());
        supplier.setSupplierName(dto.getSupplierName());
        supplier.setContact(dto.getContact());
        supplier.setPhone(dto.getPhone());
        supplier.setAddress(dto.getAddress());
        supplier.setTaxNo(dto.getTaxNo());
        supplier.setPaymentTerm(dto.getPaymentTerm());
    }

    /**
     * 实体转展示对象。
     */
    private SupplierVO toVO(Supplier supplier) {
        SupplierVO vo = new SupplierVO();
        vo.setId(supplier.getId());
        vo.setSupplierCode(supplier.getSupplierCode());
        vo.setSupplierName(supplier.getSupplierName());
        vo.setContact(supplier.getContact());
        vo.setPhone(supplier.getPhone());
        vo.setAddress(supplier.getAddress());
        vo.setTaxNo(supplier.getTaxNo());
        vo.setPaymentTerm(supplier.getPaymentTerm());
        vo.setStatus(supplier.getStatus());
        vo.setCreateTime(supplier.getCreateTime());
        vo.setUpdateTime(supplier.getUpdateTime());
        return vo;
    }

    /**
     * 实体转契约 DTO，只暴露跨服务需要的字段。
     */
    private SupplierDTO toDTO(Supplier supplier) {
        SupplierDTO dto = new SupplierDTO();
        dto.setId(supplier.getId());
        dto.setSupplierCode(supplier.getSupplierCode());
        dto.setSupplierName(supplier.getSupplierName());
        dto.setContact(supplier.getContact());
        dto.setPhone(supplier.getPhone());
        dto.setPaymentTerm(supplier.getPaymentTerm());
        dto.setStatus(supplier.getStatus());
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
