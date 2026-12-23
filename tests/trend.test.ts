import assert from 'node:assert/strict'
import { test } from 'node:test'
import { trend } from '../src/services/trend.ts'

test('readings and limit lines share one scale', () => {
  assert.equal(trend([80], [150, 180], 300, 80), null)
  // scale 75..185: higher rates and limits sit higher up (smaller y)
  assert.deepEqual(trend([80, 90], [150, 180], 300, 110), { points: '0.0,105.0 300.0,95.0', limits: [35, 5] })
})
