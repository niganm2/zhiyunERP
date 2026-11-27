package com.zhiyun.erp.production.vo;

import lombok.Data;

/**
 * MRP 生产建议转工单结果。
 */
@Data
public class MrpToWorkOrderVO {

    /** 新工单主键 */
    private Long workOrderId;

    /** 新工单号 */
    private String woNo;
}
