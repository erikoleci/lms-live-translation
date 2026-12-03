<template>
  <v-btn-toggle
    :model-value="modelValue"
    mandatory
    color="primary"
    variant="outlined"
    rounded="lg"
    divided
    aria-label="Gjuha e caption-eve"
    @update:model-value="emit('update:modelValue', $event)"
  >
    <v-btn
      v-for="lang in options"
      :key="lang.value"
      :value="lang.value"
      class="px-3 px-sm-5"
      :aria-label="lang.label"
    >
      <span style="font-size:20px">{{ lang.flag }}</span>
      <span class="ml-2 text-body-2 font-weight-medium d-none d-sm-inline">{{ lang.label }}</span>
    </v-btn>
  </v-btn-toggle>
</template>

<script setup>
import { computed } from 'vue'
import { LANGUAGE_META } from '../../stores/config.js'

const props = defineProps({
  modelValue: String,
  languages: { type: Array, default: () => ['SQ', 'EN', 'IT'] },
})
const emit = defineEmits(['update:modelValue'])

const options = computed(() => props.languages.map(v => ({ value: v, label: LANGUAGE_META[v]?.label ?? v, flag: LANGUAGE_META[v]?.flag ?? '🌐' })))
</script>
