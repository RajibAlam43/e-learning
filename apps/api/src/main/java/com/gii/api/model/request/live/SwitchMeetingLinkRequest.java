package com.gii.api.model.request.live;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SwitchMeetingLinkRequest(@NotBlank @Size(max = 2048) String meetingUrl) {}
