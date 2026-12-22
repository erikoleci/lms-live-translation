<template>
  <header class="head">
    <v-btn v-if="back" :to="back" icon="mdi-arrow-left" variant="text" aria-label="Kthehu" class="ml-n3" />
    <div class="head__text">
      <h1>{{ title }}</h1>
      <p v-if="subtitle" class="z-soft">{{ subtitle }}</p>
    </div>
    <div v-if="$slots.default" class="head__actions"><slot /></div>
  </header>
</template>

<script setup>
defineProps({ title: String, subtitle: String, back: String })
</script>

<style scoped>
.head { display: flex; align-items: center; flex-wrap: wrap; gap: 12px 16px; margin-bottom: 24px; }
.head__text { flex: 1 1 240px; min-width: 0; }
.head h1 { font: 700 1.875rem/1.2 var(--z-display); margin: 0; overflow-wrap: anywhere; }
.head__actions { display: flex; flex-wrap: wrap; align-items: center; gap: 8px; }
@media (max-width: 600px) {
  .head { margin-bottom: 18px; }
  .head h1 { font-size: 1.625rem; }
}
</style>
