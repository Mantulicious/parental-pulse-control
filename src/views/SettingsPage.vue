<script setup lang="ts">
import {
  IonButton, IonCard, IonCardContent, IonCardHeader, IonCardTitle, IonContent, IonHeader, IonInput, IonItem,
  IonLabel, IonNote, IonPage, IonRadio, IonRadioGroup, IonText, IonTitle, IonToggle, IonToolbar,
} from '@ionic/vue'
import { onUnmounted, reactive, ref } from 'vue'
import { useHeartRate } from '../composables/useHeartRate'
import { useSettings } from '../composables/useSettings'
import { HeartRate, isValidThreshold, type FoundDevice } from '../services/monitoring'

const { status } = useHeartRate()
const { alarm, device, ready, setAlarm, setDevice } = useSettings()

const form = reactive<{ maxBpm: number | string; warningMargin: 20 | 30 }>({ ...alarm })
ready.then(() => Object.assign(form, alarm))
const message = ref('')
const found = ref<FoundDevice[]>([])
const scanError = ref('')

async function saveThresholds() {
  const next = { maxBpm: Number(form.maxBpm), warningMargin: form.warningMargin }
  if (!isValidThreshold(next.maxBpm, next.warningMargin)) {
    message.value = 'Enter a whole number from 60 to 250.'
    return
  }
  try {
    await setAlarm(next)
    if (status.value?.running) await HeartRate.updateConfig(next)
    message.value = 'Saved.'
  } catch (e) {
    message.value = String(e)
  }
}

const listener = HeartRate.addListener('deviceFound', (d) => { found.value.push(d) })
onUnmounted(() => { listener.then((l) => l.remove()).catch(() => {}) })

async function scan() {
  found.value = []
  scanError.value = ''
  try {
    await HeartRate.scanDevices()
  } catch (e) {
    scanError.value = e instanceof Error ? e.message : String(e)
  }
}

async function select(id: string) {
  await setDevice({ lastDeviceId: id })
  await HeartRate.stopScan().catch(() => {})
  found.value = []
}
</script>

<template>
  <IonPage>
    <IonHeader><IonToolbar><IonTitle>Settings</IonTitle></IonToolbar></IonHeader>
    <IonContent color="light">
      <div class="page">
        <IonCard>
          <IonCardHeader><IonCardTitle class="title">Demonstration thresholds</IonCardTitle></IonCardHeader>
          <IonCardContent>
            <p class="current">
              In use now: warning at <strong>{{ alarm.maxBpm - alarm.warningMargin }} BPM</strong>,
              maximum <strong>{{ alarm.maxBpm }} BPM</strong>.
            </p>
            <IonInput
              v-model="form.maxBpm" type="number" inputmode="numeric" label="Maximum BPM"
              label-placement="stacked" fill="outline"
            />
            <p class="hint"><strong>When should the early warning sound?</strong></p>
            <IonRadioGroup v-model="form.warningMargin">
              <IonItem v-for="margin in [20, 30]" :key="margin">
                <IonRadio :value="margin" justify="start" label-placement="end">
                  {{ margin }} BPM before the maximum
                  <p v-if="Number(form.maxBpm) > margin">Warns at {{ Number(form.maxBpm) - margin }} BPM</p>
                </IonRadio>
              </IonItem>
            </IonRadioGroup>
            <IonButton expand="block" class="ion-margin-top" @click="saveThresholds">Save thresholds</IonButton>
            <p v-if="message" class="ion-text-center">{{ message }}</p>
          </IonCardContent>
        </IonCard>

        <IonCard>
          <IonCardHeader><IonCardTitle class="title">Sensor</IonCardTitle></IonCardHeader>
          <IonCardContent>
            <IonItem lines="full">
              <IonToggle
                :checked="device.demoMode" :disabled="status?.running"
                @ion-change="setDevice({ demoMode: $event.detail.checked })"
              >Demo mode (simulated data)</IonToggle>
            </IonItem>
            <IonItem lines="none">
              <IonLabel>Selected sensor</IonLabel>
              <IonNote slot="end">{{ device.lastDeviceId ?? 'None' }}</IonNote>
            </IonItem>
            <IonButton
              expand="block" fill="outline" class="ion-margin-top" :disabled="status?.running" @click="scan"
            >Scan for sensors</IonButton>
            <IonText color="danger"><p v-if="scanError">{{ scanError }}</p></IonText>
            <IonItem v-for="d in found" :key="d.deviceId" button @click="select(d.deviceId)">
              <IonLabel>{{ d.name }}<p>{{ d.deviceId }}</p></IonLabel>
            </IonItem>
            <p class="hint">Wear the chest strap while scanning. Do not pair it in Android Bluetooth settings.</p>
          </IonCardContent>
        </IonCard>

        <IonCard>
          <IonCardHeader><IonCardTitle class="title">Monitoring limitations</IonCardTitle></IonCardHeader>
          <IonCardContent>
            <p>Educational demonstration, not a medical device. Do not rely on it for emergencies.</p>
            <p class="hint">Monitoring does not restart after a force-stop or reboot, and battery saving may stop it.</p>
            <p class="hint">Sound follows your volume, notification and Do Not Disturb settings.</p>
          </IonCardContent>
        </IonCard>
      </div>
    </IonContent>
  </IonPage>
</template>

<style scoped>
.title { font-size: 1.125rem; }
.current { margin: 0 0 1rem; }
.hint { margin: 16px 0 8px; }
ion-item { --padding-start: 0; --inner-padding-end: 0; }
</style>
