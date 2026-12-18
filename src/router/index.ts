import { createRouter, createWebHistory } from '@ionic/vue-router'
import HomePage from '../views/HomePage.vue'
import RemindersPage from '../views/RemindersPage.vue'
import SettingsPage from '../views/SettingsPage.vue'

export default createRouter({
  history: createWebHistory(import.meta.env.BASE_URL),
  routes: [
    { path: '/', redirect: '/home' },
    { path: '/home', component: HomePage },
    { path: '/reminders', component: RemindersPage },
    { path: '/settings', component: SettingsPage },
  ],
})
