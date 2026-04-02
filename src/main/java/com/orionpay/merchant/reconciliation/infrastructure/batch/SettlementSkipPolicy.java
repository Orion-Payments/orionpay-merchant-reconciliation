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
    private static final int MAX_SKIP_COUNT = 100; // Limite total de itens pulados por execução

    @Override
    public boolean shouldSkip(@NonNull Throwable t, long skipCount) throws SkipLimitExceededException {
        // Regra 1: Limite total de itens pulados
        if (skipCount >= MAX_SKIP_COUNT) {
            logger.error("Limite máximo de pulos atingido ({}). Abortando step.", MAX_SKIP_COUNT);
            return false;
        }

        // Regra 2: Pular Exceções de Negócio (ex: dados inválidos na transação, conta não encontrada)
        // Isso permite que o Job continue processando outros registros mesmo com erros de domínio.
        if (t instanceof BusinessException) {
            logger.warn("Pulo (Skip) por erro de negócio [Item: {}]: {}", skipCount, t.getMessage());
            return true;
        }

        // Regra 3: Pular Erros de Conexão Temporários
        // Erros de rede/timeout podem ser ignorados para tentar processar outros registros que podem estar em outro shard/servidor.
        if (t instanceof ConnectException) {
            logger.warn("Pulo (Skip) por erro de conexão temporário [Item: {}]: {}", skipCount, t.getMessage());
            return true;
        }

        // Regra 4: Erros Críticos de Banco de Dados (DataAccessException)
        // Se houver um erro de sintaxe SQL ou perda de conexão total com o banco, não pular.
        // O Job deve parar para evitar um loop de erros em todos os registros.
        if (t instanceof DataAccessException) {
            logger.error("Erro crítico de banco de dados. Não será realizado o pulo. Abortando...");
            return false;
        }

        // Regra Padrão: Para qualquer outro erro desconhecido, realizar o log e pular (modo seguro)
        logger.error("Erro não esperado [Pulo: {}]. Causa: {}", skipCount, t.getClass().getSimpleName(), t);
        return true;
    }
}
