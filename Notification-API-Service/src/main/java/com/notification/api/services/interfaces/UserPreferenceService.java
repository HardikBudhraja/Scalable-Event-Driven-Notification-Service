package com.notification.api.services.interfaces;

import com.notification.api.models.request.UserPreferenceRequest;
import com.notification.common.models.UserPreferenceDTO;

public interface UserPreferenceService {

    UserPreferenceDTO upsertPreference(String userId, UserPreferenceRequest request);

    UserPreferenceDTO getPreference(String userId);
}
