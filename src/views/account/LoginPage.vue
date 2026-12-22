<template>
  <AccountFrame>
    <h1 class="title">Hyr në llogari</h1>
    <p class="z-soft mb-8">Për mësues dhe administratorë.</p>

    <form novalidate @submit.prevent="submit">
      <v-text-field v-model="email" label="Email" type="email" name="email" autocomplete="username" inputmode="email"
        autocapitalize="none" autofocus hide-details class="mb-4" />
      <v-text-field v-model="password" label="Fjalëkalimi" name="password" autocomplete="current-password" hide-details
        :type="visible ? 'text' : 'password'">
        <template #append-inner>
          <v-btn :icon="visible ? 'mdi-eye-off-outline' : 'mdi-eye-outline'" variant="text" size="small"
            :aria-label="visible ? 'Fshih fjalëkalimin' : 'Shfaq fjalëkalimin'" @click="visible = !visible" />
        </template>
      </v-text-field>

      <v-alert v-if="error" type="error" variant="tonal" density="compact" class="mt-4" role="alert">{{ error }}</v-alert>
      <v-btn type="submit" color="primary" size="x-large" variant="flat" block class="mt-6" :loading="loading">Hyr</v-btn>
    </form>

    <p class="z-soft text-body-2 mt-6">
      Keni harruar fjalëkalimin ose nuk keni llogari? Kërkojini administratorit të institucionit tuaj.
    </p>
    <hr class="rule" />
    <p class="mb-3">Jeni student? Nuk ju duhet llogari.</p>
    <v-btn to="/student/join" variant="outlined" size="large" block>Hyr me kodin e leksionit</v-btn>
  </AccountFrame>
</template>

<script setup>
import { ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import AccountFrame from './AccountFrame.vue'
import { useAuthStore } from '../../stores/auth.js'
import { apiErrorMessage } from '../../services/api.js'

const auth = useAuthStore()
const route = useRoute()
const router = useRouter()
const email = ref('')
const password = ref('')
const visible = ref(false)
const loading = ref(false)
const error = ref('')

async function submit() {
  if (!email.value.trim() || !password.value) {
    error.value = 'Shkruani email-in dhe fjalëkalimin.'
    return
  }
  loading.value = true
  error.value = ''
  try {
    const user = await auth.login(email.value.trim(), password.value)
    if (user.mustChangePassword) return router.replace('/password')
    const next = String(route.query.next ?? '')
    // Only in-app paths; the router sends people away from screens their role can't open.
    router.replace(next.startsWith('/') && !next.startsWith('//') ? next : auth.homePath)
  } catch (e) {
    error.value = apiErrorMessage(e, 'Hyrja nuk u krye. Provoni përsëri.')
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.title { font: 700 2.125rem/1.15 var(--z-display); margin: 0 0 6px; }
.rule { border: 0; border-top: 1px solid var(--z-line); margin: 28px 0 24px; }
</style>
