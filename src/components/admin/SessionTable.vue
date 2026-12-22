<template>
  <ul class="rows">
    <li v-for="s in sessions" :key="s.id">
      <div class="rows__main">
        <strong>{{ s.title }}</strong>
        <span class="z-soft">{{ teacherName(s.teacherId) }}<template v-if="s.courseId">, {{ s.courseId }}</template></span>
      </div>
      <div class="rows__when z-soft">
        <span>{{ formatDateTime(s.startedAt ?? s.createdAt) }}</span>
        <span v-if="s.startedAt">{{ formatMinutes(sessionMinutes(s)) }}<template v-if="isRunning(s)">, {{ s.participantCount }} të lidhur</template></span>
      </div>
      <StatusChip :status="s.status" />
      <v-btn v-if="isRunning(s)" :to="`/admin/monitor/${s.id}`" variant="tonal" color="primary" class="rows__go">Ndiq live</v-btn>
      <v-btn v-else-if="isEnded(s)" :to="`/teacher/session/${s.id}/transcript`" variant="text" color="primary" class="rows__go">Transkripti</v-btn>
      <span v-else class="rows__go" />
    </li>
  </ul>
</template>

<script setup>
import StatusChip from '../shared/StatusChip.vue'
import { formatDateTime, formatMinutes, sessionMinutes, isRunning, isEnded } from '../../data/format.js'

const props = defineProps({ sessions: Array, teachers: { type: Array, default: () => [] } })
function teacherName(id) {
  return props.teachers.find(t => t.id === id)?.fullName ?? 'Mësues pa llogari'
}
</script>

<style scoped>
.rows { list-style: none; margin: 0; padding: 0; border-top: 1px solid var(--z-line); }
.rows li { display: grid; grid-template-columns: minmax(0, 1fr) 190px 124px 124px; gap: 16px; align-items: center; padding: 14px 20px; }
.rows li + li { border-top: 1px solid var(--z-line); }
.rows div { display: flex; flex-direction: column; min-width: 0; }
.rows div > * { overflow: hidden; text-overflow: ellipsis; }
.rows strong { font-weight: 650; }
.rows__when { font-size: .875rem; }
.rows li > .v-chip { justify-self: start; }
.rows__go { justify-self: end; }
@media (max-width: 860px) {
  .rows li { grid-template-columns: minmax(0, 1fr) auto; gap: 8px 12px; padding: 14px 16px; }
  .rows__main { grid-column: 1; }
  .rows__when { grid-column: 1; grid-row: 2; }
  .rows__go { grid-column: 2; grid-row: 2; }
}
</style>
