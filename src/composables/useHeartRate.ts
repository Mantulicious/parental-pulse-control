import { ref } from 'vue'
import { HeartRate, isValidThreshold, type MonitoringConfig, type MonitoringStatus } from '../services/monitoring'

const status = ref<MonitoringStatus | null>(null)
const error = ref('')
const history = ref<number[]>([]) // recent live readings for the trend line, memory only
let initialised = false

const fail = (e: unknown) => { error.value = e instanceof Error ? e.message : String(e) }

// The service outlives the WebView, so always ask it rather than trust old state.
const refresh = () => HeartRate.getStatus().then((s) => { status.value = s }).catch(fail)

function init() {
  if (initialised) return
  initialised = true
  for (const event of ['heartRate', 'connectionState', 'warning', 'monitoringError'] as const) {
    HeartRate.addListener(event, (s) => {
      status.value = s
      if (event === 'heartRate' && s.bpm !== null) history.value = [...history.value.slice(-59), s.bpm]
      if (s.message) error.value = s.message
    }).catch(fail)
  }
  document.addEventListener('visibilitychange', () => { if (!document.hidden) refresh() })
  refresh()
}

async function start(config: MonitoringConfig) {
  error.value = ''
  history.value = []
  if (!isValidThreshold(config.maxBpm, config.warningMargin)) return fail('Max BPM must be 60-250 and margin 20 or 30.')
  await HeartRate.startMonitoring(config).catch(fail)
  await refresh()
}

async function stop() {
  await HeartRate.stopMonitoring().catch(fail)
  await refresh()
}

export function useHeartRate() {
  init()
  return { status, error, history, start, stop }
}
