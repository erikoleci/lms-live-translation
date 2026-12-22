<template>
  <div class="frame">
    <aside class="frame__side">
      <router-link to="/" class="frame__brand"><img src="/zana.png" alt="" width="40" height="40" />ZANA</router-link>
      <div class="frame__lines" aria-hidden="true">
        <p v-for="g in GREETINGS" :key="g.lang" :lang="g.lang">{{ g.text }}</p>
      </div>
    </aside>
    <main class="frame__main">
      <router-link to="/" class="frame__brand frame__brand--small"><img src="/zana.png" alt="" width="36" height="36" />ZANA</router-link>
      <div class="frame__form"><slot /></div>
    </main>
  </div>
</template>

<script setup>
const GREETINGS = [
  { lang: 'it', text: 'Buongiorno a tutti.' },
  { lang: 'sq', text: 'Mirëdita të gjithëve.' },
  { lang: 'en', text: 'Good morning, everyone.' },
  { lang: 'de', text: 'Guten Morgen zusammen.' },
  { lang: 'el', text: 'Καλημέρα σε όλους.' },
]
</script>

<style scoped>
.frame { min-height: 100dvh; display: grid; grid-template-columns: minmax(0, 5fr) minmax(0, 6fr); background: var(--z-raised); color: var(--z-ink); }
.frame__side { display: flex; flex-direction: column; justify-content: space-between; padding: 40px 48px 48px; color: #fff; background: #0a2fb0 radial-gradient(90% 70% at 10% 100%, #00c8f5 0%, #1257ff 45%, transparent 100%); }
.frame__brand { display: inline-flex; align-items: center; gap: 12px; color: inherit; text-decoration: none; font: 750 1.375rem/1 var(--z-display); }
.frame__brand img { border-radius: 10px; }
.frame__brand--small { display: none; }
.frame__lines { font: 650 clamp(1.75rem, 2.9vw, 2.75rem)/1.3 var(--z-display); letter-spacing: -.02em; }
.frame__lines p:not(:first-child) { opacity: .72; }
.frame__main { display: grid; place-items: center; padding: 48px 24px; }
.frame__form { width: 100%; max-width: 400px; }
@media (max-width: 860px) {
  .frame { grid-template-columns: 1fr; }
  .frame__side { display: none; }
  .frame__main { place-items: start center; align-content: start; gap: 48px; padding: 24px 20px 40px; }
  .frame__brand--small { display: inline-flex; justify-self: start; }
}
</style>
