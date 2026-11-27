package com.zhiyun.erp.platform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhiyun.erp.platform.entity.Customer;
import org.apache.ibatis.annotations.Mapper;

/**
 * 客户 Mapper：单表 CRUD 由 MyBatis-Plus 提供。
 */
@Mapper
public interface CustomerMapper extends BaseMapper<Customer> {
}
