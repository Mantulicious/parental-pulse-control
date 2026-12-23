import assert from 'node:assert/strict'
import { test } from 'node:test'
import { suggestMaxBpm } from '../src/services/ageEstimate.ts'

test('suggests a maximum for ages 1 to 17 only', () => {
  assert.equal(suggestMaxBpm(1), 207)
  assert.equal(suggestMaxBpm(5), 205)
  assert.equal(suggestMaxBpm(10), 201)
  assert.equal(suggestMaxBpm(17), 196)
  for (const age of [0, 18, 6.5, NaN]) assert.equal(suggestMaxBpm(age), null)
})
