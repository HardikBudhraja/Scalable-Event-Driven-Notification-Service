package com.notification.api.models.entity;

import java.util.Map;
import java.util.UUID;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import com.notification.common.models.AbstractEntity;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@Document(collection = "templates")
@CompoundIndex(name = "idx_template_tenant_name_unique", def = "{'tenantId': 1, 'name': 1}", unique = true)
@EqualsAndHashCode(callSuper = true)
public class Template extends AbstractEntity {

    @Id 
    private UUID id;

    private String name;
    private Map<String, String> variables;
    private String messageTemplate;
    private UUID tenantId;

}

