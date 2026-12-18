import { reactive } from 'vue'
import {
  loadAlarmSettings, loadDeviceSettings, saveAlarmSettings, saveDeviceSettings,
  type AlarmSettings, type DeviceSettings,
} from '../services/preferences'

const alarm = reactive<AlarmSettings>({ maxBpm: 180, warningMargin: 30 })
const device = reactive<DeviceSettings>({ lastDeviceId: null, demoMode: true })
const ready = Promise.all([loadAlarmSettings(), loadDeviceSettings()]).then(([a, d]) => {
  Object.assign(alarm, a)
  Object.assign(device, d)
})

export function useSettings() {
  return {
    alarm,
    device,
    ready,
    async setAlarm(s: AlarmSettings) {
      await saveAlarmSettings(s)
      Object.assign(alarm, s)
    },
    async setDevice(s: Partial<DeviceSettings>) {
      Object.assign(device, s)
      await saveDeviceSettings({ ...device })
    },
  }
}
