package com.notification.processor.dao.interfaces;

import java.util.UUID;

import com.notification.common.models.UserPreferenceDTO;

public interface UserPreferenceReader {

    UserPreferenceDTO getPreference(UUID tenantId, String userId);
}
