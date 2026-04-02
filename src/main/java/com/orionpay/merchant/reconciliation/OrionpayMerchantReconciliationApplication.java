package com.orionpay.merchant.reconciliation;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class OrionpayMerchantReconciliationApplication {

    public static void main(String[] args) {
        SpringApplication.run(OrionpayMerchantReconciliationApplication.class, args);
    }

}
