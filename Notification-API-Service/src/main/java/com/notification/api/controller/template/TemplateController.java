package com.notification.api.controller.template;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.notification.api.models.request.TemplateFilterRequest;
import com.notification.api.models.request.TemplateRequest;
import com.notification.api.models.request.UpdateTemplateRequest;
import com.notification.api.models.response.FilterTemplateResponse;
import com.notification.api.models.response.TemplateResponse;
import com.notification.api.services.interfaces.TemplateService;
import com.notification.common.models.ApiResponse;
import com.notification.common.web.ResponseHandler;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/v1/template")
@RequiredArgsConstructor
public class TemplateController {

    private final TemplateService templateService;
    private final ResponseHandler responseHandler;

    @PostMapping
    public ResponseEntity<ApiResponse<TemplateResponse>> createTemplate(
            @Valid @RequestBody final TemplateRequest templateRequest
    ) {
        TemplateResponse response = templateService.createTemplate(templateRequest);
        return responseHandler.created(response);
    }

    @GetMapping
    public ResponseEntity<ApiResponse<FilterTemplateResponse>> findAllTemplates(
            final TemplateFilterRequest filterRequest
    ) {
        return responseHandler.ok(templateService.findAllTemplates(filterRequest));
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ApiResponse<TemplateResponse>> updateTemplate(
            @Valid @RequestBody final UpdateTemplateRequest templateRequest,
            @PathVariable final String id
    ) {
        return responseHandler.ok(templateService.updateTemplate(id, templateRequest));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteTemplate(@PathVariable final String id) {
        templateService.deleteTemplate(id);
        return responseHandler.noContent();
    }
}
