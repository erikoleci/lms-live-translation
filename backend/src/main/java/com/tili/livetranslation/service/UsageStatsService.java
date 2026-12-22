package com.tili.livetranslation.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.*;

/** Aggregated usage statistics for the admin dashboard (spec 2 "Can view usage statistics", spec 12). */
@ApplicationScoped
public class UsageStatsService {

    @Inject
    EntityManager em;

    /**
     * @param teacherIds limits the numbers to these teachers' sessions; empty = whole platform.
     *                   Provider calls and costs are only included for the whole platform.
     */
    @Transactional
    public Map<String, Object> summary(Instant since, Optional<List<String>> teacherIds) {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("since", since.toString());

        Object[] sessions = (Object[]) query("""
                select count(*),
                       count(*) filter (where status in ('ACTIVE','PAUSED')),
                       coalesce(sum(extract(epoch from (coalesce(ended_at, now()) - started_at)) / 60) filter (where started_at is not null), 0),
                       coalesce(sum(cost_spent_cents), 0)
                from live_session s where s.created_at >= :since {scope}
                """, since, teacherIds).getSingleResult();
        out.put("sessions", num(sessions[0]));
        out.put("activeSessions", num(sessions[1]));
        out.put("totalMinutes", Math.round(dbl(sessions[2])));
        if (teacherIds.isEmpty()) out.put("estimatedCostCents", num(sessions[3]));

        Object participants = query("""
                select count(*) from live_participant p join live_session s on s.id = p.session_id
                where s.created_at >= :since {scope}
                """, since, teacherIds).getSingleResult();
        out.put("participants", num(participants));

        List<Map<String, Object>> byProvider = new ArrayList<>();
        @SuppressWarnings("unchecked")
        List<Object[]> rows = teacherIds.isPresent() ? List.of() : em.createNativeQuery("""
                select provider_code, provider_type, count(*), count(*) filter (where not success),
                       coalesce(sum(units), 0), coalesce(sum(cost_estimate_cents), 0), coalesce(avg(latency_ms), 0)
                from usage_log where created_at >= :since
                group by provider_code, provider_type order by provider_type, provider_code
                """).setParameter("since", since).getResultList();
        for (Object[] r : rows) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("providerCode", r[0]);
            m.put("providerType", r[1]);
            m.put("calls", num(r[2]));
            m.put("failures", num(r[3]));
            m.put("units", num(r[4]));
            m.put("costCents", num(r[5]));
            m.put("avgLatencyMs", Math.round(dbl(r[6])));
            byProvider.add(m);
        }
        out.put("byProvider", byProvider);

        Map<String, Map<String, Object>> days = new TreeMap<>();
        LocalDate start = since.atZone(ZoneOffset.UTC).toLocalDate();
        for (LocalDate d = start; !d.isAfter(LocalDate.now(ZoneOffset.UTC)); d = d.plusDays(1)) {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("date", d.toString());
            m.put("sessions", 0L);
            m.put("minutes", 0L);
            m.put("participants", 0L);
            days.put(d.toString(), m);
        }
        @SuppressWarnings("unchecked")
        List<Object[]> daily = query("""
                select to_char(date_trunc('day', created_at at time zone 'UTC'), 'YYYY-MM-DD'), count(*),
                       coalesce(sum(extract(epoch from (coalesce(ended_at, now()) - started_at)) / 60)
                                filter (where started_at is not null), 0)
                from live_session s where s.created_at >= :since {scope} group by 1 order by 1
                """, since, teacherIds).getResultList();
        for (Object[] r : daily) {
            Map<String, Object> m = days.get(String.valueOf(r[0]));
            if (m == null) continue;
            m.put("sessions", num(r[1]));
            m.put("minutes", Math.round(dbl(r[2])));
        }
        @SuppressWarnings("unchecked")
        List<Object[]> dailyParticipants = query("""
                select to_char(date_trunc('day', p.joined_at at time zone 'UTC'), 'YYYY-MM-DD'), count(*)
                from live_participant p join live_session s on s.id = p.session_id
                where p.joined_at >= :since {scope} group by 1
                """, since, teacherIds).getResultList();
        for (Object[] r : dailyParticipants) {
            Map<String, Object> m = days.get(String.valueOf(r[0]));
            if (m != null) m.put("participants", num(r[1]));
        }
        out.put("daily", new ArrayList<>(days.values()));

        @SuppressWarnings("unchecked")
        List<Object[]> langs = em.createNativeQuery("""
                select p.target_language, count(*) from live_participant p join live_session s on s.id = p.session_id
                where s.created_at >= :since {scope} group by 1 order by 2 desc
                """, since, teacherIds).getResultList();
        Map<String, Long> byLanguage = new LinkedHashMap<>();
        for (Object[] r : langs) byLanguage.put(String.valueOf(r[0]), num(r[1]));
        out.put("participantsByLanguage", byLanguage);
        return out;
    }

    /** {scope} becomes a filter on the session's teacher when the caller may not see everything. */
    private Query query(String sql, Instant since, Optional<List<String>> teacherIds) {
        Query query = em.createNativeQuery(sql.replace("{scope}",
                teacherIds.isPresent() ? "and s.teacher_id in (:teacherIds)" : ""));
        query.setParameter("since", since);
        teacherIds.ifPresent(ids -> query.setParameter("teacherIds", ids));
        return query;
    }

    private static long num(Object o) {
        return o == null ? 0 : ((Number) o).longValue();
    }

    private static double dbl(Object o) {
        return o == null ? 0 : ((Number) o).doubleValue();
    }
}
