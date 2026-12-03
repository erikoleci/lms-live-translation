package com.tili.livetranslation.dto;

import com.tili.livetranslation.domain.TranscriptSegment;
import com.tili.livetranslation.domain.TranslationSegment;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record TranscriptSegmentDto(
        UUID id,
        long sequenceNo,
        String sourceLanguage,
        String originalText,
        boolean isFinal,
        Float confidence,
        Long startOffsetMs,
        Long endOffsetMs,
        Instant createdAt,
        List<TranslationSegmentDto> translations
) {
    public static TranscriptSegmentDto from(TranscriptSegment s) {
        return from(s, List.of());
    }

    public static TranscriptSegmentDto from(TranscriptSegment s, List<TranslationSegment> translations) {
        return new TranscriptSegmentDto(s.id, s.sequenceNo, s.sourceLanguage, s.originalText,
                s.isFinal, s.confidence, s.startOffsetMs, s.endOffsetMs, s.createdAt,
                translations.stream().map(TranslationSegmentDto::from).toList());
    }
}
