<template>
  <div>
    <el-row :gutter="16">
      <el-col v-for="item in stats" :key="item.label" :span="6">
        <el-card shadow="never">
          <div class="stat-label">{{ item.label }}</div>
          <div class="stat-value">{{ item.value }}</div>
        </el-card>
      </el-col>
    </el-row>

    <el-card shadow="never" class="mt">
      <template #header>系统信息</template>
      <el-descriptions :column="2" border>
        <el-descriptions-item label="后端架构">Spring Cloud Alibaba 微服务</el-descriptions-item>
        <el-descriptions-item label="注册中心">Nacos 2.3.2</el-descriptions-item>
        <el-descriptions-item label="限流熔断">Sentinel Dashboard 1.8.8</el-descriptions-item>
        <el-descriptions-item label="当前用户">{{ userStore.username || '-' }}</el-descriptions-item>
      </el-descriptions>
    </el-card>
  </div>
</template>

<script setup lang="ts">
import { useUserStore } from '@/store/user'

const userStore = useUserStore()

// 骨架阶段为占位数据，后续接各服务的统计接口
const stats = [
  { label: '待处理采购单', value: 0 },
  { label: '待发货销售单', value: 0 },
  { label: '生产中工单', value: 0 },
  { label: '库存预警物料', value: 0 }
]
</script>

<style scoped>
.stat-label {
  color: #909399;
  font-size: 13px;
}

.stat-value {
  margin-top: 8px;
  font-size: 26px;
  font-weight: 600;
}

.mt {
  margin-top: 16px;
}
</style>
