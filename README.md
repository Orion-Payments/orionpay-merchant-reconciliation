# OrionPay Merchant Reconciliation Service

Este projeto implementa um serviço de reconciliação de liquidações para a plataforma OrionPay, utilizando **Spring Boot**, **Spring Batch**, **RabbitMQ** e seguindo os princípios da **Arquitetura Hexagonal (Ports & Adapters)**.

## Visão Geral do Projeto

O objetivo principal deste serviço é processar entradas de liquidação (`SettlementEntry`) que estão no status `PENDING`, verificar sua situação contábil e atualizar seu status para `SCHEDULED` ou `FAILED`. Ele utiliza uma estratégia de resiliência baseada em retentativas via mensageria e uma rede de segurança via processamento em lote.

## Estratégia de Resiliência e Fluxo de Mensageria

O sistema utiliza o RabbitMQ para processamento assíncrono com uma estratégia de **Wait Queues** e **Dead Letter Queues (DLQ)** para garantir que nenhuma liquidação seja perdida.

### Ciclo de Vida da Mensagem (Retry & DLQ)

1.  **Processamento Inicial**: A mensagem entra na `liquidation.queue` e é consumida pelo `SettlementConsumer`.
2.  **Falha Temporária**: Caso ocorra um erro (ex: timeout de banco), a mensagem é enviada para a `liquidation.retry.queue`.
3.  **Espera (Wait Queue)**: A fila de retry possui um **TTL de 30 segundos**. Durante este tempo, a mensagem fica aguardando.
4.  **Re-tentativa**: Após o TTL, a mensagem expira e volta para a `liquidation.queue` principal para uma nova tentativa.
5.  **DLQ (Final)**: Se as tentativas esgotarem, a mensagem é movida para a `liquidation.dlq` para análise manual.

### Rede de Segurança: Spring Batch Reconciler

Caso ocorra uma falha catastrófica no sistema de mensageria ou o registro fique "preso" como `PENDING` por falhas sistêmicas:
-   O **Job de Reconciliação** busca registros que estão com status `PENDING` há mais de **10 minutos**.
-   Este tempo garante que o RabbitMQ já esgotou suas tentativas automáticas.
-   O Job assume a responsabilidade, processa a liquidação e garante a integridade do banco de dados.

#### Configuração de Reinicialização (Restart & Idempotência)
O Job foi configurado com `saveState(false)` no seu `ItemReader`. Esta é uma decisão de design crítica para reconciliação:
-   O controle de progresso é gerenciado pelo **próprio estado do dado** (filtro `PENDING`) e não pelo offset do Spring Batch.
-   Isso permite que o Job falhe e seja reiniciado sem o erro de "shifting offset", garantindo que ele sempre processe o que ainda resta como pendente até completar o lote.

## Arquitetura Hexagonal (Ports & Adapters)

### 1. Camada de Domínio (Core / Hexágono)

Contém as regras de negócio e os casos de uso, isolada de tecnologias externas.

-   **`ReconcileSettlementUseCase`**: Interface para o caso de uso de reconciliação.
-   **`ProcessAccountingUseCase`**: Interface para a escrituração contábil (Partidas Dobradas).
-   **Entidades**: `SettlementEntry`, `Journal`, `LedgerEntry`, `Transaction`.

### 2. Camada de Infraestrutura (Adapters)

#### Input Adapters (Entrada)
-   **RabbitMQ Consumer**: Processa mensagens em tempo real vinda das filas de liquidação.
-   **Spring Batch Reconciler**: Motor de processamento em lote para recuperação de falhas.
-   **Scheduler**: Agendador dinâmico configurado via Cron no `application.yml`.

#### Output Adapters (Saída)
-   **Repositories**: Implementações JPA para persistência de dados nos schemas `ops`, `accounting` e `core`.

## Configuração e Execução

### Pré-requisitos
-   Java 21+
-   Maven 3.x
-   PostgreSQL (Schema conforme `context/orionpay-database.sql`)
-   RabbitMQ Server

### application.yml Principal
```yaml
app:
  reconciliation:
    cron: "0 0/5 * * * ?" # Execução a cada 5 minutos
```

### Como Rodar
1.  Certifique-se que o PostgreSQL e RabbitMQ estão rodando.
2.  Execute o script SQL em `context/orionpay-database.sql`.
3.  Execute a aplicação via Maven: `mvn spring-boot:run`.

---
**OrionPay - Reconciliation Service**
