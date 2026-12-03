<template>
  <v-chip :color="color" size="x-small" variant="tonal" role="status" :aria-label="`Lidhja: ${label}`">
    <template #prepend>
      <v-icon size="8" class="mr-1">mdi-circle</v-icon>
    </template>
    {{ label }}
  </v-chip>
</template>

<script setup>
import { computed } from 'vue'
const props = defineProps({ status: String })
const color = computed(() => ({ CONNECTED: 'success', DISCONNECTED: 'error', RECONNECTING: 'warning', CONNECTING: 'info', UNAUTHORIZED: 'error' }[props.status] ?? 'grey'))
const label = computed(() => ({ CONNECTED: 'Lidhur', DISCONNECTED: 'Pa lidhje', RECONNECTING: 'Po rilidhet…', CONNECTING: 'Po lidhet…', UNAUTHORIZED: 'Pa autorizim' }[props.status] ?? props.status))
</script>
