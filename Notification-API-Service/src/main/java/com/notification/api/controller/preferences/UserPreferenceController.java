package com.notification.api.controller.preferences;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.notification.api.models.request.UserPreferenceRequest;
import com.notification.api.services.interfaces.UserPreferenceService;
import com.notification.common.models.ApiResponse;
import com.notification.common.models.UserPreferenceDTO;
import com.notification.common.web.ResponseHandler;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/preferences")
@RequiredArgsConstructor
public class UserPreferenceController {

    private final UserPreferenceService userPreferenceService;
    private final ResponseHandler responseHandler;

    @PutMapping("/{userId}")
    public ResponseEntity<ApiResponse<UserPreferenceDTO>> upsertPreference(
            @PathVariable final String userId,
            @Valid @RequestBody final UserPreferenceRequest request
    ) {
        return responseHandler.ok(userPreferenceService.upsertPreference(userId, request));
    }

    @GetMapping("/{userId}")
    public ResponseEntity<ApiResponse<UserPreferenceDTO>> getPreference(@PathVariable final String userId) {
        return responseHandler.ok(userPreferenceService.getPreference(userId));
    }
}
