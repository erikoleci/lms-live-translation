<template>
  <div class="session-controls">
    <div class="d-flex flex-column gap-2">
      <template v-if="status === 'WAITING' || status === 'CREATED'">
        <v-alert type="info" variant="tonal" rounded="lg" density="compact" icon="mdi-qrcode">
          Studentët mund të hyjnë me QR. Shtypni “Fillo” kur të jeni gati.
        </v-alert>
        <v-btn color="success" variant="flat" prepend-icon="mdi-play" :loading="loading" @click="emit('start')">Fillo sesionin</v-btn>
      </template>

      <div v-if="status === 'ACTIVE' || status === 'PAUSED'" class="d-flex gap-2">
        <v-btn
          v-if="status === 'ACTIVE'"
          color="warning" variant="flat" class="flex-grow-1"
          prepend-icon="mdi-pause" :loading="loading" @click="emit('pause')"
        >Pauzë</v-btn>
        <v-btn
          v-if="status === 'PAUSED'"
          color="success" variant="flat" class="flex-grow-1"
          prepend-icon="mdi-play" :loading="loading" @click="emit('resume')"
        >Vazhdo</v-btn>
        <v-btn
          color="error" variant="tonal" class="flex-grow-1"
          prepend-icon="mdi-stop" :loading="loading" @click="confirmEnd = true"
        >Përfundo</v-btn>
      </div>

      <v-chip
        v-if="['ENDED', 'EXPIRED', 'FAILED'].includes(status)"
        color="default" variant="tonal"
        prepend-icon="mdi-check-circle" class="justify-center"
      >Sesioni ka përfunduar</v-chip>
    </div>

    <v-dialog v-model="confirmEnd" max-width="400">
      <v-card rounded="xl">
        <v-card-title class="pt-6 px-6">
          <v-icon color="error" class="mr-2">mdi-alert</v-icon>
          Të përfundohet sesioni?
        </v-card-title>
        <v-card-text class="px-6">
          Sesioni do të mbyllet për të <strong>{{ participantCount ?? 0 }}</strong> studentët e lidhur dhe transkripti do të finalizohet.
        </v-card-text>
        <v-card-actions class="px-6 pb-6 gap-2">
          <v-spacer />
          <v-btn variant="text" @click="confirmEnd = false">Anulo</v-btn>
          <v-btn color="error" variant="flat" @click="() => { confirmEnd = false; emit('end') }">Përfundo</v-btn>
        </v-card-actions>
      </v-card>
    </v-dialog>
  </div>
</template>

<script setup>
import { ref } from 'vue'

defineProps({
  status: String,
  loading: { type: Boolean, default: false },
  micActive: Boolean,
  muted: Boolean,
  participantCount: Number,
})

const emit = defineEmits(['start', 'pause', 'resume', 'end'])
const confirmEnd = ref(false)
</script>
