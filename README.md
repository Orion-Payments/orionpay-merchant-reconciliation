# OrionPay Merchant Reconciliation Service

Este projeto implementa um serviço de reconciliação de liquidações para a plataforma OrionPay, utilizando **Spring Boot**, **Spring Batch** e seguindo os princípios da **Arquitetura Hexagonal (Ports & Adapters)**.

## Visão Geral do Projeto

O objetivo principal deste serviço é processar entradas de liquidação (`SettlementEntry`) que estão no status `PENDING`, verificar sua situação contábil e atualizar seu status para `SCHEDULED` ou `FAILED`, conforme as regras de negócio. Ele atua como um componente crítico para garantir a integridade financeira e a correta escrituração das transações dos lojistas.

## Arquitetura Hexagonal (Ports & Adapters)

A arquitetura do projeto é baseada no padrão Hexagonal, que visa isolar a lógica de negócio (Domínio) das preocupações de infraestrutura (Adapters).

### 1. Camada de Domínio (Core / Hexágono)

Esta é a parte central da aplicação, contendo as regras de negócio e os casos de uso. É agnóstica a qualquer tecnologia de infraestrutura.

-   **`SettlementEntry`**: Entidade principal que representa uma entrada de liquidação.
-   **`Journal`**: Entidade que representa um registro no diário contábil.
-   **`LedgerEntry`**: Entidade que representa um lançamento contábil.
-   **`Transaction`**: Entidade que representa uma transação original.
-   **`SettlementStatus`**: Enum que define os possíveis estados de uma liquidação.
-   **`BusinessException`**: Exceção de domínio para erros de negócio.

#### Ports (Interfaces de Domínio)

-   **`ReconcileSettlementUseCase`**: Interface que define o contrato para o caso de uso de reconciliação de liquidações.
    -   **Implementação**: `ReconcileSettlementService`
-   **`ProcessAccountingUseCase`**: Interface que define o contrato para o caso de uso de processamento contábil.
    -   **Implementação**: `ProcessAccountingService`
-   **`SettlementRepository`**: Port para acesso a dados de liquidações.
-   **`AccountingRepository`**: Port para acesso a dados contábeis (Journal, Ledger).
-   **`TransactionRepository`**: Port para acesso a dados de transações.

#### Services (Lógica de Negócio)

-   **`ReconcileSettlementService`**: Implementa `ReconcileSettlementUseCase`.
    -   Verifica se a transação já possui escrituração no Ledger.
    -   Se não possuir, dispara o `ProcessAccountingUseCase`.
    -   Atualiza o status para `SCHEDULED`.
    -   Incrementa `retry_count` em caso de falha e, após 3 erros, marca como `FAILED`.
    -   **Regra**: Não conhece classes do Spring Batch.
-   **`ProcessAccountingService`**: Implementa `ProcessAccountingUseCase`.
    -   Busca a transação original.
    -   Cria um `Journal` para agrupar os lançamentos.
    -   Cria lançamentos de `CRÉDITO` para o lojista (valor líquido) e para a OrionPay (receita de MDR), seguindo o princípio de partidas dobradas.

### 2. Camada de Infraestrutura (Adapters)

Esta camada contém as implementações dos Ports de domínio, adaptando-os a tecnologias externas (banco de dados, frameworks, etc.).

#### Input Adapters (Entrada)

-   **Spring Batch (`SettlementReconcilerJobConfig`)**: Atua estritamente como um Input Adapter.
    -   **`SettlementReconciliationScheduler`**: Componente agendado (`@Scheduled`) que dispara o `settlementReconcilerJob` em intervalos configuráveis via `application.yml`.
    -   **`JpaPagingItemReader`**: Lê `SettlementEntry` com status `PENDING` e `retry_count < 3` do banco de dados, utilizando JPA para mapeamento eficiente.
    -   **`SettlementItemProcessor`**: Delega a lógica de reconciliação para o `ReconcileSettlementUseCase` do domínio.
    -   **`SettlementItemWriter`**: Persiste as `SettlementEntry` atualizadas no banco de dados.
    -   **`SettlementSkipPolicy`**: Define regras para pular itens com erros específicos (ex: `BusinessException`, `ConnectException`) e abortar o Job em caso de erros críticos (`DataAccessException`).

#### Output Adapters (Saída)

-   **`SettlementRepositoryImpl`**: Implementa `SettlementRepository` usando **Spring Data JPA** e `EntityManager` para persistência de `SettlementEntry`.
-   **`AccountingRepositoryImpl`**: Implementa `AccountingRepository` usando **Spring Data JPA** e `EntityManager` para persistência de `Journal` e `LedgerEntry`, além de buscar IDs de contas contábeis.
-   **`TransactionRepositoryImpl`**: Implementa `TransactionRepository` usando **Spring Data JPA** e `EntityManager` para buscar `Transaction` por ID.

## Configuração e Execução

### Pré-requisitos

-   Java 21+
-   Maven 3.x
-   PostgreSQL (com as tabelas criadas conforme `context/orionpay-database.sql`)

### Configuração do Banco de Dados

O arquivo `context/orionpay-database.sql` contém o esquema das tabelas necessárias para o funcionamento do serviço. Certifique-se de executá-lo em seu banco de dados PostgreSQL.

### `application.yml`

O arquivo `src/main/resources/application.yml` contém as configurações essenciais:

-   **Conexão com o Banco de Dados**: `spring.datasource.*`
-   **JPA**: `spring.jpa.*` para Hibernate e dialeto PostgreSQL.
-   **Spring Batch**:
    -   `spring.batch.job.enabled: false`: Impede a execução automática do Job na inicialização.
    -   `spring.batch.jdbc.initialize-schema: always`: Cria as tabelas de controle do Spring Batch se não existirem.
-   **Agendamento**: `app.reconciliation.cron` para configurar a frequência do Job.

### `logback-spring.xml`

O arquivo `src/main/resources/logback-spring.xml` configura o sistema de logging, com logs em português e níveis de detalhe específicos para o domínio e o Spring Batch.

### Como Rodar

1.  **Clonar o Repositório**:
    ```bash
    git clone <URL_DO_REPOSITORIO>
    cd orionpay-merchant-reconciliation
    ```
2.  **Configurar o Banco de Dados**:
    -   Crie o banco de dados `orion_payments` no PostgreSQL.
    -   Execute o script `context/orionpay-database.sql`.
    -   Certifique-se de que as credenciais no `application.yml` (`username: postgres`, `password: admin`) correspondam às suas configurações.
3.  **Adicionar `spring-boot-starter-web` (Opcional, mas recomendado para manter o serviço ativo)**:
    Para que o agendador (`@Scheduled`) funcione continuamente e a aplicação não finalize após a inicialização, é recomendado adicionar a dependência web ao `pom.xml`:
    ```xml
    <dependency>
        <groupId>org.springframework.boot</groupId>
        <artifactId>spring-boot-starter-web</artifactId>
    </dependency>
    ```
    Após adicionar, execute `mvn clean install`.
4.  **Executar a Aplicação**:
    ```bash
    mvn spring-boot:run
    ```

A aplicação será iniciada e o `SettlementReconciliationScheduler` começará a disparar o Job de reconciliação conforme a expressão cron configurada. Os logs detalharão o processo de leitura, processamento e escrita das liquidações.

## Contribuição

Sinta-se à vontade para contribuir com melhorias, correções de bugs ou novas funcionalidades.

---
**OrionPay - Reconciliation Service**
