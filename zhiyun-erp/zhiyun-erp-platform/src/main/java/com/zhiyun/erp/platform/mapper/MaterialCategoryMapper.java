package com.zhiyun.erp.platform.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.zhiyun.erp.platform.entity.MaterialCategory;

/**
 * 物料分类 Mapper，分类树由 Service 用 selectList 结果递归组装。
 */
public interface MaterialCategoryMapper extends BaseMapper<MaterialCategory> {
}
