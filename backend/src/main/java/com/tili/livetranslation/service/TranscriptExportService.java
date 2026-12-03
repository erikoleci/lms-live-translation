package com.tili.livetranslation.service;

import com.tili.livetranslation.domain.LiveSession;
import com.tili.livetranslation.domain.TranscriptSegment;
import com.tili.livetranslation.domain.TranslationSegment;
import com.tili.livetranslation.dto.TranscriptSegmentDto;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.transaction.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/** Session transcript export (spec 3, 13, 15): json / txt / srt / vtt, original or one translation. */
@ApplicationScoped
public class TranscriptExportService {

    public record Export(String content, String mediaType, String filename) {}

    @Transactional
    public List<TranscriptSegmentDto> segmentsWithTranslations(UUID sessionId) {
        List<TranscriptSegment> segments = TranscriptSegment.findBySessionOrdered(sessionId);
        Map<UUID, List<TranslationSegment>> bySegment = TranslationSegment
                .findBySegments(segments.stream().map(s -> s.id).toList()).stream()
                .collect(Collectors.groupingBy(t -> t.transcriptSegmentId));
        return segments.stream()
                .map(s -> TranscriptSegmentDto.from(s, bySegment.getOrDefault(s.id, List.of())))
                .toList();
    }

    @Transactional
    public Export export(LiveSession session, String format, String language) {
        List<TranscriptSegmentDto> segs = segmentsWithTranslations(session.id).stream()
                .filter(TranscriptSegmentDto::isFinal).toList();
        String lang = language == null || language.isBlank() ? null : language.toUpperCase();
        String base = "transcript-" + session.joinCode + (lang != null ? "-" + lang.toLowerCase() : "");
        return switch (format == null ? "txt" : format.toLowerCase()) {
            case "srt" -> new Export(subtitles(segs, lang, false), "application/x-subrip; charset=utf-8", base + ".srt");
            case "vtt" -> new Export(subtitles(segs, lang, true), "text/vtt; charset=utf-8", base + ".vtt");
            default -> new Export(text(session, segs, lang), "text/plain; charset=utf-8", base + ".txt");
        };
    }

    private String text(LiveSession session, List<TranscriptSegmentDto> segs, String lang) {
        StringBuilder sb = new StringBuilder();
        sb.append("Session: ").append(session.title).append('\n');
        if (session.courseId != null) sb.append("Course: ").append(session.courseId).append('\n');
        sb.append("Languages: ").append(session.sourceLanguage).append(" -> ")
                .append(String.join(", ", session.targetLanguageList())).append('\n');
        if (session.startedAt != null) sb.append("Started: ").append(session.startedAt).append('\n');
        sb.append("-".repeat(60)).append("\n\n");
        for (TranscriptSegmentDto s : segs) {
            sb.append('[').append(clock(s.startOffsetMs(), false)).append("] ");
            if (lang == null) {
                sb.append(s.originalText()).append('\n');
                for (var t : s.translations()) {
                    sb.append("    [").append(t.targetLanguage()).append("] ").append(t.translatedText()).append('\n');
                }
            } else {
                sb.append(textFor(s, lang)).append('\n');
            }
            sb.append('\n');
        }
        return sb.toString();
    }

    private String subtitles(List<TranscriptSegmentDto> segs, String lang, boolean vtt) {
        StringBuilder sb = new StringBuilder(vtt ? "WEBVTT\n\n" : "");
        int i = 1;
        for (TranscriptSegmentDto s : segs) {
            long start = s.startOffsetMs() == null ? 0 : s.startOffsetMs();
            long end = s.endOffsetMs() == null || s.endOffsetMs() <= start ? start + 3000 : s.endOffsetMs();
            sb.append(i++).append('\n')
                    .append(clock(start, true).replace('.', vtt ? '.' : ',')).append(" --> ")
                    .append(clock(end, true).replace('.', vtt ? '.' : ',')).append('\n')
                    .append(lang == null ? s.originalText() : textFor(s, lang)).append("\n\n");
        }
        return sb.toString();
    }

    private static String textFor(TranscriptSegmentDto s, String lang) {
        if (lang.equalsIgnoreCase(s.sourceLanguage())) return s.originalText();
        return s.translations().stream().filter(t -> t.targetLanguage().equalsIgnoreCase(lang))
                .map(t -> t.translatedText()).findFirst().orElse(s.originalText());
    }

    private static String clock(Long ms, boolean withMillis) {
        long v = ms == null ? 0 : ms;
        long h = v / 3_600_000, m = (v % 3_600_000) / 60_000, sec = (v % 60_000) / 1000, milli = v % 1000;
        return withMillis ? String.format("%02d:%02d:%02d.%03d", h, m, sec, milli)
                : (h > 0 ? String.format("%02d:%02d:%02d", h, m, sec) : String.format("%02d:%02d", m, sec));
    }
}
