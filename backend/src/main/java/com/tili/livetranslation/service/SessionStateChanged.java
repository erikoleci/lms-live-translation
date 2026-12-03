package com.tili.livetranslation.service;

import com.tili.livetranslation.domain.SessionState;

import java.util.UUID;

/** CDI event fired after every successful session state transition. */
public record SessionStateChanged(UUID sessionId, SessionState previous, SessionState current) {}
