import { computed, ref } from 'vue'
import * as notifications from '../services/notifications'
import { loadReminders, saveReminders } from '../services/preferences'
import { MAX_TIMES, nextOccurrence, notificationId, reminderIdOf, type Reminder } from '../services/schedule'

const reminders = ref<Reminder[]>([])
const error = ref('')
const now = ref(new Date())
let loading: Promise<void> | null = null

const fail = (e: unknown) => { error.value = e instanceof Error ? e.message : String(e) }

// One operation at a time: the exact-alarm screen triggers a resume (reconcile) in the middle of a save.
let queue: Promise<unknown> = Promise.resolve()
function serial<A extends unknown[], R>(fn: (...args: A) => Promise<R>) {
  return (...args: A): Promise<R> => {
    const result = queue.then(() => fn(...args))
    queue = result.catch(() => {})
    return result
  }
}

async function persist(list: Reminder[]) {
  await saveReminders(list)
  reminders.value = list
}

/** On launch and resume: make Android's pending notifications match what is stored. */
async function reconcile() {
  now.value = new Date()
  const stored = await loadReminders()
  const pending = await notifications.pendingIds()
  const exact = await notifications.exactAllowed().catch(() => true)
  // A fired one-time reminder is switched off; a late (still pending) one is left alone.
  const list = stored.map((r) =>
    r.enabled && !nextOccurrence(r) && !pending.some((id) => reminderIdOf(id) === r.id) ? { ...r, enabled: false } : r)
  // Anything pending that no enabled reminder owns is stale (deleted, disabled, or an older id format).
  const wanted = new Set(list.flatMap((r) => r.enabled ? r.times.map((_, i) => notificationId(r.id, i)) : []))
  await notifications.cancel(pending.filter((id) => !wanted.has(id)))
  for (const r of list) if (r.enabled) await notifications.schedule(r, exact)
  await persist(list)
}

/** Add (id 0) or replace a reminder. Returns false and sets `error` if it could not be saved. */
async function save(reminder: Reminder) {
  error.value = ''
  try {
    const r = { ...reminder, title: reminder.title.trim() }
    if (!r.title) throw new Error('Enter the medicine name.')
    if (!r.times.length || r.times.some((t) => !t)) throw new Error('Enter a valid time (hour 1-12, minute 00-59) in every row, or remove it.')
    r.times = [...new Set(r.times)].sort()
    if (r.times.length > MAX_TIMES) throw new Error(`Use at most ${MAX_TIMES} times a day.`)
    if (r.repeat === 'once' && !r.date) throw new Error('Choose a date.')
    if (r.enabled && !nextOccurrence(r)) throw new Error('Choose a future date and time.')
    if (r.enabled) await notifications.ensurePermission()
    r.id ||= Math.max(0, ...reminders.value.map((x) => x.id)) + 1
    await notifications.cancelReminder(r.id)
    if (r.enabled) {
      await notifications.schedule(r, true)
    }
    await persist([...reminders.value.filter((x) => x.id !== r.id), r].sort((a, b) => a.times[0].localeCompare(b.times[0])))
    now.value = new Date()
    return true
  } catch (e) {
    fail(e)
    return false
  }
}

async function remove(id: number) {
  error.value = ''
  try {
    await notifications.cancelReminder(id)
    await persist(reminders.value.filter((r) => r.id !== id))
  } catch (e) {
    fail(e)
  }
}

async function needsAccess() {
  try {
    return !(await notifications.notificationsAllowed()) || !(await notifications.exactAllowed())
  } catch {
    return false // browser preview has no such permissions
  }
}

async function allow() {
  error.value = ''
  await notifications.requestAccess().catch(fail)
  await refresh()
}

const saveSerial = serial(save)
const removeSerial = serial(remove)

const next = computed(() =>
  reminders.value
    .flatMap((r) => {
      const at = r.enabled ? nextOccurrence(r, now.value) : null
      return at ? [{ title: r.title, at }] : []
    })
    .sort((a, b) => a.at.getTime() - b.at.getTime())[0])

const refresh = serial(() => reconcile().catch(fail))

function init() {
  if (loading) return
  loading = refresh()
  document.addEventListener('visibilitychange', () => { if (!document.hidden) refresh() })
  setInterval(() => { now.value = new Date() }, 30000)
}

export function useReminders() {
  init()
  return { reminders, next, error, needsAccess, allow, save: saveSerial, remove: removeSerial }
}
