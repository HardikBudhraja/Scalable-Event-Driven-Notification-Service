package com.notification.api.models.request;

import static java.util.Optional.ofNullable;

import java.lang.reflect.Field;
import java.util.UUID;


import org.springframework.data.domain.Example;
import org.springframework.data.domain.ExampleMatcher;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;

import com.notification.common.exception.ValidationException;
import com.notification.common.context.NotificationContextHolder;
import com.notification.common.utils.CommonUtils;

import static com.notification.common.utils.CommonUtils.getCurrentTenantId;
import static com.notification.common.utils.CommonUtils.isNotEmpty;

public abstract class BaseSearchDTO<T> {

    private Integer pageNumber = 0;
    private Integer pageSize = 10;
    private SortRequest sortRequest;

    public PageRequest buildPageRequest() {

        Sort sort = ofNullable(sortRequest)
                .filter(CommonUtils::isNotEmpty)
                .filter(r -> isNotEmpty(r.getSortKey()) && isNotEmpty(r.getSortType()))
                .filter(r -> {
                    try {
                        this.getClass().getDeclaredField(r.getSortKey());
                        return true;
                    } catch (NoSuchFieldException e) {
                        throw new ValidationException("Invalid Sort Key", HttpStatus.BAD_REQUEST.value());
                    }
                }).map(r -> Sort.by(Sort.Direction.fromString(r.getSortType().getValue()), r.getSortKey()))
                .orElse(Sort.by(Sort.DEFAULT_DIRECTION, "createdAt"));

        return PageRequest.of(ofNullable(pageNumber).orElse(0), ofNullable(pageSize).orElse(10), sort);
    }

    public Example<T> buildSearchItem() {
        Class<T> c = getSearchEntityClass();
        try {
            T t = c.getDeclaredConstructor().newInstance();

            injectTenantId(t);

            for (Field field : this.getClass().getDeclaredFields()) {
                field.setAccessible(true);

                if (field.get(this) != null) {
                    Field entityField = getField(c, field.getName());
                    entityField.setAccessible(true);
                    entityField.set(t, field.get(this));
                }
            }

            ExampleMatcher matcher = ExampleMatcher.matchingAll()
                    .withIgnoreNullValues()
                    .withIgnoreCase()
                    .withStringMatcher(ExampleMatcher.StringMatcher.CONTAINING);

            return Example.of(t, matcher);

        } catch (Exception e) {
            throw new ValidationException("Error while searching", HttpStatus.INTERNAL_SERVER_ERROR.value());
        }
    }

    public abstract Class<T> getSearchEntityClass();

    public Field getField(final Class<?> c, final String name) {
        Class<?> currentClass = c;
        while (currentClass != null) {
            try {
                return currentClass.getDeclaredField(name);
            } catch (NoSuchFieldException e) {
                currentClass = currentClass.getSuperclass();
            }
        }

        return null;
    }

    private void injectTenantId(final T t){
        if(NotificationContextHolder.getContext() == null || NotificationContextHolder.getContext().ignoreTenantIdInjection()){
            System.out.println("TenantId injection is ignored for this request");
            return;
        }
        Field tenantIdField = getField(getSearchEntityClass(), "tenantId");
        if (tenantIdField != null) {
            tenantIdField.setAccessible(true);
            try {
				tenantIdField.set(t, UUID.fromString(getCurrentTenantId()));
			} catch (Exception e) {
				throw new ValidationException("Unable to inject tenantId into search entity", HttpStatus.INTERNAL_SERVER_ERROR.value());
			}
        }
    }

}
