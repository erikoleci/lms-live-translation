<template>
  <div class="pa-4 d-flex flex-column ga-4">

    <!-- Language -->
    <v-card rounded="xl" elevation="0" border>
      <v-card-title class="text-body-2 font-weight-bold pt-3 px-4">
        <v-icon start size="16" color="primary">mdi-translate</v-icon>
        Gjuha e shfaqjes
      </v-card-title>
      <v-card-text class="px-4 pb-4">
        <LanguageSelector :model-value="selectedLanguage" :languages="languages" @update:model-value="emit('update:selectedLanguage', $event)" />
        <v-switch
          :model-value="showOriginal"
          label="Shfaq edhe tekstin origjinal"
          color="primary" density="compact" hide-details class="mt-3"
          @update:model-value="emit('update:showOriginal', $event)"
        />
      </v-card-text>
    </v-card>

    <!-- Caption size -->
    <v-card rounded="xl" elevation="0" border>
      <v-card-title class="text-body-2 font-weight-bold pt-3 px-4">
        <v-icon start size="16" color="primary">mdi-format-size</v-icon>
        Madhësia e tekstit
      </v-card-title>
      <v-card-text class="px-4 pb-4">
        <v-slider
          :model-value="captionFontSize"
          min="12" max="36" step="2" color="primary"
          track-color="grey-lighten-2" thumb-label
          @update:model-value="emit('update:captionFontSize', $event)"
        />
        <div class="d-flex ga-2 flex-wrap">
          <v-btn
            v-for="size in [14, 18, 24, 32]" :key="size"
            size="small" rounded="lg"
            :variant="captionFontSize === size ? 'flat' : 'outlined'"
            :color="captionFontSize === size ? 'primary' : 'default'"
            @click="emit('update:captionFontSize', size)"
          >{{ size }}px</v-btn>
        </div>
      </v-card-text>
    </v-card>

    <!-- Appearance (these buttons don't fit in the top bar on phones) -->
    <v-card rounded="xl" elevation="0" border class="d-sm-none">
      <v-card-text class="px-4 py-2">
        <v-switch :model-value="uiStore.darkMode" label="Pamje e errët" color="primary" density="compact" hide-details @update:model-value="uiStore.toggleDarkMode()" />
        <v-switch :model-value="uiStore.highContrastMode" label="Kontrast i lartë" color="primary" density="compact" hide-details @update:model-value="uiStore.toggleHighContrast()" />
      </v-card-text>
    </v-card>

    <!-- Audio -->
    <v-card rounded="xl" elevation="0" border>
      <v-card-title class="text-body-2 font-weight-bold pt-3 px-4">
        <v-icon start size="16" color="primary">mdi-volume-high</v-icon>
        Audio
      </v-card-title>
      <v-card-text class="px-4 pb-4">
        <v-switch
          :model-value="audioEnabled"
          :color="audioEnabled ? 'success' : 'grey'"
          :label="audioEnabled ? 'Audio e përkthyer: ON' : 'Audio e përkthyer: OFF'"
          density="comfortable" hide-details class="mb-3"
          @update:model-value="emit('update:audioEnabled', $event)"
        />

        <!-- AI disclosure -->
        <v-sheet
          color="orange-lighten-5"
          border="orange-lighten-3"
          rounded="lg"
          class="d-flex align-center ga-2 pa-2 mb-4"
        >
          <v-icon size="14" color="orange">mdi-robot</v-icon>
          <span class="text-caption text-medium-emphasis">Audio gjenerohet nga AI — nuk është zëri i një personi real.</span>
        </v-sheet>

        <p class="text-caption text-medium-emphasis font-weight-bold text-uppercase mb-2">Zgjidh zërin</p>
        <div class="d-flex flex-wrap ga-2">
          <v-btn
            v-for="voice in availableVoices" :key="voice.code"
            size="small" rounded="lg"
            :variant="selectedVoice === voice.code ? 'flat' : 'outlined'"
            :color="selectedVoice === voice.code ? 'primary' : 'default'"
            :prepend-icon="voice.icon"
            @click="emit('update:selectedVoice', voice.code)"
          >{{ voice.name }}</v-btn>
          <p v-if="!availableVoices.length" class="text-caption text-disabled ma-0">Nuk ka zëra për këtë gjuhë.</p>
        </div>
      </v-card-text>
    </v-card>

    <!-- Session info -->
    <v-card rounded="xl" elevation="0" border>
      <v-card-text class="px-4 py-3 d-flex align-center ga-2">
        <v-icon size="16" color="primary">mdi-account-group</v-icon>
        <span class="text-caption">{{ participantCount }} studentë të lidhur</span>
      </v-card-text>
    </v-card>

  </div>
</template>

<script setup>
import { useUiStore } from '../../stores/ui.js'
import LanguageSelector from './LanguageSelector.vue'
import LanguageBadge from '../shared/LanguageBadge.vue'

const uiStore = useUiStore()
defineProps({
  selectedLanguage: String,
  showOriginal: Boolean,
  audioEnabled: Boolean,
  selectedVoice: String,
  availableVoices: { type: Array, default: () => [] },
  participantCount: { type: Number, default: 0 },
  captionFontSize: { type: Number, default: 18 },
  hideClose: Boolean,
  languages: { type: Array, default: () => ['SQ', 'EN', 'IT'] },
})

const emit = defineEmits([
  'update:selectedLanguage',
  'update:showOriginal',
  'update:audioEnabled',
  'update:selectedVoice',
  'update:captionFontSize',
  'close',
])
</script>
