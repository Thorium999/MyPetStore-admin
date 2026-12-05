package org.csu.mypetstore;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 管理端（卖家系统）启动类。与用户端是两个独立工程，共用 MySQL 的七张业务表。
 * 端口 8081，Cookie 名 PETSTORE_ADMIN_SESSION，与用户端会话互不影响。
 */
@SpringBootApplication
public class MyPetStoreAdminApplication {

public static void main(String[] args) {
    SpringApplication.run(MyPetStoreAdminApplication.class, args);
}

}
