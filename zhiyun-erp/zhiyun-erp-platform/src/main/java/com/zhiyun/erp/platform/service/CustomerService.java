package com.zhiyun.erp.platform.service;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.zhiyun.erp.api.dto.CustomerDTO;
import com.zhiyun.erp.common.api.PageResult;
import com.zhiyun.erp.common.api.ResultCode;
import com.zhiyun.erp.common.exception.BusinessException;
import com.zhiyun.erp.platform.dto.CustomerQuery;
import com.zhiyun.erp.platform.dto.CustomerSaveDTO;
import com.zhiyun.erp.platform.entity.Customer;
import com.zhiyun.erp.platform.mapper.CustomerMapper;
import com.zhiyun.erp.platform.vo.CustomerVO;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * 客户服务。
 * 下拉返回类型直接用 erp-api 里的 CustomerDTO，保证与 Feign 调用方的字段定义完全一致；
 * 档案维护用本服务的 CustomerVO。
 */
@Service
@RequiredArgsConstructor
@DS("md")
public class CustomerService {

    private final CustomerMapper customerMapper;

    /**
     * 分页查询客户。keyword 同时匹配编码与名称；结果按编码升序。
     */
    public PageResult<CustomerVO> page(CustomerQuery query) {
        LambdaQueryWrapper<Customer> wrapper = new LambdaQueryWrapper<>();

        // 关键字条件用 and(...) 包起来，避免 OR 与后续 AND 的优先级问题
        if (StringUtils.hasText(query.getKeyword())) {
            String keyword = escapeLike(query.getKeyword().trim());
            wrapper.and(w -> w.like(Customer::getCustomerCode, keyword)
                    .or()
                    .like(Customer::getCustomerName, keyword));
        }

        wrapper.eq(query.getStatus() != null, Customer::getStatus, query.getStatus())
                .orderByAsc(Customer::getCustomerCode);

        IPage<Customer> page = customerMapper.selectPage(
                new Page<>(query.getPageNo(), query.getPageSize()), wrapper);
        List<CustomerVO> records = page.getRecords().stream().map(this::toVO).toList();
        return PageResult.of(page.getTotal(), page.getCurrent(), page.getSize(), records);
    }

    /**
     * 新增客户。编码全局唯一；状态不传默认启用。
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(cacheNames = "customerOptions", allEntries = true)
    public Long save(CustomerSaveDTO dto) {
        ensureCodeUnique(dto.getCustomerCode(), null);

        Customer customer = new Customer();
        copyEditableFields(dto, customer);
        customer.setStatus(dto.getStatus() == null ? 1 : dto.getStatus());
        customer.setCreateBy(0L);
        customer.setUpdateBy(0L);

        customerMapper.insert(customer);
        return customer.getId();
    }

    /**
     * 修改客户。状态不传时保留库中原值。
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(cacheNames = "customerOptions", allEntries = true)
    public void update(CustomerSaveDTO dto) {
        if (dto.getId() == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "修改客户时 id 不能为空");
        }
        Customer existing = customerMapper.selectById(dto.getId());
        if (existing == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "客户不存在或已删除");
        }
        ensureCodeUnique(dto.getCustomerCode(), dto.getId());

        Customer patch = new Customer();
        patch.setId(dto.getId());
        copyEditableFields(dto, patch);
        patch.setStatus(dto.getStatus() == null ? existing.getStatus() : dto.getStatus());
        patch.setUpdateBy(0L);
        customerMapper.updateById(patch);
    }

    /**
     * 启用 / 停用。停用后不允许被新销售单选用；历史单据仍正常展示。
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(cacheNames = "customerOptions", allEntries = true)
    public void changeStatus(Long id, Integer status) {
        if (status == null || (status != 0 && status != 1)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "状态只能为 0（停用）或 1（启用）");
        }
        if (customerMapper.selectById(id) == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "客户不存在或已删除");
        }

        Customer patch = new Customer();
        patch.setId(id);
        patch.setStatus(status);
        patch.setUpdateBy(0L);
        customerMapper.updateById(patch);
    }

    /**
     * 删除客户（逻辑删除）。
     * 删除前把编码改写为 {code}_del_{时间戳}，释放唯一索引，使同一编码可以再次新建。
     * 注：销售订单在 erp_trade 库，跨库引用无法在此校验，靠停用来保护。
     */
    @Transactional(rollbackFor = Exception.class)
    @CacheEvict(cacheNames = "customerOptions", allEntries = true)
    public void delete(Long id) {
        Customer customer = customerMapper.selectById(id);
        if (customer == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "客户不存在或已删除");
        }

        // customer_code 列长度 64，追加后缀前先截断，避免拼接后超长导致更新失败
        String suffix = "_del_" + System.currentTimeMillis();
        String base = customer.getCustomerCode();
        if (base.length() + suffix.length() > 64) {
            base = base.substring(0, 64 - suffix.length());
        }

        Customer patch = new Customer();
        patch.setId(id);
        patch.setCustomerCode(base + suffix);
        patch.setUpdateBy(0L);
        customerMapper.updateById(patch);

        customerMapper.deleteById(id);
    }

    /**
     * 启用客户列表：只返回 status=1，停用客户不允许被新销售单选用。
     */
    @Cacheable(cacheNames = "customerOptions", key = "'all'")
    public List<CustomerDTO> listEnabled() {
        return new ArrayList<>(customerMapper.selectList(new LambdaQueryWrapper<Customer>()
                        .eq(Customer::getStatus, 1)
                        .orderByAsc(Customer::getCustomerCode))
                .stream()
                .map(this::toDTO)
                .toList());
    }

    /**
     * 校验客户编码唯一。excludeId 非空时排除自身（修改场景）。
     */
    private void ensureCodeUnique(String customerCode, Long excludeId) {
        Long count = customerMapper.selectCount(new LambdaQueryWrapper<Customer>()
                .eq(Customer::getCustomerCode, customerCode)
                .ne(excludeId != null, Customer::getId, excludeId));
        if (count != null && count > 0) {
            throw new BusinessException(ResultCode.CONFLICT, "客户编码 " + customerCode + " 已存在");
        }
    }

    /**
     * 复制前端可编辑字段；deleted、createBy、createTime 不在此处赋值。
     */
    private void copyEditableFields(CustomerSaveDTO dto, Customer customer) {
        customer.setCustomerCode(dto.getCustomerCode());
        customer.setCustomerName(dto.getCustomerName());
        customer.setContact(dto.getContact());
        customer.setPhone(dto.getPhone());
        customer.setAddress(dto.getAddress());
        customer.setTaxNo(dto.getTaxNo());
        customer.setCreditLimit(dto.getCreditLimit());
        customer.setPaymentTerm(dto.getPaymentTerm());
    }

    /**
     * 实体转展示对象。
     */
    private CustomerVO toVO(Customer customer) {
        CustomerVO vo = new CustomerVO();
        vo.setId(customer.getId());
        vo.setCustomerCode(customer.getCustomerCode());
        vo.setCustomerName(customer.getCustomerName());
        vo.setContact(customer.getContact());
        vo.setPhone(customer.getPhone());
        vo.setAddress(customer.getAddress());
        vo.setTaxNo(customer.getTaxNo());
        vo.setCreditLimit(customer.getCreditLimit());
        vo.setPaymentTerm(customer.getPaymentTerm());
        vo.setStatus(customer.getStatus());
        vo.setCreateTime(customer.getCreateTime());
        vo.setUpdateTime(customer.getUpdateTime());
        return vo;
    }

    /**
     * 实体转契约 DTO，只暴露跨服务需要的字段；信用额度一并下发，供销售审核校验。
     */
    private CustomerDTO toDTO(Customer customer) {
        CustomerDTO dto = new CustomerDTO();
        dto.setId(customer.getId());
        dto.setCustomerCode(customer.getCustomerCode());
        dto.setCustomerName(customer.getCustomerName());
        dto.setContact(customer.getContact());
        dto.setPhone(customer.getPhone());
        dto.setCreditLimit(customer.getCreditLimit());
        dto.setPaymentTerm(customer.getPaymentTerm());
        dto.setStatus(customer.getStatus());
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
