package com.zhiyun.erp.platform.service;

import com.baomidou.dynamic.datasource.annotation.DS;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.zhiyun.erp.api.dto.LocationOptionDTO;
import com.zhiyun.erp.platform.entity.Location;
import com.zhiyun.erp.platform.mapper.LocationMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * 货位服务。
 * 返回类型直接用 erp-api 里的 LocationOptionDTO，保证与 Feign 调用方的字段定义完全一致。
 */
@Service
@RequiredArgsConstructor
@DS("md")
public class LocationService {

    private final LocationMapper locationMapper;

    /**
     * 启用货位列表：只返回 status=1。
     * warehouseId 非空时按仓库过滤，为空则返回全部启用货位（前端可本地联动）。
     */
    @Cacheable(cacheNames = "locationOptions",
            key = "#p0 == null ? 'all' : #p0.toString()")
    public List<LocationOptionDTO> listEnabled(Long warehouseId) {
        return new ArrayList<>(locationMapper.selectList(new LambdaQueryWrapper<Location>()
                        .eq(Location::getStatus, 1)
                        .eq(warehouseId != null, Location::getWarehouseId, warehouseId)
                        .orderByAsc(Location::getLocationCode))
                .stream()
                .map(this::toDTO)
                .toList());
    }

    /**
     * 实体转契约 DTO，只暴露跨服务需要的字段。
     */
    private LocationOptionDTO toDTO(Location location) {
        LocationOptionDTO dto = new LocationOptionDTO();
        dto.setId(location.getId());
        dto.setWarehouseId(location.getWarehouseId());
        dto.setLocationCode(location.getLocationCode());
        dto.setLocationName(location.getLocationName());
        dto.setStatus(location.getStatus());
        return dto;
    }
}
