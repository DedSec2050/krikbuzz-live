package com.krikbuzz.krikbuzz_live;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class KrikbuzzLiveApplication {

	public static void main(String[] args) {
		System.out.println("JVM Timezone: " +
            java.util.TimeZone.getDefault().getID());

    System.out.println("JVM ZoneId: " +
            java.time.ZoneId.systemDefault());
		SpringApplication.run(KrikbuzzLiveApplication.class, args);
	}

}
