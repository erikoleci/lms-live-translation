<template>
  <AccountFrame>
    <h1 class="title">{{ forced ? 'Zgjidhni fjalëkalimin tuaj' : 'Ndrysho fjalëkalimin' }}</h1>
    <p class="z-soft mb-8">
      {{ forced ? 'Fjalëkalimi që morët ishte i përkohshëm. Vendosni një që e dini vetëm ju.' : 'Pas ndryshimit, dilni automatikisht nga pajisjet e tjera.' }}
    </p>

    <form novalidate @submit.prevent="submit">
      <input type="text" name="username" autocomplete="username" :value="auth.user?.email" hidden readonly />
      <v-text-field v-model="current" :type="type" :label="forced ? 'Fjalëkalimi i përkohshëm' : 'Fjalëkalimi aktual'"
        autocomplete="current-password" hide-details class="mb-4" autofocus />
      <v-text-field v-model="next" :type="type" label="Fjalëkalimi i ri" autocomplete="new-password"
        hint="Të paktën 10 karaktere" persistent-hint class="mb-2" />
      <v-text-field v-model="repeat" :type="type" label="Përsërit fjalëkalimin e ri" autocomplete="new-password" hide-details />
      <v-checkbox v-model="visible" label="Shfaq fjalëkalimet" density="compact" hide-details color="primary" class="mt-2" />

      <v-alert v-if="error" type="error" variant="tonal" density="compact" class="mt-3" role="alert">{{ error }}</v-alert>
      <v-btn type="submit" color="primary" size="x-large" variant="flat" block class="mt-5" :loading="loading">Ruaj fjalëkalimin</v-btn>
      <v-btn v-if="forced" variant="text" block class="mt-3" @click="signOut">Dil</v-btn>
      <v-btn v-else :to="auth.homePath" variant="text" block class="mt-3">Anulo</v-btn>
    </form>
  </AccountFrame>
</template>

<script setup>
import { ref, computed } from 'vue'
import { useRouter } from 'vue-router'
import AccountFrame from './AccountFrame.vue'
import { useAuthStore } from '../../stores/auth.js'
import { apiErrorMessage } from '../../services/api.js'

const auth = useAuthStore()
const router = useRouter()
const forced = auth.user?.mustChangePassword ?? false
const current = ref('')
const next = ref('')
const repeat = ref('')
const visible = ref(false)
const type = computed(() => (visible.value ? 'text' : 'password'))
const loading = ref(false)
const error = ref('')

async function submit() {
  error.value = ''
  if (next.value.length < 10) { error.value = 'Fjalëkalimi i ri duhet të ketë të paktën 10 karaktere.'; return }
  if (next.value !== repeat.value) { error.value = 'Dy fjalëkalimet e reja nuk janë njësoj.'; return }
  loading.value = true
  try {
    await auth.changePassword(current.value, next.value)
    router.replace(auth.homePath)
  } catch (e) {
    error.value = apiErrorMessage(e, 'Fjalëkalimi nuk u ndryshua. Provoni përsëri.')
  } finally {
    loading.value = false
  }
}

function signOut() {
  auth.logout()
  router.replace('/login')
}
</script>

<style scoped>
.title { font: 700 2.125rem/1.15 var(--z-display); margin: 0 0 6px; }
</style>
