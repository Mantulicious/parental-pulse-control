import { LocalNotifications, type Schedule } from '@capacitor/local-notifications'
import { notificationId, occurrenceOf, reminderIdOf, type Reminder } from './schedule'

const CHANNEL = 'reminders_v1'

export const exactAllowed = async () =>
  (await LocalNotifications.checkExactNotificationSetting()).exact_alarm === 'granted'

export async function ensurePermission() {
  let { display } = await LocalNotifications.checkPermissions()
  if (display !== 'granted') display = (await LocalNotifications.requestPermissions()).display
  if (display !== 'granted') throw new Error('Allow notifications in Android settings to use reminders.')
}

export const notificationsAllowed = async () => (await LocalNotifications.checkPermissions()).display === 'granted'

/** The user tapped Allow: Android's notification prompt, then its "Alarms & reminders" screen if that is still off. */
export async function requestAccess() {
  await ensurePermission()
  if (!(await exactAllowed())) await LocalNotifications.changeExactNotificationSetting()
}

export const pendingIds = async () => (await LocalNotifications.getPending()).notifications.map((n) => n.id)

export async function cancel(ids: number[]) {
  if (ids.length) await LocalNotifications.cancel({ notifications: ids.map((id) => ({ id })) })
}

export const cancelReminder = async (reminderId: number) =>
  cancel((await pendingIds()).filter((id) => reminderIdOf(id) === reminderId))

/** One notification per time. exact=true lets the plugin open the "Alarms & reminders" setting if needed. */
export async function schedule(r: Reminder, exact: boolean) {
  const notifications = r.times.flatMap((time, index) => {
    const at = occurrenceOf(r, time)
    if (!at) return []
    const [hour, minute] = time.split(':').map(Number)
    const when: Schedule = r.repeat === 'daily'
      ? { on: { hour, minute, second: 0 }, allowWhileIdle: true } // without second it fires up to 59 s late
      : { at, allowWhileIdle: true }
    return [{
      id: notificationId(r.id, index), title: 'Medication reminder', body: r.title,
      channelId: CHANNEL, schedule: when, isExactNotification: exact,
    }]
  })
  if (!notifications.length) return
  await LocalNotifications.createChannel({ id: CHANNEL, name: 'Medication reminders', importance: 4, visibility: 1 })
    .catch(() => {}) // not available in the browser
  await LocalNotifications.schedule({ notifications })
}
