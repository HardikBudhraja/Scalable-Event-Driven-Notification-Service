package com.notification.api.models.request;

import java.util.Map;

import com.notification.common.exception.ValidationException;
import jakarta.validation.constraints.AssertTrue;
import lombok.Data;

import static com.notification.common.constants.ErrorConstants.*;
import static com.notification.common.utils.CommonUtils.isNotEmpty;

@Data 
public class UpdateTemplateRequest {

    private String name;

    private Map<String, String> variables;

    private String messageTemplate;

    @AssertTrue
    public boolean validateTemplateVariable(){
        if(isNotEmpty(variables) && variables.size() > 20)
            throw new ValidationException(TEMPLATE_VARIABLE_ERROR);

        if(isNotEmpty(name) && name.trim().length() > 100)
            throw new ValidationException(TEMPLATE_NAME_ERROR);

        if(isNotEmpty(messageTemplate) && messageTemplate.trim().length() > 10000)
            throw new ValidationException(TEMPLATE_MESSAGE_ERROR);
        return true;
    }
}
