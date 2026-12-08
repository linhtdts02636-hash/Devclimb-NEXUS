// Các helper dùng chung cho KPI sparkline và hero chart để cách tính không bị lệch nhau.

// Sparkline luôn nhận mảng point { date, count } từ backend.
export function trendCounts(points = []) {
  return points.map((point) => {
    const value = Number(point?.count ?? point ?? 0)
    return Number.isFinite(value) ? value : 0
  })
}

export function trendTotal(points = []) {
  return trendCounts(points).reduce((sum, value) => sum + value, 0)
}

// changeRate là tỉ lệ 0..1; null nghĩa là kỳ trước không có dữ liệu.
// Khi đó hiển thị "New" nếu kỳ này có phát sinh, ngược lại là "—".
export function formatChangeRate(changeRate, current = 0) {
  const rate = Number(changeRate)
  if (changeRate === null || changeRate === undefined || !Number.isFinite(rate)) {
    return {
      label: Number(current) > 0 ? 'New' : '—',
      tone: 'flat',
      percent: null,
    }
  }

  const percent = Math.round(rate * 100)
  return {
    label: `${percent > 0 ? '+' : ''}${percent}%`,
    tone: percent > 0 ? 'up' : percent < 0 ? 'down' : 'flat',
    percent,
  }
}

// Vẽ path SVG trong viewBox 0 0 100 28; mọi điểm 0 sẽ thành một đường phẳng sát đáy.
export function buildSparklinePath(points = []) {
  const values = trendCounts(points)
  if (!values.length) return 'M0 26 L100 26'

  const max = Math.max(...values)
  const min = Math.min(...values)
  const span = max - min || 1

  if (values.length === 1) {
    const y = 26 - ((values[0] - min) / span) * 24
    return `M0 ${y.toFixed(1)} L100 ${y.toFixed(1)}`
  }

  return values
    .map((value, index) => {
      const x = (index / (values.length - 1)) * 100
      const y = 26 - ((value - min) / span) * 24
      return `${index ? 'L' : 'M'}${x.toFixed(1)} ${y.toFixed(1)}`
    })
    .join(' ')
}
