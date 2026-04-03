package com.orionpay.merchant.reconciliation.infrastructure.messaging.consumer;

import com.orionpay.merchant.reconciliation.domain.entity.SettlementEntry;

import com.orionpay.merchant.reconciliation.domain.enums.SettlementStatus;
import com.orionpay.merchant.reconciliation.domain.repository.SettlementRepository;
import com.orionpay.merchant.reconciliation.domain.usecase.ReconcileSettlementUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.support.AmqpHeaders;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class SettlementConsumer {

    private static final Logger logger = LoggerFactory.getLogger(SettlementConsumer.class);

    private final SettlementRepository settlementRepository;
    private final ReconcileSettlementUseCase reconcileSettlementUseCase;

    public SettlementConsumer(SettlementRepository settlementRepository, ReconcileSettlementUseCase reconcileSettlementUseCase) {
        this.settlementRepository = settlementRepository;
        this.reconcileSettlementUseCase = reconcileSettlementUseCase;
    }

    @RabbitListener(queues = "liquidation.queue")
    public void consume(Message message, @Header(AmqpHeaders.DELIVERY_TAG) long deliveryTag) throws Exception {
        String payload = new String(message.getBody());
        UUID settlementId = UUID.fromString(payload);
        
        logger.info("[Worker] Recebida mensagem [tag: {}] para o ID da liquidação: {}", deliveryTag, settlementId);

        SettlementEntry settlement = settlementRepository.findById(settlementId);
        if (settlement == null) {
            logger.warn("[Worker] Liquidação {} não encontrada no banco. Mensagem ignorada.", settlementId);
            return;
        }

        // Idempotência: Se já foi processado ou está sendo processado pelo Job, ignore
        if (settlement.getStatus() != SettlementStatus.PENDING) {
            logger.info("[Worker] Liquidação {} já está com status {}. Mensagem [tag: {}] ignorada.", 
                         settlementId, settlement.getStatus(), deliveryTag);
            return;
        }

        try {
            // Processa via UseCase (Core)
            reconcileSettlementUseCase.execute(settlementId);
            logger.info("[Worker] Processamento de liquidação concluído para o ID: {} [tag: {}]", settlementId, deliveryTag);
        } catch (Exception e) {
            logger.error("[Worker] Falha ao processar liquidação {}. Movendo para Retry [tag: {}]", settlementId, deliveryTag);
            // Lançar exceção para que o RabbitMQ dispare a DLX de Retry
            throw e;
        }
    }
}
