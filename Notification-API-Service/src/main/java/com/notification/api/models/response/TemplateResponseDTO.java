package com.notification.api.models.response;

import java.util.Map;

import com.notification.api.models.entity.Template;

import lombok.Data;

@Data
public class TemplateResponseDTO {

    private String id;
    private String name;
    private Map<String, String> templateVariables;

    public TemplateResponseDTO(final Template template) {
        setId(template.getId().toString());
        setName(template.getName());
        setTemplateVariables(template.getVariables());
    }
}
