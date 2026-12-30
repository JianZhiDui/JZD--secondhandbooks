package com.campus.books;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/** EnableScheduling：订单 48 小时超时自动取消的每小时定时任务。 */
@EnableScheduling
@SpringBootApplication
public class SecondhandBooksApplication {
    public static void main(String[] args) {
        SpringApplication.run(SecondhandBooksApplication.class, args);
    }
}
