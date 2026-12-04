package com.orionpay.merchant.reconciliation.infrastructure.repository;

import com.orionpay.merchant.reconciliation.domain.entity.SettlementEntry;
import com.orionpay.merchant.reconciliation.domain.repository.SettlementRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Repository
public class SettlementRepositoryImpl implements SettlementRepository {

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public SettlementEntry findById(UUID id) {
        return entityManager.find(SettlementEntry.class, id);
    }

    @Override
    @Transactional
    public void save(SettlementEntry settlementEntry) {
        // Se a entidade já possui ID, usamos merge para sincronizar o estado com o banco.
        // O merge retorna a instância gerenciada e atualiza o banco no commit da transação.
        if (entityManager.contains(settlementEntry)) {
            entityManager.flush(); // Garante a sincronização se já estiver no contexto
        } else {
            entityManager.merge(settlementEntry);
        }
    }
}
