package com.orionpay.merchant.reconciliation.infrastructure.batch.payout;

import com.orionpay.merchant.reconciliation.domain.entity.Payout;
import com.orionpay.merchant.reconciliation.domain.entity.PayoutResolution;
import com.orionpay.merchant.reconciliation.domain.port.PaymentServicePort;
import com.orionpay.merchant.reconciliation.domain.repository.PayoutRepository;
import com.orionpay.merchant.reconciliation.domain.usecase.WithdrawMoneyUseCase;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * O ZELADOR DE PAYOUTS
 * Garante que saques em limbo ou com ledger incompleto sejam finalizados.
 */
@Component
public class PayoutReconciliationJob {

    private static final Logger logger = LoggerFactory.getLogger(PayoutReconciliationJob.class);

    private final PayoutRepository payoutRepository;
    private final PaymentServicePort paymentServicePort;
    private final WithdrawMoneyUseCase withdrawMoneyUseCase;

    public PayoutReconciliationJob(PayoutRepository payoutRepository, 
                                   PaymentServicePort paymentServicePort, 
                                   WithdrawMoneyUseCase withdrawMoneyUseCase) {
        this.payoutRepository = payoutRepository;
        this.paymentServicePort = paymentServicePort;
        this.withdrawMoneyUseCase = withdrawMoneyUseCase;
    }

    @Scheduled(cron = "${app.reconciliation.cron}")
    public void run() {
        logger.info("[ZELADOR-PAYOUT] Iniciando ciclo de auditoria e reconciliação.");

        // Busca registros antigos (mais de 2 minutos) que podem estar inconsistentes
        LocalDateTime cutoffTime = LocalDateTime.now().minusMinutes(1);
        List<Payout> payouts = payoutRepository.findPendingReconciliation(null, cutoffTime);

        if (payouts.isEmpty()) {
            logger.debug("[ZELADOR-PAYOUT] Nenhuma pendência encontrada.");
            return;
        }

        logger.info("[ZELADOR-PAYOUT] Encontrados {} registros para verificação de integridade.", payouts.size());

        for (Payout payout : payouts) {
            reconcileIndividualPayout(payout);
        }
    }

    private void reconcileIndividualPayout(Payout payout) {
        try {
            // Se o Payout já está COMPLETED no banco de dados, o Zelador age como AUDITOR
            // para garantir que a linha do Ledger não foi perdida.
            if ("COMPLETED".equals(payout.getStatus())) {
                logger.info("[ZELADOR-PAYOUT] Auditando Ledger para Payout já finalizado: {}", payout.getId());
                withdrawMoneyUseCase.confirmPayout(payout, "AUDIT_RECONCILIATION");
                return;
            }

            // Caso contrário, consulta o banco externo normalmente
            PayoutResolution resolution = paymentServicePort.checkStatus(payout.getId(), payout.getExternalReference());

            if (resolution == PayoutResolution.STATUS_PAID) {
                withdrawMoneyUseCase.confirmPayout(payout, "RECONCILIATION_ZELADOR");
                logger.info("[ZELADOR-PAYOUT] Payout {} movido para COMPLETED e Ledger sincronizado.", payout.getId());
            } else if (resolution == PayoutResolution.STATUS_REJECTED || resolution == PayoutResolution.STATUS_NOT_FOUND) {
                withdrawMoneyUseCase.failPayout(payout, "RECONCILIATION_ZELADOR", resolution.name());
                logger.warn("[ZELADOR-PAYOUT] Payout {} falhou e saldo foi estornado no Ledger.", payout.getId());
            }
        } catch (Exception e) {
            logger.error("[ZELADOR-PAYOUT] Erro ao processar registro {}: {}", payout.getId(), e.getMessage());
        }
    }
}
