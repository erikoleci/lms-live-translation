<template>
  <v-dialog v-model="open" max-width="480">
    <v-card class="pa-2">
      <v-card-title class="text-h6 font-weight-bold">{{ user ? 'Ndrysho të dhënat' : isAdminRole ? 'Admin i ri' : 'Mësues i ri' }}</v-card-title>
      <form novalidate @submit.prevent="submit">
        <v-card-text>
          <p v-if="!user" class="z-soft text-body-2 mb-4">
            Pas krijimit merrni një fjalëkalim të përkohshëm për t'ia dërguar {{ isAdminRole ? 'administratorit' : 'mësuesit' }}.
          </p>
          <v-text-field v-model="form.fullName" label="Emri dhe mbiemri" autocomplete="off" maxlength="255" autofocus hide-details class="mb-4" />
          <v-text-field v-model="form.email" label="Email" type="email" inputmode="email" autocapitalize="none" autocomplete="off" hide-details class="mb-4" />
          <v-text-field v-if="isAdminRole" v-model="form.institution" label="Institucioni" placeholder="p.sh. Universiteti i Tiranës" maxlength="255" hide-details />
          <v-alert v-if="error" type="error" variant="tonal" density="compact" class="mt-4" role="alert">{{ error }}</v-alert>
        </v-card-text>
        <v-card-actions class="px-6 pb-4">
          <v-spacer />
          <v-btn variant="text" @click="open = false">Anulo</v-btn>
          <v-btn type="submit" color="primary" variant="flat" class="px-5" :loading="saving">{{ user ? 'Ruaj' : 'Krijo llogarinë' }}</v-btn>
        </v-card-actions>
      </form>
    </v-card>
  </v-dialog>
</template>

<script setup>
import { ref, computed, watch } from 'vue'
import { usersApi } from '../../services/accountApi.js'
import { apiErrorMessage } from '../../services/api.js'

const open = defineModel({ type: Boolean })
const props = defineProps({ role: String, user: Object })
/** created: { user, temporaryPassword }, updated: user */
const emit = defineEmits(['created', 'updated'])

const isAdminRole = computed(() => props.role === 'ADMIN')
const form = ref({})
const saving = ref(false)
const error = ref('')

watch(open, (isOpen) => {
  if (!isOpen) return
  error.value = ''
  form.value = { fullName: props.user?.fullName ?? '', email: props.user?.email ?? '', institution: props.user?.institution ?? '' }
})

async function submit() {
  saving.value = true
  error.value = ''
  const payload = { ...form.value }
  if (!isAdminRole.value) delete payload.institution
  try {
    if (props.user) emit('updated', await usersApi.update(props.user.id, payload))
    else emit('created', await usersApi.create(payload))
    open.value = false
  } catch (e) {
    error.value = apiErrorMessage(e, 'Llogaria nuk u ruajt. Provoni përsëri.')
  } finally {
    saving.value = false
  }
}
</script>
