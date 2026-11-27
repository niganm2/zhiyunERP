package com.zhiyun.erp.platform.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 货位主数据，对应表 md_location。
 * 货位挂在仓库下，入库时按仓库过滤可选货位。
 */
@Data
@TableName("md_location")
public class Location {

    /** 主键，雪花 ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 所属仓库 ID，关联 md_warehouse.id */
    private Long warehouseId;

    /** 货位编码，同一仓库内唯一 */
    private String locationCode;

    /** 货位名称 */
    private String locationName;

    /** 状态：1 启用 0 停用 */
    private Integer status;

    /** 逻辑删除标记：0 未删除 1 已删除，由 MyBatis-Plus 自动过滤 */
    @TableLogic
    private Integer deleted;

    /** 创建人 ID */
    private Long createBy;

    /** 创建时间，由数据库默认值填充 */
    private LocalDateTime createTime;

    /** 更新人 ID */
    private Long updateBy;

    /** 更新时间，由数据库 ON UPDATE 自动维护 */
    private LocalDateTime updateTime;
}
