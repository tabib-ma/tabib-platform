package com.teleconsult.assistant.infrastructure.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Corps de POST /api/assistant/orientation. La question n'est jamais stockee. */
public record OrientationRequest(@NotBlank @Size(min = 10, max = 1000) String question) {}
