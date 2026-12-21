package com.notification.api.models.request;

import java.util.Map;

import com.notification.common.exception.ValidationException;
import com.notification.common.models.NotificationType;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import static com.notification.common.constants.ErrorConstants.*;
import static com.notification.common.utils.CommonUtils.isEmpty;

@Data 
public class SendNotificationRequest {

    @NotBlank(message = TEMPLATE_ID_IS_REQUIRED)
    private String templateId;

    private String userId;

    private String recipient;

    private String subject;

    private Map<String, Object> dynamicVariables;

    private NotificationType notificationType;

    @AssertTrue
    public boolean validateNotificationType(){
        if(isEmpty(notificationType))
            throw new ValidationException(NOTIFICATION_TYPE_ERROR);

        if(isEmpty(dynamicVariables))
            throw new ValidationException(NOTIFICATION_VARIABLE_ERROR);

        return true;
    }
}
