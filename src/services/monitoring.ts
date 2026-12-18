import { registerPlugin, type PluginListenerHandle } from '@capacitor/core'

export interface MonitoringConfig {
  maxBpm: number
  warningMargin: 20 | 30
  demoMode: boolean
  deviceId?: string | null
}

export interface MonitoringStatus {
  running: boolean
  demoMode: boolean
  connection: 'disconnected' | 'connecting' | 'connected'
  bpm: number | null // null = unavailable or older than 5 s
  warningState: 'unavailable' | 'normal' | 'warning' | 'maximum'
  maxBpm: number
  warningMargin: number
  message?: string // monitoringError only
}

export interface FoundDevice {
  deviceId: string
  name: string
}

type StatusEvent = 'heartRate' | 'connectionState' | 'warning' | 'monitoringError'

interface HeartRatePlugin {
  startMonitoring(config: MonitoringConfig): Promise<void>
  stopMonitoring(): Promise<void>
  updateConfig(config: Pick<MonitoringConfig, 'maxBpm' | 'warningMargin'>): Promise<void>
  getStatus(): Promise<MonitoringStatus>
  scanDevices(): Promise<void>
  stopScan(): Promise<void>
  addListener(event: StatusEvent, cb: (status: MonitoringStatus) => void): Promise<PluginListenerHandle>
  addListener(event: 'deviceFound', cb: (device: FoundDevice) => void): Promise<PluginListenerHandle>
}

export const HeartRate = registerPlugin<HeartRatePlugin>('HeartRate')

// Same rule as WarningEngine.isValid in Kotlin.
export const isValidThreshold = (maxBpm: number, warningMargin: number) =>
  Number.isInteger(maxBpm) && maxBpm >= 60 && maxBpm <= 250 &&
  (warningMargin === 20 || warningMargin === 30) && warningMargin < maxBpm
