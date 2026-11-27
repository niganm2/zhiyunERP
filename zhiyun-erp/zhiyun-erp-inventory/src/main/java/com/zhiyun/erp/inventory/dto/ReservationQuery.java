package com.zhiyun.erp.inventory.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

/**
 * 库存预占分页查询入参。
 */
@Data
public class ReservationQuery {

    /** 业务单号（销售订单号），模糊匹配 */
    private String bizDocNo;

    /** 物料 ID，精确匹配 */
    private Long materialId;

    /** 仓库 ID，精确匹配 */
    private Long warehouseId;

    /** 业务类型：1 销售订单预占 */
    private Integer bizType;

    /** 预占状态：0 生效中 / 1 已核销 / 2 已释放；不传表示全部 */
    private Integer status;

    /** 页码，从 1 开始 */
    @Min(value = 1, message = "页码最小为 1")
    private Integer pageNo = 1;

    /** 每页条数，上限 500 */
    @Min(value = 1, message = "每页条数最小为 1")
    @Max(value = 500, message = "每页条数最大为 500")
    private Integer pageSize = 10;
}
