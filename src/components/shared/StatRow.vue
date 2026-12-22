<template>
  <dl class="stats z-panel" :style="{ '--n': items.length }">
    <div v-for="s in items" :key="s.label">
      <dt>{{ s.label }}</dt>
      <dd :class="{ 'stats__live': s.live }">{{ loading ? '–' : s.value }}</dd>
    </div>
  </dl>
</template>

<script setup>
/** items: [{ label, value, live? }] */
defineProps({ items: { type: Array, required: true }, loading: Boolean })
</script>

<style scoped>
.stats { display: grid; grid-template-columns: repeat(var(--n), 1fr); margin: 0 0 24px; overflow: hidden; }
.stats > div { padding: 18px 20px; box-shadow: -1px -1px 0 0 var(--z-line); min-width: 0; }
.stats dt { color: var(--z-soft); font-size: .875rem; }
.stats dd { margin: 2px 0 0; font: 700 1.875rem/1.2 var(--z-display); font-variant-numeric: tabular-nums; }
.stats__live { color: rgb(var(--v-theme-success)); }
@media (max-width: 760px) {
  .stats { grid-template-columns: 1fr 1fr; }
  .stats > div { padding: 14px 16px; }
  .stats dd { font-size: 1.5rem; }
}
</style>
