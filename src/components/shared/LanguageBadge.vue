<template>
  <span class="lang"><span aria-hidden="true">{{ meta?.flag ?? '🌐' }}</span>{{ meta?.label ?? lang }}</span>
</template>

<script setup>
import { computed } from 'vue'
import { LANGUAGE_META } from '../../data/languages.js'

const props = defineProps({ lang: String })
const meta = computed(() => LANGUAGE_META[props.lang])
</script>

<style scoped>
.lang { display: inline-flex; align-items: center; gap: 5px; font-size: .8125rem; font-weight: 600; white-space: nowrap; }
</style>
