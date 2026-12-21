package com.notification.api.bootstrap;

import com.mongodb.client.MongoClient;
import com.notification.api.config.ApplicationProperties;
import com.notification.common.exception.ValidationException;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.kafka.clients.admin.AdminClient;
import org.apache.kafka.clients.admin.KafkaAdminClient;
import org.apache.kafka.clients.admin.ListTopicsResult;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.concurrent.TimeUnit;

@Component
@ConditionalOnProperty(value = "bootstrap.connection-validation.enabled", havingValue = "true", matchIfMissing = true)
@RequiredArgsConstructor
@Slf4j
public class ConnectionValidator {

    private final RedisConnectionFactory redisConnectionFactory;
    private final MongoClient mongoClient;
    private final ApplicationProperties applicationProperties;

    @PostConstruct
    public void init(){
        testRedisConnection();
        testMongoConnection();
        testKafkaConnection();
    }

    private void testRedisConnection(){
        try{
            redisConnectionFactory.getConnection().ping();
        }catch (Exception e){
            log.error("Error while connecting to Redis");
            throw e;
        }
    }

    private void testMongoConnection(){
        try{
            mongoClient.listDatabases().first();
        }catch (Exception e){
            log.error("Error while connecting to MongoDB");
            throw e;
        }
    }

    private void testKafkaConnection(){
        try(AdminClient client =
                    AdminClient.create(Map.of("bootstrap.servers",
                            applicationProperties.getBootstrapKafkaServers()))){

            ListTopicsResult topics = client.listTopics();
            topics.names().get(5, TimeUnit.SECONDS);

        }catch (Exception e){
            log.error("Error while connecting to Kafka : ", e);
            throw new ValidationException("Error while connecting to Kafka", HttpStatus.SERVICE_UNAVAILABLE.value());
        }
    }


}
