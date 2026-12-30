import test from 'node:test'
import assert from 'node:assert/strict'
import { fmtTime, timeAgo } from './format.js'

test('fmtTime 空值与无效时间返回空字符串', () => {
  assert.equal(fmtTime(null), '')
  assert.equal(fmtTime(''), '')
  assert.equal(fmtTime('not-a-date'), '')
})

test('fmtTime 输出本地时间 YYYY-MM-DD HH:mm', () => {
  assert.equal(fmtTime(new Date(2026, 11, 30, 9, 5)), '2026-12-30 09:05')
  assert.equal(fmtTime(new Date(2026, 0, 2, 23, 59)), '2026-01-02 23:59')
})

test('timeAgo 空值与近一分钟', () => {
  assert.equal(timeAgo(null), '')
  assert.equal(timeAgo(''), '')
  assert.equal(timeAgo(Date.now() - 30 * 1000), '刚刚')
})

test('timeAgo 分钟/小时/天', () => {
  const now = Date.now()
  assert.equal(timeAgo(now - 5 * 60 * 1000 - 1000), '5 分钟前')
  assert.equal(timeAgo(now - 3 * 3600 * 1000 - 1000), '3 小时前')
  assert.equal(timeAgo(now - 2 * 86400 * 1000 - 1000), '2 天前')
})

test('timeAgo 超过 30 天返回日期', () => {
  const t = new Date(2026, 9, 1, 12, 0).getTime()
  assert.equal(timeAgo(t), '2026-10-01')
})
