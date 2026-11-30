package com.parish.parishis;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Starts the whole application, so it needs the real MySQL database. It runs only when PARISH_DB_PASSWORD is set
 * (the same variable the application uses); otherwise it is skipped and "mvn test" still passes on a machine with no database.
 */
@SpringBootTest
@EnabledIfEnvironmentVariable(named = "PARISH_DB_PASSWORD", matches = ".+")
class ParishisApplicationTests {

    @Test
    void contextLoads() {
    }

}
