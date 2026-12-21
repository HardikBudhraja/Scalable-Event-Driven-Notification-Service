package com.notification.api.models.response;

import java.util.List;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data 
@EqualsAndHashCode(callSuper = true)
public class FilterTemplateResponse extends BaseTemplateResponse<TemplateResponseDTO, Long> {

    public FilterTemplateResponse(final List<TemplateResponseDTO> data, final boolean hasNext, final Long totalCount) {
        super.setData(data);
        super.setHasNext(hasNext);
        super.setTotalCount(totalCount);
    }
}
