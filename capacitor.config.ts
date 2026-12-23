import type { CapacitorConfig } from '@capacitor/cli'

const config: CapacitorConfig = {
  appId: 'com.mantulicious.parentalpulsecontrol',
  appName: 'Parental Pulse Control',
  webDir: 'dist',
  // Dark app: light status bar icons, and no white flash before the page loads.
  android: { backgroundColor: '#0b0b12' },
  plugins: { SystemBars: { style: 'DARK' } },
}

export default config
