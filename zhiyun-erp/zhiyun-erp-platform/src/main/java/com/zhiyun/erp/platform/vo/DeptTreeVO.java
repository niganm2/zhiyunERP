package com.zhiyun.erp.platform.vo;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.List;

/**
 * 部门树形结构返回体。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class DeptTreeVO extends DeptVO {

    private static final long serialVersionUID = 1L;

    /** 子部门 */
    private List<DeptTreeVO> children;
}
