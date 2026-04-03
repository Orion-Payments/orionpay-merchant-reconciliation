package com.orionpay.merchant.reconciliation.infrastructure.repository;

import com.orionpay.merchant.reconciliation.domain.entity.Journal;
import com.orionpay.merchant.reconciliation.domain.entity.LedgerAccount;
import com.orionpay.merchant.reconciliation.domain.entity.LedgerEntry;
import com.orionpay.merchant.reconciliation.domain.repository.AccountingRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public class AccountingRepositoryImpl implements AccountingRepository {

    private static final Logger logger = LoggerFactory.getLogger(AccountingRepositoryImpl.class);

    @PersistenceContext
    private EntityManager entityManager;

    @Override
    public void saveJournal(Journal journal) {
        entityManager.persist(journal);
    }

    @Override
    public void saveLedgerEntry(LedgerEntry ledgerEntry) {
        entityManager.persist(ledgerEntry);
    }

    @Override
    public LedgerAccount findMerchantAccountId(UUID merchantId) {
        String query = "SELECT a FROM LedgerAccount a WHERE a.merchant.id = :merchantId";
        try {
            return entityManager.createQuery(query, LedgerAccount.class)
                    .setParameter("merchantId", merchantId)
                    .getSingleResult();
        } catch (Exception e) {
            logger.warn("Conta contábil não encontrada para o merchantId: {}", merchantId);
            return null;
        }
    }

    @Override
    public LedgerAccount findCompanyRevenueAccountId() {
        String query = "SELECT a FROM LedgerAccount a WHERE a.accountCode = 'REVENUE_MDR'";
        try {
            return entityManager.createQuery(query, LedgerAccount.class)
                    .getSingleResult();
        } catch (Exception e) {
            logger.warn("Conta de receita REVENUE_MDR não encontrada.");
            return null;
        }
    }

    @Override
    public boolean existsByTypeAndCorrelationId(String type, UUID correlationId) {
        String query = "SELECT COUNT(l) FROM LedgerEntry l WHERE l.type = :type AND l.correlationId = :correlationId";
        Long count = entityManager.createQuery(query, Long.class)
                .setParameter("type", type)
                .setParameter("correlationId", correlationId)
                .getSingleResult();
        return count > 0;
    }

    @Override
    public LedgerAccount findAccountIdByMerchantId(UUID merchantId) {
        // Correção: Selecionar a entidade (a) e acessar o id através do relacionamento (a.merchant.id)
        String query = "SELECT a FROM LedgerAccount a WHERE a.merchant.id = :merchantId";
        try {
            return entityManager
                    .createQuery(query, LedgerAccount.class)
                    .setParameter("merchantId", merchantId)
                    .getSingleResult();
        } catch (Exception e) {
            logger.error("Erro ao buscar LedgerAccount para o merchantId {}: {}", merchantId, e.getMessage());
            return null;
        }
    }
}
