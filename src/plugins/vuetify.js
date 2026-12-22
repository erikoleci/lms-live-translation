import { createVuetify } from 'vuetify'
import 'vuetify/styles'
import '@mdi/font/css/materialdesignicons.css'

export default createVuetify({
  theme: {
    defaultTheme: 'light',
    themes: {
      light: {
        colors: {
          primary: '#1257FF', secondary: '#0B3BB8', accent: '#00B8D9',
          success: '#0E7C4A', warning: '#A85B00', error: '#C6283A', info: '#0B6FB8',
          surface: '#FFFFFF', background: '#F3F5F8',
          'on-background': '#0C111D', 'on-surface': '#0C111D',
        },
      },
      dark: {
        colors: {
          primary: '#7DA2FF', secondary: '#A9C1FF', accent: '#4DD9F0',
          success: '#4CCB8C', warning: '#F2AE4E', error: '#FF8088', info: '#69B8F5',
          surface: '#131A2B', background: '#0B101C',
          'on-primary': '#0B101C', 'on-background': '#EEF2FA', 'on-surface': '#EEF2FA',
        },
      },
    },
  },
  defaults: {
    VBtn: { rounded: 'pill' },
    VCard: { rounded: 'xl' },
    VTextField: { variant: 'outlined', rounded: 'lg', color: 'primary' },
    VCombobox: { variant: 'outlined', rounded: 'lg', color: 'primary' },
    VAutocomplete: { variant: 'outlined', rounded: 'lg', color: 'primary' },
    VSelect: { variant: 'outlined', rounded: 'lg', color: 'primary' },
    VChip: { rounded: 'lg' },
  },
})
