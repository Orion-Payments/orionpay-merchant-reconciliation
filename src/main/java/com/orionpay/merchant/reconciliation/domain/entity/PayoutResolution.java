package com.orionpay.merchant.reconciliation.domain.entity;

/**
 * Enum que define as resoluções possíveis para um saque (Payout) 
 * após verificação com o banco/gateway externo.
 */
public enum PayoutResolution {
    STATUS_PAID,      // Confirmado pelo banco
    STATUS_REJECTED,  // Rejeitado pelo banco (ex: chave inválida, erro sistêmico)
    STATUS_NOT_FOUND  // Registro não encontrado no banco (não foi enviado)
}
