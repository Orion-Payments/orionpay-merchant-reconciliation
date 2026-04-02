package com.orionpay.merchant.reconciliation.infrastructure.repository;

import com.orionpay.merchant.reconciliation.domain.entity.Journal;
import com.orionpay.merchant.reconciliation.domain.entity.LedgerEntry;
import com.orionpay.merchant.reconciliation.domain.repository.AccountingRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Repository;

import java.util.UUID;

@Repository
public class AccountingRepositoryImpl implements AccountingRepository {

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
    public UUID findMerchantAccountId(UUID merchantId) {
        String query = "SELECT a.accountId FROM LedgerAccount a WHERE a.merchantId = :merchantId";
        try {
            return entityManager.createQuery(query, UUID.class)
                    .setParameter("merchantId", merchantId)
                    .getSingleResult();
        } catch (Exception e) {
            return null;
        }
    }

    @Override
    public UUID findCompanyRevenueAccountId() {
        // Busca uma conta de sistema reservada para MDR (ex: conta com código 'REVENUE_MDR')
        String query = "SELECT a.accountId FROM LedgerAccount a WHERE a.accountCode = 'REVENUE_MDR'";
        try {
            return entityManager.createQuery(query, UUID.class)
                    .getSingleResult();
        } catch (Exception e) {
            // Em um sistema real, essa conta deveria existir previamente no banco
            return null;
        }
    }
}
