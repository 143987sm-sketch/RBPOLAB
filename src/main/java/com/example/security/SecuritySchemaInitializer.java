package com.example.security;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Component
public class SecuritySchemaInitializer implements ApplicationRunner {

    @PersistenceContext
    private EntityManager em;

    private final TransactionTemplate transactionTemplate;

    public SecuritySchemaInitializer(PlatformTransactionManager transactionManager) {
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    @Override
    public void run(ApplicationArguments args) {
        transactionTemplate.executeWithoutResult(status -> {
            em.createNativeQuery("alter table users add column if not exists password_hash varchar(255)").executeUpdate();
            em.createNativeQuery("alter table users add column if not exists role varchar(20)").executeUpdate();
            em.createNativeQuery("update users set role = 'USER' where role is null").executeUpdate();
        });
    }
}

