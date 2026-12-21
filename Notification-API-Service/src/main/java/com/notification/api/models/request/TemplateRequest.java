package com.notification.api.models.request;

import java.util.Map;

import static com.notification.common.constants.ErrorConstants.*;
import static com.notification.common.utils.CommonUtils.isNotEmpty;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data 
public class TemplateRequest {

    @Size(max = 100, message = TEMPLATE_NAME_ERROR)
    @NotBlank(message = "Template name is required")
    private String name;

    private Map<String, String> variables;

    @Size(max = 10000, message = TEMPLATE_MESSAGE_ERROR)
    @NotBlank (message = "Message template is required")
    private String messageTemplate;

    @AssertTrue(message = TEMPLATE_VARIABLE_ERROR)
    public boolean validateTemplateVariable(){
        return isNotEmpty(variables) && variables.size() <= 20;
    }
}
