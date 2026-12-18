// Pure reminder/settings logic (no Capacitor imports) so it can be tested with plain Node.
export const MAX_TIMES = 6
const MAX_ID = 8999 // notification ids are id * 100 + time index, and 900000+ belongs to the monitoring service

export interface Reminder {
  id: number
  title: string
  times: string[] // local HH:mm, 1 to MAX_TIMES per day
  date?: string // local YYYY-MM-DD, required when repeat is 'once'
  repeat: 'once' | 'daily'
  enabled: boolean
}

export const notificationId = (id: number, index: number) => id * 100 + index
export const reminderIdOf = (notification: number) => Math.floor(notification / 100)

/** Validates a stored value; also upgrades the first format, which had a single `time`. */
export function parseReminder(raw: any): Reminder | null {
  const times = Array.isArray(raw?.times) ? raw.times : [raw?.time]
  const valid = Number.isInteger(raw?.id) && raw.id > 0 && raw.id <= MAX_ID &&
    typeof raw.title === 'string' && raw.title.trim() !== '' &&
    times.length >= 1 && times.length <= MAX_TIMES &&
    times.every((t: unknown) => typeof t === 'string' && /^([01]\d|2[0-3]):[0-5]\d$/.test(t)) &&
    (raw.repeat === 'daily' || (raw.repeat === 'once' && /^\d{4}-\d{2}-\d{2}$/.test(raw.date))) &&
    typeof raw.enabled === 'boolean'
  if (!valid) return null
  const { id, title, date, repeat, enabled } = raw
  return { id, title, times, date, repeat, enabled }
}

/** Next local time one entry of `times` fires, or null for a one-time entry that has passed. */
export function occurrenceOf(r: Reminder, time: string, now = new Date()): Date | null {
  const [hour, minute] = time.split(':').map(Number)
  if (r.repeat === 'once') {
    const [y, m, d] = r.date!.split('-').map(Number)
    const at = new Date(y, m - 1, d, hour, minute)
    return at > now ? at : null
  }
  const at = new Date(now.getFullYear(), now.getMonth(), now.getDate(), hour, minute)
  if (at <= now) at.setDate(at.getDate() + 1)
  return at
}

/** The soonest upcoming time of a reminder. */
export function nextOccurrence(r: Reminder, now = new Date()): Date | null {
  const upcoming = r.times.flatMap((t) => occurrenceOf(r, t, now) ?? [])
  return upcoming.sort((a, b) => a.getTime() - b.getTime())[0] ?? null
}

export interface Time12 { hour: string; minute: string; period: 'AM' | 'PM' }

/** 12-hour fields to stored HH:mm. Returns '' unless hour is 1-12 and minute is 0-59. */
export function to24({ hour, minute, period }: Time12): string {
  if (!/^\d{1,2}$/.test(hour) || !/^\d{1,2}$/.test(minute)) return ''
  const h = Number(hour)
  if (h < 1 || h > 12 || Number(minute) > 59) return ''
  return `${String((h % 12) + (period === 'PM' ? 12 : 0)).padStart(2, '0')}:${minute.padStart(2, '0')}`
}

export function to12(time: string): Time12 {
  const [h, minute] = time.split(':')
  return { hour: String(Number(h) % 12 || 12), minute, period: Number(h) < 12 ? 'AM' : 'PM' }
}

export function format12(time: string): string {
  const { hour, minute, period } = to12(time)
  return `${hour}:${minute} ${period}`
}
