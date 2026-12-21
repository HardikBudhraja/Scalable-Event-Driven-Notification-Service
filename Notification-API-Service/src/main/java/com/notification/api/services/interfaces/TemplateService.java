package com.notification.api.services.interfaces;


import com.notification.api.models.request.TemplateFilterRequest;
import com.notification.api.models.request.TemplateRequest;
import com.notification.api.models.request.UpdateTemplateRequest;
import com.notification.api.models.response.FilterTemplateResponse;
import com.notification.api.models.response.TemplateResponse;


public interface TemplateService {

    TemplateResponse createTemplate(TemplateRequest templateRequest);

    FilterTemplateResponse findAllTemplates(TemplateFilterRequest filterRequest);

    TemplateResponse updateTemplate(String id, UpdateTemplateRequest templateRequest);

    void deleteTemplate(String id);

}
