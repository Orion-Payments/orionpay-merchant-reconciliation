package com.orionpay.merchant.reconciliation.infrastructure.repository;

import com.orionpay.merchant.reconciliation.domain.entity.Transaction;
import com.orionpay.merchant.reconciliation.domain.repository.TransactionRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public class TransactionRepositoryImpl implements TransactionRepository {

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public Transaction findById(UUID transactionId) {
        return entityManager.find(Transaction.class, transactionId);
    }
}
