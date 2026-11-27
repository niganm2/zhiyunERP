/**
 * 列表页本地过滤（骨架阶段替代后端分页查询）。
 * 后端接口就绪后，直接改为传参调用分页接口即可。
 */
export function filterRows<T extends Record<string, any>>(
  source: T[],
  query: Record<string, string>
): T[] {
  const active = Object.entries(query).filter(([, value]) => value)
  if (!active.length) return source
  return source.filter((row) =>
    active.every(([key, value]) => String(row[key] ?? '').includes(value))
  )
}
