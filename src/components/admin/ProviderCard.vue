<template>
  <v-card rounded="xl" border flat :style="!provider.enabled ? 'opacity:0.6' : ''" class="h-100">
    <v-card-item>
      <template #prepend>
        <v-avatar :color="typeColor" size="40" rounded="lg">
          <v-icon color="white" size="20">{{ typeIcon }}</v-icon>
        </v-avatar>
      </template>
      <v-card-title class="text-body-1 font-weight-bold">{{ provider.displayName }}</v-card-title>
      <v-card-subtitle class="text-caption">{{ provider.providerCode }}</v-card-subtitle>
      <template #append>
        <v-switch
          :model-value="provider.enabled"
          color="success" hide-details density="compact"
          :aria-label="provider.enabled ? 'Çaktivizo' : 'Aktivizo'"
          @update:model-value="emit('toggle', provider.id)"
        />
      </template>
    </v-card-item>

    <v-card-text class="pt-0">
      <div class="d-flex flex-wrap ga-1 mb-3">
        <LanguageBadge v-for="lang in provider.supportedLanguages" :key="lang" :lang="lang" />
      </div>
      <div class="d-flex flex-wrap ga-1 mb-2">
        <v-chip size="x-small" :color="provider.paid ? 'orange' : 'success'" variant="tonal">{{ provider.paid ? 'Me pagesë' : 'Falas' }}</v-chip>
        <v-chip v-if="!provider.implemented" size="x-small" color="grey" variant="tonal">Pa adapter</v-chip>
        <v-chip v-if="provider.credentialsRef" size="x-small" :color="provider.credentialsConfigured ? 'success' : 'error'" variant="tonal"
          :prepend-icon="provider.credentialsConfigured ? 'mdi-key' : 'mdi-key-alert'">
          {{ provider.credentialsConfigured ? 'Çelësi OK' : 'Mungon çelësi' }}
        </v-chip>
      </div>
      <v-row class="text-caption text-medium-emphasis" dense>
        <v-col cols="6"><v-icon size="12" class="mr-1">mdi-sort-numeric-ascending</v-icon>Prioriteti: <strong>{{ provider.priority }}</strong></v-col>
        <v-col cols="6"><v-icon size="12" class="mr-1">mdi-timer-outline</v-icon>Timeout: <strong>{{ provider.timeoutMs / 1000 }}s</strong></v-col>
        <v-col v-if="provider.costLimitCents != null && provider.paid" cols="6"><v-icon size="12" class="mr-1">mdi-currency-usd</v-icon>Limit: <strong>${{ (provider.costLimitCents / 100).toFixed(2) }}/muaj</strong></v-col>
        <v-col v-if="provider.fallbackProviderCode" cols="6"><v-icon size="12" class="mr-1">mdi-backup-restore</v-icon>Fallback: <strong>{{ provider.fallbackProviderCode }}</strong></v-col>
        <v-col v-if="provider.endpointUrl" cols="12" class="text-truncate"><v-icon size="12" class="mr-1">mdi-link</v-icon>{{ provider.endpointUrl }}</v-col>
      </v-row>
    </v-card-text>

    <v-card-actions class="px-4 pb-4 pt-0">
      <v-chip size="x-small" :color="typeColor" variant="tonal" class="font-weight-bold">{{ provider.providerType }}</v-chip>
      <v-spacer />
      <v-btn size="small" variant="text" icon="mdi-delete-outline" color="error" aria-label="Fshi" @click="emit('remove', provider.id)" />
      <v-btn size="small" variant="text" prepend-icon="mdi-pencil" @click="emit('edit', provider.id)">Ndrysho</v-btn>
    </v-card-actions>
  </v-card>
</template>

<script setup>
import { computed } from 'vue'
import LanguageBadge from '../shared/LanguageBadge.vue'

const props = defineProps({ provider: Object })
const emit = defineEmits(['toggle', 'edit', 'remove'])

const typeColor = computed(() => ({ STT: 'blue', TRANSLATION: 'purple', TTS: 'teal' }[props.provider.providerType] ?? 'grey'))
const typeIcon = computed(() => ({ STT: 'mdi-microphone-settings', TRANSLATION: 'mdi-translate', TTS: 'mdi-speaker-wireless' }[props.provider.providerType] ?? 'mdi-cog'))
</script>
