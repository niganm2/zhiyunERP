package com.zhiyun.erp.platform.service;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhiyun.erp.api.dto.WarehouseDTO;
import com.zhiyun.erp.platform.entity.Warehouse;
import com.zhiyun.erp.platform.mapper.WarehouseMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 仓库服务。
 * 返回类型直接用 erp-api 里的 WarehouseDTO，保证与 Feign 调用方的字段定义完全一致。
 */
@Service
@RequiredArgsConstructor
@DS("md")
public class WarehouseService {

    private final WarehouseMapper warehouseMapper;

    /**
     * 启用仓库列表：只返回 status=1，停用仓库不允许被新入库单选用。
     */
    @Cacheable(cacheNames = "warehouseOptions", key = "'all'")
    public List<WarehouseDTO> listEnabled() {
        return new ArrayList<>(warehouseMapper.selectList(new LambdaQueryWrapper<Warehouse>()
                        .eq(Warehouse::getStatus, 1)
                        .orderByAsc(Warehouse::getWarehouseCode))
                .stream()
                .map(this::toDTO)
                .toList());
    }

    /**
     * 实体转契约 DTO，只暴露跨服务需要的字段。
     */
    private WarehouseDTO toDTO(Warehouse warehouse) {
        WarehouseDTO dto = new WarehouseDTO();
        dto.setId(warehouse.getId());
        dto.setWarehouseCode(warehouse.getWarehouseCode());
        dto.setWarehouseName(warehouse.getWarehouseName());
        dto.setAddress(warehouse.getAddress());
        dto.setManager(warehouse.getManager());
        dto.setStatus(warehouse.getStatus());
        return dto;
    }
}
