package com.zhiyun.erp.platform.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 物料分类（erp_md.md_material_category），树形结构。
 */
@Data
@TableName("md_material_category")
public class MaterialCategory implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键，雪花 ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 上级分类 ID，0 表示根节点 */
    private Long parentId;

    /** 分类编码，全局唯一 */
    private String categoryCode;

    /** 分类名称 */
    private String categoryName;

    /** 显示排序，值越小越靠前 */
    private Integer sort;

    /** 状态：1 启用 0 停用 */
    private Integer status;

    /** 逻辑删除标记：0 正常 1 已删除 */
    @TableLogic
    private Integer deleted;

    /** 创建人 ID */
    private Long createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新人 ID */
    private Long updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
