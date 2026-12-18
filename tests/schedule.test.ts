import assert from 'node:assert/strict'
import { test } from 'node:test'
import { format12, nextOccurrence, notificationId, to12, to24, parseReminder, reminderIdOf, type Reminder } from '../src/services/schedule.ts'

const daily: Reminder = { id: 1, title: 'Vitamin', times: ['08:00', '20:00'], repeat: 'daily', enabled: true }
const once: Reminder = { ...daily, repeat: 'once', date: '2027-01-02' }

test('picks the soonest of several daily times and rolls over', () => {
  assert.equal(nextOccurrence(daily, new Date(2026, 11, 31, 7, 59))!.getHours(), 8)
  assert.equal(nextOccurrence(daily, new Date(2026, 11, 31, 9, 0))!.getHours(), 20)
  assert.equal(nextOccurrence(daily, new Date(2026, 11, 31, 20, 0))!.getFullYear(), 2027)
})

test('one-time returns null only after its last time', () => {
  assert.equal(nextOccurrence(once, new Date(2027, 0, 2, 8, 0))!.getHours(), 20)
  assert.equal(nextOccurrence(once, new Date(2027, 0, 2, 20, 0)), null)
})

test('old single-time reminders are upgraded, not lost', () => {
  const old = { id: 3, title: 'Iron', time: '09:30', repeat: 'daily', enabled: true }
  assert.deepEqual(parseReminder(old)!.times, ['09:30'])
})

test('corrupt stored reminders are rejected', () => {
  assert.ok(parseReminder(daily) && parseReminder(once))
  for (const bad of [null, {}, { ...daily, times: [] }, { ...daily, times: ['25:00'] },
    { ...daily, times: Array(7).fill('08:00') }, { ...once, date: undefined }, { ...daily, id: 9000 }]) {
    assert.equal(parseReminder(bad), null)
  }
})

test('notification ids map back to their reminder', () => {
  assert.equal(reminderIdOf(notificationId(12, 5)), 12)
})

test('12-hour entry is limited to 1-12 and 0-59', () => {
  assert.equal(to24({ hour: '12', minute: '00', period: 'AM' }), '00:00')
  assert.equal(to24({ hour: '12', minute: '5', period: 'PM' }), '12:05')
  assert.equal(to24({ hour: '8', minute: '59', period: 'PM' }), '20:59')
  for (const [hour, minute] of [['13', '00'], ['0', '00'], ['8', '60'], ['', '00'], ['8', ''], ['a', '00']]) {
    assert.equal(to24({ hour, minute, period: 'AM' }), '')
  }
  for (const t of ['00:00', '09:30', '12:00', '23:59']) assert.equal(to24(to12(t)), t)
  assert.equal(format12('00:07'), '12:07 AM')
})
