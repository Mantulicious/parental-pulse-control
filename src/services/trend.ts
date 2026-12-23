// SVG geometry for recent readings and the two limits. The scale covers all of them, so both lines stay in view.
export function trend(values: number[], limits: number[], width: number, height: number) {
  if (values.length < 2) return null
  const low = Math.min(...values, ...limits) - 5
  const span = Math.max(...values, ...limits) + 5 - low
  const y = (bpm: number) => Number((height - ((bpm - low) / span) * height).toFixed(1))
  return {
    points: values.map((v, i) => `${((i / (values.length - 1)) * width).toFixed(1)},${y(v).toFixed(1)}`).join(' '),
    limits: limits.map(y),
  }
}
