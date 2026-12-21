package com.notification.processor.dao.interfaces;

import java.util.Optional;

public interface CacheService {

    <T> Optional<T> getByName(String tenantId, String name, Class<T> value);

    <T> Optional<T> getById(String tenantId, String id, Class<T> value);

    <T> void putByName(String tenantId, String name, T value);

    <T> void putById(String tenantId, String id, T value);

    void deleteByName(String tenantId, String name);

    void deleteById(String tenantId, String id);

}
