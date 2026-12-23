<script setup lang="ts">
import {
  IonBadge, IonButton, IonCard, IonCardContent, IonContent, IonHeader, IonIcon, IonPage, IonText,
  IonTitle, IonToolbar,
} from '@ionic/vue'
import { alarmOutline, bluetoothOutline } from 'ionicons/icons'
import { computed } from 'vue'
import HeartVisual from '../components/HeartVisual.vue'
import { useHeartRate } from '../composables/useHeartRate'
import { useReminders } from '../composables/useReminders'
import { useSettings } from '../composables/useSettings'
import { format12 } from '../services/schedule'
import { trend } from '../services/trend'

const { status, error, history, start, stop } = useHeartRate()
const { next } = useReminders()
const { alarm, device, ready } = useSettings()

const STATES = {
  unavailable: ['Unavailable', 'medium'],
  normal: ['Below warning', 'success'],
  warning: ['Warning reached', 'warning'],
  maximum: ['Maximum reached', 'danger'],
} as const
const state = computed(() => STATES[status.value?.warningState ?? 'unavailable'])
const limits = computed(() => (status.value?.running ? status.value : alarm))
const demo = computed(() => (status.value?.running ? status.value.demoMode : device.demoMode))
const connection = computed(() => status.value?.connection ?? 'disconnected')

const chart = computed(() =>
  status.value?.running && status.value.bpm !== null
    ? trend(history.value, [limits.value.maxBpm - limits.value.warningMargin, limits.value.maxBpm], 300, 80)
    : null)

// format12 rather than the device locale, so Home matches the Reminders screen.
const when = (at: Date) =>
  `${at.toLocaleDateString([], { weekday: 'short', day: 'numeric', month: 'short' })}, ${format12(`${at.getHours()}:${String(at.getMinutes()).padStart(2, '0')}`)}`

async function startMonitoring() {
  await ready
  await start({ ...alarm, demoMode: device.demoMode, deviceId: device.lastDeviceId })
}
</script>

<template>
  <IonPage>
    <IonHeader><IonToolbar><IonTitle>Parental Pulse Control</IonTitle></IonToolbar></IonHeader>
    <IonContent>
      <div class="page">
        <div class="column">
          <div v-if="demo" class="ion-text-center">
            <IonBadge color="warning">DEMO MODE: SIMULATED DATA</IonBadge>
          </div>

          <HeartVisual :bpm="status?.running ? status.bpm : null" :state="status?.warningState ?? 'unavailable'" />

          <IonCard>
            <IonCardContent>
              <div class="pulse">
                <span>Pulse rate</span>
                <span><span class="bpm">{{ status?.bpm ?? '--' }}</span> BPM</span>
              </div>
              <IonText :color="state[1]"><p class="state">{{ state[0] }}</p></IonText>
              <template v-if="chart">
                <div class="chart">
                  <svg class="trend" viewBox="0 0 300 80" preserveAspectRatio="none" role="img" aria-label="Recent heart rate trend with warning and maximum lines">
                    <line v-for="(y, i) in chart.limits" :key="i" :class="i ? 'at-maximum' : 'at-warning'" x1="0" x2="300" :y1="y" :y2="y" />
                    <polyline :points="chart.points" />
                  </svg>
                  <!-- HTML, not SVG text, because the drawing is stretched. -->
                  <span
                    v-for="(y, i) in chart.limits" :key="i" :class="['limit', i ? 'at-maximum' : 'at-warning']"
                    :style="{ top: `${(y / 80) * 100}%` }"
                  >{{ i ? limits.maxBpm : limits.maxBpm - limits.warningMargin }}</span>
                </div>
                <p class="range">Lowest {{ Math.min(...history) }} · Highest {{ Math.max(...history) }} BPM (last {{ history.length }} readings)</p>
              </template>
              <p v-else class="no-trend">The trend line appears while there are live readings.</p>
            </IonCardContent>
          </IonCard>
        </div>

        <div class="column">
          <div class="tiles">
            <IonCard>
              <IonCardContent>
                <p>Warning at</p>
                <IonText color="warning"><div class="value">{{ limits.maxBpm - limits.warningMargin }}</div></IonText>
                <p>BPM</p>
              </IonCardContent>
            </IonCard>
            <IonCard>
              <IonCardContent>
                <p>Maximum</p>
                <IonText color="danger"><div class="value">{{ limits.maxBpm }}</div></IonText>
                <p>BPM</p>
              </IonCardContent>
            </IonCard>
          </div>

          <IonCard>
            <IonCardContent class="row">
              <IonIcon :icon="bluetoothOutline" :color="connection === 'connected' ? 'success' : 'medium'" />
              <div>
                <p>Sensor</p>
                <strong class="capitalize">{{ connection }}</strong>
              </div>
            </IonCardContent>
          </IonCard>

          <IonCard>
            <IonCardContent class="row">
              <IonIcon :icon="alarmOutline" color="primary" />
              <div>
                <p>Next reminder</p>
                <strong>{{ next?.title ?? 'None scheduled' }}</strong>
                <p v-if="next">
                  {{ when(next.at) }}
                </p>
              </div>
            </IonCardContent>
          </IonCard>

          <div>
            <IonText v-if="error" color="danger"><p class="ion-text-center">{{ error }}</p></IonText>
            <IonButton v-if="status?.running" expand="block" size="large" color="medium" @click="stop">
              Stop monitoring
            </IonButton>
            <IonButton v-else expand="block" size="large" @click="startMonitoring">Start monitoring</IonButton>
          </div>

          <IonText color="medium">
            <p class="ion-text-center"><small>Educational demonstration. Not a medical device.</small></p>
          </IonText>
        </div>
      </div>
    </IonContent>
  </IonPage>
</template>

<style scoped>
.pulse { display: flex; justify-content: space-between; align-items: baseline; gap: 1rem; font-size: 1rem; }
.bpm { font-size: clamp(3.5rem, 15vmin, 6rem); font-weight: 600; line-height: 1; color: var(--ion-text-color); }
.state { font-size: 1.1rem; font-weight: 600; text-align: center; margin: 0.75rem 0; }
.chart { position: relative; }
.trend { display: block; width: calc(100% - 2.5rem); height: 12rem; overflow: visible; }
.limit { position: absolute; right: 0; transform: translateY(-50%); font-size: 0.85rem; font-weight: 600; }
span.at-warning { color: var(--ion-color-warning); }
span.at-maximum { color: var(--ion-color-danger); }
.range { text-align: center; font-size: 0.8rem; opacity: 0.7; margin: 0.75rem 0 0; }
.trend polyline { fill: none; stroke: var(--ion-color-primary); stroke-width: 2; stroke-linejoin: round; stroke-linecap: round; vector-effect: non-scaling-stroke; }
.trend line { stroke-width: 1.5; stroke-dasharray: 6 4; vector-effect: non-scaling-stroke; }
.at-warning { stroke: var(--ion-color-warning); }
.at-maximum { stroke: var(--ion-color-danger); }
.no-trend { text-align: center; font-size: 0.8rem; opacity: 0.6; }
.tiles { display: grid; grid-template-columns: 1fr 1fr; gap: 1rem; text-align: center; }
.value { font-size: clamp(2rem, 8vmin, 3.5rem); font-weight: 700; line-height: 1.4; }
.row { display: flex; align-items: center; gap: 1rem; }
.row ion-icon { font-size: 1.75rem; flex-shrink: 0; }
.capitalize { text-transform: capitalize; }
</style>
