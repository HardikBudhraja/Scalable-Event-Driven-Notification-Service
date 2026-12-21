package com.notification.processor.models.entity;

import java.util.Map;
import java.util.UUID;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import com.notification.common.models.AbstractEntity;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@Document(collection = "templates")
@EqualsAndHashCode(callSuper = true)
public class Template extends AbstractEntity {

    @Id 
    private UUID id;

    private String name;
    private Map<String, String> variables;
    private String messageTemplate;
    private UUID tenantId;

}

