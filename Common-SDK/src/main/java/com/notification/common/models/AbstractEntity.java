package com.notification.common.models;

import com.notification.common.utils.CommonUtils;

import lombok.Data;

@Data
public class AbstractEntity {

    private Long createdAt;
    private Long updatedAt;

    public void entityCreated() {
        long now = CommonUtils.getCurrentTimeInMillis();
        setCreatedAt(now);
        setUpdatedAt(now);
    }

    public void entityUpdated() {
        setUpdatedAt(CommonUtils.getCurrentTimeInMillis());
    }
}
