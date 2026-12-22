<template>
  <!-- The product in one picture: one sentence is spoken, every phone shows it in its own language. -->
  <figure class="stage" :aria-label="`Shembull: mësuesi thotë “${line.it}” dhe studentët e lexojnë në gjuhën e tyre.`">
    <div class="stage__spoken" aria-hidden="true">
      <div class="stage__wave"><i v-for="n in 34" :key="n" :style="{ '--h': HEIGHTS[n % HEIGHTS.length], animationDelay: `${(n % 9) * -0.13}s` }" :class="{ quiet: !speaking }" /></div>
      <p class="stage__who">Mësuesi, italisht</p>
      <p class="stage__sentence"><span v-for="(w, i) in words" :key="i" :class="{ said: i < spoken }">{{ `${w} ` }}</span></p>
    </div>
    <div class="stage__phones" aria-hidden="true">
      <div v-for="(p, i) in PHONES" :key="p.code" class="phone" :class="`phone--${i}`">
        <p class="phone__lang">{{ p.label }}</p>
        <p class="phone__old">{{ previous[p.code] }}</p>
        <p class="phone__now">{{ caught(p.code, i) }}<span v-if="speaking" class="phone__caret" /></p>
      </div>
    </div>
  </figure>
</template>

<script setup>
import { ref, computed, onMounted, onUnmounted } from 'vue'

const HEIGHTS = [0.35, 0.7, 0.5, 1, 0.6, 0.85, 0.3, 0.75]
const PHONES = [{ code: 'sq', label: 'Shqip' }, { code: 'en', label: 'English' }, { code: 'de', label: 'Deutsch' }]
const LINES = [
  { it: 'Ogni cellula contiene le istruzioni per costruire tutto il corpo.', sq: 'Çdo qelizë përmban udhëzimet për të ndërtuar gjithë trupin.', en: 'Every cell contains the instructions to build the whole body.', de: 'Jede Zelle enthält die Anleitung für den ganzen Körper.' },
  { it: 'Queste istruzioni sono scritte nel DNA con quattro lettere.', sq: 'Këto udhëzime janë shkruar në ADN me katër shkronja.', en: 'These instructions are written in DNA with four letters.', de: 'Diese Anleitung ist in der DNA mit vier Buchstaben geschrieben.' },
  { it: 'Per la prossima lezione, leggete il capitolo tre.', sq: 'Për leksionin tjetër, lexoni kapitullin e tretë.', en: 'For the next lecture, read chapter three.', de: 'Lest für die nächste Vorlesung Kapitel drei.' },
]
const HOLD = 9 // ticks a finished sentence stays on screen

const index = ref(0)
const tick = ref(0)
const line = computed(() => LINES[index.value])
const previous = computed(() => LINES[(index.value + LINES.length - 1) % LINES.length])
const words = computed(() => line.value.it.split(' '))
const spoken = computed(() => Math.min(tick.value, words.value.length))
const speaking = computed(() => tick.value < words.value.length + 4)

/** Translations follow the voice by a couple of words, each phone a little later than the one before. */
function caught(code, phone) {
  const target = line.value[code].split(' ')
  const share = Math.max(0, tick.value - 2 - phone) / words.value.length
  return target.slice(0, Math.ceil(share * target.length)).join(' ')
}

let timer = null
onMounted(() => {
  if (window.matchMedia('(prefers-reduced-motion: reduce)').matches) {
    tick.value = 99
    return
  }
  timer = setInterval(() => {
    if (document.hidden) return
    if (tick.value > words.value.length + HOLD) {
      index.value = (index.value + 1) % LINES.length
      tick.value = 0
    } else tick.value++
  }, 330)
})
onUnmounted(() => clearInterval(timer))
</script>

<style scoped>
.stage { margin: 0; border-radius: 24px; overflow: hidden; color: #fff; display: grid; grid-template-columns: minmax(0, 1fr) minmax(0, 1.25fr); gap: 32px; padding: 48px 0 0 48px; min-height: 480px;
  background: #0a2fb0 radial-gradient(70% 90% at 100% 0%, #00c8f5 0%, #1257ff 48%, transparent 100%); }
.stage__spoken { align-self: end; padding-bottom: 48px; }
.stage__wave { display: flex; align-items: center; gap: 4px; height: 64px; margin-bottom: 28px; max-width: 320px; }
.stage__wave i { flex: 1; height: calc(var(--h) * 100%); border-radius: 3px; background: #fff; transform-origin: center; animation: speak .9s ease-in-out infinite alternate; }
.stage__wave i.quiet { animation: none; transform: scaleY(.12); transition: transform .3s; }
@keyframes speak { from { transform: scaleY(.25); } to { transform: scaleY(1); } }
.stage__who { opacity: .85; font-size: .9375rem; }
.stage__sentence { white-space: pre-wrap; font: 650 clamp(1.5rem, 2.5vw, 2.125rem)/1.25 var(--z-display); letter-spacing: -.015em; min-height: 5em; margin-top: 6px; }
.stage__sentence span { opacity: .28; transition: opacity .2s; }
.stage__sentence .said { opacity: 1; }
.stage__phones { display: flex; align-items: flex-end; gap: 16px; padding-right: 40px; }
.phone { flex: 1 1 0; min-width: 0; background: #fff; color: #0c111d; border-radius: 26px 26px 0 0; padding: 22px 18px 24px; height: 360px; display: flex; flex-direction: column; justify-content: flex-end; }
.phone--1 { height: 410px; }
.phone--2 { height: 330px; }
.phone__lang { margin-bottom: auto; font-weight: 650; font-size: .9375rem; }
.phone__old { color: #566076; font-size: .9375rem; line-height: 1.4; margin-bottom: 14px; }
.phone__now { font-size: 1.125rem; line-height: 1.35; font-weight: 650; min-height: 6.8em; }
.phone__caret { display: inline-block; width: 8px; height: 1em; margin-left: 4px; vertical-align: -.12em; background: #1257ff; border-radius: 2px; }
@media (max-width: 960px) {
  .stage { grid-template-columns: 1fr; padding: 28px 20px 0; gap: 8px; border-radius: 20px; }
  .stage__spoken { padding-bottom: 16px; }
  .stage__wave { height: 44px; margin-bottom: 18px; }
  .stage__sentence { min-height: 3.8em; }
  .stage__phones { padding: 0; gap: 12px; }
}
@media (max-width: 600px) {
  .phone { height: 270px; padding: 16px 14px 18px; border-radius: 20px 20px 0 0; }
  .phone--1 { height: 300px; }
  .phone--2, .phone__old { display: none; }
  .phone__now { font-size: 1rem; }
}
</style>
