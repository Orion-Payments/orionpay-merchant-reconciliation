package com.orionpay.merchant.reconciliation.infrastructure.repository;

import com.orionpay.merchant.reconciliation.domain.entity.Payout;
import com.orionpay.merchant.reconciliation.domain.repository.PayoutRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Repository
public class PayoutRepositoryImpl implements PayoutRepository {

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public List<Payout> findPendingReconciliation(String status, LocalDateTime cutoffTime) {
        // BUSCA CRÍTICA: Busca tanto saques aguardando banco quanto saques já completados 
        // mas que podem estar com o Ledger inconsistente (Zelador Auditor).
        String query = "SELECT p FROM Payout p WHERE p.status IN ('WAITING_BANK_CONFIRMATION', 'COMPLETED') " +
                       "AND p.createdAt < :cutoffTime";
        return entityManager.createQuery(query, Payout.class)
                .setParameter("cutoffTime", cutoffTime)
                .getResultList();
    }

    @Override
    public Payout findById(UUID id) {
        return entityManager.find(Payout.class, id);
    }

    @Override
    public void save(Payout payout) {
        if (entityManager.find(Payout.class, payout.getId()) == null) {
            entityManager.persist(payout);
        } else {
            entityManager.merge(payout);
        }
    }
}
