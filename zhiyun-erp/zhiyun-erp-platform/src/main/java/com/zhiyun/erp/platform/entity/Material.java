package com.zhiyun.erp.platform.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.Version;
import lombok.Data;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 物料档案（erp_md.md_material）。
 * 只映射表字段；分类名称、单位名称等展示字段由 VO 拼装。
 */
@Data
@TableName("md_material")
public class Material implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 主键，雪花 ID */
    @TableId(value = "id", type = IdType.ASSIGN_ID)
    private Long id;

    /** 物料编码，全局唯一；逻辑删除时改写为 {code}_del_{时间戳} 以释放唯一性 */
    private String materialCode;

    /** 物料名称 */
    private String materialName;

    /** 所属分类 ID，对应 md_material_category.id */
    private Long categoryId;

    /** 计量单位 ID，对应 md_unit.id */
    private Long unitId;

    /** 物料类型：1 原材料 2 半成品 3 成品 4 外购件 */
    private Integer materialType;

    /** 规格型号 */
    private String spec;

    /** 安全库存，低于该值触发库存预警 */
    private BigDecimal safetyStock;

    /** 移动加权平均成本，仅由库存核算回写，前端不可编辑 */
    private BigDecimal avgCost;

    /** 标准成本，人工维护 */
    private BigDecimal standardCost;

    /** 状态：1 启用 0 停用 */
    private Integer status;

    /** 乐观锁版本号，用于 avg_cost 并发回写 */
    @Version
    private Integer version;

    /** 备注 */
    private String remark;

    /** 逻辑删除标记：0 正常 1 已删除 */
    @TableLogic
    private Integer deleted;

    /** 创建人 ID，登录体系接入前固定为 0 */
    private Long createBy;

    /** 创建时间，由数据库默认值填充 */
    private LocalDateTime createTime;

    /** 更新人 ID，登录体系接入前固定为 0 */
    private Long updateBy;

    /** 更新时间，由数据库 ON UPDATE 自动维护 */
    private LocalDateTime updateTime;
}
