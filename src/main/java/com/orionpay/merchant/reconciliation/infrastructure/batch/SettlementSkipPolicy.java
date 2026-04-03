package com.orionpay.merchant.reconciliation.infrastructure.batch;

import com.orionpay.merchant.reconciliation.domain.exception.BusinessException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.batch.core.step.skip.SkipLimitExceededException;
import org.springframework.batch.core.step.skip.SkipPolicy;
import org.springframework.dao.DataAccessException;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;

import java.net.ConnectException;

@Component
public class SettlementSkipPolicy implements SkipPolicy {

    private static final Logger logger = LoggerFactory.getLogger(SettlementSkipPolicy.class);
    private static final int MAX_SKIP_COUNT = 100;

    @Override
    public boolean shouldSkip(@NonNull Throwable t, long skipCount) throws SkipLimitExceededException {
        if (skipCount >= MAX_SKIP_COUNT) {
            return false;
        }

        // 1. Pular explicitamente erros de domínio
        if (t instanceof BusinessException) {
            logger.warn("Pulo por erro de negócio: {}", t.getMessage());
            return true;
        }

        // 2. Pular erros de rede temporários
        if (t instanceof ConnectException) {
            logger.warn("Pulo por erro de rede: {}", t.getMessage());
            return true;
        }

        // 3. NÃO pular erros de banco ou erros graves/desconhecidos (para permitir RESTART)
        // Se retornar false, o Step falha e o Job para, permitindo ser reiniciado do ponto de falha.
        logger.error("ERRO GRAVE DETECTADO. O Job será interrompido para permitir recuperação manual/restart. Causa: {}", t.getMessage());
        return false;
    }
}
