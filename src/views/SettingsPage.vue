<script setup lang="ts">
import {
  IonButton, IonCard, IonCardContent, IonCardHeader, IonCardTitle, IonContent, IonHeader, IonInput, IonItem,
  IonLabel, IonNote, IonPage, IonRadio, IonRadioGroup, IonText, IonTitle, IonToggle, IonToolbar,
} from '@ionic/vue'
import { computed, onUnmounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { useHeartRate } from '../composables/useHeartRate'
import { useSettings } from '../composables/useSettings'
import { isChildAge, MAX_AGE, suggestMaxBpm } from '../services/ageEstimate'
import { HeartRate, isValidThreshold, type FoundDevice } from '../services/monitoring'

const { status, start } = useHeartRate()
const router = useRouter()
const { alarm, device, ready, setAlarm, setDevice } = useSettings()

// Kept as text: Vue turns '' into 0 on an input that previously held a number.
const fromSaved = () => ({ maxBpm: String(alarm.maxBpm), warningMargin: alarm.warningMargin })
const form = reactive(fromSaved())
ready.then(() => Object.assign(form, fromSaved()))
const message = ref('')
const found = ref<FoundDevice[]>([])
const scanError = ref('')

// A new age fills in the suggested maximum, which the parent can still change.
const age = ref('')
ready.then(() => { age.value = String(alarm.age ?? '') })
const suggestion = computed(() => suggestMaxBpm(Number(age.value)))
function applyAge(event: any) {
  age.value = String(event.detail.value ?? '')
  message.value = ''
  if (suggestion.value) form.maxBpm = String(suggestion.value)
}

async function saveThresholds() {
  if (!isChildAge(Number(age.value))) {
    message.value = `Enter the child's age, from 1 to ${MAX_AGE}.`
    return
  }
  const next = { maxBpm: Number(form.maxBpm), warningMargin: form.warningMargin, age: Number(age.value) }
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

// Tapping a sensor is the explicit user action that starts monitoring; Home shows progress and errors.
async function select(id: string) {
  await setDevice({ lastDeviceId: id, demoMode: false })
  await HeartRate.stopScan().catch(() => {})
  found.value = []
  await ready
  await start({ ...alarm, demoMode: false, deviceId: id })
  router.push('/home')
}
</script>

<template>
  <IonPage>
    <IonHeader><IonToolbar><IonTitle>Settings</IonTitle></IonToolbar></IonHeader>
    <IonContent>
      <div class="page">
        <IonCard>
          <IonCardHeader><IonCardTitle class="title">Demonstration thresholds</IonCardTitle></IonCardHeader>
          <IonCardContent>
            <p class="current">
              In use now: warning at <strong>{{ alarm.maxBpm - alarm.warningMargin }} BPM</strong>,
              maximum <strong>{{ alarm.maxBpm }} BPM</strong>.
            </p>
            <p class="field-label">Child's age (required)</p>
            <IonInput
              :value="age" type="number" inputmode="numeric" fill="outline" aria-label="Child's age, required"
              :placeholder="`1 to ${MAX_AGE} years`" @ion-input="applyAge"
            />
            <p v-if="suggestion" class="note">
              Suggested maximum: <strong class="suggested">{{ suggestion }} BPM</strong>
            </p>
            <p v-else-if="age" class="note">
              <IonText color="danger">Age must be from 1 to {{ MAX_AGE }}.</IonText>
            </p>

            <p class="field-label">Maximum BPM</p>
            <IonInput
              v-model="form.maxBpm" type="number" inputmode="numeric" fill="outline" aria-label="Maximum BPM"
            />
            <p class="note">
              Filled in from the age. You can change it. This is an estimate, not medical advice.
            </p>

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
            <p class="hint">Tap a sensor to connect and start monitoring. Wear the chest strap while scanning. Do not pair it in Android Bluetooth settings.</p>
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
.field-label { margin: 1rem 0 0.375rem; font-weight: 600; color: var(--ion-text-color, #000); }
.note { margin: 0.375rem 0 0; font-size: 0.8rem; }
.suggested { color: var(--ion-color-primary); font-size: 1.1rem; }
.hint { margin: 16px 0 8px; }
ion-item { --padding-start: 0; --inner-padding-end: 0; }
</style>
