<script setup lang="ts">
import {
  IonButton, IonDatetime, IonIcon, IonInput, IonModal, IonSegment, IonSegmentButton, IonText,
} from '@ionic/vue'
import { timeOutline } from 'ionicons/icons'
import { computed, reactive, ref, watch } from 'vue'
import { to12, to24, type Time12 } from '../services/schedule'

// v-model is 24-hour "HH:mm", or "" while the typed time is incomplete or invalid.
const model = defineModel<string>({ required: true })
defineProps<{ label: string }>()

const fields = reactive<Time12>(model.value ? to12(model.value) : { hour: '', minute: '', period: 'AM' })
const picking = ref(false)

watch(fields, () => { model.value = to24(fields) })
watch(model, (value) => { if (value && value !== to24(fields)) Object.assign(fields, to12(value)) })

const problem = computed(() => {
  if (fields.hour && (Number(fields.hour) < 1 || Number(fields.hour) > 12)) return 'Hour must be 1 to 12.'
  if (fields.minute && Number(fields.minute) > 59) return 'Minute must be 00 to 59.'
  return ''
})

function type(part: 'hour' | 'minute', event: any) {
  const digits = String(event.detail.value ?? '').replace(/\D/g, '').slice(0, 2)
  fields[part] = digits
  event.target.value = digits
}

const padMinute = () => { if (fields.minute.length === 1) fields.minute = `0${fields.minute}` }

function picked(event: any) {
  const time = /(\d{2}:\d{2})/.exec(String(event.detail.value))?.[1]
  if (time) model.value = time
  picking.value = false
}
</script>

<template>
  <div class="field">
    <p>{{ label }}</p>
    <div class="row">
      <IonInput
        :value="fields.hour" inputmode="numeric" :maxlength="2" fill="outline" placeholder="08"
        :aria-label="`${label} hour`" @ion-input="type('hour', $event)"
      />
      <strong>:</strong>
      <IonInput
        :value="fields.minute" inputmode="numeric" :maxlength="2" fill="outline" placeholder="00"
        :aria-label="`${label} minute`" @ion-input="type('minute', $event)" @ion-blur="padMinute"
      />
      <IonSegment v-model="fields.period" mode="ios" class="period">
        <IonSegmentButton value="AM">AM</IonSegmentButton>
        <IonSegmentButton value="PM">PM</IonSegmentButton>
      </IonSegment>
      <IonButton fill="clear" :aria-label="`Pick ${label} from a clock`" @click="picking = true">
        <IonIcon slot="icon-only" :icon="timeOutline" />
      </IonButton>
    </div>
    <IonText v-if="problem" color="danger"><p>{{ problem }}</p></IonText>

    <IonModal class="picker" :is-open="picking" @did-dismiss="picking = false">
      <IonDatetime
        presentation="time" hour-cycle="h12" :prefer-wheel="true" :show-default-buttons="true"
        :value="`2000-01-01T${model || '08:00'}:00`" @ion-change="picked" @ion-cancel="picking = false"
      />
    </IonModal>
  </div>
</template>

<style scoped>
.field { flex: 1; min-width: 0; }
.field p { margin: 0 0 0.25rem; }
.row { display: flex; align-items: center; gap: 0.375rem; }
.row ion-input { width: 3.25rem; flex: 0 0 auto; text-align: center; }
.row ion-button { margin: 0; --padding-start: 0.25rem; --padding-end: 0.25rem; }
.period { flex: 0 1 7rem; min-width: 0; margin: 0 auto; }
.period ion-segment-button { min-width: 0; min-height: 3rem; font-size: 1rem; --padding-start: 0; --padding-end: 0; }
</style>
