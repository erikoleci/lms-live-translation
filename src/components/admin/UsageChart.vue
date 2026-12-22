<template>
  <section class="z-panel chart">
    <div class="z-panel__head">
      <h2 class="z-panel__title">{{ title }}</h2>
      <v-spacer />
      <v-btn-toggle v-model="metric" density="compact" mandatory rounded="pill" color="primary" variant="outlined" divided>
        <v-btn v-for="(label, key) in METRICS" :key="key" :value="key" size="small">{{ label }}</v-btn>
      </v-btn-toggle>
    </div>
    <p v-if="!total" class="z-soft px-5 pb-6">Nuk ka të dhëna në këtë periudhë.</p>
    <div v-else class="plot">
      <p class="plot__read" aria-live="polite">
        <strong>{{ shown ? shown[metric] : total }}</strong> {{ METRICS[metric].toLowerCase() }}
        <span class="z-soft">{{ shown ? shortDate(shown.date) : 'gjithsej' }}</span>
      </p>
      <div class="plot__bars" role="img" :aria-label="`${title}: ${total} ${METRICS[metric].toLowerCase()} gjithsej, maksimumi ${max} në ditë`" @mouseleave="active = null">
        <button v-for="(d, i) in daily" :key="d.date" type="button" tabindex="-1" :class="{ on: active === i }" @mouseenter="active = i" @click="active = i">
          <span :style="{ height: `${(d[metric] / max) * 100}%` }" />
        </button>
      </div>
      <div class="plot__axis z-soft"><span>{{ shortDate(daily[0].date) }}</span><span>{{ shortDate(daily[daily.length - 1].date) }}</span></div>
    </div>
  </section>
</template>

<script setup>
import { ref, computed } from 'vue'

const props = defineProps({ daily: { type: Array, default: () => [] }, title: { type: String, default: 'Përdorimi' } })
const METRICS = { minutes: 'Minuta', sessions: 'Sesione', participants: 'Studentë' }
const metric = ref('minutes')
const active = ref(null)
const shown = computed(() => props.daily[active.value] ?? null)
const total = computed(() => props.daily.reduce((sum, d) => sum + (d[metric.value] ?? 0), 0))
const max = computed(() => Math.max(1, ...props.daily.map(d => d[metric.value] ?? 0)))
function shortDate(d) {
  const [, month, day] = d.split('-')
  return `${Number(day)}.${month}`
}
</script>

<style scoped>
.plot { padding: 0 20px 18px; }
.plot__read { margin-bottom: 12px !important; }
.plot__read strong { font: 700 1.5rem/1 var(--z-display); }
.plot__bars { display: flex; align-items: stretch; height: 150px; border-bottom: 1px solid var(--z-line); }
.plot__bars button { flex: 1 1 0; min-width: 0; display: flex; align-items: flex-end; padding: 0 1px; border: 0; background: none; cursor: default; }
.plot__bars span { display: block; width: 100%; max-width: 28px; margin: 0 auto; background: var(--z-blue); border-radius: 4px 4px 0 0; }
.plot__bars:hover button:not(.on) span { opacity: .4; }
.plot__axis { display: flex; justify-content: space-between; font-size: .8125rem; padding-top: 6px; }
</style>
