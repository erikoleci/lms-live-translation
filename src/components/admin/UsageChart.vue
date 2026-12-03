<template>
  <v-card rounded="xl" elevation="0" border>
    <v-card-title class="text-body-1 font-weight-bold pt-4 px-4 d-flex align-center">
      <v-icon start color="primary">mdi-chart-bar</v-icon>
      {{ title }}
      <v-spacer />
      <v-btn-toggle v-model="metric" density="compact" mandatory rounded="lg" color="primary" variant="outlined">
        <v-btn value="minutes" size="x-small">Minuta</v-btn>
        <v-btn value="sessions" size="x-small">Sesione</v-btn>
        <v-btn value="participants" size="x-small">Studentë</v-btn>
      </v-btn-toggle>
    </v-card-title>
    <v-card-text class="px-4 pb-4">
      <v-sheet class="d-flex align-end gap-1 pa-2 rounded-lg" style="height:160px" color="grey-lighten-5"
        role="img" :aria-label="`Grafik ditor: ${metricLabel}`">
        <div v-for="d in daily" :key="d.date" class="d-flex flex-column align-center flex-grow-1" style="height:100%; min-width:0">
          <v-tooltip :text="`${d.date}: ${d[metric]} ${metricLabel}`" location="top">
            <template #activator="{ props: tip }">
              <div v-bind="tip" class="w-100 rounded-t mt-auto"
                style="background:linear-gradient(180deg,#42A5F5,#1565C0); min-height:2px; transition:height .4s"
                :style="`height:${(d[metric] / max) * 130}px`" />
            </template>
          </v-tooltip>
          <span v-if="daily.length <= 14" class="text-caption text-medium-emphasis" style="font-size:10px">{{ shortDate(d.date) }}</span>
        </div>
      </v-sheet>
      <p v-if="!daily.length" class="text-caption text-disabled text-center mt-2">Nuk ka të dhëna ende.</p>
    </v-card-text>
  </v-card>
</template>

<script setup>
import { ref, computed } from 'vue'

const props = defineProps({
  daily: { type: Array, default: () => [] },
  title: { type: String, default: 'Përdorimi' },
})
const metric = ref('minutes')
const metricLabel = computed(() => ({ minutes: 'minuta', sessions: 'sesione', participants: 'studentë' }[metric.value]))
const max = computed(() => Math.max(1, ...props.daily.map(d => d[metric.value] ?? 0)))
function shortDate(d) { return new Date(d).toLocaleDateString([], { day: '2-digit', month: '2-digit' }) }
</script>
