// 金额显示：两位小数 + 千分位
export function fmtMoney(value) {
  const n = Number(value ?? 0)
  if (Number.isNaN(n)) return '0.00'
  return n.toLocaleString('zh-CN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })
}

// 今天（浏览器本地时区）yyyy-MM-dd
export function todayStr() {
  const d = new Date()
  const p = (n) => String(n).padStart(2, '0')
  return d.getFullYear() + '-' + p(d.getMonth() + 1) + '-' + p(d.getDate())
}

// 当前月 yyyy-MM
export function currentMonth() {
  return todayStr().slice(0, 7)
}

// yyyy-MM -> 2026 年 12 月
export function monthLabel(ym) {
  if (!ym) return ''
  const parts = ym.split('-')
  return parts[0] + ' 年 ' + Number(parts[1]) + ' 月'
}

// yyyy-MM-dd -> MM-dd
export function shortDate(dateStr) {
  return dateStr ? dateStr.slice(5) : ''
}

// 后端 seed 的 icon 名（utensils 等）映射到 Bootstrap Icons 类名
const ICON_MAP = {
  utensils: 'egg-fried',
  bus: 'bus-front',
  home: 'house',
  gamepad: 'controller',
  ellipsis: 'three-dots',
}

export function iconClass(icon) {
  return 'bi-' + (ICON_MAP[icon] || icon || 'tag')
}
