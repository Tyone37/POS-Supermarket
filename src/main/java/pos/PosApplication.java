package pos;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class PosApplication {

    public static void main(String[] args) throws Exception {
        if (Boolean.parseBoolean(System.getenv("POS_WAIT_FOR_MYSQL"))) {
            MySqlStartup.awaitReady(System.getenv("SPRING_DATASOURCE_URL"),
                    System.getenv("SPRING_DATASOURCE_USERNAME"), System.getenv("SPRING_DATASOURCE_PASSWORD"));
        }
        SpringApplication.run(PosApplication.class, args);
    }
}
