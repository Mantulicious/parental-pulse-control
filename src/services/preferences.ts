import { Preferences } from '@capacitor/preferences'
import { isValidThreshold } from './monitoring'
import { parseReminder, type Reminder } from './schedule'

export interface AlarmSettings { maxBpm: number; warningMargin: 20 | 30; age?: number }
export interface DeviceSettings { lastDeviceId: string | null; demoMode: boolean }

// Missing or corrupt values fall back to defaults.
async function read(key: string): Promise<any> {
  try {
    return JSON.parse((await Preferences.get({ key })).value ?? 'null')
  } catch {
    return null
  }
}

const write = (key: string, value: unknown) => Preferences.set({ key, value: JSON.stringify(value) })

export async function loadAlarmSettings(): Promise<AlarmSettings> {
  const s = await read('alarm_settings')
  return s && isValidThreshold(s.maxBpm, s.warningMargin) ? s : { maxBpm: 180, warningMargin: 30 }
}

export async function loadDeviceSettings(): Promise<DeviceSettings> {
  const s = await read('device_settings')
  return {
    lastDeviceId: typeof s?.lastDeviceId === 'string' ? s.lastDeviceId : null,
    demoMode: s?.demoMode !== false,
  }
}

export async function loadReminders(): Promise<Reminder[]> {
  const list = await read('reminders')
  return Array.isArray(list) ? list.flatMap((r) => parseReminder(r) ?? []) : []
}

export const saveAlarmSettings = (s: AlarmSettings) => write('alarm_settings', s)
export const saveDeviceSettings = (s: DeviceSettings) => write('device_settings', s)
export const saveReminders = (list: Reminder[]) => write('reminders', list)
