<script setup lang="ts">
import {
  IonBadge, IonButton, IonCard, IonCardContent, IonContent, IonHeader, IonIcon, IonPage, IonText,
  IonTitle, IonToolbar,
} from '@ionic/vue'
import { alarmOutline, bluetoothOutline, heart } from 'ionicons/icons'
import { computed } from 'vue'
import { useHeartRate } from '../composables/useHeartRate'
import { useReminders } from '../composables/useReminders'
import { useSettings } from '../composables/useSettings'

const { status, error, start, stop } = useHeartRate()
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

async function startMonitoring() {
  await ready
  await start({ ...alarm, demoMode: device.demoMode, deviceId: device.lastDeviceId })
}
</script>

<template>
  <IonPage>
    <IonHeader><IonToolbar><IonTitle>Parental Pulse Control</IonTitle></IonToolbar></IonHeader>
    <IonContent color="light">
      <div class="page">
        <div class="column">
          <div v-if="demo" class="ion-text-center">
            <IonBadge color="warning">DEMO MODE: SIMULATED DATA</IonBadge>
          </div>

          <IonCard>
            <IonCardContent class="ion-text-center hero">
              <IonIcon :icon="heart" :color="state[1]" class="hero-icon" />
              <IonText color="dark"><div class="bpm">{{ status?.bpm ?? '--' }}</div></IonText>
              <p>BPM</p>
              <IonBadge :color="state[1]" class="state">{{ state[0] }}</IonBadge>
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
                <IonText color="dark"><strong class="capitalize">{{ connection }}</strong></IonText>
              </div>
            </IonCardContent>
          </IonCard>

          <IonCard>
            <IonCardContent class="row">
              <IonIcon :icon="alarmOutline" color="primary" />
              <div>
                <p>Next reminder</p>
                <IonText color="dark"><strong>{{ next?.title ?? 'None scheduled' }}</strong></IonText>
                <p v-if="next">
                  {{ next.at.toLocaleString([], { weekday: 'short', day: 'numeric', month: 'short', hour: '2-digit', minute: '2-digit' }) }}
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
.hero { padding: 16px; }
.hero p { margin: 0; }
.hero-icon { font-size: 2rem; }
.bpm { font-size: clamp(4rem, 18vmin, 9rem); font-weight: 700; line-height: 1.1; }
.state { font-size: 1rem; padding: 0.5rem 1rem; margin-top: 0.75rem; }
.tiles { display: grid; grid-template-columns: 1fr 1fr; gap: 1rem; text-align: center; }
.value { font-size: clamp(2rem, 8vmin, 3.5rem); font-weight: 700; line-height: 1.4; }
.row { display: flex; align-items: center; gap: 1rem; }
.row ion-icon { font-size: 1.75rem; flex-shrink: 0; }
.capitalize { text-transform: capitalize; }
</style>
