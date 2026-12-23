<script setup lang="ts">
import {
  IonAlert, IonButton, IonButtons, IonCard, IonCardContent, IonChip, IonContent, IonFab, IonFabButton, IonFooter, IonHeader, IonIcon, IonInput, IonItem,
  IonLabel, IonModal, IonPage, IonSegment, IonSegmentButton, IonText, IonTitle, IonToggle, IonToolbar, onIonViewDidEnter,
} from '@ionic/vue'
import { add, addCircleOutline, alarmOutline, close, closeCircle, trashOutline } from 'ionicons/icons'
import { ref, watch } from 'vue'
import TimeField from '../components/TimeField.vue'
import { useReminders } from '../composables/useReminders'
import { format12, MAX_TIMES, type Reminder } from '../services/schedule'

const { reminders, error, needsAccess, allow, save, remove } = useReminders()

// Asked once per app start.
const asking = ref(false)
let asked = false
onIonViewDidEnter(async () => {
  if (asked) return
  asked = true
  asking.value = await needsAccess()
})
const askButtons = [{ text: 'Not now', role: 'cancel' }, { text: 'Allow', handler: () => { allow() } }]
const editing = ref<Reminder | null>(null)
// A message about old input should not linger while the user corrects it.
watch(editing, () => { error.value = '' }, { deep: true })

function open(reminder?: Reminder) {
  error.value = ''
  editing.value = reminder
    ? { ...reminder, times: [...reminder.times] }
    : { id: 0, title: '', times: ['08:00'], repeat: 'daily', enabled: true }
}

async function submit() {
  if (editing.value && (await save(editing.value))) editing.value = null
}
</script>

<template>
  <IonPage>
    <IonHeader><IonToolbar><IonTitle>Reminders</IonTitle></IonToolbar></IonHeader>
    <IonContent>
      <div class="page">
      <IonText v-if="error && !editing" color="danger"><p class="ion-padding-horizontal">{{ error }}</p></IonText>
      <div v-if="!reminders.length" class="empty">
        <IonIcon :icon="alarmOutline" />
        <p>No reminders yet.<br />Tap + to add one.</p>
      </div>
        <IonCard v-for="r in reminders" :key="r.id">
        <IonItem lines="none">
          <IonLabel @click="open(r)">
            <h2><strong>{{ r.title }}</strong></h2>
            <p>{{ r.repeat === 'daily' ? 'Every day' : `Once on ${r.date}` }} · {{ r.times.length }}× a day</p>
            <IonChip v-for="time in r.times" :key="time" color="primary">{{ format12(time) }}</IonChip>
          </IonLabel>
          <IonToggle
            slot="end" :checked="r.enabled" :aria-label="`Enable ${r.title}`"
            @ion-change="$event.detail.checked !== r.enabled && save({ ...r, enabled: $event.detail.checked })
              .then((ok) => { if (!ok) $event.target.checked = r.enabled })"
          />
          <IonButton slot="end" fill="clear" color="danger" :aria-label="`Delete ${r.title}`" @click="remove(r.id)">
            <IonIcon slot="icon-only" :icon="trashOutline" />
          </IonButton>
        </IonItem>
        </IonCard>
      </div>
      <IonAlert
        :is-open="asking" header="Allow reminders"
        message="To remind you on time, the app needs permission for notifications and for alarms and reminders."
        :buttons="askButtons" @did-dismiss="asking = false"
      />
      <IonFab slot="fixed" vertical="bottom" horizontal="end">
        <IonFabButton aria-label="Add reminder" @click="open()"><IonIcon :icon="add" /></IonFabButton>
      </IonFab>

      <IonModal class="sheet" :is-open="!!editing" @did-dismiss="editing = null">
        <IonHeader>
          <IonToolbar>
            <IonTitle>{{ editing?.id ? 'Edit reminder' : 'New reminder' }}</IonTitle>
            <IonButtons slot="end">
              <IonButton aria-label="Close" @click="editing = null"><IonIcon slot="icon-only" :icon="close" /></IonButton>
            </IonButtons>
          </IonToolbar>
          <IonToolbar v-if="editing">
            <IonSegment v-model="editing.repeat" mode="ios" class="repeat">
              <IonSegmentButton value="daily"><IonLabel>Every day</IonLabel></IonSegmentButton>
              <IonSegmentButton value="once"><IonLabel>One day only</IonLabel></IonSegmentButton>
            </IonSegment>
          </IonToolbar>
        </IonHeader>
        <IonContent v-if="editing">
          <div class="form">
            <IonCard>
              <IonCardContent>
                <IonInput
                  v-model="editing.title" label="Medicine name" label-placement="stacked" fill="outline"
                  :maxlength="60" placeholder="e.g. Vitamin C"
                />
                <IonInput
                  v-if="editing.repeat === 'once'" v-model="editing.date" type="date" label="Date"
                  label-placement="stacked" fill="outline" class="ion-margin-top"
                />
              </IonCardContent>
            </IonCard>

            <IonCard>
              <IonCardContent>
                <p><strong>Times to take it</strong></p>
                <!-- Key includes the count so rows are rebuilt, not reused, when one is added or removed. -->
                <div v-for="(_, i) in editing.times" :key="`${editing.times.length}-${i}`" class="time-row">
                  <TimeField v-model="editing.times[i]" :label="`Time ${i + 1}`" />
                  <IonButton
                    v-if="editing.times.length > 1" fill="clear" color="medium"
                    :aria-label="`Remove time ${i + 1}`" @click="editing.times.splice(i, 1)"
                  >
                    <IonIcon slot="icon-only" :icon="closeCircle" />
                  </IonButton>
                </div>
                <IonButton
                  v-if="editing.times.length < MAX_TIMES" fill="outline" expand="block" class="ion-margin-top"
                  @click="editing.times.push('')"
                >
                  <IonIcon slot="start" :icon="addCircleOutline" />
                  Add another time
                </IonButton>
              </IonCardContent>
            </IonCard>
          </div>
        </IonContent>
        <IonFooter>
          <IonToolbar>
            <IonText v-if="error" color="danger"><p class="ion-text-center">{{ error }}</p></IonText>
            <div class="actions">
              <IonButton fill="outline" color="medium" size="large" @click="editing = null">Cancel</IonButton>
              <IonButton size="large" @click="submit">Save</IonButton>
            </div>
          </IonToolbar>
        </IonFooter>
      </IonModal>
    </IonContent>
  </IonPage>
</template>

<style scoped>
.page { grid-template-columns: repeat(auto-fill, minmax(min(20rem, 100%), 1fr)); }
.page ion-item { padding: 0.375rem 0; }
.empty { grid-column: 1 / -1; text-align: center; padding: 4rem 1rem; color: var(--ion-color-medium); }
.empty ion-icon { font-size: 3.5rem; }
.form { display: flex; flex-direction: column; gap: 1rem; padding: 1rem; }
.form ion-card { margin: 0; }
.repeat { width: calc(100% - 2.5rem); margin: 0.25rem auto 0.75rem; }
.repeat ion-segment-button { min-height: 3.5rem; font-size: 1rem; }
.time-row { display: flex; align-items: flex-end; margin-top: 0.75rem; }
.time-row > ion-button { margin: 0 0 0.625rem; --padding-start: 0.25rem; --padding-end: 0; }
.actions { display: grid; grid-template-columns: 1fr 1fr; gap: 0.75rem; padding: 0.25rem 1rem; }
</style>
