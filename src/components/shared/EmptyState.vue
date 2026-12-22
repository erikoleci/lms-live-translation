<template>
  <div class="empty">
    <p class="empty__title">{{ title }}</p>
    <p v-if="text" class="z-soft">{{ text }}</p>
    <div v-if="$slots.default" class="mt-5"><slot /></div>
  </div>
</template>

<script setup>
defineProps({ title: String, text: String })
</script>

<style scoped>
.empty { padding: 48px 20px 52px; text-align: center; }
.empty p { max-width: 420px; margin: 0 auto; }
.empty__title { font: 650 1.1875rem/1.4 var(--z-display); }
</style>
