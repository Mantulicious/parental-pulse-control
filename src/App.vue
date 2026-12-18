<script setup lang="ts">
import { IonApp, IonIcon, IonLabel, IonPage, IonRouterOutlet, IonTabBar, IonTabButton, IonTabs } from '@ionic/vue'
import { alarmOutline, heartOutline, settingsOutline } from 'ionicons/icons'
</script>

<template>
  <IonApp>
    <IonPage>
      <IonTabs>
        <IonRouterOutlet />
        <IonTabBar slot="bottom">
          <IonTabButton tab="home" href="/home">
            <IonIcon :icon="heartOutline" />
            <IonLabel>Home</IonLabel>
          </IonTabButton>
          <IonTabButton tab="reminders" href="/reminders">
            <IonIcon :icon="alarmOutline" />
            <IonLabel>Reminders</IonLabel>
          </IonTabButton>
          <IonTabButton tab="settings" href="/settings">
            <IonIcon :icon="settingsOutline" />
            <IonLabel>Settings</IonLabel>
          </IonTabButton>
        </IonTabBar>
      </IonTabs>
    </IonPage>
  </IonApp>
</template>
