package com.notification.api.models.entity;

import java.util.UUID;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import com.notification.common.models.AbstractEntity;
import com.notification.common.models.UserPreferenceDTO;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@Document(collection = "user_preferences")
@CompoundIndex(name = "idx_prefs_tenant_user", def = "{'tenantId': 1, 'userId': 1}", unique = true)
@EqualsAndHashCode(callSuper = true)
public class UserPreference extends AbstractEntity {

    @Id
    private UUID id;

    private UUID tenantId;
    private String userId;
    private boolean emailEnabled = true;
    private boolean smsEnabled = true;
    private boolean pushEnabled = true;
    private boolean webhookEnabled = true;
    private String quietHoursStart;
    private String quietHoursEnd;
    private String timezone = "UTC";

    public UserPreferenceDTO toDto() {
        return new UserPreferenceDTO(
                tenantId,
                userId,
                emailEnabled,
                smsEnabled,
                pushEnabled,
                webhookEnabled,
                quietHoursStart,
                quietHoursEnd,
                timezone
        );
    }
}
